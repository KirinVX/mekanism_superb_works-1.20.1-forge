package com.kirinvx.mekanismsuperbworks.recipe;

import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import com.kirinvx.mekanismsuperbworks.config.SafeTomlParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.tags.ITag;
import net.minecraftforge.registries.tags.ITagManager;

/**
 * Immutable recipe snapshot built from the server's active RecipeManager on start / datapack
 * reload. It holds every valid SBW assembling recipe (container and item results) and provides:
 * dismantle lookup by container NBT and recipe-marker selection by result. Snapshots are replaced
 * atomically, never mutated on the tick path.
 */
public final class AssemblyRecipeIndex {
    public static final ResourceLocation RECIPE_TYPE_ID = ResourceLocation.fromNamespaceAndPath("superbwarfare", "vehicle_assembling");
    private static final String SBW_MOD_ID = "superbwarfare";
    private static final String INSTANTUNIFY_MOD_ID = "instantunify";
    private static final String INSTANTUNIFY_FILE = "instantunify-common.toml";

    public record ResultKey(ResourceLocation itemId, @Nullable ResourceLocation entityType) {
    }

    public record DismantleLookup(@Nullable AssemblyRecipe recipe, boolean ambiguous) {
        public static DismantleLookup none() {
            return new DismantleLookup(null, false);
        }
    }

    public record MarkerLookup(@Nullable AssemblyRecipe recipe, boolean ambiguous) {
    }

    private final long generation;
    private final Map<ResourceLocation, AssemblyRecipe> byId;
    private final Map<ResultKey, List<AssemblyRecipe>> byResult;

    private AssemblyRecipeIndex(long generation, List<AssemblyRecipe> recipes,
                                Map<ResultKey, List<AssemblyRecipe>> byResult) {
        this.generation = generation;
        Map<ResourceLocation, AssemblyRecipe> ids = new LinkedHashMap<>();
        for (AssemblyRecipe recipe : recipes) {
            ids.put(recipe.id(), recipe);
        }
        this.byId = Map.copyOf(ids);
        this.byResult = Map.copyOf(byResult);
    }

    public static AssemblyRecipeIndex empty(long generation) {
        return new AssemblyRecipeIndex(generation, List.of(), Map.of());
    }

    public long generation() {
        return generation;
    }

    @Nullable
    public AssemblyRecipe findById(ResourceLocation id) {
        return id == null ? null : byId.get(id);
    }

    /** SBW container results carry BlockEntityTag.EntityType on the result item stack. */
    @Nullable
    public static ResourceLocation readContainerEntityType(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CompoundTag root = stack.getTag();
        if (root == null || !root.contains("BlockEntityTag", Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag blockEntity = root.getCompound("BlockEntityTag");
        if (!blockEntity.contains("EntityType", Tag.TAG_STRING)) {
            return null;
        }
        String raw = blockEntity.getString("EntityType");
        return raw.isEmpty() ? null : ResourceLocation.tryParse(raw);
    }

    public static ResultKey resultKey(ItemStack stack) {
        ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return new ResultKey(itemId == null ? ResourceLocation.fromNamespaceAndPath("minecraft", "air") : itemId,
                readContainerEntityType(stack));
    }

    /**
     * @param allowNonContainer whether item-result (non-container) recipes take part.
     */
    public DismantleLookup findDismantle(ItemStack input, boolean allowNonContainer) {
        if (input == null || input.isEmpty()) {
            return DismantleLookup.none();
        }
        ResultKey key = resultKey(input);
        if (key.entityType() == null && !allowNonContainer) {
            return DismantleLookup.none();
        }
        List<AssemblyRecipe> group = byResult.get(key);
        if (group == null || group.isEmpty()) {
            return DismantleLookup.none();
        }
        if (group.size() > 1) {
            return new DismantleLookup(null, true);
        }
        return new DismantleLookup(group.get(0), false);
    }

    public MarkerLookup findMarker(ItemStack marker) {
        if (marker == null || marker.isEmpty()) {
            return new MarkerLookup(null, false);
        }
        List<AssemblyRecipe> group = byResult.get(resultKey(marker));
        if (group == null || group.isEmpty()) {
            return new MarkerLookup(null, false);
        }
        if (group.size() > 1) {
            return new MarkerLookup(null, true);
        }
        return new MarkerLookup(group.get(0), false);
    }

    public static AssemblyRecipeIndex build(MinecraftServer server, long generation, String trigger) {
        return build(server.getRecipeManager(), server.registryAccess(), generation, trigger);
    }

    /** Same immutable snapshot builder, but usable on the client's synced RecipeManager (no packets). */
    public static AssemblyRecipeIndex build(RecipeManager recipeManager, RegistryAccess registryAccess, long generation, String trigger) {
        long startedNanos = System.nanoTime();
        if (!ModList.get().isLoaded(SBW_MOD_ID)) {
            MekanismSuperbWorks.LOGGER.warn("[MSW] index trigger={} generation={} status=missing_superbwarfare", trigger, generation);
            return empty(generation);
        }
        String sbwVersion = ModList.get().getModContainerById(SBW_MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString()).orElse("unknown");
        if (!VersionGate.isSupportedSbwVersion(sbwVersion)) {
            MekanismSuperbWorks.LOGGER.warn("[MSW] index trigger={} generation={} status=unsupported_superbwarfare version={} verified={}",
                    trigger, generation, sbwVersion, VersionGate.VERIFIED_SBW_VERSION);
            return empty(generation);
        }
        SbwRecipeAdapter adapter;
        try {
            adapter = SbwRecipeAdapter.create();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            MekanismSuperbWorks.LOGGER.warn("[MSW] index trigger={} generation={} status=adapter_unavailable reason={}",
                    trigger, generation, safeMessage(exception));
            return empty(generation);
        }
        UnifySnapshot unify = loadUnifySnapshot();
        TagResolver tags = new TagResolver(unify.config());
        int scanned = 0;
        int skippedInvalid = 0;
        int containerCount = 0;
        int itemCount = 0;
        List<AssemblyRecipe> valid = new ArrayList<>();
        for (Recipe<?> recipe : recipeManager.getRecipes()) {
            ResourceLocation actualType = ForgeRegistries.RECIPE_TYPES.getKey(recipe.getType());
            if (!RECIPE_TYPE_ID.equals(actualType)) {
                continue;
            }
            scanned++;
            ResourceLocation recipeId = recipe.getId();
            try {
                String rawEntityType = adapter.readEntityResult(recipe);
                ItemStack result = recipe.getResultItem(registryAccess).copy();
                if (result.isEmpty() || result.getItem() == Items.AIR) {
                    skippedInvalid++;
                    MekanismSuperbWorks.LOGGER.warn("[MSW] skip recipe={} reason=empty_result", recipeId);
                    continue;
                }
                boolean container = rawEntityType != null && !rawEntityType.isBlank();
                ResourceLocation declaredEntity = null;
                if (container) {
                    declaredEntity = ResourceLocation.tryParse(rawEntityType);
                    ResourceLocation canonicalEntity = readContainerEntityType(result);
                    if (declaredEntity == null || canonicalEntity == null || !declaredEntity.equals(canonicalEntity)) {
                        skippedInvalid++;
                        MekanismSuperbWorks.LOGGER.warn("[MSW] skip recipe={} reason=non_canonical_container_result declared={} canonical={}",
                                recipeId, declaredEntity, canonicalEntity);
                        continue;
                    }
                }
                List<SbwRecipeAdapter.RawInput> rawInputs = adapter.readInputs(recipe);
                if (rawInputs.isEmpty()) {
                    skippedInvalid++;
                    MekanismSuperbWorks.LOGGER.warn("[MSW] skip recipe={} reason=empty_inputs", recipeId);
                    continue;
                }
                List<AssemblyRecipe.IngredientSpec> inputs = new ArrayList<>();
                LinkedHashMap<Item, Long> totals = new LinkedHashMap<>();
                String invalid = null;
                for (int i = 0; i < rawInputs.size(); i++) {
                    SbwRecipeAdapter.RawInput raw = rawInputs.get(i);
                    SbwIngredientContract.NormalizedInput normalized;
                    try {
                        normalized = SbwIngredientContract.normalize(raw.ingredientString(), raw.count());
                    } catch (IngredientAmountParser.IngredientFormatException exception) {
                        invalid = "input[" + i + "]: " + exception.getMessage();
                        break;
                    }
                    ResourceLocation ingredientId = ResourceLocation.tryParse(normalized.resourceLocation());
                    if (ingredientId == null) {
                        invalid = "input[" + i + "]: invalid resource location";
                        break;
                    }
                    Item item;
                    if (normalized.tag()) {
                        item = tags.resolve(ingredientId);
                        if (item == null) {
                            invalid = "input[" + i + "]: tag #" + ingredientId + " unresolved";
                            break;
                        }
                    } else {
                        item = ForgeRegistries.ITEMS.getValue(ingredientId);
                        if (item == null || item == Items.AIR) {
                            invalid = "input[" + i + "]: unregistered/air item " + ingredientId;
                            break;
                        }
                    }
                    inputs.add(new AssemblyRecipe.IngredientSpec(normalized.tag(), ingredientId, normalized.count()));
                    totals.merge(item, (long) normalized.count(), Long::sum);
                }
                if (invalid != null) {
                    skippedInvalid++;
                    MekanismSuperbWorks.LOGGER.warn("[MSW] skip recipe={} reason={}", recipeId, invalid);
                    continue;
                }
                if (totals.isEmpty()) {
                    skippedInvalid++;
                    continue;
                }
                List<AssemblyRecipe.OutputSpec> outputs = new ArrayList<>();
                for (Map.Entry<Item, Long> entry : totals.entrySet()) {
                    outputs.add(new AssemblyRecipe.OutputSpec(new ItemStack(entry.getKey()), entry.getValue()));
                }
                valid.add(new AssemblyRecipe(recipeId, result, declaredEntity, container, inputs, outputs));
                if (container) {
                    containerCount++;
                } else {
                    itemCount++;
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
                skippedInvalid++;
                MekanismSuperbWorks.LOGGER.warn("[MSW] skip recipe={} reason=adapter_or_build_error: {}", recipeId, safeMessage(exception));
            }
        }
        Map<ResultKey, List<AssemblyRecipe>> byResult = new LinkedHashMap<>();
        for (AssemblyRecipe recipe : valid) {
            byResult.computeIfAbsent(resultKey(recipe.result()), ignored -> new ArrayList<>()).add(recipe);
        }
        long elapsedMillis = (System.nanoTime() - startedNanos) / 1_000_000L;
        MekanismSuperbWorks.LOGGER.info("[MSW] index trigger={} generation={} scanned={} valid={} container={} item={} skipped={} elapsed_ms={} sbw={} unify={}",
                trigger, generation, scanned, valid.size(), containerCount, itemCount,
                skippedInvalid, elapsedMillis, sbwVersion, unify.config() == null ? unify.defaultSource() : "valid_snapshot");
        return new AssemblyRecipeIndex(generation, valid, byResult);
    }

    private static String safeMessage(Throwable throwable) {
        String message = throwable.getMessage();
        return message == null || message.isBlank() ? throwable.getClass().getSimpleName() : message.replace('\n', ' ');
    }

    private static UnifySnapshot loadUnifySnapshot() {
        if (!ModList.get().isLoaded(INSTANTUNIFY_MOD_ID)) {
            return new UnifySnapshot(null, "instantunify_not_loaded");
        }
        String version = ModList.get().getModContainerById(INSTANTUNIFY_MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString()).orElse("unknown");
        if (!VersionGate.isSupportedInstantUnifyVersion(version)) {
            MekanismSuperbWorks.LOGGER.warn("[MSW] InstantUnify version {} unsupported; using tag fallback", version);
            return new UnifySnapshot(null, "invalid_instantunify_config");
        }
        Path file = FMLPaths.CONFIGDIR.get().resolve(INSTANTUNIFY_FILE);
        if (!Files.isRegularFile(file)) {
            MekanismSuperbWorks.LOGGER.warn("[MSW] InstantUnify config {} missing; using tag fallback", file);
            return new UnifySnapshot(null, "invalid_instantunify_config");
        }
        try {
            if (Files.size(file) > SafeTomlParser.MAX_BYTES) {
                return new UnifySnapshot(null, "invalid_instantunify_config");
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            UnifyConfig config = UnifyConfigParser.parse(text);
            return new UnifySnapshot(config, "valid_snapshot");
        } catch (IOException | RuntimeException | UnifyConfigParser.UnifyConfigException exception) {
            MekanismSuperbWorks.LOGGER.warn("[MSW] InstantUnify config {} unusable ({}); using tag fallback", file, safeMessage(exception));
            return new UnifySnapshot(null, "invalid_instantunify_config");
        }
    }

    private record UnifySnapshot(UnifyConfig config, String defaultSource) {
    }

    private static final class TagResolver {
        private final UnifyConfig config;
        private final Map<String, TagSelector.Selection> resolved = new LinkedHashMap<>();

        private TagResolver(UnifyConfig config) {
            this.config = config;
        }

        private Item resolve(ResourceLocation tagId) {
            String key = tagId.toString();
            if (resolved.containsKey(key)) {
                TagSelector.Selection previous = resolved.get(key);
                return previous == null ? null : itemOf(previous.itemId());
            }
            List<String> members = directMemberIds(tagId);
            TagSelector.Selection selection;
            try {
                selection = TagSelector.select(config, key, members,
                        equivalent -> {
                            ResourceLocation id = ResourceLocation.tryParse(equivalent);
                            return id == null ? List.of() : directMemberIds(id);
                        });
            } catch (RuntimeException exception) {
                MekanismSuperbWorks.LOGGER.warn("[MSW] tag={} selection_error={}", key, safeMessage(exception));
                selection = null;
            }
            Item selected = selection == null ? null : itemOf(selection.itemId());
            if (selection != null && selected == null) {
                selection = TagSelector.select(null, key, members, ignored -> List.of());
                selected = selection == null ? null : itemOf(selection.itemId());
            }
            resolved.put(key, selection);
            return selected;
        }

        private static Item itemOf(String rawId) {
            ResourceLocation id = ResourceLocation.tryParse(rawId);
            if (id == null) {
                return null;
            }
            Item item = ForgeRegistries.ITEMS.getValue(id);
            return item == null || item == Items.AIR ? null : item;
        }

        private static List<String> directMemberIds(ResourceLocation tagId) {
            ITagManager<Item> tagManager = ForgeRegistries.ITEMS.tags();
            if (tagManager == null) {
                return List.of();
            }
            ITag<Item> tag = tagManager.getTag(TagKey.create(Registries.ITEM, tagId));
            if (tag == null || tag.isEmpty()) {
                return List.of();
            }
            TreeSet<String> ids = new TreeSet<>();
            for (Item item : tag) {
                if (item == null || item == Items.AIR) {
                    continue;
                }
                ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
                if (id != null) {
                    ids.add(id.toString());
                }
            }
            return List.copyOf(ids);
        }
    }
}

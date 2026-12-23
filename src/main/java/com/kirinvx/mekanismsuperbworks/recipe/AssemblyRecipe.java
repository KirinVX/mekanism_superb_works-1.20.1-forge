package com.kirinvx.mekanismsuperbworks.recipe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Immutable view of one Superb Warfare {@code vehicle_assembling} recipe as it can be used by the
 * Assembly Table. SBW recipe classes never leak beyond the builder; only vanilla items/stacks and
 * plain data are stored.
 */
public record AssemblyRecipe(
        ResourceLocation id,
        ItemStack result,
        @Nullable ResourceLocation entityType,
        boolean containerResult,
        List<IngredientSpec> inputs,
        List<OutputSpec> outputs
) {
    public AssemblyRecipe {
        result = result.copy();
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
    }

    @Override
    public ItemStack result() {
        return result.copy();
    }

    public record IngredientSpec(boolean tag, ResourceLocation id, int count) {
        public boolean matches(Item item) {
            if (item == null || item == Items.AIR) {
                return false;
            }
            if (tag) {
                return item.getDefaultInstance().is(TagKey.create(Registries.ITEM, id));
            }
            return id.equals(ForgeRegistries.ITEMS.getKey(item));
        }

    }

    public record OutputSpec(ItemStack template, long amount) {
        public OutputSpec {
            template = template.copyWithCount(1);
        }

        @Override
        public ItemStack template() {
            return template.copy();
        }
    }

    /**
     * At-least input match: every recipe line is satisfied, but extra items are allowed and simply
     * stay in the input grid. Backtracking handles tags / items that can satisfy several lines.
     */
    public boolean matchesAtLeast(Map<Item, Integer> counts) {
        Map<Item, Integer> remaining = new LinkedHashMap<>();
        for (Map.Entry<Item, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > 0) {
                remaining.put(entry.getKey(), entry.getValue());
            }
        }
        return satisfyLine(0, remaining);
    }

    private boolean satisfyLine(int line, Map<Item, Integer> remaining) {
        if (line >= inputs.size()) {
            return true;
        }
        IngredientSpec spec = inputs.get(line);
        for (Item item : new ArrayList<>(remaining.keySet())) {
            int have = remaining.getOrDefault(item, 0);
            if (have < spec.count() || !spec.matches(item)) {
                continue;
            }
            remaining.put(item, have - spec.count());
            if (satisfyLine(line + 1, remaining)) {
                remaining.put(item, have);
                return true;
            }
            remaining.put(item, have);
        }
        return false;
    }

    /**
     * Returns exactly what should be consumed per item to satisfy every recipe line, or null if
     * the grid does not satisfy the recipe. Extra items are deliberately absent from the plan, so
     * they remain in their slots after the cycle.
     */
    @Nullable
    public Map<Item, Integer> planConsumption(Map<Item, Integer> counts) {
        Map<Item, Integer> remaining = new LinkedHashMap<>();
        for (Map.Entry<Item, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > 0) {
                remaining.put(entry.getKey(), entry.getValue());
            }
        }
        Map<Item, Integer> plan = new LinkedHashMap<>();
        return planLine(0, remaining, plan) ? plan : null;
    }

    private boolean planLine(int line, Map<Item, Integer> remaining, Map<Item, Integer> plan) {
        if (line >= inputs.size()) {
            return true;
        }
        IngredientSpec spec = inputs.get(line);
        for (Item item : new ArrayList<>(remaining.keySet())) {
            int have = remaining.getOrDefault(item, 0);
            if (have < spec.count() || !spec.matches(item)) {
                continue;
            }
            int before = plan.getOrDefault(item, 0);
            remaining.put(item, have - spec.count());
            plan.put(item, before + spec.count());
            if (planLine(line + 1, remaining, plan)) {
                remaining.put(item, have);
                return true;
            }
            remaining.put(item, have);
            if (before == 0) {
                plan.remove(item);
            } else {
                plan.put(item, before);
            }
        }
        return false;
    }
}

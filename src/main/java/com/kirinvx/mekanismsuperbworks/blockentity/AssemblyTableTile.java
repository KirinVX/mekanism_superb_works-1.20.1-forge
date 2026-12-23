package com.kirinvx.mekanismsuperbworks.blockentity;

import com.kirinvx.mekanismsuperbworks.balance.RetainedAmount;
import com.kirinvx.mekanismsuperbworks.balance.RetentionCalculator;
import com.kirinvx.mekanismsuperbworks.balance.RetentionEntry;
import com.kirinvx.mekanismsuperbworks.balance.RetentionPlan;
import com.kirinvx.mekanismsuperbworks.balance.WeightResolver;
import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import com.kirinvx.mekanismsuperbworks.config.ConfigManager;
import com.kirinvx.mekanismsuperbworks.config.Settings;
import com.kirinvx.mekanismsuperbworks.inventory.AssemblySlot;
import com.kirinvx.mekanismsuperbworks.machine.MachineMode;
import com.kirinvx.mekanismsuperbworks.machine.MachineStatus;
import com.kirinvx.mekanismsuperbworks.recipe.AssemblyRecipe;
import com.kirinvx.mekanismsuperbworks.recipe.AssemblyRecipeIndex;
import com.kirinvx.mekanismsuperbworks.recipe.RecipeIndexManager;
import com.kirinvx.mekanismsuperbworks.registry.ModRegistry;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.chemical.gas.IGasTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.FloatingLong;
import mekanism.client.sound.SoundHandler;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableBoolean;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.container.sync.SyncableItemStack;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.chemical.GasInventorySlot;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.common.config.MekanismConfig;
import mekanism.common.tile.interfaces.IHasDumpButton;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registries.MekanismGases;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Assembly Table tile built on Mekanism's configurable machine base. It supports dismantling
 * (single container input -> 6x4 material outputs), precise dismantling (rare guarantee) and
 * assembling (6x4 inputs -> single output), with Mekanism upgrades, gas/energy, side config,
 * security, redstone and capability integration inheriting from the MEK base classes.
 */
public class AssemblyTableTile extends TileEntityConfigurableMachine implements IHasDumpButton {
    public static final int GRID_COLS = 6;
    public static final int GRID_ROWS = 4;
    public static final int GRID_SIZE = GRID_COLS * GRID_ROWS;
    public static final int GRID_X = 8;
    public static final int GRID_Y = 59;
    public static final int SINGLE_X = 152;
    public static final int SINGLE_Y = 77;
    public static final int MARKER_X = 131;
    public static final int MARKER_Y = 16;
    public static final int DUMP_X = 128;
    public static final int DUMP_Y = 38;
    /** Mini chemical bar (GuiChemicalBar, chemical-injection-chamber style), not a slot. */
    public static final int GAS_BAR_X = 127;
    public static final int GAS_BAR_Y = 93;
    public static final int GAS_BAR_W = 8;
    public static final int GAS_BAR_H = 14;
    public static final int GAS_SLOT_X = 124;
    public static final int GAS_SLOT_Y = 113;
    public static final int ENERGY_BAR_X = 163;
    public static final int ENERGY_BAR_Y = 14;
    public static final int ENERGY_SLOT_X = 8;
    public static final int ENERGY_SLOT_Y = 36;
    public static final int PROGRESS_X = 119;
    public static final int PROGRESS_Y = 82;
    public static final int STATUS_X = 27;
    public static final int STATUS_Y = 14;
    public static final int STATUS_W = 88;
    public static final int STATUS_H = 40;
    public static final int PRECISION_SWITCH_X = 97;
    public static final int PRECISION_SWITCH_Y = 26;

    private List<AssemblySlot> gridSlots;
    private AssemblySlot singleSlot;
    private GasInventorySlot gasSlot;
    private EnergyInventorySlot energySlot;
    private MachineEnergyContainer<AssemblyTableTile> energyContainer;
    private IGasTank gasTank;

    @Nullable
    private SoundInstance mswActiveSound;
    private int mswSoundCooldown;

    private MachineMode mode = MachineMode.DISMANTLE;
    private boolean precision;
    private MachineStatus status = MachineStatus.IDLE;
    private ItemStack recipeMarker = ItemStack.EMPTY;
    private int progress;
    private int hintTicks;

    @Nullable
    private ResourceLocation boundRecipeId;
    private boolean hasPending;
    private final List<ItemStack> pendingOutputs = new ArrayList<>();

    public AssemblyTableTile(BlockPos pos, BlockState state) {
        super(ModRegistry.ASSEMBLY_TABLE, pos, state);
        configureSides();
    }

    private void configureSides() {
        rebuildConfigComponent();
        ejectorComponent = new TileComponentEjector(this);
    }

    /**
     * Rebuild the whole MEK config component instead of only re-calling setupItemIOConfig:
     * ConfigInfo keeps a container->DataType mapping that is append-only, so an in-place rebuild
     * would keep stale role classifications (GUI slot colors and side data types) from the old mode.
     */
    private void rebuildConfigComponent() {
        if (configComponent != null) {
            getComponents().remove(configComponent);
        }
        configComponent = new TileComponentConfig(this, TransmissionType.ITEM, TransmissionType.GAS, TransmissionType.ENERGY);
        configureItemRoles();
        configComponent.setupInputConfig(TransmissionType.GAS, gasTank);
        configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer);
    }

    /**
     * Item side configuration follows the current role: dismantle = single input + 6x4 outputs,
     * assemble = 6x4 inputs + single output. Rebuilding the item config on a mode switch keeps
     * MEK's side tab, capability exposure and GUI slot colors aligned with the actual roles.
     */
    private void configureItemRoles() {
        if (configComponent == null || singleSlot == null || gasSlot == null || energySlot == null || gridSlots == null) {
            return;
        }
        List<IInventorySlot> inputs = new ArrayList<>();
        List<IInventorySlot> outputs = new ArrayList<>();
        if (mode == MachineMode.DISMANTLE) {
            inputs.add(singleSlot);
            inputs.add(gasSlot);
            outputs.addAll(gridSlots);
        } else {
            inputs.addAll(gridSlots);
            inputs.add(gasSlot);
            outputs.add(singleSlot);
        }
        // setupItemIOConfig calls ConfigInfo.setDefaults(), which would wipe the player's per-side
        // input/output choices. Preserve them across every role rebuild (mode switch and cycle end).
        Map<RelativeSide, DataType> savedSides = snapshotItemSides();
        configComponent.setupItemIOConfig(inputs, outputs, energySlot, false);
        restoreItemSides(savedSides);
    }

    private Map<RelativeSide, DataType> snapshotItemSides() {
        ConfigInfo itemConfig = configComponent == null ? null : configComponent.getConfig(TransmissionType.ITEM);
        if (itemConfig == null) {
            return Map.of();
        }
        Map<RelativeSide, DataType> sides = new EnumMap<>(RelativeSide.class);
        for (RelativeSide side : RelativeSide.values()) {
            DataType type = itemConfig.getDataType(side);
            if (type != null) {
                sides.put(side, type);
            }
        }
        return sides;
    }

    private void restoreItemSides(Map<RelativeSide, DataType> sides) {
        ConfigInfo itemConfig = configComponent == null ? null : configComponent.getConfig(TransmissionType.ITEM);
        if (itemConfig == null) {
            return;
        }
        for (Map.Entry<RelativeSide, DataType> entry : sides.entrySet()) {
            itemConfig.setDataType(entry.getValue(), entry.getKey());
        }
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this::getDirection, this::getConfig);
        gridSlots = new ArrayList<>();
        singleSlot = new AssemblySlot(this, AssemblySlot.Kind.SINGLE, listener, SINGLE_X, SINGLE_Y);
        builder.addSlot(singleSlot);
        for (int row = 0; row < GRID_ROWS; row++) {
            for (int col = 0; col < GRID_COLS; col++) {
                AssemblySlot slot = new AssemblySlot(this, AssemblySlot.Kind.GRID, listener,
                        GRID_X + col * 18, GRID_Y + row * 18);
                gridSlots.add(slot);
                builder.addSlot(slot);
            }
        }
        gasSlot = GasInventorySlot.fillOrConvert(gasTank, this::getLevel, listener, GAS_SLOT_X, GAS_SLOT_Y);
        // The minus overlay marks this as a chemical input slot. It only fills the machine tank;
        // the gauge dropper on the mini chemical bar still provides extraction.
        gasSlot.setSlotOverlay(SlotOverlay.MINUS);
        builder.addSlot(gasSlot);
        energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, ENERGY_SLOT_X, ENERGY_SLOT_Y);
        builder.addSlot(energySlot);
        return builder.build();
    }

    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this::getDirection, this::getConfig);
        energyContainer = MachineEnergyContainer.input(this, listener);
        builder.addContainer(energyContainer);
        return builder.build();
    }

    @Override
    public IChemicalTankHolder<mekanism.api.chemical.gas.Gas, mekanism.api.chemical.gas.GasStack, IGasTank> getInitialGasTanks(IContentsListener listener) {
        ChemicalTankHelper<mekanism.api.chemical.gas.Gas, mekanism.api.chemical.gas.GasStack, IGasTank> builder =
                ChemicalTankHelper.forSideGasWithConfig(this::getDirection, this::getConfig);
        Settings settings = ConfigManager.settings();
        gasTank = mekanism.api.chemical.ChemicalTankBuilder.GAS.create(
                settings.gasCapacityMb(),
                mekanism.api.chemical.ChemicalTankBuilder.GAS.notExternal,
                mekanism.api.chemical.ChemicalTankBuilder.GAS.alwaysTrueBi,
                gas -> gas == MekanismGases.ETHENE.get(),
                listener);
        builder.addTank(gasTank);
        return builder.build();
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableInt.create(() -> mode.id(), value -> mode = MachineMode.byId(value)));
        container.track(SyncableBoolean.create(() -> precision, value -> precision = value));
        container.track(SyncableInt.create(() -> status.ordinal(), value -> status = statusByOrdinal(value)));
        container.track(SyncableInt.create(() -> progress, value -> progress = Math.max(0, value)));
        container.track(SyncableInt.create(() -> hintTicks, value -> hintTicks = Math.max(0, value)));
        container.track(SyncableItemStack.create(() -> recipeMarker, value -> recipeMarker = value == null ? ItemStack.EMPTY : value));
    }

    private static MachineStatus statusByOrdinal(int ordinal) {
        MachineStatus[] values = MachineStatus.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : MachineStatus.IDLE;
    }

    // ---- persistence ----

    @Override
    protected void addGeneralPersistentData(CompoundTag tag) {
        super.addGeneralPersistentData(tag);
        tag.putInt("MswMode", mode.id());
        tag.putBoolean("MswPrecision", precision);
        if (!recipeMarker.isEmpty()) {
            tag.put("MswMarker", recipeMarker.save(new CompoundTag()));
        }
        if (boundRecipeId != null) {
            tag.putString("MswBoundRecipe", boundRecipeId.toString());
        }
        tag.putInt("MswProgress", progress);
        tag.putBoolean("MswHasPending", hasPending);
        if (hasPending) {
            ListTag list = new ListTag();
            for (ItemStack stack : pendingOutputs) {
                if (!stack.isEmpty()) {
                    list.add(stack.save(new CompoundTag()));
                }
            }
            tag.put("MswPendingOutputs", list);
        }
    }

    @Override
    protected void loadGeneralPersistentData(CompoundTag tag) {
        super.loadGeneralPersistentData(tag);
        mode = MachineMode.byId(tag.getInt("MswMode"));
        precision = tag.getBoolean("MswPrecision");
        if (precision && mode != MachineMode.DISMANTLE) {
            precision = false;
        }
        recipeMarker = tag.contains("MswMarker", Tag.TAG_COMPOUND)
                ? ItemStack.of(tag.getCompound("MswMarker")) : ItemStack.EMPTY;
        boundRecipeId = tag.contains("MswBoundRecipe", Tag.TAG_STRING)
                ? ResourceLocation.tryParse(tag.getString("MswBoundRecipe")) : null;
        progress = Math.max(0, tag.getInt("MswProgress"));
        hasPending = tag.getBoolean("MswHasPending");
        pendingOutputs.clear();
        if (hasPending && tag.contains("MswPendingOutputs", Tag.TAG_LIST)) {
            for (Tag element : tag.getList("MswPendingOutputs", Tag.TAG_COMPOUND)) {
                ItemStack stack = ItemStack.of((CompoundTag) element);
                if (!stack.isEmpty()) {
                    pendingOutputs.add(stack);
                }
            }
        }
        status = MachineStatus.IDLE;
    }

    // ---- server tick / processing ----

    @Override
    protected void onUpdateServer() {
        super.onUpdateServer();
        if (gasSlot != null) {
            gasSlot.fillTankOrConvert();
        }
        if (energySlot != null) {
            energySlot.fillContainerOrConvert();
        }
        if (hintTicks > 0) {
            hintTicks--;
        }
        processServer();
        ejectOutputs();
    }

    // ---- client sound controller (MEK loop sound, edge/cooldown guarded) ----

    /**
     * MEK's default per-tile updateSound path restarted/interleaved loop instances in the test
     * environment. We disable that path for this tile and own one looping SoundInstance: it is
     * started at most once per activation (or after a 20-tick retry cooldown), never inserted on
     * every tick, stops when the machine is not active, and is stopped explicitly on removal.
     */
    @Override
    protected boolean canPlaySound() {
        return false;
    }

    @Override
    protected void onUpdateClient() {
        super.onUpdateClient();
        manageMswSound();
    }

    @Override
    public void setRemoved() {
        stopMswSound();
        super.setRemoved();
    }

    private void manageMswSound() {
        if (level == null || !level.isClientSide || soundEvent == null || !hasSound()) {
            stopMswSound();
            return;
        }
        boolean shouldPlay = getActive() && !isRemoved() && MekanismConfig.client.enableMachineSounds.get();
        if (!shouldPlay || isFullyMuffled()) {
            stopMswSound();
            return;
        }
        if (mswActiveSound != null && Minecraft.getInstance().getSoundManager().isActive(mswActiveSound)) {
            return;
        }
        if (mswSoundCooldown > 0) {
            mswSoundCooldown--;
            return;
        }
        mswActiveSound = SoundHandler.startTileSound(soundEvent, getSoundCategory(), getInitialVolume(),
                level.getRandom(), getSoundPos(), true);
        mswSoundCooldown = 20;
        if (mswActiveSound != null) {
            MekanismSuperbWorks.LOGGER.info("[sound] assembly table loop started at {}", getSoundPos());
        }
    }

    private void stopMswSound() {
        if (mswActiveSound != null || mswSoundCooldown != 0) {
            SoundHandler.stopTileSound(getSoundPos());
            mswActiveSound = null;
            mswSoundCooldown = 0;
            MekanismSuperbWorks.LOGGER.info("[sound] assembly table loop stopped at {}", getSoundPos());
        }
    }

    @Override
    public void recalculateUpgrades(Upgrade upgrade) {
        super.recalculateUpgrades(upgrade);
        if (energyContainer != null) {
            energyContainer.updateMaxEnergy();
            energyContainer.updateEnergyPerTick();
        }
    }

    private void processServer() {
        if (level == null || level.isClientSide || level.getServer() == null) {
            return;
        }
        // Honor Mekanism's redstone control tab (disabled / high / low / pulse). The tab is added
        // by GuiMekanismTile because the block type has Attributes.REDSTONE; without this gate the
        // button only changed the synced mode and had no effect on processing.
        if (!MekanismUtils.canFunction(this)) {
            status = MachineStatus.DISABLED;
            setActive(false);
            return;
        }
        AssemblyRecipeIndex index = RecipeIndexManager.current();
        Settings settings = ConfigManager.settings();
        if (index.generation() == 0) {
            setActive(false);
            return;
        }
        AssemblyRecipe recipe = boundRecipeId == null ? null : index.findById(boundRecipeId);
        if (boundRecipeId != null && recipe == null) {
            resetCycle();
        }
        if (boundRecipeId != null && progress == 0 && (recipe == null || !inputsMatch(recipe, settings))) {
            resetCycle();
            recipe = null;
        }
        if (boundRecipeId == null) {
            AssemblyRecipe candidate = chooseCandidate(index, settings);
            if (candidate == null) {
                setActive(false);
                return;
            }
            if (!inputsMatch(candidate, settings)) {
                status = MachineStatus.NOT_ENOUGH_INPUT;
                setActive(false);
                return;
            }
            if (!beginCycle(candidate, settings)) {
                setActive(false);
                return;
            }
            recipe = candidate;
        }
        if (recipe == null || !hasPending) {
            setActive(false);
            return;
        }
        if (!inputsMatch(recipe, settings)) {
            status = MachineStatus.NOT_ENOUGH_INPUT;
            setActive(false);
            return;
        }
        if (!canPlacePending()) {
            status = MachineStatus.NOT_ENOUGH_OUTPUT_SPACE;
            setActive(false);
            return;
        }
        int ticks = Math.max(1, MekanismUtils.getTicks(this, settings.cycleTicks()));
        boolean precisionCost = mode == MachineMode.DISMANTLE && precision && recipeHasEligibleRare(recipe, settings);
        FloatingLong energyPerTick = MekanismUtils.getEnergyPerTick(this,
                FloatingLong.parseFloatingLong(Integer.toString(settings.usageJoules())));
        if (precisionCost) {
            energyPerTick = energyPerTick.multiply(settings.precisionEnergyMultiplier());
        }
        energyContainer.setEnergyPerTick(energyPerTick);
        long gasPerTick = 0L;
        if (mode == MachineMode.DISMANTLE && settings.gasPerCycleMb() > 0) {
            double basePerTick = settings.gasPerCycleMb() / (double) Math.max(1, settings.cycleTicks());
            double multiplier = MekanismUtils.getGasPerTickMeanMultiplier(this);
            if (precisionCost) {
                multiplier *= settings.precisionGasMultiplier();
            }
            gasPerTick = Math.max(0L, Math.round(basePerTick * multiplier));
        }
        if (progress >= ticks) {
            finishCycle(recipe, settings);
            return;
        }
        if (!energyContainer.getEnergy().greaterOrEqual(energyPerTick)) {
            status = MachineStatus.NOT_ENOUGH_ENERGY;
            setActive(false);
            return;
        }
        if (gasPerTick > 0 && gasTank.getStored() < gasPerTick) {
            status = MachineStatus.NOT_ENOUGH_GAS;
            setActive(false);
            return;
        }
        energyContainer.extract(energyPerTick, Action.EXECUTE, AutomationType.INTERNAL);
        if (gasPerTick > 0) {
            gasTank.extract(gasPerTick, Action.EXECUTE, AutomationType.INTERNAL);
        }
        progress++;
        status = MachineStatus.WORKING;
        setActive(true);
        markForSave();
        if (progress >= ticks) {
            finishCycle(recipe, settings);
        }
    }

    @Nullable
    private AssemblyRecipe chooseCandidate(AssemblyRecipeIndex index, Settings settings) {
        if (mode == MachineMode.DISMANTLE) {
            ItemStack input = singleSlot.getStack();
            if (input.isEmpty()) {
                status = MachineStatus.IDLE;
                return null;
            }
            AssemblyRecipeIndex.DismantleLookup lookup = index.findDismantle(input, settings.dismantleNonContainer());
            if (lookup.ambiguous()) {
                status = MachineStatus.AMBIGUOUS_RECIPE;
                return null;
            }
            if (lookup.recipe() == null) {
                status = MachineStatus.NO_RECIPE;
                return null;
            }
            return lookup.recipe();
        }
        if (!recipeMarker.isEmpty()) {
            AssemblyRecipeIndex.MarkerLookup lookup = index.findMarker(recipeMarker);
            if (lookup.ambiguous()) {
                status = MachineStatus.AMBIGUOUS_RECIPE;
                return null;
            }
            AssemblyRecipe recipe = lookup.recipe();
            if (recipe == null || (!recipe.containerResult() && !settings.assembleNonContainer())) {
                status = MachineStatus.NO_RECIPE;
                return null;
            }
            return recipe;
        }
        // Auto-matching was abandoned: assembly always requires an explicit recipe marker.
        status = MachineStatus.NEED_MARKER;
        return null;
    }

    private boolean beginCycle(AssemblyRecipe recipe, Settings settings) {
        if (mode == MachineMode.ASSEMBLE) {
            // Assembly output is the recipe result itself (container NBT or item result); the
            // retention/weight calculation only applies to dismantling.
            ItemStack result = recipe.result();
            if (result.isEmpty()) {
                status = MachineStatus.NO_RECIPE;
                return false;
            }
            pendingOutputs.clear();
            pendingOutputs.add(result);
            boundRecipeId = recipe.id();
            hasPending = true;
            progress = 0;
            markForSave();
            return true;
        }
        List<RetentionEntry> entries = new ArrayList<>();
        for (AssemblyRecipe.OutputSpec output : recipe.outputs()) {
            ItemStack template = output.template();
            WeightResolver.Resolved resolved = WeightResolver.resolve(template, settings.weightRules(), settings.defaultWeight());
            ResourceLocation itemId = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(template.getItem());
            if (itemId == null) {
                continue;
            }
            entries.add(new RetentionEntry(itemId, output.amount(), resolved.weight(), resolved.rare()));
        }
        RetentionPlan plan = RetentionCalculator.plan(entries, settings,
                mode == MachineMode.DISMANTLE && precision,
                bound -> level.random.nextInt(bound));
        if (plan.rejectedTotalWeightZero()) {
            status = MachineStatus.INVALID_TOTAL_WEIGHT;
            boundRecipeId = null;
            hasPending = false;
            pendingOutputs.clear();
            progress = 0;
            return false;
        }
        pendingOutputs.clear();
        for (RetainedAmount retained : plan.outputs()) {
            Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(retained.itemId());
            if (item == null || item == net.minecraft.world.item.Items.AIR) {
                continue;
            }
            long remaining = retained.amount();
            while (remaining > 0) {
                int chunk = (int) Math.min(64L, remaining);
                pendingOutputs.add(new ItemStack(item, chunk));
                remaining -= chunk;
            }
        }
        boundRecipeId = recipe.id();
        hasPending = true;
        progress = 0;
        markForSave();
        return true;
    }

    private void finishCycle(AssemblyRecipe recipe, Settings settings) {
        if (!inputsMatch(recipe, settings)) {
            status = MachineStatus.NOT_ENOUGH_INPUT;
            setActive(false);
            return;
        }
        // Snapshot the exact amounts to consume before placing the output. The recipe only uses
        // its required counts; surplus items stay in the input grid.
        Map<Item, Integer> consumptionPlan = mode == MachineMode.ASSEMBLE
                ? recipe.planConsumption(gridCounts()) : null;
        if (mode == MachineMode.ASSEMBLE && consumptionPlan == null) {
            status = MachineStatus.NOT_ENOUGH_INPUT;
            setActive(false);
            return;
        }
        if (!canPlacePending() || !placePending()) {
            status = MachineStatus.NOT_ENOUGH_OUTPUT_SPACE;
            setActive(false);
            return;
        }
        consumeInputs(consumptionPlan);
        resetCycle();
        configureItemRoles();
        status = MachineStatus.IDLE;
        setActive(false);
        markForSave();
    }

    private void resetCycle() {
        boundRecipeId = null;
        hasPending = false;
        pendingOutputs.clear();
        progress = 0;
        setActive(false);
        markForSave();
    }

    private boolean inputsMatch(AssemblyRecipe recipe, Settings settings) {
        if (mode == MachineMode.DISMANTLE) {
            ItemStack input = singleSlot.getStack();
            if (input.isEmpty()) {
                return false;
            }
            AssemblyRecipeIndex.DismantleLookup lookup = RecipeIndexManager.current()
                    .findDismantle(input, settings.dismantleNonContainer());
            return lookup.recipe() != null && lookup.recipe().id().equals(recipe.id());
        }
        // Assembly accepts >= required per ingredient; extra materials remain in the grid.
        return recipe.matchesAtLeast(gridCounts());
    }

    private boolean recipeHasEligibleRare(AssemblyRecipe recipe, Settings settings) {
        for (AssemblyRecipe.OutputSpec output : recipe.outputs()) {
            WeightResolver.Resolved resolved = WeightResolver.resolve(output.template(), settings.weightRules(), settings.defaultWeight());
            if (resolved.rare() && resolved.weight() > 0) {
                return true;
            }
        }
        return false;
    }

    private void consumeInputs(@Nullable Map<Item, Integer> consumptionPlan) {
        if (mode == MachineMode.DISMANTLE) {
            singleSlot.shrinkStack(1, Action.EXECUTE);
            return;
        }
        if (consumptionPlan == null) {
            return;
        }
        // Consume only the planned recipe amounts, matching specific item types (important for
        // overlapping tags); all surplus stacks/counts remain untouched in the input grid.
        for (Map.Entry<Item, Integer> entry : consumptionPlan.entrySet()) {
            Item item = entry.getKey();
            int remaining = entry.getValue();
            for (AssemblySlot slot : gridSlots) {
                if (remaining <= 0) {
                    break;
                }
                ItemStack stack = slot.getStack();
                if (stack.isEmpty() || stack.getItem() != item) {
                    continue;
                }
                int take = Math.min(remaining, stack.getCount());
                int taken = slot.shrinkStack(take, Action.EXECUTE);
                remaining -= taken;
            }
        }
    }

    // ---- output placement ----

    private boolean canPlacePending() {
        if (pendingOutputs.isEmpty()) {
            return true;
        }
        if (mode == MachineMode.ASSEMBLE) {
            ItemStack simulated = singleSlot.getStack().copy();
            for (ItemStack output : pendingOutputs) {
                if (simulated.isEmpty()) {
                    simulated = output.copy();
                } else if (ItemStack.isSameItemSameTags(simulated, output)) {
                    if (simulated.getCount() + output.getCount() > 64) {
                        return false;
                    }
                    simulated.grow(output.getCount());
                } else {
                    return false;
                }
            }
            return simulated.getCount() <= 64;
        }
        ItemStack[] simulated = new ItemStack[GRID_SIZE];
        for (int i = 0; i < GRID_SIZE; i++) {
            simulated[i] = gridSlots.get(i).getStack().copy();
        }
        return simulateInsert(simulated, pendingOutputs);
    }

    private static boolean simulateInsert(ItemStack[] slots, List<ItemStack> outputs) {
        for (ItemStack output : outputs) {
            int remaining = output.getCount();
            for (int i = 0; i < slots.length && remaining > 0; i++) {
                ItemStack existing = slots[i];
                if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, output) && existing.getCount() < 64) {
                    int add = Math.min(remaining, 64 - existing.getCount());
                    existing.grow(add);
                    remaining -= add;
                }
            }
            for (int i = 0; i < slots.length && remaining > 0; i++) {
                if (slots[i].isEmpty()) {
                    int add = Math.min(remaining, 64);
                    slots[i] = output.copyWithCount(add);
                    remaining -= add;
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    private boolean placePending() {
        if (pendingOutputs.isEmpty()) {
            return true;
        }
        if (mode == MachineMode.ASSEMBLE) {
            ItemStack current = singleSlot.getStack();
            ItemStack result;
            if (current.isEmpty()) {
                result = pendingOutputs.get(0).copy();
            } else {
                if (!ItemStack.isSameItemSameTags(current, pendingOutputs.get(0))) {
                    return false;
                }
                result = current.copy();
                result.grow(pendingOutputs.get(0).getCount());
            }
            if (result.getCount() > 64) {
                return false;
            }
            singleSlot.setStackInternal(result);
            return true;
        }
        ItemStack[] live = new ItemStack[GRID_SIZE];
        for (int i = 0; i < GRID_SIZE; i++) {
            live[i] = gridSlots.get(i).getStack().copy();
        }
        if (!simulateInsert(live, pendingOutputs)) {
            return false;
        }
        for (int i = 0; i < GRID_SIZE; i++) {
            if (!ItemStack.matches(live[i], gridSlots.get(i).getStack())) {
                gridSlots.get(i).setStackInternal(live[i]);
            }
        }
        return true;
    }

    /**
     * Pushes machine outputs to adjacent item handlers, but only on sides configured as item
     * outputs AND only when auto-eject ("主动弹出") is enabled in the MEK item config. Without an
     * output side / eject toggle nothing is pushed (hoppers may still pull from output sides).
     */
    private void ejectOutputs() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (configComponent == null) {
            return;
        }
        ConfigInfo itemConfig = configComponent.getConfig(TransmissionType.ITEM);
        if (itemConfig == null || !itemConfig.isEjecting()) {
            return;
        }
        List<AssemblySlot> outputs = mode == MachineMode.DISMANTLE ? gridSlots
                : (singleSlot == null || singleSlot.isEmpty() ? List.of() : List.of(singleSlot));
        Direction facing = getDirection();
        for (Direction direction : Direction.values()) {
            RelativeSide relativeSide = RelativeSide.fromDirections(facing, direction);
            DataType sideType = itemConfig.getDataType(relativeSide);
            if (sideType == null || !sideType.canOutput()) {
                continue;
            }
            net.minecraft.world.level.block.entity.BlockEntity neighbor = level.getBlockEntity(worldPosition.relative(direction));
            if (neighbor == null) {
                continue;
            }
            IItemHandler handler = neighbor.getCapability(ForgeCapabilities.ITEM_HANDLER, direction.getOpposite()).orElse(null);
            if (handler == null) {
                continue;
            }
            for (AssemblySlot slot : outputs) {
                ItemStack stack = slot.getStack();
                if (stack.isEmpty()) {
                    continue;
                }
                ItemStack remainder = ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
                if (remainder.getCount() != stack.getCount()) {
                    slot.setStackInternal(remainder.isEmpty() ? ItemStack.EMPTY : remainder);
                }
            }
        }
    }

    // ---- slot/automation policy ----

    public boolean isItemValid(AssemblySlot.Kind kind, ItemStack stack, AutomationType type) {
        if (stack.isEmpty()) {
            return false;
        }
        if (kind == AssemblySlot.Kind.SINGLE) {
            return mode == MachineMode.DISMANTLE && singleAllowed(stack);
        }
        if (kind == AssemblySlot.Kind.GRID) {
            if (mode != MachineMode.ASSEMBLE || type == AutomationType.INTERNAL) {
                return false;
            }
            if (recipeMarker.isEmpty()) {
                return false;
            }
            return gridManualAllowed(stack);
        }
        return false;
    }

    public boolean canInsert(AssemblySlot.Kind kind, ItemStack stack, AutomationType type) {
        if (stack.isEmpty() || type == AutomationType.INTERNAL) {
            return false;
        }
        if (kind == AssemblySlot.Kind.SINGLE) {
            return mode == MachineMode.DISMANTLE && singleAllowed(stack);
        }
        if (kind == AssemblySlot.Kind.GRID) {
            if (mode != MachineMode.ASSEMBLE) {
                return false;
            }
            if (recipeMarker.isEmpty()) {
                // Auto-matching was abandoned: without a pinned recipe marker neither manual
                // placement nor hopper automation may fill the grid. With a pinned marker, both
                // may supply the recipe's materials.
                return false;
            }
            return gridManualAllowed(stack);
        }
        return false;
    }

    public boolean canExtract(AssemblySlot.Kind kind, AutomationType type) {
        if (kind == AssemblySlot.Kind.SINGLE) {
            if (mode == MachineMode.ASSEMBLE) {
                return true;
            }
            return type == AutomationType.MANUAL || type == AutomationType.INTERNAL;
        }
        if (kind == AssemblySlot.Kind.GRID) {
            if (mode == MachineMode.DISMANTLE) {
                return true;
            }
            return type == AutomationType.MANUAL || type == AutomationType.INTERNAL;
        }
        return false;
    }

    private boolean singleAllowed(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        AssemblyRecipeIndex.DismantleLookup lookup = RecipeIndexManager.current()
                .findDismantle(stack, ConfigManager.settings().dismantleNonContainer());
        return lookup.recipe() != null && (boundRecipeId == null || lookup.recipe().id().equals(boundRecipeId));
    }

    private boolean gridManualAllowed(ItemStack stack) {
        if (stack.isEmpty() || recipeMarker.isEmpty()) {
            return false;
        }
        AssemblyRecipeIndex.MarkerLookup lookup = RecipeIndexManager.current().findMarker(recipeMarker);
        AssemblyRecipe recipe = lookup.recipe();
        if (recipe == null || (!recipe.containerResult() && !ConfigManager.settings().assembleNonContainer())) {
            return false;
        }
        if (boundRecipeId != null && !boundRecipeId.equals(recipe.id())) {
            return false;
        }
        // Quantity is NOT locked: normal container stacking applies. The slot accepts the whole
        // stack as long as the item belongs to the pinned recipe; exact counts are checked by
        // inputsMatch before a cycle starts, and providers are responsible for accurate amounts.
        for (AssemblyRecipe.IngredientSpec spec : recipe.inputs()) {
            if (spec.matches(stack.getItem())) {
                return true;
            }
        }
        return false;
    }

    // ---- user actions ----

    /**
     * Toggles Dismantle <-> Assemble. There is no mode-switch lock: the cycle is reset and items
     * stay in their slots; a short status-panel hint asks the player to check the slots.
     */
    public boolean toggleMode() {
        boolean hadItems = !inputsEmpty();
        mode = mode == MachineMode.ASSEMBLE ? MachineMode.DISMANTLE : MachineMode.ASSEMBLE;
        resetCycle();
        // Update the existing config component in place so the component/trackers and all other
        // (gas/energy) options stay; configureItemRoles snapshots/restores the item side choices.
        configureItemRoles();
        status = MachineStatus.IDLE;
        if (hadItems) {
            hintTicks = 100;
        }
        markForSave();
        return true;
    }

    /**
     * Precision dismantling is an independent switch in the status panel. Changing it only resets
     * an in-progress dismantle cycle (spent energy/gas are not refunded); in assemble mode the flag
     * is stored but has no effect.
     */
    public boolean togglePrecision() {
        precision = !precision;
        if (mode == MachineMode.DISMANTLE) {
            resetCycle();
            status = MachineStatus.IDLE;
        }
        markForSave();
        return true;
    }

    /** MEK dump-button path: clear the ghost marker (same canEditMarker() rule as setting it). */
    @Override
    public void dump() {
        clearMarker();
    }

    /** Fraction of the current cycle elapsed; used by the MEK GuiProgress indicator. */
    public double getScaledProgress() {
        if (progress <= 0) {
            return 0.0;
        }
        int ticks = Math.max(1, MekanismUtils.getTicks(this, ConfigManager.settings().cycleTicks()));
        return Math.max(0.0, Math.min(1.0, progress / (double) ticks));
    }

    public boolean canEditMarker() {
        return inputsEmpty() && progress == 0;
    }

    public boolean trySetMarker(ItemStack stack) {
        if (!canEditMarker()) {
            hintTicks = 100;
            return false;
        }
        if (stack == null || stack.isEmpty()) {
            recipeMarker = ItemStack.EMPTY;
            resetCycle();
            status = MachineStatus.IDLE;
            return true;
        }
        AssemblyRecipeIndex.MarkerLookup lookup = RecipeIndexManager.current().findMarker(stack);
        if (lookup.recipe() == null) {
            return false;
        }
        recipeMarker = stack.copyWithCount(1);
        resetCycle();
        status = MachineStatus.IDLE;
        markForSave();
        return true;
    }

    public boolean clearMarker() {
        if (!canEditMarker()) {
            if (!recipeMarker.isEmpty()) {
                hintTicks = 100;
            }
            return false;
        }
        if (recipeMarker.isEmpty()) {
            return false;
        }
        recipeMarker = ItemStack.EMPTY;
        resetCycle();
        status = MachineStatus.IDLE;
        markForSave();
        return true;
    }

    private boolean inputsEmpty() {
        if (singleSlot != null && !singleSlot.isEmpty()) {
            return false;
        }
        return gridEmpty();
    }

    public boolean gridEmpty() {
        for (AssemblySlot slot : gridSlots) {
            if (!slot.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public Map<Item, Integer> gridCounts() {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (AssemblySlot slot : gridSlots) {
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty()) {
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    // ---- accessors for GUI ----

    public MachineMode mode() {
        return mode;
    }

    public boolean precision() {
        return precision;
    }

    public MachineStatus status() {
        return status;
    }

    public ItemStack recipeMarker() {
        return recipeMarker;
    }

    /** Transient status-panel hint ticks ("check slots"), shown instead of silently blocking. */
    public int hintTicks() {
        return hintTicks;
    }

    public MachineEnergyContainer<AssemblyTableTile> energyContainer() {
        return energyContainer;
    }

    public IGasTank gasTank() {
        return gasTank;
    }

    public List<AssemblySlot> gridSlots() {
        return gridSlots;
    }

}

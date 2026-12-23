package com.kirinvx.mekanismsuperbworks.client;

import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import com.kirinvx.mekanismsuperbworks.blockentity.AssemblyTableTile;
import com.kirinvx.mekanismsuperbworks.inventory.AssemblySlot;
import com.kirinvx.mekanismsuperbworks.inventory.AssemblyTableContainer;
import com.kirinvx.mekanismsuperbworks.machine.MachineMode;
import com.kirinvx.mekanismsuperbworks.machine.MachineStatus;
import com.kirinvx.mekanismsuperbworks.network.ModNetwork;
import com.kirinvx.mekanismsuperbworks.recipe.AssemblyRecipe;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiDigitalSwitch;
import mekanism.client.gui.element.GuiDigitalSwitch.SwitchType;
import mekanism.client.gui.element.GuiDumpButton;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.bar.GuiChemicalBar;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.button.ToggleButton;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.IProgressInfoHandler;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.slot.GuiSlot;
import mekanism.client.gui.element.slot.SlotType;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.client.jei.interfaces.IJEIGhostTarget;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.tile.component.config.DataType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 2.0.2 layout, following the user's rearranged mockup and MEK references:
 * mode ToggleButton + energy slot on the left, dark status panel on top, EXTRA marker above the
 * DUMP button, energy bar at the far right, 6x4 grid with a group frame, directional always-on MEK
 * progress arrows, single slot, mini GuiChemicalBar (chemical injection chamber style) and the
 * cyan gas input slot with the minus overlay.
 */
public class AssemblyTableScreen extends GuiConfigurableTile<AssemblyTableTile, AssemblyTableContainer> {
    private static final ResourceLocation PRECISION_ICON =
            ResourceLocation.fromNamespaceAndPath(MekanismSuperbWorks.MOD_ID, "textures/gui/switch/precision.png");

    private static final int OUT_BRIGHT = 0xFF4141A0;
    private static final int IN_BRIGHT = 0xFF9C4043;
    private int lastMouseX;
    private int lastMouseY;
    private boolean deferringTooltips;
    private boolean tooltipDeferred;
    private List<GhostHint> ghostHints = List.of();

    public AssemblyTableScreen(AssemblyTableContainer container, Inventory inv, Component title) {
        super(container, inv, title);
        this.imageWidth = 176;
        this.imageHeight = 238;
        this.inventoryLabelY = this.imageHeight - 94;
        this.inventoryLabelX = 8;
        this.titleLabelY = 5;
        this.dynamicSlots = true;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();

        // Mode ToggleButton (rotary condensentrator style), placed above the energy slot on the left.
        addRenderableWidget(new ToggleButton(this, 7, 14, () -> tile.mode() == MachineMode.ASSEMBLE,
                () -> sendButton(0), getOnHover(() -> Component.translatable(
                "tooltip.mekanism_superb_works.mode", modeName()))));

        addRenderableWidget(new GuiEnergyTab(this, tile.energyContainer(), tile::getActive));
        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.energyContainer(),
                AssemblyTableTile.ENERGY_BAR_X, AssemblyTableTile.ENERGY_BAR_Y);
        // MEK power bars turn into the yellow/black warning tape while a cycle is underpowered.
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY, () -> tile.status() == MachineStatus.NOT_ENOUGH_ENERGY);
        addRenderableWidget(powerBar);

        // Mini chemical bar (chemical injection chamber style). Its own border stays untouched;
        // only the gas item input slot is cyan.
        addRenderableWidget(new GuiChemicalBar<>(this,
                GuiChemicalBar.getProvider(tile.gasTank(), List.of(tile.gasTank())),
                AssemblyTableTile.GAS_BAR_X, AssemblyTableTile.GAS_BAR_Y,
                AssemblyTableTile.GAS_BAR_W, AssemblyTableTile.GAS_BAR_H, false));

        // Always-present MEK progress arrows; direction follows the mode (rotary condensentrator style):
        // dismantle = single input on the right -> grid outputs on the left (left arrow);
        // assemble  = grid inputs on the left -> single output on the right (right arrow).
        addRenderableWidget(recipeProgress(new IProgressInfoHandler() {
            @Override
            public double getProgress() {
                return tile.getScaledProgress();
            }

            @Override
            public boolean isActive() {
                return tile.mode() == MachineMode.DISMANTLE;
            }
        }, ProgressType.SMALL_LEFT));
        addRenderableWidget(recipeProgress(new IProgressInfoHandler() {
            @Override
            public double getProgress() {
                return tile.getScaledProgress();
            }

            @Override
            public boolean isActive() {
                return tile.mode() == MachineMode.ASSEMBLE;
            }
        }, ProgressType.SMALL_RIGHT));
        // Dark MEK status screen: status / mode / marker (precision state is shown by the switch).
        addRenderableWidget(new GuiInnerScreen(this, AssemblyTableTile.STATUS_X, AssemblyTableTile.STATUS_Y,
                AssemblyTableTile.STATUS_W, AssemblyTableTile.STATUS_H,
                () -> List.of(statusText(), modeLine(), markerText())).spacing(1).clearFormat());

        // Precision dismantling as an independent digital switch inside the status panel.
        // LOWER_ICON is used with a transparent icon so there is no marker/icon to the left of
        // the ON/OFF switch (only the switch itself is shown).
        addRenderableWidget(new GuiDigitalSwitch(this, AssemblyTableTile.PRECISION_SWITCH_X,
                AssemblyTableTile.PRECISION_SWITCH_Y, PRECISION_ICON, () -> tile.precision(),
                Component.translatable("tooltip.mekanism_superb_works.precision"),
                () -> sendButton(2), SwitchType.LOWER_ICON));

        // Ghost marker (cyan border, MEK OUTPUT_2/DARK_AQUA color) above the MEK DUMP button.
        GuiSlot markerSlot = new GuiSlot(SlotType.OUTPUT_2, this,
                AssemblyTableTile.MARKER_X - 1, AssemblyTableTile.MARKER_Y - 1) {
            @Override
            public void renderToolTip(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
                // No fixed hint text: show the marked item's own tooltip (and nothing when empty).
                ItemStack marker = tile.recipeMarker();
                if (!marker.isEmpty()) {
                    guiGraphics.renderTooltip(AssemblyTableScreen.this.getFont(), marker, mouseX, mouseY);
                }
            }
        };
        markerSlot.stored(tile::recipeMarker);
        markerSlot.setGhostHandler(new IJEIGhostTarget.IGhostIngredientConsumer() {
            @Override
            public boolean supportsIngredient(Object ingredient) {
                return ingredient instanceof ItemStack;
            }

            @Override
            public void accept(Object ingredient) {
                if (ingredient instanceof ItemStack stack) {
                    ModNetwork.sendMarker(tile.getBlockPos(), stack);
                }
            }
        });
        addRenderableWidget(markerSlot);

        // Native MEK DUMP button; kept Shift-gated (confirmed working in 2.0.1).
        GuiDumpButton<AssemblyTableTile> dumpButton = new GuiDumpButton<>(this, tile,
                AssemblyTableTile.DUMP_X, AssemblyTableTile.DUMP_Y) {
            @Override
            public void onClick(double mouseX, double mouseY, int button) {
                if (Screen.hasShiftDown()) {
                    super.onClick(mouseX, mouseY, button);
                }
            }

            @Override
            public void renderToolTip(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
                super.renderToolTip(guiGraphics, mouseX, mouseY);
                AssemblyTableScreen.this.displayTooltips(guiGraphics, mouseX, mouseY,
                        Component.translatable("tooltip.mekanism_superb_works.clear_marker"));
            }
        };
        addRenderableWidget(dumpButton);

        // Group frames: only the outer perimeter of the 6x4 group is colored; inner borders stay
        // the default MEK slot color. Single slot is a one-slot group and gets the same frame.
        addRenderableWidget(new RoleFrame(leftPos + AssemblyTableTile.GRID_X - 1,
                topPos + AssemblyTableTile.GRID_Y - 1,
                AssemblyTableTile.GRID_COLS * 18, AssemblyTableTile.GRID_ROWS * 18,
                () -> tile.mode() == MachineMode.DISMANTLE));
        addRenderableWidget(new RoleFrame(leftPos + AssemblyTableTile.SINGLE_X - 1,
                topPos + AssemblyTableTile.SINGLE_Y - 1, 18, 18,
                () -> tile.mode() == MachineMode.ASSEMBLE));
    }

    private void sendButton(int id) {
        if (Minecraft.getInstance().gameMode != null) {
            Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    /** Directional progress arrow; JEI's registered recipe click area handles hover/click. */
    private GuiProgress recipeProgress(IProgressInfoHandler handler, ProgressType type) {
        return new GuiProgress(handler, type, this, AssemblyTableTile.PROGRESS_X, AssemblyTableTile.PROGRESS_Y);
    }

    private Component modeName() {
        return Component.translatable(tile.mode() == MachineMode.ASSEMBLE
                ? "mekanism_superb_works.mode.assemble" : "mekanism_superb_works.mode.dismantle");
    }

    private Component statusText() {
        if (tile.hintTicks() > 0) {
            return Component.translatable("mekanism_superb_works.hint.check_slots");
        }
        return Component.translatable("mekanism_superb_works.status." + tile.status().name().toLowerCase(java.util.Locale.ROOT));
    }

    private Component modeLine() {
        return Component.translatable("mekanism_superb_works.status.mode", modeName());
    }

    private Component markerText() {
        return Component.translatable(tile.recipeMarker().isEmpty()
                ? "mekanism_superb_works.marker.empty" : "mekanism_superb_works.marker.selected");
    }

    /**
     * Grid and single slot borders are drawn by the role frames (dynamic per mode). The gas input
     * slot is cyan (MEK OUTPUT_2 / aqua, like the electrolytic separator's gas slot); the energy
     * slot keeps its MEK green POWER border from the config.
     */
    @Override
    @Nullable
    protected DataType findDataType(InventoryContainerSlot slot) {
        int sx = slot.x;
        int sy = slot.y;
        if (sx >= AssemblyTableTile.GRID_X && sx < AssemblyTableTile.GRID_X + AssemblyTableTile.GRID_COLS * 18
                && sy >= AssemblyTableTile.GRID_Y && sy < AssemblyTableTile.GRID_Y + AssemblyTableTile.GRID_ROWS * 18) {
            return null;
        }
        if (sx == AssemblyTableTile.SINGLE_X && sy == AssemblyTableTile.SINGLE_Y) {
            return null;
        }
        if (sx == AssemblyTableTile.GAS_SLOT_X && sy == AssemblyTableTile.GAS_SLOT_Y) {
            // Fixed INPUT red; does not change with the machine's dismantle/assemble mode.
            return DataType.INPUT;
        }
        return super.findDataType(slot);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && insideMarker(mouseX, mouseY)) {
            ItemStack carried = getCarriedItem();
            if (!carried.isEmpty()) {
                ModNetwork.sendMarker(tile.getBlockPos(), carried);
                return true;
            }
            if (!tile.recipeMarker().isEmpty()) {
                // Empty hand: non-cheat JEI lookup for the marked item (left click, like JEI).
                JeiRecipeOpener.openItemRecipes(tile.recipeMarker());
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        // Compute the client-side recipe preview once per frame. Ghost icons + missing-count
        // overlays are drawn after super.render (above slot items/counts) and before tooltips.
        this.ghostHints = computeGhostHints();
        this.deferringTooltips = true;
        this.tooltipDeferred = false;
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.deferringTooltips = false;
        renderGhostIcons(guiGraphics);
        renderGhostCounts(guiGraphics);
        this.ghostHints = List.of();
        if (tooltipDeferred) {
            super.renderTooltip(guiGraphics, mouseX, mouseY);
        }
    }

    @Override
    public void renderTooltip(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (deferringTooltips) {
            tooltipDeferred = true;
            return;
        }
        super.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_R && insideMarker(lastMouseX, lastMouseY) && !tile.recipeMarker().isEmpty()) {
            // R over the marker slot: non-cheat JEI "show recipes" for the marked item.
            JeiRecipeOpener.openItemRecipes(tile.recipeMarker());
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean insideMarker(double mouseX, double mouseY) {
        return mouseX >= leftPos + AssemblyTableTile.MARKER_X - 1 && mouseX < leftPos + AssemblyTableTile.MARKER_X + 17
                && mouseY >= topPos + AssemblyTableTile.MARKER_Y - 1 && mouseY < topPos + AssemblyTableTile.MARKER_Y + 17;
    }

    @Override
    protected void drawForegroundText(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        renderTitleText(guiGraphics);
        drawString(guiGraphics, playerInventoryTitle, inventoryLabelX, inventoryLabelY, titleTextColor());
        super.drawForegroundText(guiGraphics, mouseX, mouseY);
    }

    private static final class GhostHint {
        final int slot;
        final ItemStack stack;
        final int missing;

        GhostHint(int slot, ItemStack stack, int missing) {
            this.slot = slot;
            this.stack = stack;
            this.missing = missing;
        }
    }

    /**
     * Client-side recipe preview (no packets, no server sync). The recipe is unordered:
     * item/tag requirements are aggregated and matched against the whole 6x4 grid. One ghost hint
     * per ingredient with a shortfall; its displayed count is the MISSING amount.
     */
    private List<GhostHint> computeGhostHints() {
        if (tile.mode() != MachineMode.ASSEMBLE || tile.recipeMarker().isEmpty() || !getWindows().isEmpty()) {
            return List.of();
        }
        AssemblyRecipe recipe = ClientRecipeIndex.current().findMarker(tile.recipeMarker()).recipe();
        if (recipe == null || recipe.inputs().isEmpty()) {
            return List.of();
        }
        List<AssemblySlot> slots = tile.gridSlots();
        LinkedHashMap<String, Integer> required = new LinkedHashMap<>();
        LinkedHashMap<String, AssemblyRecipe.IngredientSpec> reps = new LinkedHashMap<>();
        for (AssemblyRecipe.IngredientSpec spec : recipe.inputs()) {
            String key = (spec.tag() ? "#" : "") + spec.id();
            required.merge(key, spec.count(), Integer::sum);
            reps.putIfAbsent(key, spec);
        }
        LinkedHashMap<String, Integer> present = new LinkedHashMap<>();
        for (AssemblySlot slot : slots) {
            if (slot.isEmpty()) {
                continue;
            }
            for (Map.Entry<String, AssemblyRecipe.IngredientSpec> entry : reps.entrySet()) {
                if (entry.getValue().matches(slot.getStack().getItem())) {
                    present.merge(entry.getKey(), slot.getStack().getCount(), Integer::sum);
                }
            }
        }
        boolean[] used = new boolean[slots.size()];
        List<GhostHint> hints = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : required.entrySet()) {
            int missing = entry.getValue() - present.getOrDefault(entry.getKey(), 0);
            if (missing <= 0) {
                continue;
            }
            AssemblyRecipe.IngredientSpec spec = reps.get(entry.getKey());
            ItemStack display = ingredientDisplayStack(spec);
            if (display.isEmpty()) {
                continue;
            }
            // Ghost hints ONLY occupy empty slots. Real materials keep their actual counts
            // untouched, so the player can clearly distinguish actual vs still-missing numbers.
            int chosen = -1;
            for (int i = 0; i < slots.size(); i++) {
                if (!used[i] && slots.get(i).isEmpty()) {
                    chosen = i;
                    break;
                }
            }
            if (chosen < 0) {
                continue;
            }
            used[chosen] = true;
            hints.add(new GhostHint(chosen, display, missing));
        }
        return hints;
    }

    private int ghostAbsX(GhostHint hint) {
        return leftPos + AssemblyTableTile.GRID_X + (hint.slot % AssemblyTableTile.GRID_COLS) * 18;
    }

    private int ghostAbsY(GhostHint hint) {
        return topPos + AssemblyTableTile.GRID_Y + (hint.slot / AssemblyTableTile.GRID_COLS) * 18;
    }

    /** Ghost icons are drawn above slot items, before the missing-count overlay. */
    private void renderGhostIcons(@NotNull GuiGraphics guiGraphics) {
        for (GhostHint hint : ghostHints) {
            int x = ghostAbsX(hint);
            int y = ghostAbsY(hint);
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.5F);
            guiGraphics.renderItem(hint.stack, x, y);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
    }

    /** Missing-count overlays are drawn above slot icon layers, before tooltips (empty slots only). */
    private void renderGhostCounts(@NotNull GuiGraphics guiGraphics) {
        // Ghost hints only occupy empty slots (real occupied slots keep their actual counts), so
        // there is no real count beneath. Vanilla item sprites sit around z=250 and their count
        // decorations around z=300; MEK tooltips render higher. Push the ghost count to z=350 so
        // it stays legible above any slot/item layer while remaining below tooltips.
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 350.0F);
        for (GhostHint hint : ghostHints) {
            int x = ghostAbsX(hint);
            int y = ghostAbsY(hint);
            String text = Integer.toString(hint.missing);
            int right = x + 17;
            int textWidth = getFont().width(text);
            // Empty-slot ghost only: real occupied slots keep their actual counts. Backdrop ensures
            // the missing number stays legible over the ghost icon.
            guiGraphics.fill(right - textWidth - 1, y + 8, right + 2, y + 18, 0xBB303030);
            // Orange = ghost/missing hint number; actual stack counts stay vanilla white.
            guiGraphics.drawString(getFont(), text, right - textWidth, y + 9, 0xFFFFA500, true);
        }
        guiGraphics.pose().popPose();
    }

    @SuppressWarnings("deprecation")
    private static ItemStack ingredientDisplayStack(AssemblyRecipe.IngredientSpec spec) {
        if (!spec.tag()) {
            Item item = ForgeRegistries.ITEMS.getValue(spec.id());
            return item == null ? ItemStack.EMPTY : new ItemStack(item);
        }
        TagKey<Item> tag = TagKey.create(Registries.ITEM, spec.id());
        return BuiltInRegistries.ITEM.getTag(tag)
                .flatMap(holders -> holders.stream().findFirst())
                .map(holder -> new ItemStack(holder.value()))
                .orElse(ItemStack.EMPTY);
    }

    /** One-pixel MEK-like input/output group frame drawn over the outer slot border. */
    private static final class RoleFrame extends AbstractWidget {
        private final BooleanSupplier output;

        RoleFrame(int x, int y, int width, int height, BooleanSupplier output) {
            super(x, y, width, height, Component.empty());
            this.output = output;
            this.active = false;
        }

        @Override
        protected void renderWidget(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            boolean out = output.getAsBoolean();
            int bright = out ? OUT_BRIGHT : IN_BRIGHT;
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            guiGraphics.fill(x, y, x + w, y + 1, bright);
            guiGraphics.fill(x, y + h - 1, x + w, y + h, bright);
            guiGraphics.fill(x, y + 1, x + 1, y + h - 1, bright);
            guiGraphics.fill(x + w - 1, y + 1, x + w, y + h - 1, bright);
        }

        @Override
        public void updateWidgetNarration(@NotNull NarrationElementOutput narration) {
        }
    }

}

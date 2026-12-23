package com.kirinvx.mekanismsuperbworks.inventory;

import com.kirinvx.mekanismsuperbworks.blockentity.AssemblyTableTile;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.item.ItemStack;

/** Dynamic MEK-style inventory slot whose role follows the machine mode. */
public final class AssemblySlot extends BasicInventorySlot {
    public enum Kind {
        SINGLE,
        GRID
    }

    private final AssemblyTableTile tile;
    private final Kind kind;

    public AssemblySlot(AssemblyTableTile tile, Kind kind, IContentsListener listener, int x, int y) {
        super(
                (stack, type) -> tile.canExtract(kind, type),
                (stack, type) -> tile.canInsert(kind, stack, type),
                stack -> tile.isItemValid(kind, stack, AutomationType.MANUAL),
                listener, x, y
        );
        this.tile = tile;
        this.kind = kind;
    }

    /**
     * Overrides MEK's fixed-limit behavior so the 6x4 grid can hold overstacks while capacity
     * upgrades are installed via Mekanism's normal upgrade slots. The single slot
     * stays at a normal 64 stack. The grid limit is dynamic: removing upgrades lowers the limit
     * for future insertions without deleting items already present.
     */
    @Override
    public int getLimit(ItemStack stack) {
        if (kind == Kind.GRID) {
            return tile.gridStackLimit();
        }
        return super.getLimit(stack);
    }

    /**
     * Internal machine output placement bypasses the player/automation insertion validator; MEK
     * output slots use the same unchecked path for their own recipe output.
     */
    public void setStackInternal(ItemStack stack) {
        super.setStackUnchecked(stack);
    }
}

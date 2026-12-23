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

    public AssemblySlot(AssemblyTableTile tile, Kind kind, IContentsListener listener, int x, int y) {
        super(
                (stack, type) -> tile.canExtract(kind, type),
                (stack, type) -> tile.canInsert(kind, stack, type),
                stack -> tile.isItemValid(kind, stack, AutomationType.MANUAL),
                listener, x, y
        );
    }

    /**
     * Internal machine output placement bypasses the player/automation insertion validator; MEK
     * output slots use the same unchecked path for their own recipe output.
     */
    public void setStackInternal(ItemStack stack) {
        super.setStackUnchecked(stack);
    }
}

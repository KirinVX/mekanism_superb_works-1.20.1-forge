package com.kirinvx.mekanismsuperbworks.inventory;

import com.kirinvx.mekanismsuperbworks.blockentity.AssemblyTableTile;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.registration.impl.ContainerTypeRegistryObject;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

public class AssemblyTableContainer extends MekanismTileContainer<AssemblyTableTile> {
    public AssemblyTableContainer(ContainerTypeRegistryObject<?> type, int id, Inventory inv, AssemblyTableTile tile) {
        super(type, id, inv, tile);
    }

    @Override
    protected int getInventoryYOffset() {
        return 156;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0) {
            tile.toggleMode();
            broadcastChanges();
            return true;
        }
        if (id == 1) {
            tile.clearMarker();
            broadcastChanges();
            return true;
        }
        if (id == 2) {
            tile.togglePrecision();
            broadcastChanges();
            return true;
        }
        return super.clickMenuButton(player, id);
    }
}

package com.kirinvx.mekanismsuperbworks.block;

import com.kirinvx.mekanismsuperbworks.blockentity.AssemblyTableTile;
import java.util.function.UnaryOperator;
import mekanism.api.text.ILangEntry;
import mekanism.common.block.prefab.BlockTile;
import mekanism.common.content.blocktype.BlockTypeTile;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class AssemblyTableBlock extends BlockTile<AssemblyTableTile, BlockTypeTile<AssemblyTableTile>> {
    /**
     * MEK shows this text for Shift+N (descriptionKey); Shift itself stays reserved for the
     * inherited details (security/owner, energy, upgrades). See ItemBlockTooltip.appendHoverText.
     */
    private static final ILangEntry DESCRIPTION = new ILangEntry() {
        @Override
        public String getTranslationKey() {
            return "tooltip.mekanism_superb_works.assembly_table.description";
        }
    };

    public AssemblyTableBlock(BlockTypeTile<AssemblyTableTile> type, UnaryOperator<BlockBehaviour.Properties> properties) {
        super(type, properties);
    }

    @Override
    @NotNull
    public ILangEntry getDescription() {
        return DESCRIPTION;
    }

    /**
     * Explicit ticker wiring (independent of the registration-helper's ticker slot order): every
     * Mekanism machine tick runs through TileEntityMekanism.tickServer/tickClient.
     */
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        TileEntityTypeRegistryObject<AssemblyTableTile> tileType = getTileType();
        if (tileType == null || type != tileType.get()) {
            return null;
        }
        if (level.isClientSide) {
            return (BlockEntityTicker<T>) (lvl, pos, st, be) ->
                    TileEntityMekanism.tickClient(lvl, pos, st, (TileEntityMekanism) be);
        }
        return (BlockEntityTicker<T>) (lvl, pos, st, be) ->
                TileEntityMekanism.tickServer(lvl, pos, st, (TileEntityMekanism) be);
    }
}

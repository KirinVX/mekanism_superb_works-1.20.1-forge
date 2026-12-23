package com.kirinvx.mekanismsuperbworks.registry;

import com.kirinvx.mekanismsuperbworks.block.AssemblyTableBlock;
import com.kirinvx.mekanismsuperbworks.block.AssemblyTableItem;
import com.kirinvx.mekanismsuperbworks.blockentity.AssemblyTableTile;
import com.kirinvx.mekanismsuperbworks.config.ConfigManager;
import com.kirinvx.mekanismsuperbworks.inventory.AssemblyTableContainer;
import com.kirinvx.mekanismsuperbworks.item.CapacityUpgradeItem;
import com.kirinvx.mekanismsuperbworks.machine.CapacityUpgrades;
import java.util.EnumSet;
import mekanism.api.Upgrade;
import mekanism.common.block.attribute.AttributeEnergy;
import mekanism.common.block.attribute.AttributeGui;
import mekanism.common.block.attribute.AttributeSound;
import mekanism.common.block.attribute.AttributeStateFacing;
import mekanism.common.block.attribute.AttributeUpgradeSupport;
import mekanism.common.block.attribute.Attributes;
import mekanism.common.content.blocktype.BlockTypeTile;
import mekanism.common.registration.impl.BlockDeferredRegister;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registration.impl.ContainerTypeDeferredRegister;
import mekanism.common.registration.impl.ContainerTypeRegistryObject;
import mekanism.common.registration.impl.SoundEventDeferredRegister;
import mekanism.common.registration.impl.SoundEventRegistryObject;
import mekanism.common.registration.impl.TileEntityTypeDeferredRegister;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registration for the single Assembly Table machine. Mekanism registration helpers are reused so
 * that the block/tile participate in Mekanism's attribute, capability, upgrade and GUI systems.
 */
public final class ModRegistry {
    public static final String MOD_ID = "mekanism_superb_works";

    public static final BlockDeferredRegister BLOCKS = new BlockDeferredRegister(MOD_ID);
    public static final TileEntityTypeDeferredRegister TILE_ENTITIES = new TileEntityTypeDeferredRegister(MOD_ID);
    public static final ContainerTypeDeferredRegister CONTAINERS = new ContainerTypeDeferredRegister(MOD_ID);
    public static final SoundEventDeferredRegister SOUNDS = new SoundEventDeferredRegister(MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final SoundEventRegistryObject<SoundEvent> ASSEMBLY_TABLE_RUNNING =
            SOUNDS.register("tile.machine.assembly_table_running");

    public static final BlockTypeTile<AssemblyTableTile> ASSEMBLY_TABLE_TYPE;
    public static final BlockRegistryObject<AssemblyTableBlock, AssemblyTableItem> ASSEMBLY_TABLE;
    public static TileEntityTypeRegistryObject<AssemblyTableTile> ASSEMBLY_TABLE_TILE;
    public static ContainerTypeRegistryObject<AssemblyTableContainer> ASSEMBLY_TABLE_CONTAINER;
    /** Capacity upgrade plugin; stacks to 64 as an item, up to 8 installed per machine. */
    public static final RegistryObject<Item> CAPACITY_UPGRADE =
            ITEMS.register("capacity_upgrade", () -> new CapacityUpgradeItem(
                    new Item.Properties().stacksTo(64)));
    public static final RegistryObject<CreativeModeTab> CREATIVE_TAB;

    static {
        ASSEMBLY_TABLE_TYPE = new BlockTypeTile<>(() -> ASSEMBLY_TABLE_TILE,
                () -> "block." + MOD_ID + ".assembly_table");
        ASSEMBLY_TABLE_TYPE.add(
                new AttributeStateFacing(),
                Attributes.ACTIVE,
                Attributes.INVENTORY,
                Attributes.REDSTONE,
                Attributes.SECURITY,
                Attributes.COMPARATOR,
                new AttributeGui(() -> ASSEMBLY_TABLE_CONTAINER, null),
                new AttributeSound(ASSEMBLY_TABLE_RUNNING),
                new AttributeUpgradeSupport(EnumSet.of(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.GAS,
                        Upgrade.MUFFLING, CapacityUpgrades.capacity())),
                new AttributeEnergy(ConfigManager::usageJoules, ConfigManager::storageJoules)
        );

        ASSEMBLY_TABLE = BLOCKS.register("assembly_table",
                () -> new AssemblyTableBlock(ASSEMBLY_TABLE_TYPE,
                        props -> props.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(4.0F, 12.0F)),
                AssemblyTableItem::new);

        ASSEMBLY_TABLE_TILE = TILE_ENTITIES.register(ASSEMBLY_TABLE, AssemblyTableTile::new,
                (level, pos, state, tile) -> TileEntityMekanism.tickClient(level, pos, state, tile),
                (level, pos, state, tile) -> TileEntityMekanism.tickServer(level, pos, state, tile));

        ASSEMBLY_TABLE_CONTAINER = CONTAINERS.register("assembly_table", AssemblyTableTile.class,
                (id, inv, tile) -> new AssemblyTableContainer(ASSEMBLY_TABLE_CONTAINER, id, inv, tile));

        CREATIVE_TAB = TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + MOD_ID))
                .icon(() -> new ItemStack(ASSEMBLY_TABLE.getBlock().asItem()))
                .displayItems((params, output) -> {
                    output.accept(ASSEMBLY_TABLE.getBlock().asItem());
                    output.accept(CAPACITY_UPGRADE.get());
                })
                .build());
    }

    private ModRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        TILE_ENTITIES.register(modBus);
        CONTAINERS.register(modBus);
        SOUNDS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}

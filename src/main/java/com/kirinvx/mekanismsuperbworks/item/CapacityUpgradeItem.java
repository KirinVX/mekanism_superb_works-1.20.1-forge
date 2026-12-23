package com.kirinvx.mekanismsuperbworks.item;

import com.kirinvx.mekanismsuperbworks.machine.CapacityUpgrades;
import mekanism.common.item.ItemUpgrade;

/**
 * Capacity upgrade plugin. Extends Mekanism's native {@link ItemUpgrade}, so it inherits the
 * standard MEK upgrade behavior: shift-right-click a supported machine to install directly,
 * native "hold Shift for details" tooltip with the upgrade description and max-installed count,
 * upgrade-type lookup for MEK's upgrade tab/slots, and appropriate item rarity.
 */
public final class CapacityUpgradeItem extends ItemUpgrade {
    public CapacityUpgradeItem(Properties properties) {
        super(CapacityUpgrades.capacity(), properties);
    }
}

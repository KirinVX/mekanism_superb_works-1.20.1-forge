package com.kirinvx.mekanismsuperbworks.machine;

import mekanism.api.Upgrade;

/**
 * Runtime handle to the capacity-upgrade enum constant appended to Mekanism's {@link Upgrade}
 * enum by {@code UpgradeMixin}. The constant is installed while {@code Upgrade.<clinit>} runs, so
 * Mekanism's own upgrade tab, upgrade input/output slots, max-count enforcement and NBT
 * serialization treat it exactly like a built-in upgrade.
 */
public final class CapacityUpgrades {
    /** Set by UpgradeMixin during Upgrade class initialization. */
    public static Upgrade CAPACITY;

    private CapacityUpgrades() {
    }

    /** Returns the appended Upgrade constant, forcing enum initialization if necessary. */
    public static Upgrade capacity() {
        if (CAPACITY == null) {
            // Triggers Upgrade.<clinit> where the mixin appends the constant.
            Upgrade.values();
        }
        if (CAPACITY == null) {
            throw new IllegalStateException("Capacity upgrade enum constant was not installed");
        }
        return CAPACITY;
    }
}

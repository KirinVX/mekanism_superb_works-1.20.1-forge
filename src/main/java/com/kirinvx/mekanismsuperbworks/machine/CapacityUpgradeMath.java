package com.kirinvx.mekanismsuperbworks.machine;

/**
 * Slot-capacity rules for the capacity upgrade. Kept as pure arithmetic so SelfCheck can verify
 * the boundaries without a Minecraft bootstrap.
 *
 * <p>Base 6x4-grid slot limit is one vanilla stack (64). Each installed capacity upgrade doubles
 * that limit. At most 2 upgrades may be installed, for a maximum of 4 stacks = 256 items per
 * grid slot. The single slot is deliberately not affected.</p>
 */
public final class CapacityUpgradeMath {
    public static final int BASE_STACK_LIMIT = 64;
    public static final int STACK_MULTIPLIER = 2;
    public static final int MAX_UPGRADES = 2;

    private CapacityUpgradeMath() {
    }

    /** Clamps an arbitrary slot/item count to the installable 0..2 range. */
    public static int installed(int rawCount) {
        return Math.max(0, Math.min(MAX_UPGRADES, rawCount));
    }

    /** Per-slot limit of the 6x4 grid: 64 * 2^installed (64 / 128 / 256). */
    public static int gridStackLimit(int installedUpgrades) {
        return BASE_STACK_LIMIT << installed(installedUpgrades);
    }
}

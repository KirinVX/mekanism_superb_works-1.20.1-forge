package com.kirinvx.mekanismsuperbworks.config;

import java.util.List;
import mekanism.api.math.FloatingLong;

public record Settings(
        int usageJoules,
        int storageJoules,
        int precisionEnergyMultiplier,
        int precisionGasMultiplier,
        int cycleTicks,
        int gasPerCycleMb,
        int gasCapacityMb,
        boolean dismantleNonContainer,
        boolean assembleNonContainer,
        int quantityRateMin,
        int quantityRateMax,
        int retentionRateMin,
        int retentionRateMax,
        int defaultWeight,
        List<WeightRule> weightRules,
        FloatingLong usageFloating,
        FloatingLong storageFloating
) {
    public static final int RATE_MAX = 10000;
    public static final int RATE_DEFAULT = 10000;
    public static final int DEFAULT_WEIGHT_DEFAULT = 10;
    public static final int DEFAULT_USAGE_JOULES = 2500;
    public static final int DEFAULT_STORAGE_JOULES = 5_000_000;
    public static final int DEFAULT_CYCLE_TICKS = 200;
    public static final int DEFAULT_GAS_PER_CYCLE_MB = 200;
    public static final int DEFAULT_GAS_CAPACITY_MB = 1000;

    public static Settings defaults(List<WeightRule> defaultRules) {
        return new Settings(
                DEFAULT_USAGE_JOULES, DEFAULT_STORAGE_JOULES, 8, 4,
                DEFAULT_CYCLE_TICKS, DEFAULT_GAS_PER_CYCLE_MB, DEFAULT_GAS_CAPACITY_MB,
                true, true,
                RATE_DEFAULT, RATE_DEFAULT, RATE_DEFAULT, RATE_DEFAULT,
                DEFAULT_WEIGHT_DEFAULT, List.copyOf(defaultRules),
                FloatingLong.parseFloatingLong("2500"), FloatingLong.parseFloatingLong("5000000")
        );
    }
}

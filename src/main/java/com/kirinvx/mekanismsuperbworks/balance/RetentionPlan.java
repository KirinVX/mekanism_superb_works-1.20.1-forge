package com.kirinvx.mekanismsuperbworks.balance;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Result of one weighted-stochastic retention calculation. A rejected plan (total weight zero)
 * must not consume input/energy/gas or advance a cycle.
 */
public record RetentionPlan(
        List<RetainedAmount> outputs,
        long totalWeight,
        int totalRate,
        List<Integer> speciesRates,
        boolean rejectedTotalWeightZero,
        boolean precisionCostApplies,
        boolean guaranteeUsed
) {
}

package com.kirinvx.mekanismsuperbworks.balance;

import com.kirinvx.mekanismsuperbworks.config.Settings;
import java.util.ArrayList;
import java.util.List;

/**
 * Weighted stochastic retention (the former "additional" mode has been removed).
 *
 * <ul>
 *   <li>q = one shared total retention rate rolled uniformly in [quantity_rate_min, quantity_rate_max].</li>
 *   <li>s_i = independent per-species rate rolled uniformly in
 *       [retention_rate_min, retention_rate_max].</li>
 *   <li>Weight factor w_i = min(1, weight_i / max(1, default_weight)); default-weight items have
 *       factor 1, lower-weight (rare/special) items have a proportionally lower factor.</li>
 *   <li>Per-item retention probability p_i = q/10000 * s_i/10000 * w_i (clamped to 1).</li>
 *   <li>Output count = stochastic rounding of amount_i * p_i: floor(expected) plus one more with
 *       probability equal to the fractional part, capped at amount_i. This gives every item a
 *       real chance to survive even when its expected count is below 0.5 (old half-up rounding
 *       made low-weight rare items always 0).</li>
 *   <li>Precision only affects dismantling: precision cost applies iff the recipe has an eligible
 *       rare type; after normal retention, if no eligible rare type has output, one is chosen
 *       uniformly and set to 1.</li>
 * </ul>
 */
public final class RetentionCalculator {
    private static final long PROBABILITY_DENOMINATOR = 100_000_000L;
    private static final int FRACTION_TICKETS = 10000;

    private RetentionCalculator() {
    }

    @FunctionalInterface
    public interface IntSource {
        int nextInt(int bound);
    }

    public static RetentionPlan plan(List<RetentionEntry> entries, Settings settings,
                                     boolean precision, IntSource random) {
        long totalWeight = 0;
        boolean hasEligibleRare = false;
        for (RetentionEntry entry : entries) {
            totalWeight += Math.max(0, entry.weight());
            hasEligibleRare |= entry.eligibleRare();
        }
        boolean precisionCost = precision && hasEligibleRare;
        if (totalWeight <= 0) {
            return new RetentionPlan(List.of(), totalWeight, 0, List.of(), true, precisionCost, false);
        }
        int q = draw(settings.quantityRateMin(), settings.quantityRateMax(), random);
        long referenceWeight = Math.max(1, settings.defaultWeight());
        long unitDenominator = PROBABILITY_DENOMINATOR * referenceWeight;
        List<Integer> speciesRates = new ArrayList<>(entries.size());
        List<Long> amounts = new ArrayList<>(entries.size());
        for (RetentionEntry entry : entries) {
            int s = draw(settings.retentionRateMin(), settings.retentionRateMax(), random);
            speciesRates.add(s);
            long amount = entry.amount();
            if (amount <= 0 || q == 0 || s == 0 || entry.weight() <= 0) {
                amounts.add(0L);
                continue;
            }
            long unitNumerator = (long) q * s * entry.weight();
            if (unitNumerator >= unitDenominator || amount > Long.MAX_VALUE / unitNumerator) {
                // Weight at/above the reference weight means a 100% per-unit chance; never exceed
                // the original amount.
                amounts.add(amount);
                continue;
            }
            long expectedNumerator = amount * unitNumerator;
            long base = expectedNumerator / unitDenominator;
            long remainder = expectedNumerator % unitDenominator;
            long output = Math.min(amount, base);
            if (remainder > 0 && output < amount) {
                long threshold = remainder * FRACTION_TICKETS / unitDenominator;
                if (threshold > 0 && random.nextInt(FRACTION_TICKETS) < threshold) {
                    output++;
                }
            }
            amounts.add(Math.min(amount, output));
        }

        int guaranteedIndex = -1;
        boolean guaranteeUsed = false;
        if (precision && hasEligibleRare) {
            boolean anyRare = false;
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).eligibleRare() && amounts.get(i) > 0) {
                    anyRare = true;
                    break;
                }
            }
            if (!anyRare) {
                List<Integer> candidates = new ArrayList<>();
                for (int i = 0; i < entries.size(); i++) {
                    if (entries.get(i).eligibleRare()) {
                        candidates.add(i);
                    }
                }
                if (!candidates.isEmpty()) {
                    guaranteedIndex = candidates.get(random.nextInt(candidates.size()));
                    amounts.set(guaranteedIndex, 1L);
                    guaranteeUsed = true;
                }
            }
        }

        List<RetainedAmount> retained = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            long amount = amounts.get(i);
            if (amount > 0) {
                retained.add(new RetainedAmount(entries.get(i).itemId(), amount));
            }
        }
        return new RetentionPlan(List.copyOf(retained), totalWeight, q, List.copyOf(speciesRates),
                false, precisionCost, guaranteeUsed);
    }

    private static int draw(int min, int max, IntSource random) {
        if (min < 0 || max > Settings.RATE_MAX || min > max) {
            throw new IllegalArgumentException("invalid rate range [" + min + "," + max + "]");
        }
        if (min == max) {
            return min;
        }
        return min + random.nextInt(max - min + 1);
    }
}

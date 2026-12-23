package com.kirinvx.mekanismsuperbworks.selfcheck;

import com.kirinvx.mekanismsuperbworks.balance.RetainedAmount;
import com.kirinvx.mekanismsuperbworks.balance.RetentionCalculator;
import com.kirinvx.mekanismsuperbworks.balance.RetentionEntry;
import com.kirinvx.mekanismsuperbworks.balance.RetentionPlan;
import com.kirinvx.mekanismsuperbworks.balance.UpgradeMath;
import com.kirinvx.mekanismsuperbworks.config.Settings;
import com.kirinvx.mekanismsuperbworks.machine.CapacityUpgradeMath;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public final class SelfCheck {
    private static int checks;
    private static final List<String> failures = new ArrayList<>();

    private SelfCheck() {
    }

    public static void main(String[] args) {
        testWeightedStochasticAndSharedQ();
        testWeightScaleAndProbability();
        testRetentionRateRange();
        testPrecisionGuarantee();
        testPrecisionCostOnlyWithEligibleRare();
        testZeroRateAndWeightZero();
        testUpgradeBounds();
        testCapacityUpgradeMath();
        System.out.println("SelfCheck: " + checks + " checks, " + failures.size() + " failures");
        for (String f : failures) {
            System.out.println("FAIL: " + f);
        }
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static Settings settings(int min, int max, int retentionRate) {
        return settings(min, max, retentionRate, 10000, 10);
    }

    private static Settings settings(int min, int max, int retentionRate, int defaultWeight) {
        return settings(min, max, retentionRate, 10000, defaultWeight);
    }

    private static Settings settings(int min, int max, int retentionMin, int retentionMax, int defaultWeight) {
        return new Settings(2500, 5_000_000, 8, 4, 200, 200, 1000,
                true, true, min, max, retentionMin, retentionMax, defaultWeight,
                List.of(), mekanism.api.math.FloatingLong.parseFloatingLong("2500"),
                mekanism.api.math.FloatingLong.parseFloatingLong("5000000"));
    }

    private static RetentionEntry e(String id, long amount, int weight, boolean rare) {
        return new RetentionEntry(ResourceLocation.fromNamespaceAndPath("test", id), amount, weight, rare);
    }

    private static RetentionPlan run(List<RetentionEntry> entries, Settings settings, boolean precision, int... seq) {
        int[] idx = {0};
        return RetentionCalculator.plan(entries, settings, precision, bound -> seq[idx[0]++]);
    }

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) {
            failures.add(label);
        }
    }

    /**
     * q=5000 shared; s_A=10000, s_B=5000; default weight 10:
     * A: 10 * 0.5 = 5 (exact, no rounding ticket); B: 5 * 0.25 = 1.25 -> 1 + Bernoulli(0.25).
     */
    private static void testWeightedStochasticAndSharedQ() {
        RetentionPlan p = run(List.of(e("a", 10, 10, false), e("b", 5, 10, false)),
                settings(5000, 10000, 5000), false, 0, 5000, 0, 9999);
        check(p.totalRate() == 5000, "q shared value");
        check(p.speciesRates().equals(List.of(10000, 5000)), "per-species rates stored");
        check(amount(p, "a") == 5, "exact part a=5, got " + amount(p, "a"));
        check(amount(p, "b") == 1, "fraction 1.25 rejected by high ticket -> 1, got " + amount(p, "b"));
        check(p.totalWeight() == 20, "totalWeight=20");
    }

    private static void testWeightScaleAndProbability() {
        // q=8000, s=10000, default_weight=10:
        // normal (w10, amount 8): p=0.8 -> 6.4 -> 6 + Bernoulli(0.4)
        // rare   (w3,  amount 1): p=0.24 -> 0 + Bernoulli(0.24)
        var entries = List.of(e("normal", 8, 10, false), e("rare", 1, 3, true));
        Settings s = settings(8000, 8000, 10000, 10);
        RetentionPlan low = run(entries, s, false, 0, 0);
        check(amount(low, "normal") == 7, "0.4 fraction awarded -> 7, got " + amount(low, "normal"));
        check(amount(low, "rare") == 1, "rare 24% chance can produce 1, got " + amount(low, "rare"));
        check(low.totalWeight() == 13, "totalWeight=13");

        RetentionPlan high = run(entries, s, false, 9999, 9999);
        check(amount(high, "normal") == 6, "0.4 fraction rejected -> 6, got " + amount(high, "normal"));
        check(amount(high, "rare") == 0, "rare 24% chance can produce 0, got " + amount(high, "rare"));

        RetentionPlan mixed = run(entries, s, false, 0, 9999);
        check(amount(mixed, "normal") == 7 && amount(mixed, "rare") == 0,
                "independent tickets: normal 7, rare 0");
        RetentionPlan mixed2 = run(entries, s, false, 9999, 0);
        check(amount(mixed2, "normal") == 6 && amount(mixed2, "rare") == 1,
                "independent tickets: normal 6, rare 1");

        // 0.4 per-unit chance: ticket 0 succeeds, ticket 5000 fails.
        RetentionPlan fortyLow = run(List.of(e("a", 1, 10, false)), settings(4000, 4000, 10000), false, 0);
        RetentionPlan fortyHigh = run(List.of(e("a", 1, 10, false)), settings(4000, 4000, 10000), false, 5000);
        check(amount(fortyLow, "a") == 1, "p=0.4 ticket 0 -> 1");
        check(amount(fortyHigh, "a") == 0, "p=0.4 ticket 5000 -> 0");

        // Weight above the reference clamps to 100%, never duplicates items.
        RetentionPlan clamped = run(List.of(e("a", 5, 20, false)), settings(10000, 10000, 10000), false);
        check(amount(clamped, "a") == 5, "weight 20/default 10 clamps to amount 5, got " + amount(clamped, "a"));
    }

    private static void testPrecisionGuarantee() {
        // q=0 kills normal output; precision guarantees one eligible rare (only candidate core).
        RetentionPlan p = run(List.of(e("core", 1, 1, true), e("steel", 100, 10, false)),
                settings(0, 0, 10000), true, 0);
        check(p.precisionCostApplies(), "precision cost with eligible rare");
        check(p.guaranteeUsed(), "guarantee used when no rare output");
        check(amount(p, "core") == 1, "guarantee sets rare to 1");
        check(amount(p, "steel") == 0, "q=0 normal output is 0");

        // Two rare items already produced -> no guarantee change.
        RetentionPlan q = run(List.of(e("r1", 50, 10, true), e("r2", 50, 10, true)),
                settings(10000, 10000, 10000), true);
        check(!q.guaranteeUsed(), "no guarantee when rare output already exists");
        check(amount(q, "r1") == 50 && amount(q, "r2") == 50, "existing rare quantities untouched");

        // q=0 with both rare and normal: only rare guarantee survives.
        RetentionPlan z = run(List.of(e("r", 10, 1, true), e("n", 10, 1, false)),
                settings(0, 0, 10000), true, 0);
        check(z.guaranteeUsed() && amount(z, "r") == 1, "q=0 precision guarantee");
        check(amount(z, "n") == 0, "q=0 normal stays 0 with precision");
    }

    /** s_i must be drawn from the configured [retention_rate_min, retention_rate_max] range. */
    private static void testRetentionRateRange() {
        // q=10000 fixed; s in [4000,6000]; amount10 w10/default10 => p=s/10000 => output 4..6.
        RetentionPlan low = run(List.of(e("a", 10, 10, false)),
                settings(10000, 10000, 4000, 6000, 10), false, 0);
        RetentionPlan high = run(List.of(e("a", 10, 10, false)),
                settings(10000, 10000, 4000, 6000, 10), false, 2000);
        check(low.speciesRates().equals(List.of(4000)), "s_i min=4000 recorded, got " + low.speciesRates());
        check(high.speciesRates().equals(List.of(6000)), "s_i max=6000 recorded, got " + high.speciesRates());
        check(amount(low, "a") == 4, "s=4000 => 10*0.4=4, got " + amount(low, "a"));
        check(amount(high, "a") == 6, "s=6000 => 10*0.6=6, got " + amount(high, "a"));
        // min=max fixes s and consumes no ticket for s.
        RetentionPlan fixed = run(List.of(e("a", 10, 10, false)),
                settings(10000, 10000, 5000, 5000, 10), false);
        check(fixed.speciesRates().equals(List.of(5000)), "s fixed at 5000");
        check(amount(fixed, "a") == 5, "s=5000 => 5, got " + amount(fixed, "a"));
    }

    private static void testPrecisionCostOnlyWithEligibleRare() {
        RetentionPlan noRare = run(List.of(e("a", 10, 10, false)),
                settings(10000, 10000, 10000), true);
        check(!noRare.precisionCostApplies(), "no rare => normal cost");
        check(!noRare.guaranteeUsed(), "no rare => no guarantee");
        RetentionPlan zeroRare = run(List.of(e("core", 1, 0, true)),
                settings(10000, 10000, 10000), true);
        check(zeroRare.rejectedTotalWeightZero(), "weight 0 => reject");
        check(!zeroRare.precisionCostApplies(), "weight-0 rare is not eligible for precision cost");
        RetentionPlan rareNoTrigger = run(List.of(e("core", 100, 10, true)),
                settings(10000, 10000, 10000), true);
        check(rareNoTrigger.precisionCostApplies(), "precision cost applies if rare exists even when guarantee not needed");
        check(amount(rareNoTrigger, "core") == 100, "rare quantity not overwritten");
    }

    private static void testZeroRateAndWeightZero() {
        RetentionPlan p = run(List.of(e("a", 10, 1, false), e("b", 10, 0, true)),
                settings(0, 0, 0), false, 0, 0);
        check(p.outputs().isEmpty(), "q=0 => no output");
        check(!p.rejectedTotalWeightZero(), "mixed weights with one positive weight is not rejected");

        RetentionPlan allZero = run(List.of(e("a", 10, 0, false), e("b", 10, 0, true)),
                settings(10000, 10000, 10000), false);
        check(allZero.rejectedTotalWeightZero(), "all weights 0 => rejected");
        check(allZero.outputs().isEmpty(), "rejected plan has no outputs");

        RetentionPlan zeroOne = run(List.of(e("a", 10, 0, false), e("b", 10, 10, false)),
                settings(10000, 10000, 10000), false);
        check(amount(zeroOne, "a") == 0, "weight 0 item never outputs");
        check(amount(zeroOne, "b") == 10, "default-weight item fully outputs at q=s=10000");
        check(zeroOne.totalWeight() == 10, "zero-weight entry does not add totalWeight");
    }

    private static void testUpgradeBounds() {
        double usage = 2500;
        double storage = 5_000_000;
        check(UpgradeMath.perTickEnergyFits(usage, storage, 8), "energy per-tick worst fits storage");
        check(Math.round(UpgradeMath.energyPerTickJoules(usage * 8, 8, 0)) == 2_000_000L, "worst precision energy 2M J/t");
        check(UpgradeMath.perTickGasFits(200, 200, 1000, 4), "gas per-tick worst fits tank");
        check(Math.round(UpgradeMath.gasPerTickMb(200, 200, 8, 0, 4)) == 400, "worst precision gas 400 mB/t");
        double fullEnergy = UpgradeMath.energyPerTickJoules(usage * 8, 8, 8);
        double fullStorage = UpgradeMath.storageJoules(storage, 8);
        check(fullEnergy <= fullStorage, "all upgrades full energy fits");
        check(Math.round(fullEnergy) == 200_000L, "all upgrades full precision 200k J/t");
        check(UpgradeMath.ticks(200, 8) == 20, "max speed ticks 20");
        check(Math.round(UpgradeMath.storageJoules(storage, 8)) == 50_000_000L, "energy-full storage 50M J");
        double precisionCycleEnergy = UpgradeMath.energyPerTickJoules(usage * 8, 8, 0) * UpgradeMath.ticks(200, 8);
        check(precisionCycleEnergy > 5_000_000, "precision speed8 energy0 needs > base storage per cycle (documented boundary)");
        check(UpgradeMath.perTickEnergyFits(usage, storage, 8, 10.0), "energy bound holds with multiplier 10");
        check(!UpgradeMath.perTickEnergyFits(usage, storage, 8, 20.0), "energy bound rejects multiplier 20");
        check(UpgradeMath.perTickGasFits(200, 200, 1000, 4, 10.0), "gas bound holds with multiplier 10");
        check(!UpgradeMath.perTickGasFits(200, 200, 1000, 4, 20.0), "gas bound rejects multiplier 20");
        check(Math.round(UpgradeMath.energyPerTickJoules(usage * 8, 8, 0, 20.0)) == 8_000_000L,
                "multiplier 20 worst precision energy 8M J/t");
    }

    private static void testCapacityUpgradeMath() {
        check(CapacityUpgradeMath.gridStackLimit(0) == 64, "capacity: base grid limit 64");
        check(CapacityUpgradeMath.gridStackLimit(1) == 128, "capacity: 1 upgrade -> 128 per grid slot");
        check(CapacityUpgradeMath.gridStackLimit(2) == 256, "capacity: 2 upgrades -> 256 per grid slot");
        check(CapacityUpgradeMath.gridStackLimit(3) == 256, "capacity: 3 upgrades clamps to 2");
        check(CapacityUpgradeMath.gridStackLimit(2) == 4 * CapacityUpgradeMath.BASE_STACK_LIMIT,
                "capacity: max = 4 stacks (256)");
        check(CapacityUpgradeMath.gridStackLimit(-3) == 64, "capacity: negative count clamps to 0");
        check(CapacityUpgradeMath.installed(100) == 2, "capacity: installed() clamps to 2");
        check(CapacityUpgradeMath.MAX_UPGRADES == 2, "capacity: installable maximum is 2");
    }

    private static long amount(RetentionPlan plan, String id) {
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath("test", id);
        return plan.outputs().stream().filter(o -> o.itemId().equals(rl)).mapToLong(RetainedAmount::amount).sum();
    }
}

package com.kirinvx.mekanismsuperbworks.balance;

/**
 * Test-only oracle for Mekanism-standard upgrade boundaries (SPEED 8, ENERGY 8, GAS 8;
 * maxUpgradeMultiplier = 10 by default). Production code uses MekanismUtils directly; SelfCheck
 * covers fixed critical combinations rather than an exhaustive matrix.
 */
public final class UpgradeMath {
    public static final int SPEED_MAX = 8;
    public static final int ENERGY_MAX = 8;
    public static final int GAS_MAX = 8;
    public static final double MAX_UPGRADE_MULTIPLIER = 10.0;

    private UpgradeMath() {
    }

    public static int ticks(int baseTicks, int speed) {
        int s = clamp(speed, 0, SPEED_MAX);
        return Math.max(1, (int) (baseTicks * Math.pow(MAX_UPGRADE_MULTIPLIER, -s / (double) SPEED_MAX)));
    }

    public static double energyPerTickJoules(double baseEnergyPerTick, int speed, int energy) {
        return energyPerTickJoules(baseEnergyPerTick, speed, energy, MAX_UPGRADE_MULTIPLIER);
    }

    public static double energyPerTickJoules(double baseEnergyPerTick, int speed, int energy, double multiplier) {
        int s = clamp(speed, 0, SPEED_MAX);
        int e = clamp(energy, 0, ENERGY_MAX);
        return baseEnergyPerTick * Math.pow(multiplier, 2.0 * s / SPEED_MAX - e / (double) ENERGY_MAX);
    }

    public static double storageJoules(double baseStorageJoules, int energy) {
        int e = clamp(energy, 0, ENERGY_MAX);
        return baseStorageJoules * Math.pow(MAX_UPGRADE_MULTIPLIER, e / (double) ENERGY_MAX);
    }

    public static double gasPerTickMb(double baseGasPerCycleMb, int baseTicks, int speed, int gas, int precisionGasMultiplier) {
        return gasPerTickMb(baseGasPerCycleMb, baseTicks, speed, gas, precisionGasMultiplier, MAX_UPGRADE_MULTIPLIER);
    }

    public static double gasPerTickMb(double baseGasPerCycleMb, int baseTicks, int speed, int gas, int precisionGasMultiplier,
                                      double multiplier) {
        int s = clamp(speed, 0, SPEED_MAX);
        int g = clamp(gas, 0, GAS_MAX);
        double basePerTick = baseGasPerCycleMb / (double) Math.max(1, baseTicks);
        return basePerTick * precisionGasMultiplier
                * Math.pow(multiplier, (2.0 * s - g) / GAS_MAX);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static boolean perTickEnergyFits(double baseUsageJoules, double baseStorageJoules, int precisionMultiplier) {
        return perTickEnergyFits(baseUsageJoules, baseStorageJoules, precisionMultiplier, MAX_UPGRADE_MULTIPLIER);
    }

    public static boolean perTickEnergyFits(double baseUsageJoules, double baseStorageJoules, int precisionMultiplier, double multiplier) {
        double worst = energyPerTickJoules(baseUsageJoules * precisionMultiplier, SPEED_MAX, 0, multiplier);
        return worst <= baseStorageJoules + 1e-6;
    }

    public static boolean perTickGasFits(double baseGasPerCycleMb, int baseTicks, double gasCapacityMb, int precisionMultiplier) {
        return perTickGasFits(baseGasPerCycleMb, baseTicks, gasCapacityMb, precisionMultiplier, MAX_UPGRADE_MULTIPLIER);
    }

    public static boolean perTickGasFits(double baseGasPerCycleMb, int baseTicks, double gasCapacityMb, int precisionMultiplier, double multiplier) {
        double worst = gasPerTickMb(baseGasPerCycleMb, baseTicks, SPEED_MAX, 0, precisionMultiplier, multiplier);
        return worst <= gasCapacityMb + 1e-6;
    }
}

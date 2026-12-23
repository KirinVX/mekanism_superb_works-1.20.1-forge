package com.kirinvx.mekanismsuperbworks.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import mekanism.api.math.FloatingLong;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Own TOML configuration. Power sections follow Mekanism's machine-usage/machine-storage format
 * and store Joules; comments document FE x 2.5 = J (Mekanism feConversionRate default 2.5).
 * Every invalid value falls back to its default; warnings go to the log at startup and to the
 * singleplayer host when joining a world. Dedicated servers only log.
 */
public final class ConfigManager {
    private static final String FILE_NAME = "mekanism_superb_works.toml";
    private static final List<WeightRule> DEFAULT_RULES = List.of(
            rule("kubejs:fire_control_core", true),
            rule("kubejs:ai_targeting_core", true),
            rule("kubejs:stabilizer_core", true),
            rule("kubejs:radar_core", true),
            rule("kubejs:avionics_core", true),
            rule("kubejs:power_management_core", true),
            rule("superbwarfare:cannon_core", true),
            rule("superbwarfare:light_armament_module", true),
            rule("superbwarfare:medium_armament_module", true),
            rule("superbwarfare:heavy_armament_module", true)
    );

    private static volatile Settings settings = Settings.defaults(DEFAULT_RULES);
    private static volatile List<String> warnings = List.of();

    private ConfigManager() {
    }

    private static WeightRule rule(String target, boolean rare) {
        int weight = target.startsWith("superbwarfare:light_") ? 5
                : target.startsWith("superbwarfare:medium_armament") ? 3 : 1;
        return new WeightRule(target, false, weight, rare);
    }

    public static Settings settings() {
        return settings;
    }

    public static List<String> warnings() {
        return warnings;
    }

    public static FloatingLong usageJoules() {
        return settings.usageFloating();
    }

    public static FloatingLong storageJoules() {
        return settings.storageFloating();
    }

    public static Path configFile() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    public static void load() {
        List<String> w = new ArrayList<>();
        try {
            Path file = configFile();
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, defaultTemplate(), StandardCharsets.UTF_8);
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            CommentedConfig config = SafeTomlParser.parse(text);
            Settings parsed = validatePerTickBounds(parse(config, w), w);
            settings = parsed;
            warnings = List.copyOf(w);
            for (String warning : w) {
                MekanismSuperbWorks.LOGGER.warn("[config] {}", warning);
            }
            MekanismSuperbWorks.LOGGER.info("[config] effective usage={} J/t storage={} J cycle={}t gas={}mB/{}mB precision={}x/{}x retention=weighted_stochastic rates=[{},{}] retention_rate=[{},{}] default_weight={} rules={}",
                    parsed.usageJoules(), parsed.storageJoules(), parsed.cycleTicks(),
                    parsed.gasPerCycleMb(), parsed.gasCapacityMb(),
                    parsed.precisionEnergyMultiplier(), parsed.precisionGasMultiplier(),
                    parsed.quantityRateMin(), parsed.quantityRateMax(),
                    parsed.retentionRateMin(), parsed.retentionRateMax(),
                    parsed.defaultWeight(), parsed.weightRules().size());
        } catch (Exception exception) {
            String message = safeMessage(exception);
            w.add("config load failed, using defaults: " + message);
            settings = Settings.defaults(DEFAULT_RULES);
            warnings = List.copyOf(w);
            MekanismSuperbWorks.LOGGER.error("[config] {}; using defaults", message);
        }
    }

    private static Settings parse(CommentedConfig c, List<String> w) {
        Settings d = Settings.defaults(DEFAULT_RULES);
        int usage = intValue(section(c, "usage"), "assembly_table", d.usageJoules(), 1, Integer.MAX_VALUE, "usage.assembly_table", w);
        int storage = intValue(section(c, "storage"), "assembly_table", d.storageJoules(), 1, Integer.MAX_VALUE, "storage.assembly_table", w);
        int pEnergy = intValue(section(c, "precision"), "energy_multiplier", d.precisionEnergyMultiplier(), 1, 1000, "precision.energy_multiplier", w);
        int pGas = intValue(section(c, "precision"), "gas_multiplier", d.precisionGasMultiplier(), 1, 1000, "precision.gas_multiplier", w);
        int cycle = intValue(section(c, "work"), "cycle_ticks", d.cycleTicks(), 1, 1_000_000, "work.cycle_ticks", w);
        int gasCycle = intValue(section(c, "gas"), "per_cycle_mb", d.gasPerCycleMb(), 0, Integer.MAX_VALUE, "gas.per_cycle_mb", w);
        int gasCap = intValue(section(c, "gas"), "capacity_mb", d.gasCapacityMb(), 1, Integer.MAX_VALUE, "gas.capacity_mb", w);
        boolean dismantleNonContainer = boolValue(section(c, "features"), "dismantle_non_container", d.dismantleNonContainer(), "features.dismantle_non_container", w);
        boolean assembleNonContainer = boolValue(section(c, "features"), "assemble_non_container", d.assembleNonContainer(), "features.assemble_non_container", w);
        if (section(c, "features").contains("auto_match")) {
            w.add("features.auto_match is obsolete (auto-matching abandoned); ignored");
        }
        Config retention = section(c, "retention");
        if (retention.contains("mode")) {
            w.add("retention.mode is obsolete (additional mode removed); retention is now always weighted stochastic");
        }
        int min = intValue(retention, "quantity_rate_min", d.quantityRateMin(), 0, 10000, "retention.quantity_rate_min", w);
        int max = intValue(retention, "quantity_rate_max", d.quantityRateMax(), 0, 10000, "retention.quantity_rate_max", w);
        if (min > max) {
            w.add("retention.quantity_rate_min > quantity_rate_max; both reset to 10000");
            min = 10000;
            max = 10000;
        }
        int retentionMin;
        int retentionMax;
        if (retention.contains("retention_rate_min") || retention.contains("retention_rate_max")) {
            if (retention.contains("retention_rate")) {
                w.add("retention.retention_rate is obsolete; ignored (use retention_rate_min/retention_rate_max)");
            }
            retentionMin = intValue(retention, "retention_rate_min", d.retentionRateMin(), 0, 10000, "retention.retention_rate_min", w);
            retentionMax = intValue(retention, "retention_rate_max", d.retentionRateMax(), 0, 10000, "retention.retention_rate_max", w);
        } else if (retention.contains("retention_rate")) {
            w.add("retention.retention_rate is obsolete; using it as retention_rate_min and 10000 as retention_rate_max");
            retentionMin = intValue(retention, "retention_rate", d.retentionRateMin(), 0, 10000, "retention.retention_rate", w);
            retentionMax = 10000;
        } else {
            retentionMin = intValue(retention, "retention_rate_min", d.retentionRateMin(), 0, 10000, "retention.retention_rate_min", w);
            retentionMax = intValue(retention, "retention_rate_max", d.retentionRateMax(), 0, 10000, "retention.retention_rate_max", w);
        }
        if (retentionMin > retentionMax) {
            w.add("retention.retention_rate_min > retention_rate_max; both reset to 10000");
            retentionMin = 10000;
            retentionMax = 10000;
        }
        int defaultWeight = intValue(retention, "default_weight", d.defaultWeight(), 0, 1_000_000, "retention.default_weight", w);
        List<WeightRule> rules;
        if (!retention.contains("weights")) {
            w.add("missing retention.weights; using built-in defaults");
            rules = d.weightRules();
        } else {
            rules = parseRules(retention.get("weights"), d.defaultWeight(), w);
            if (rules.isEmpty()) {
                w.add("retention.weights has no valid entries; using built-in defaults");
                rules = d.weightRules();
            }
        }
        return new Settings(usage, storage, pEnergy, pGas, cycle, gasCycle, gasCap,
                dismantleNonContainer, assembleNonContainer,
                min, max, retentionMin, retentionMax, defaultWeight, List.copyOf(rules),
                FloatingLong.parseFloatingLong(Integer.toString(usage)),
                FloatingLong.parseFloatingLong(Integer.toString(storage)));
    }

    private static Config section(CommentedConfig c, String name) {
        Object raw = c.get(name);
        return raw instanceof Config nc ? nc : Config.inMemory();
    }

    private static int intValue(Config s, String key, int def, int min, int max, String fullKey, List<String> w) {
        if (!s.contains(key)) {
            w.add("missing " + fullKey + "; using default " + def);
            return def;
        }
        Object raw = s.get(key);
        Integer parsed = parseInteger(raw);
        if (parsed == null || parsed < min || parsed > max) {
            w.add("invalid " + fullKey + "='" + raw + "' (expected int in [" + min + "," + max + "]); using default " + def);
            return def;
        }
        return parsed;
    }

    private static Integer parseInteger(Object raw) {
        if (raw instanceof Number n) {
            return n.intValue();
        }
        if (raw instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static boolean boolValue(Config s, String key, boolean def, String fullKey, List<String> w) {
        if (!s.contains(key)) {
            w.add("missing " + fullKey + "; using default " + def);
            return def;
        }
        Object raw = s.get(key);
        if (raw instanceof Boolean b) {
            return b;
        }
        w.add("invalid " + fullKey + "='" + raw + "' (expected boolean); using default " + def);
        return def;
    }

    private static List<WeightRule> parseRules(Object raw, int defaultWeight, List<String> w) {
        if (!(raw instanceof List<?> list)) {
            if (raw != null) {
                w.add("retention.weights is not an array; using built-in defaults");
            }
            return List.of();
        }
        List<WeightRule> out = new ArrayList<>();
        for (Object entry : list) {
            if (!(entry instanceof String line)) {
                w.add("retention.weights entry is not a string; skipped: " + entry);
                continue;
            }
            String text = line.trim();
            if (text.isEmpty()) {
                continue;
            }
            int eq = text.indexOf('=');
            if (eq <= 0) {
                w.add("retention.weights invalid entry (missing '='): " + line);
                continue;
            }
            String target = text.substring(0, eq).trim();
            String rhs = text.substring(eq + 1).trim();
            String[] parts = rhs.split(",", -1);
            boolean rare = parts.length == 2 && "rare".equalsIgnoreCase(parts[1].trim());
            if (parts.length > 2 || (parts.length == 2 && !rare)) {
                w.add("retention.weights invalid rare marker: " + line);
            }
            Integer weight = parseInteger(parts[0].trim());
            boolean validWeight = weight != null && weight >= 0;
            if (!validWeight) {
                w.add("retention.weights invalid weight in '" + line + "'; using default_weight " + defaultWeight);
                weight = defaultWeight;
            }
            if (!isValidTarget(target)) {
                w.add("retention.weights unknown/invalid item or tag '" + target + "'; skipped");
                continue;
            }
            out.add(new WeightRule(target, target.startsWith("#"), weight, rare));
        }
        return out;
    }

    private static boolean isValidTarget(String target) {
        boolean tag = target.startsWith("#");
        String raw = tag ? target.substring(1) : target;
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) {
            return false;
        }
        try {
            if (tag) {
                // Registry/tag existence is checked lazily during matching; syntactic validity is enough here.
                return true;
            }
            return ForgeRegistries.ITEMS.containsKey(id);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String safeMessage(Throwable t) {
        String m = t.getMessage();
        return m == null || m.isBlank() ? t.getClass().getSimpleName() : m.replace('\n', ' ');
    }

    /**
     * Validates the worst per-tick upgrade cases (speed 8, energy/gas 0, precision multiplier)
     * against storage/capacity using the effective Mekanism maxUpgradeMultiplier. If a custom
     * config makes a tick cost exceed the relevant container, both sides of that bound fall back
     * to defaults and a warning is recorded (shown in log and to the singleplayer host).
     */
    private static Settings validatePerTickBounds(Settings s, List<String> w) {
        double multiplier = 10.0;
        try {
            multiplier = Math.max(1.0, mekanism.common.config.MekanismConfig.general.maxUpgradeMultiplier.get());
        } catch (Throwable ignored) {
            // MEK config not available (e.g. early/partial load): use its documented default.
        }
        int usage = s.usageJoules();
        int storage = s.storageJoules();
        int cycle = s.cycleTicks();
        int gasCycle = s.gasPerCycleMb();
        int gasCap = s.gasCapacityMb();
        double worstEnergy = usage * (double) s.precisionEnergyMultiplier() * multiplier * multiplier;
        boolean energyChanged = false;
        if (worstEnergy > storage + 1e-6) {
            w.add("unsafe upgrade bound: worst per-tick energy " + Math.round(worstEnergy) + " J (speed 8, precision x"
                    + s.precisionEnergyMultiplier() + ", maxUpgradeMultiplier=" + multiplier
                    + ") exceeds storage " + storage + " J; usage/storage fall back to defaults 2500/5000000");
            usage = Settings.DEFAULT_USAGE_JOULES;
            storage = Settings.DEFAULT_STORAGE_JOULES;
            energyChanged = true;
        }
        double worstGas = (gasCycle / (double) Math.max(1, cycle)) * s.precisionGasMultiplier() * multiplier * multiplier;
        boolean gasChanged = false;
        if (worstGas > gasCap + 1e-6) {
            w.add("unsafe upgrade bound: worst per-tick gas " + Math.round(worstGas * 100.0) / 100.0 + " mB (speed 8, precision x"
                    + s.precisionGasMultiplier() + ", maxUpgradeMultiplier=" + multiplier
                    + ") exceeds capacity " + gasCap + " mB; gas per_cycle/capacity/cycle_ticks fall back to defaults 200/1000/200");
            cycle = Settings.DEFAULT_CYCLE_TICKS;
            gasCycle = Settings.DEFAULT_GAS_PER_CYCLE_MB;
            gasCap = Settings.DEFAULT_GAS_CAPACITY_MB;
            gasChanged = true;
        }
        if (!energyChanged && !gasChanged) {
            return s;
        }
        return new Settings(usage, storage, s.precisionEnergyMultiplier(), s.precisionGasMultiplier(),
                cycle, gasCycle, gasCap, s.dismantleNonContainer(), s.assembleNonContainer(),
                s.quantityRateMin(), s.quantityRateMax(), s.retentionRateMin(), s.retentionRateMax(),
                s.defaultWeight(), s.weightRules(),
                FloatingLong.parseFloatingLong(Integer.toString(usage)),
                FloatingLong.parseFloatingLong(Integer.toString(storage)));
    }

    private static String defaultTemplate() {
        return """
                # 通用机械：卓越工坊（Mekanism: Superb Works）配置文件
                # 能量单位为焦耳（J），沿用 Mekanism 的机器能耗/储能格式。
                # Mekanism 默认 feConversionRate=2.5：FE × 2.5 = J；1000 FE/t = 2500 J/t，2,000,000 FE = 5,000,000 J。

                [usage]
                # 每次运行 tick 消耗的能量（焦耳）；2500 J/t = 1000 FE/t（FE × 2.5 = J）。
                assembly_table = "2500"

                [storage]
                # 基础能量容量（焦耳）；5,000,000 J = 2,000,000 FE（FE × 2.5 = J）。
                assembly_table = "5000000"

                [precision]
                # 仅当拆解配方包含稀有（保底组）物品时，精准拆解倍率才会生效。
                energy_multiplier = 8
                gas_multiplier = 4

                [work]
                # 一个完整工作周期的基础时长（tick，受速度升级影响）。
                cycle_ticks = 200

                [gas]
                # 乙烯（mekanism:ethene）相关设置；运行时按 tick 消耗气体。
                per_cycle_mb = 200
                capacity_mb = 1000

                [features]
                # 是否允许拆解非集装箱（物品结果）配方；集装箱结果不受此键影响。
                dismantle_non_container = true
                # 是否允许装配非集装箱结果的配方。
                assemble_non_container = true
                # 自动匹配配方功能已放弃并移除：装配必须先设置配方标记（标记为空时输入槽锁定）。

                [retention]
                # 唯一模式（原 standard / additional 已合并）：加权概率回收 + 随机舍入。
                # 每件物品的出率 p = q/10000 × s/10000 × min(1, weight/max(1, default_weight))；
                # 期望数量 = amount × p，整数部分必出，小数部分按该概率额外产出 1 个（随机舍入）。
                # 因此低权重/稀有物品在未开精准时仍有概率产出，只是概率较低。
                # q 共享总保存率，有效值为万分比 0..10000；10000 表示 100.00%；越界会回退为 10000。
                quantity_rate_min = 10000
                quantity_rate_max = 10000
                # 每种物品的 s_i 在 [retention_rate_min, retention_rate_max] 内独立随机；10000 表示不丢失。
                # 两个值都是万分比 0..10000；min > max 时两者都回退为 10000。
                retention_rate_min = 10000
                retention_rate_max = 10000
                # 默认权重，同时作为权重基准：weight/default_weight 即该物品的概率倍率（上限 1）。
                default_weight = 10
                # 权重规则："物品ID 或 #标签=权重[,rare]"；后面的规则覆盖前面的规则。
                # 权重越低，未开精准时产出概率越低（如 3/10 = 基础概率的 30%）；weight/default_weight 中的分母下限为 1。
                # rare 表示该物品属于精准拆解的保底组（权重为 0 且 rare 的物品不会进入保底组）。
                weights = [
                    "kubejs:fire_control_core=1,rare",
                    "kubejs:ai_targeting_core=1,rare",
                    "kubejs:stabilizer_core=1,rare",
                    "kubejs:radar_core=1,rare",
                    "kubejs:avionics_core=1,rare",
                    "kubejs:power_management_core=1,rare",
                    "superbwarfare:cannon_core=1,rare",
                    "superbwarfare:light_armament_module=5,rare",
                    "superbwarfare:medium_armament_module=3,rare",
                    "superbwarfare:heavy_armament_module=1,rare",
                ]
                """;
    }
}

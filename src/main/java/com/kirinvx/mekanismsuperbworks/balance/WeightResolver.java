package com.kirinvx.mekanismsuperbworks.balance;

import com.kirinvx.mekanismsuperbworks.config.WeightRule;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Resolves weight/rare for a unified representative item. Rules are evaluated in file order and
 * the last matching rule wins as a whole (weight and rare). Weight is a probability multiplier
 * relative to default_weight in 2.0.14's weighted stochastic retention (rare marks the precision
 * guarantee group). Item rules match by registry id; tag rules match the representative item's
 * own tags. Unknown ids/tags simply never match.
 */
public final class WeightResolver {
    private WeightResolver() {
    }

    public record Resolved(int weight, boolean rare) {
    }

    public static Resolved resolve(ItemStack stack, List<WeightRule> rules, int defaultWeight) {
        if (stack == null || stack.isEmpty()) {
            return new Resolved(defaultWeight, false);
        }
        Item item = stack.getItem();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        Resolved out = new Resolved(defaultWeight, false);
        for (WeightRule rule : rules) {
            boolean match;
            if (rule.tag()) {
                ResourceLocation tagId = rule.targetId();
                if (tagId == null) {
                    continue;
                }
                TagKey<Item> key = TagKey.create(net.minecraft.core.registries.Registries.ITEM, tagId);
                match = stack.is(key);
            } else {
                match = id != null && id.equals(rule.targetId());
            }
            if (match) {
                out = new Resolved(rule.weight(), rule.rare());
            }
        }
        return out;
    }
}

package com.kirinvx.mekanismsuperbworks.config;

import net.minecraft.resources.ResourceLocation;

/**
 * One ordered weight rule parsed from {@code weights = ["id=weight[,rare]", ...]}.
 * Negative/zero weights are allowed only for 0; invalid entries never become rules.
 */
public record WeightRule(String target, boolean tag, int weight, boolean rare) {
    public ResourceLocation targetId() {
        String path = tag && target.startsWith("#") ? target.substring(1) : target;
        return ResourceLocation.tryParse(path);
    }
}

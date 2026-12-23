package com.kirinvx.mekanismsuperbworks.balance;

import net.minecraft.resources.ResourceLocation;

/** One merged output type after tag unification, with resolved weight and rare membership. */
public record RetentionEntry(ResourceLocation itemId, long amount, int weight, boolean rare) {
    public boolean eligibleRare() {
        return rare && weight > 0;
    }
}

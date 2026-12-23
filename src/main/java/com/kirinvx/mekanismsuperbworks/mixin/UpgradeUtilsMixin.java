package com.kirinvx.mekanismsuperbworks.mixin;

import com.kirinvx.mekanismsuperbworks.machine.CapacityUpgrades;
import com.kirinvx.mekanismsuperbworks.registry.ModRegistry;
import mekanism.api.Upgrade;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes Mekanism's own upgrade UI (supported-upgrade icons, installed-upgrade list, upgrade
 * tooltips) render our custom capacity item instead of hitting the enum switch default.
 */
@Mixin(value = UpgradeUtils.class, remap = false)
public abstract class UpgradeUtilsMixin {
    @Inject(method = "getStack(Lmekanism/api/Upgrade;I)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"), cancellable = true)
    private static void msw$capacityStack(Upgrade upgrade, int count,
            CallbackInfoReturnable<ItemStack> cir) {
        if (upgrade == CapacityUpgrades.CAPACITY) {
            cir.setReturnValue(new ItemStack(ModRegistry.CAPACITY_UPGRADE.get(), Math.max(1, count)));
        }
    }
}

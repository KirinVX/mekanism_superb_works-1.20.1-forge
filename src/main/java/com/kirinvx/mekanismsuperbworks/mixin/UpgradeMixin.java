package com.kirinvx.mekanismsuperbworks.mixin;

import com.kirinvx.mekanismsuperbworks.machine.CapacityUpgradeMath;
import com.kirinvx.mekanismsuperbworks.machine.CapacityUpgrades;
import java.util.Arrays;
import mekanism.api.Upgrade;
import mekanism.api.text.APILang;
import mekanism.api.text.EnumColor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Appends a real {@code Upgrade.CAPACITY} constant to Mekanism's enum, so the custom capacity
 * plugin is a first-class MEK upgrade: it uses MEK's upgrade tab/slots, its native max-count
 * handling (8) and its normal upgrade persistence. Based on the enum-extension technique used by
 * Mekanism: Empowered Core (MIT); adapted to append a single capacity upgrade only.
 */
@Mixin(value = Upgrade.class, remap = false, priority = Integer.MAX_VALUE)
public abstract class UpgradeMixin {
    @Shadow
    @Final
    @Mutable
    @Dynamic
    private static Upgrade[] $VALUES;

    @Invoker(value = "<init>")
    public static Upgrade msw$createUpgradeInstance(String internalName, int internalId, String name,
            APILang langKey, APILang descLangKey, int maxStack, EnumColor color) {
        throw new AssertionError("Mixin failed to apply");
    }

    /**
     * Runs before {@code UPGRADES = values()} in Upgrade's static initializer: $VALUES has just
     * been built from the seven built-ins, so append CAPACITY and let Mekanism derive its own
     * UPGRADES array from the extended values().
     */
    @Inject(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lmekanism/api/Upgrade;values()[Lmekanism/api/Upgrade;", ordinal = 0))
    private static void msw$appendCapacityUpgrade(CallbackInfo ci) {
        Upgrade capacity = msw$createUpgradeInstance("CAPACITY", 7, "capacity",
                // Dummy API lang entries; getTranslationKey/getDescription below return our keys.
                APILang.UPGRADE_SPEED, APILang.UPGRADE_SPEED_DESCRIPTION,
                CapacityUpgradeMath.MAX_UPGRADES, EnumColor.PINK);
        Upgrade[] old = $VALUES;
        Upgrade[] extended = Arrays.copyOf(old, old.length + 1);
        extended[old.length] = capacity;
        $VALUES = extended;
        CapacityUpgrades.CAPACITY = capacity;
    }

    @Inject(method = "getTranslationKey", at = @At("HEAD"), cancellable = true)
    private void msw$capacityTranslationKey(CallbackInfoReturnable<String> cir) {
        if ((Object) this == CapacityUpgrades.CAPACITY) {
            cir.setReturnValue("upgrade.mekanism_superb_works.capacity");
        }
    }

    @Inject(method = "getDescription", at = @At("HEAD"), cancellable = true)
    private void msw$capacityDescription(CallbackInfoReturnable<Component> cir) {
        if ((Object) this == CapacityUpgrades.CAPACITY) {
            cir.setReturnValue(Component.translatable("upgrade.mekanism_superb_works.capacity.description"));
        }
    }
}

package com.kirinvx.mekanismsuperbworks.client;

import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/**
 * Optional JEI runtime helpers (reflection only; JEI stays an optional dependency).
 * The native "show recipes" hover tooltip + progress-bar click are registered by the optional
 * JEI plugin; marker-slot left click / R (non-cheat item recipe lookup) uses these helpers.
 */
public final class JeiRecipeOpener {
    private JeiRecipeOpener() {
    }

    private static Object runtime() throws Exception {
        Class<?> internal = Class.forName("mezz.jei.common.Internal");
        Object optional = internal.getMethod("getOptionalJeiRuntime").invoke(null);
        return optional instanceof Optional<?> opt && opt.isPresent() ? opt.get() : null;
    }

    /** SBW's JEI RecipeType for vehicle assembly (used by the JEI click area plugin). */
    public static Object vehicleRecipeTypeObject() {
        try {
            Class<?> category = Class.forName("com.atsuishio.superbwarfare.compat.jei.VehicleAssemblingCategory");
            Object companion = category.getField("Companion").get(null);
            return companion.getClass().getMethod("getTYPE").invoke(companion);
        } catch (Throwable t) {
            MekanismSuperbWorks.LOGGER.debug("[gui] unable to resolve SBW JEI recipe type: {}", t.toString());
            return null;
        }
    }

    /** Non-cheat "show recipes" for the marked item (focus on it as an OUTPUT ingredient). */
    public static void openItemRecipes(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        try {
            Object runtime = runtime();
            if (runtime == null) {
                return;
            }
            Object ingredientManager = runtime.getClass().getMethod("getIngredientManager").invoke(runtime);
            Object typedOptional = Class.forName("mezz.jei.api.runtime.IIngredientManager")
                    .getMethod("createTypedIngredient", Object.class)
                    .invoke(ingredientManager, stack);
            if (!(typedOptional instanceof Optional<?> typedOpt) || typedOpt.isEmpty()) {
                return;
            }
            Object helpers = runtime.getClass().getMethod("getJeiHelpers").invoke(runtime);
            Object focusFactory = Class.forName("mezz.jei.api.helpers.IJeiHelpers")
                    .getMethod("getFocusFactory").invoke(helpers);
            Class<?> roleClass = Class.forName("mezz.jei.api.recipe.RecipeIngredientRole");
            Object outputRole = null;
            for (Object constant : roleClass.getEnumConstants()) {
                if (constant instanceof Enum<?> enumValue && "OUTPUT".equals(enumValue.name())) {
                    outputRole = constant;
                    break;
                }
            }
            if (outputRole == null) {
                return;
            }
            Class<?> typedClass = Class.forName("mezz.jei.api.ingredients.ITypedIngredient");
            Object focus = Class.forName("mezz.jei.api.recipe.IFocusFactory")
                    .getMethod("createFocus", roleClass, typedClass)
                    .invoke(focusFactory, outputRole, typedOpt.get());
            Object recipesGui = runtime.getClass().getMethod("getRecipesGui").invoke(runtime);
            Class.forName("mezz.jei.api.runtime.IRecipesGui")
                    .getMethod("show", List.class)
                    .invoke(recipesGui, List.of(focus));
        } catch (Throwable t) {
            MekanismSuperbWorks.LOGGER.debug("[gui] unable to open marked item JEI recipes: {}", t.toString());
        }
    }
}

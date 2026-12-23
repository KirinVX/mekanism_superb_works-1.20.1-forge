package com.kirinvx.mekanismsuperbworks.compat;

import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import com.kirinvx.mekanismsuperbworks.blockentity.AssemblyTableTile;
import com.kirinvx.mekanismsuperbworks.client.AssemblyTableScreen;
import com.kirinvx.mekanismsuperbworks.client.JeiRecipeOpener;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * Optional JEI plugin (only loaded by JEI when installed). Registers the progress-arrow area as a
 * native JEI recipe click area: JEI then shows its own "Show Recipes" tooltip and handles clicks
 * for the Superb Warfare vehicle-assembling category in both machine modes.
 */
@JeiPlugin
public final class AssemblyTableJeiPlugin implements IModPlugin {
    @Override
    @NotNull
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(MekanismSuperbWorks.MOD_ID, "jei");
    }

    @Override
    public void registerGuiHandlers(@NotNull IGuiHandlerRegistration registration) {
        Object type = JeiRecipeOpener.vehicleRecipeTypeObject();
        if (type instanceof RecipeType<?> recipeType) {
            registration.addRecipeClickArea(AssemblyTableScreen.class,
                    AssemblyTableTile.PROGRESS_X, AssemblyTableTile.PROGRESS_Y, 28, 9, recipeType);
        }
    }
}

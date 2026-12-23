package com.kirinvx.mekanismsuperbworks.client;

import com.kirinvx.mekanismsuperbworks.recipe.AssemblyRecipeIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * Client-side recipe lookup for the GUI (ghost recipe preview), built lazily from the client's
 * synced RecipeManager and cached until a datapack/world reload replaces that RecipeManager.
 * No extra server data is sent; the simulation/matching logic on the server is untouched.
 */
public final class ClientRecipeIndex {
    private static RecipeManager cachedManager;
    private static AssemblyRecipeIndex cachedIndex;

    private ClientRecipeIndex() {
    }

    public static AssemblyRecipeIndex current() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return AssemblyRecipeIndex.empty(0);
        }
        RecipeManager manager = minecraft.level.getRecipeManager();
        if (cachedIndex == null || cachedManager != manager) {
            cachedManager = manager;
            cachedIndex = AssemblyRecipeIndex.build(manager, minecraft.level.registryAccess(), 0, "client_gui");
        }
        return cachedIndex;
    }
}

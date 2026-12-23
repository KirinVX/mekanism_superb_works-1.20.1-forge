package com.kirinvx.mekanismsuperbworks.recipe;

import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.server.MinecraftServer;

/** Server-thread owner of the immutable recipe snapshot. */
public final class RecipeIndexManager {
    private static final AtomicLong GENERATION = new AtomicLong();
    private static volatile AssemblyRecipeIndex current = AssemblyRecipeIndex.empty(0);

    private RecipeIndexManager() {
    }

    public static AssemblyRecipeIndex current() {
        return current;
    }

    public static synchronized void resetForServerStart() {
        current = AssemblyRecipeIndex.empty(GENERATION.incrementAndGet());
    }

    public static synchronized void resetOnServerStop() {
        current = AssemblyRecipeIndex.empty(GENERATION.incrementAndGet());
    }

    public static void requestRebuild(MinecraftServer server, String trigger) {
        if (server == null) {
            return;
        }
        if (server.isSameThread()) {
            rebuildNow(server, trigger);
        } else {
            server.execute(() -> rebuildNow(server, trigger));
        }
    }

    private static synchronized void rebuildNow(MinecraftServer server, String trigger) {
        long generation = GENERATION.incrementAndGet();
        try {
            current = AssemblyRecipeIndex.build(server, generation, trigger);
        } catch (RuntimeException | LinkageError exception) {
            current = AssemblyRecipeIndex.empty(generation);
            MekanismSuperbWorks.LOGGER.warn("[MSW] index rebuild trigger={} generation={} failed: {}", trigger, generation, exception.toString());
        }
    }
}

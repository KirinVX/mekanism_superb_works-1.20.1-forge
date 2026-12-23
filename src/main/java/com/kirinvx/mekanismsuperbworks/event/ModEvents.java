package com.kirinvx.mekanismsuperbworks.event;

import com.kirinvx.mekanismsuperbworks.config.ConfigManager;
import com.kirinvx.mekanismsuperbworks.recipe.RecipeIndexManager;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Forge-bus lifecycle hooks: config reload, recipe snapshot rebuild and host-only diagnostics. */
public final class ModEvents {
    private static final Set<UUID> CHAT_WARNED = new HashSet<>();

    private ModEvents() {
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        ConfigManager.load();
        RecipeIndexManager.resetForServerStart();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        RecipeIndexManager.requestRebuild(event.getServer(), "server_started");
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        RecipeIndexManager.requestRebuild(event.getPlayerList().getServer(),
                event.getPlayer() == null ? "datapack_sync_reload" : "datapack_sync_player_join");
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        RecipeIndexManager.resetOnServerStop();
        CHAT_WARNED.clear();
    }

    /**
     * Config warnings are shown only to the singleplayer/LAN host in chat. Dedicated servers log
     * only; no custom packet or client-side state is involved.
     */
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.server;
        if (!server.isSingleplayer() || server.getSingleplayerProfile() == null) {
            return;
        }
        if (!player.getUUID().equals(server.getSingleplayerProfile().getId())) {
            return;
        }
        if (!CHAT_WARNED.add(player.getUUID())) {
            return;
        }
        java.util.List<String> warnings = ConfigManager.warnings();
        if (warnings.isEmpty()) {
            return;
        }
        player.sendSystemMessage(Component.literal("§e[Mekanism: Superb Works] 配置存在 " + warnings.size()
                + " 条回退/警告，完整内容见日志（config/mekanism_superb_works.toml）。"));
        for (String warning : warnings) {
            player.sendSystemMessage(Component.literal("§7- " + warning));
        }
    }
}

package com.kirinvx.mekanismsuperbworks.network;

import com.kirinvx.mekanismsuperbworks.MekanismSuperbWorks;
import com.kirinvx.mekanismsuperbworks.blockentity.AssemblyTableTile;
import com.kirinvx.mekanismsuperbworks.inventory.AssemblyTableContainer;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Small dedicated channel for the ghost recipe marker; everything else uses MEK's container sync. */
public final class ModNetwork {
    private static final String PROTOCOL = "1";
    public static final ResourceLocation CHANNEL_NAME = ResourceLocation.fromNamespaceAndPath(MekanismSuperbWorks.MOD_ID, "main");
    private static int id = 0;
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            CHANNEL_NAME, () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(id++, SetMarkerMessage.class, SetMarkerMessage::encode, SetMarkerMessage::decode,
                SetMarkerMessage::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void sendMarker(BlockPos pos, ItemStack marker) {
        CHANNEL.sendToServer(new SetMarkerMessage(pos, marker == null ? ItemStack.EMPTY : marker.copy()));
    }

    public record SetMarkerMessage(BlockPos pos, ItemStack marker) {
        public static void encode(SetMarkerMessage message, FriendlyByteBuf buf) {
            buf.writeBlockPos(message.pos());
            buf.writeItem(message.marker());
        }

        public static SetMarkerMessage decode(FriendlyByteBuf buf) {
            return new SetMarkerMessage(buf.readBlockPos(), buf.readItem());
        }

        public static void handle(SetMarkerMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null || !(player.containerMenu instanceof AssemblyTableContainer container)) {
                    return;
                }
                AssemblyTableTile tile = container.getTileEntity();
                if (!tile.getBlockPos().equals(message.pos()) || !container.stillValid(player)) {
                    return;
                }
                boolean accepted = message.marker().isEmpty()
                        ? tile.clearMarker() : tile.trySetMarker(message.marker());
                if (!accepted && message.marker().isEmpty()) {
                    // clearMarker only accepts an existing marker; empty input is an idempotent no-op.
                    accepted = tile.recipeMarker().isEmpty();
                }
                container.broadcastChanges();
            });
            context.setPacketHandled(true);
        }
    }
}

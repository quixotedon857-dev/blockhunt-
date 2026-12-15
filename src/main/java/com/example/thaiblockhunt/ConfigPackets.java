package com.example.thaiblockhunt;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Owner-only settings flow: Request (C2S) -> Sync (S2C) -> edit -> Update (C2S). */
public final class ConfigPackets {
    private ConfigPackets() {}

    public static class Request {
        public Request() {}
        public Request(FriendlyByteBuf b) {}
        public void encode(FriendlyByteBuf b) {}
        public static void handle(Request p, Supplier<NetworkEvent.Context> c) {
            ServerPlayer sp = c.get().getSender();
            if (sp != null) {
                if (HuntManager.isOwner(sp))
                    Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new Sync(ConfigData.fromConfig()));
                else
                    sp.sendSystemMessage(Component.literal("§c[Thai Block Hunt] Only the server owner can change settings."));
            }
            c.get().setPacketHandled(true);
        }
    }

    public static class Sync {
        final ConfigData data;
        public Sync(ConfigData d) { data = d; }
        public Sync(FriendlyByteBuf b) { data = ConfigData.decode(b); }
        public void encode(FriendlyByteBuf b) { data.encode(b); }
        public static void handle(Sync p, Supplier<NetworkEvent.Context> c) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openConfig(p.data));
            c.get().setPacketHandled(true);
        }
    }

    public static class Update {
        final ConfigData data;
        public Update(ConfigData d) { data = d; }
        public Update(FriendlyByteBuf b) { data = ConfigData.decode(b); }
        public void encode(FriendlyByteBuf b) { data.encode(b); }
        public static void handle(Update p, Supplier<NetworkEvent.Context> c) {
            ServerPlayer sp = c.get().getSender();
            if (sp != null) {
                if (HuntManager.isOwner(sp)) {
                    p.data.apply();
                    sp.sendSystemMessage(Component.literal("§a[Thai Block Hunt] Settings saved."));
                } else {
                    sp.sendSystemMessage(Component.literal("§c[Thai Block Hunt] Only the server owner can change settings."));
                }
            }
            c.get().setPacketHandled(true);
        }
    }
}

package com.example.thaiblockhunt;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String VER = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ThaiBlockHunt.MODID, "main"), () -> VER, VER::equals, VER::equals);

    public static void register() {
        CHANNEL.messageBuilder(PhasePacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PhasePacket::encode).decoder(PhasePacket::new)
                .consumerMainThread(PhasePacket::handle).add();
        CHANNEL.messageBuilder(ConfigPackets.Request.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ConfigPackets.Request::encode).decoder(ConfigPackets.Request::new)
                .consumerMainThread(ConfigPackets.Request::handle).add();
        CHANNEL.messageBuilder(ConfigPackets.Sync.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ConfigPackets.Sync::encode).decoder(ConfigPackets.Sync::new)
                .consumerMainThread(ConfigPackets.Sync::handle).add();
        CHANNEL.messageBuilder(ConfigPackets.Update.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ConfigPackets.Update::encode).decoder(ConfigPackets.Update::new)
                .consumerMainThread(ConfigPackets.Update::handle).add();
    }
}

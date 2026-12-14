package com.example.thaiblockhunt;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PhasePacket {
    public final int phase; public final String letter; public final int ticks; public final String sound; public final float volume;

    public PhasePacket(int phase, String letter, int ticks, String sound, float volume) {
        this.phase = phase; this.letter = letter; this.ticks = ticks; this.sound = sound; this.volume = volume;
    }
    public PhasePacket(FriendlyByteBuf b) {
        this(b.readVarInt(), b.readUtf(), b.readVarInt(), b.readUtf(), b.readFloat());
    }
    public void encode(FriendlyByteBuf b) {
        b.writeVarInt(phase); b.writeUtf(letter); b.writeVarInt(ticks); b.writeUtf(sound); b.writeFloat(volume);
    }
    public static void handle(PhasePacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onPacket(p));
        ctx.get().setPacketHandled(true);
    }
}

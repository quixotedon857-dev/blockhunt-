package com.example.thaiblockhunt;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Snapshot of the server settings, sent between owner client and server. */
public final class ConfigData {
    public boolean enabled, keepBedrock, protectPlaced;
    public double minInterval, maxInterval, volume;
    public int find, wipe, hold, restore, radius, maxMs;
    public String music = "";

    public static ConfigData fromConfig() {
        ConfigData d = new ConfigData();
        d.enabled = HuntConfig.ENABLED.get();
        d.keepBedrock = HuntConfig.KEEP_BEDROCK.get();
        d.protectPlaced = HuntConfig.PROTECT_PLACED.get();
        d.minInterval = HuntConfig.MIN_INTERVAL_MIN.get();
        d.maxInterval = HuntConfig.MAX_INTERVAL_MIN.get();
        d.volume = HuntConfig.VOLUME.get();
        d.find = HuntConfig.FIND_SECONDS.get();
        d.wipe = HuntConfig.WIPE_SECONDS.get();
        d.hold = HuntConfig.HOLD_SECONDS.get();
        d.restore = HuntConfig.RESTORE_SECONDS.get();
        d.radius = HuntConfig.CHUNK_RADIUS.get();
        d.maxMs = HuntConfig.MAX_MS.get();
        d.music = HuntConfig.MUSIC.get();
        return d;
    }

    private static int ci(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static double cd(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    /** Server side: clamp everything (never trust the client) and store. */
    public void apply() {
        HuntConfig.ENABLED.set(enabled);
        HuntConfig.KEEP_BEDROCK.set(keepBedrock);
        HuntConfig.PROTECT_PLACED.set(protectPlaced);
        double mn = cd(minInterval, 0.1, 1440), mx = Math.max(mn, cd(maxInterval, 0.1, 1440));
        HuntConfig.MIN_INTERVAL_MIN.set(mn);
        HuntConfig.MAX_INTERVAL_MIN.set(mx);
        HuntConfig.VOLUME.set(cd(volume, 0, 1));
        HuntConfig.FIND_SECONDS.set(ci(find, 3, 600));
        HuntConfig.WIPE_SECONDS.set(ci(wipe, 1, 120));
        HuntConfig.HOLD_SECONDS.set(ci(hold, 0, 3600));
        HuntConfig.RESTORE_SECONDS.set(ci(restore, 1, 300));
        HuntConfig.CHUNK_RADIUS.set(ci(radius, 0, 8));
        HuntConfig.MAX_MS.set(ci(maxMs, 5, 200));
        String m = music == null ? "" : music.trim();
        if (m.isEmpty() || (m.length() <= 120 && ResourceLocation.tryParse(m) != null)) HuntConfig.MUSIC.set(m);
        HuntConfig.SPEC.save();
    }

    public void encode(FriendlyByteBuf b) {
        b.writeBoolean(enabled); b.writeBoolean(keepBedrock); b.writeBoolean(protectPlaced);
        b.writeDouble(minInterval); b.writeDouble(maxInterval); b.writeDouble(volume);
        b.writeVarInt(find); b.writeVarInt(wipe); b.writeVarInt(hold); b.writeVarInt(restore);
        b.writeVarInt(radius); b.writeVarInt(maxMs); b.writeUtf(music, 200);
    }

    public static ConfigData decode(FriendlyByteBuf b) {
        ConfigData d = new ConfigData();
        d.enabled = b.readBoolean(); d.keepBedrock = b.readBoolean(); d.protectPlaced = b.readBoolean();
        d.minInterval = b.readDouble(); d.maxInterval = b.readDouble(); d.volume = b.readDouble();
        d.find = b.readVarInt(); d.wipe = b.readVarInt(); d.hold = b.readVarInt(); d.restore = b.readVarInt();
        d.radius = b.readVarInt(); d.maxMs = b.readVarInt(); d.music = b.readUtf(200);
        return d;
    }
}

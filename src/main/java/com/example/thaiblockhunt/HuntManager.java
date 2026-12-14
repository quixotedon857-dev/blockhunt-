package com.example.thaiblockhunt;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

public final class HuntManager {
    enum Phase { IDLE, SEARCH, WIPING, HOLD, RESTORING }

    private static final Random RND = new Random();
    private static Phase phase = Phase.IDLE;
    private static int timer, progress, maxH, perTick;
    private static String letter = "";
    private static MinecraftServer server;
    private static final List<ChunkSnapshot> snaps = new ArrayList<>();

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        server = e.getServer();
        phase = Phase.IDLE;
        snaps.clear();
        schedule();
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) {
        finishNow(); // กันโลกค้างสภาพโล่งตอนปิดเซิร์ฟ/ออกจากเกม
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("thaihunt").requires(s -> s.hasPermission(2))
                .then(Commands.literal("start")
                        .executes(c -> { start(null); return 1; })
                        .then(Commands.argument("letter", StringArgumentType.word())
                                .executes(c -> { start(StringArgumentType.getString(c, "letter")); return 1; })))
                .then(Commands.literal("stop").executes(c -> { stop(); return 1; })));
    }

    private static void schedule() {
        double mn = HuntConfig.MIN_INTERVAL_MIN.get();
        double mx = Math.max(mn, HuntConfig.MAX_INTERVAL_MIN.get());
        timer = (int) ((mn + RND.nextDouble() * (mx - mn)) * 1200);
    }

    static void start(String forced) {
        if (server == null || phase != Phase.IDLE || server.getPlayerList().getPlayers().isEmpty()) return;
        letter = (forced != null && forced.length() == 1) ? forced : ThaiNames.randomLetter(RND);
        phase = Phase.SEARCH;
        timer = HuntConfig.FIND_SECONDS.get() * 20;
        send(1, timer, HuntConfig.MUSIC.get());
        say("§e[Thai Block Hunt] หาบล็อกที่ขึ้นต้นด้วย §c" + letter + "§e ให้ทัน! (" + HuntConfig.FIND_SECONDS.get() + " วินาที)");
    }

    static void stop() {
        if (phase == Phase.SEARCH) { phase = Phase.IDLE; send(0, 0, ""); schedule(); }
        else finishNow();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || server == null) return;
        switch (phase) {
            case IDLE -> {
                if (!HuntConfig.ENABLED.get() || server.getPlayerList().getPlayers().isEmpty()) return;
                if (--timer <= 0) start(null);
            }
            case SEARCH -> { if (--timer <= 0) beginWipe(); }
            case WIPING -> {
                for (int i = 0; i < perTick && progress < maxH; i++, progress++)
                    for (ChunkSnapshot s : snaps) s.wipeLayer(progress, letter, HuntConfig.KEEP_BEDROCK.get());
                if (progress >= maxH) {
                    phase = Phase.HOLD;
                    timer = HuntConfig.HOLD_SECONDS.get() * 20;
                    send(3, timer, "");
                }
            }
            case HOLD -> { if (--timer <= 0) beginRestore(); }
            case RESTORING -> {
                for (int i = 0; i < perTick && progress < maxH; i++, progress++)
                    for (ChunkSnapshot s : snaps) s.restoreLayer(progress);
                if (progress >= maxH) done();
            }
        }
    }

    private static void beginWipe() {
        Set<String> seen = new HashSet<>();
        int r = HuntConfig.CHUNK_RADIUS.get();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel lv = p.serverLevel();
            ChunkPos cp = p.chunkPosition();
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (seen.add(lv.dimension().location() + ":" + (cp.x + dx) + "," + (cp.z + dz)))
                        snaps.add(new ChunkSnapshot(lv, new ChunkPos(cp.x + dx, cp.z + dz)));
        }
        if (snaps.isEmpty()) { phase = Phase.IDLE; send(0, 0, ""); schedule(); return; }
        maxH = snaps.stream().mapToInt(ChunkSnapshot::height).max().orElse(384);
        int ticks = HuntConfig.WIPE_SECONDS.get() * 20;
        perTick = Math.max(1, (int) Math.ceil(maxH / (double) ticks));
        progress = 0;
        phase = Phase.WIPING;
        send(2, ticks, "");
        say("§c[Thai Block Hunt] หมดเวลา! ชังก์กำลังหายไป...");
    }

    private static void beginRestore() {
        int ticks = HuntConfig.RESTORE_SECONDS.get() * 20;
        perTick = Math.max(1, (int) Math.ceil(maxH / (double) ticks));
        progress = 0;
        phase = Phase.RESTORING;
        send(4, ticks, "");
    }

    private static void done() {
        snaps.clear();
        phase = Phase.IDLE;
        send(5, 100, "");
        say("§a[Thai Block Hunt] คืนสภาพชังก์เรียบร้อยแล้ว!");
        schedule();
    }

    /** คืนสภาพทันที (ใช้ตอน /thaihunt stop หรือปิดเซิร์ฟ) */
    static void finishNow() {
        if (snaps.isEmpty() && phase == Phase.IDLE) return;
        for (ChunkSnapshot s : snaps) s.restoreAll();
        snaps.clear();
        phase = Phase.IDLE;
        try { send(0, 0, ""); } catch (Exception ignored) {}
        schedule();
    }

    private static void send(int ph, int ticks, String sound) {
        Net.CHANNEL.send(PacketDistributor.ALL.noArg(),
                new PhasePacket(ph, letter, ticks, sound, HuntConfig.VOLUME.get().floatValue()));
    }

    private static void say(String msg) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
    }
}

package com.example.thaiblockhunt;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

public final class HuntManager {
    enum Phase { IDLE, SEARCH, PREPARE, WIPING, HOLD, RESTORING }
    private record Pend(ServerLevel lv, ChunkPos cp) {}

    private static final Random RND = new Random();
    private static Phase phase = Phase.IDLE;
    private static int timer, progress, maxH, perTick;
    private static String letter = "";
    private static MinecraftServer server;
    private static final List<ChunkSnapshot> snaps = new ArrayList<>();
    private static final ArrayDeque<Pend> pending = new ArrayDeque<>();
    /** Blocks players placed during SEARCH (per dimension) - these survive the wipe. */
    private static final Map<ResourceLocation, Set<Long>> placed = new HashMap<>();

    /** Chunks are being (or about to be) changed: building/breaking/containers are locked. */
    private static boolean locked() {
        return phase == Phase.PREPARE || phase == Phase.WIPING || phase == Phase.HOLD || phase == Phase.RESTORING;
    }

    // ---------------------------------------------------------------- owner check
    /** Owner = host of a singleplayer/LAN world, or a level-4 operator on a dedicated server. */
    public static boolean isOwner(ServerPlayer p) {
        return p.hasPermissions(4) || (server != null && server.isSingleplayerOwner(p.getGameProfile()));
    }

    private static boolean isOwner(CommandSourceStack s) {
        if (s.hasPermission(4)) return true;
        return s.getEntity() instanceof ServerPlayer sp && isOwner(sp);
    }

    // ---------------------------------------------------------------- lifecycle
    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        server = e.getServer();
        phase = Phase.IDLE;
        snaps.clear(); pending.clear(); placed.clear();
        schedule();
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) {
        finishNow(); // never leave the world wiped when the server/game closes
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("thaihunt").requires(HuntManager::isOwner)
                .then(Commands.literal("start")
                        .executes(c -> { start(null); return 1; })
                        .then(Commands.argument("letter", StringArgumentType.word())
                                .executes(c -> { start(StringArgumentType.getString(c, "letter")); return 1; })))
                .then(Commands.literal("stop").executes(c -> { stop(); return 1; })));
    }

    /** Players who join mid-event get the current HUD/music state. */
    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        int ph, ticks = 20; String snd = "";
        if (phase == Phase.SEARCH) { ph = 1; ticks = timer; snd = HuntConfig.MUSIC.get(); }
        else if (phase == Phase.PREPARE || phase == Phase.WIPING) ph = 2;
        else if (phase == Phase.HOLD) { ph = 3; ticks = timer; }
        else if (phase == Phase.RESTORING) { ph = 4; ticks = Math.max(1, (maxH - progress) / Math.max(1, perTick)); }
        else return;
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp),
                new PhasePacket(ph, letter, ticks, snd, HuntConfig.VOLUME.get().floatValue()));
    }

    // ---------------------------------------------------------------- anti-cheat / placement rules
    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || !(e.getLevel() instanceof ServerLevel lv)) return;
        if (locked()) { e.setCanceled(true); deny(sp); return; }
        if (phase == Phase.SEARCH && HuntConfig.PROTECT_PLACED.get())
            placed.computeIfAbsent(lv.dimension().location(), k -> new HashSet<>()).add(e.getPos().asLong());
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (locked() && e.getPlayer() instanceof ServerPlayer sp) { e.setCanceled(true); deny(sp); }
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (locked() && e.getEntity() instanceof ServerPlayer sp) { e.setCanceled(true); deny(sp); }
    }

    @SubscribeEvent
    public static void onBucket(FillBucketEvent e) {
        if (locked() && e.getEntity() instanceof ServerPlayer sp) { e.setCanceled(true); deny(sp); }
    }

    private static void deny(ServerPlayer sp) {
        sp.displayClientMessage(Component.literal("§cYou can't build, break or open things while chunks are vanishing!"), true);
    }

    // ---------------------------------------------------------------- state machine
    private static void schedule() {
        double mn = HuntConfig.MIN_INTERVAL_MIN.get();
        double mx = Math.max(mn, HuntConfig.MAX_INTERVAL_MIN.get());
        timer = (int) ((mn + RND.nextDouble() * (mx - mn)) * 1200);
    }

    static void start(String forced) {
        if (server == null || phase != Phase.IDLE || server.getPlayerList().getPlayers().isEmpty()) return;
        letter = (forced != null && forced.length() == 1) ? forced : ThaiNames.randomLetter(RND);
        placed.clear();
        phase = Phase.SEARCH;
        timer = HuntConfig.FIND_SECONDS.get() * 20;
        send(1, timer, HuntConfig.MUSIC.get());
        say("§e[Thai Block Hunt] Stand on a block whose Thai name starts with §c" + letter + "§e! (" + HuntConfig.FIND_SECONDS.get() + " s)");
        if (HuntConfig.PROTECT_PLACED.get())
            say("§7Tip: any block you place now will survive the wipe. Hover over a block in your inventory to see its Thai name.");
    }

    static void stop() {
        if (phase == Phase.SEARCH || phase == Phase.PREPARE) {
            snaps.clear(); pending.clear(); placed.clear();
            phase = Phase.IDLE; send(0, 0, ""); schedule();
        } else finishNow();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || server == null) return;
        switch (phase) {
            case IDLE -> {
                if (!HuntConfig.ENABLED.get() || server.getPlayerList().getPlayers().isEmpty()) return;
                if (--timer <= 0) start(null);
            }
            case SEARCH -> { if (--timer <= 0) beginPrepare(); }
            case PREPARE -> {
                // Snapshot a few chunks per tick so big radii don't freeze the server.
                for (int i = 0; i < 12 && !pending.isEmpty(); i++) {
                    Pend p = pending.poll();
                    LevelChunk c = p.lv().getChunkSource().getChunkNow(p.cp().x, p.cp().z);
                    if (c != null) snaps.add(new ChunkSnapshot(p.lv(), c,
                            placed.computeIfAbsent(p.lv().dimension().location(), k -> new HashSet<>())));
                }
                if (pending.isEmpty()) startWipe();
            }
            case WIPING -> {
                long t0 = System.nanoTime();
                for (int i = 0; i < perTick && progress < maxH; i++, progress++) {
                    for (ChunkSnapshot s : snaps) s.wipeLayer(progress, letter, HuntConfig.KEEP_BEDROCK.get());
                    if (overBudget(t0)) { progress++; break; }
                }
                if (progress >= maxH) {
                    phase = Phase.HOLD;
                    timer = HuntConfig.HOLD_SECONDS.get() * 20;
                    send(3, timer, "");
                }
            }
            case HOLD -> { if (--timer <= 0) beginRestore(); }
            case RESTORING -> {
                long t0 = System.nanoTime();
                for (int i = 0; i < perTick && progress < maxH; i++, progress++) {
                    for (ChunkSnapshot s : snaps) s.restoreLayer(progress);
                    if (overBudget(t0)) { progress++; break; }
                }
                if (progress >= maxH) done();
            }
        }
    }

    private static boolean overBudget(long start) {
        return System.nanoTime() - start > HuntConfig.MAX_MS.get() * 1_000_000L;
    }

    private static void beginPrepare() {
        Set<String> seen = new HashSet<>();
        int r = HuntConfig.CHUNK_RADIUS.get();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel lv = p.serverLevel();
            ChunkPos cp = p.chunkPosition();
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (seen.add(lv.dimension().location() + ":" + (cp.x + dx) + "," + (cp.z + dz)))
                        pending.add(new Pend(lv, new ChunkPos(cp.x + dx, cp.z + dz)));
        }
        phase = Phase.PREPARE; // building is locked from here on
    }

    private static void startWipe() {
        if (snaps.isEmpty()) { phase = Phase.IDLE; placed.clear(); send(0, 0, ""); schedule(); return; }
        expandProtection();
        maxH = snaps.stream().mapToInt(ChunkSnapshot::height).max().orElse(384);
        int ticks = HuntConfig.WIPE_SECONDS.get() * 20;
        perTick = Math.max(1, (int) Math.ceil(maxH / (double) ticks));
        progress = 0;
        phase = Phase.WIPING;
        send(2, ticks, "");
        say("§c[Thai Block Hunt] Time's up! The chunks are vanishing...");
    }

    /** Doors, tall plants and beds occupy two blocks - protect both halves. */
    private static void expandProtection() {
        for (Map.Entry<ResourceLocation, Set<Long>> en : placed.entrySet()) {
            ServerLevel lv = server.getLevel(ResourceKey.create(Registries.DIMENSION, en.getKey()));
            if (lv == null) continue;
            List<Long> add = new ArrayList<>();
            for (long l : en.getValue()) {
                BlockPos p = BlockPos.of(l);
                BlockState st = lv.getBlockState(p);
                if (st.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF))
                    add.add((st.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? p.above() : p.below()).asLong());
                if (st.getBlock() instanceof BedBlock)
                    add.add(p.relative(BedBlock.getConnectedDirection(st)).asLong());
            }
            en.getValue().addAll(add);
        }
    }

    private static void beginRestore() {
        int ticks = HuntConfig.RESTORE_SECONDS.get() * 20;
        perTick = Math.max(1, (int) Math.ceil(maxH / (double) ticks));
        progress = 0;
        phase = Phase.RESTORING;
        send(4, ticks, "");
    }

    private static void done() {
        snaps.clear(); placed.clear();
        phase = Phase.IDLE;
        send(5, 100, "");
        say("§a[Thai Block Hunt] Chunks restored!");
        schedule();
    }

    /** Restore immediately (used by /thaihunt stop and on shutdown). */
    static void finishNow() {
        if (snaps.isEmpty() && pending.isEmpty() && phase == Phase.IDLE) return;
        for (ChunkSnapshot s : snaps) s.restoreAll();
        snaps.clear(); pending.clear(); placed.clear();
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

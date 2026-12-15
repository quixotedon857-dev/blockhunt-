package com.example.thaiblockhunt;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ThaiBlockHunt.MODID, value = Dist.CLIENT)
public final class ClientHooks {
    static int phase, ticksLeft, totalTicks = 1;
    static String letter = "";
    private static LoopSound loop;
    static final KeyMapping KEY = new KeyMapping("key.thaiblockhunt.settings",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.thaiblockhunt");

    /** Mods list -> Config button (explains how to open the real, server-synced settings). */
    public static void registerConfigScreen() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new HuntConfigScreen(parent, null)));
    }

    /** Ask the server for the settings; it only answers the owner. */
    static void requestConfig() {
        Net.CHANNEL.sendToServer(new ConfigPackets.Request());
    }

    static void openConfig(ConfigData d) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new HuntConfigScreen(mc.screen, d));
    }

    static void onPacket(PhasePacket p) {
        stopLoop();
        phase = p.phase; letter = p.letter; ticksLeft = p.ticks; totalTicks = Math.max(1, p.ticks);
        Minecraft mc = Minecraft.getInstance();
        if (phase == 1 && !p.sound.isEmpty()) {
            try {
                loop = new LoopSound(SoundEvent.createVariableRangeEvent(new ResourceLocation(p.sound)), p.volume);
                mc.getSoundManager().play(loop);
            } catch (Exception ignored) {}
        }
        if (phase == 5) mc.getSoundManager().play(ui("done", 1.0f));
        if (phase == 2) mc.getSoundManager().play(ui("wipe", 1.0f));
    }

    private static SimpleSoundInstance ui(String name, float pitch) {
        return SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(new ResourceLocation(ThaiBlockHunt.MODID, name)), pitch);
    }

    private static void stopLoop() {
        if (loop != null) { loop.stopNow(); loop = null; }
    }

    private static boolean locked() {
        return (phase >= 2 && phase <= 4) || (phase == 1 && ticksLeft <= 0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (mc.screen == null) {
                if (mc.player != null) requestConfig(); else mc.setScreen(new HuntConfigScreen(null, null));
            }
        }
        if (phase == 0) return;
        if (ticksLeft > 0) ticksLeft--;
        if (phase == 1 && ticksLeft > 0 && ticksLeft <= 100 && ticksLeft % 20 == 0) {
            float pitch = 1.0f + (100 - ticksLeft) / 100f;
            mc.getSoundManager().play(ui("tick", pitch));
        }
        if (phase == 5 && ticksLeft == 0) phase = 0;
    }

    /** Client-side mirror of the server lock so ghost blocks never appear. */
    @SubscribeEvent
    public static void rightClick(PlayerInteractEvent.RightClickBlock e) {
        if (e.getLevel().isClientSide() && locked()) e.setCanceled(true);
    }

    /** Show the Thai name (and whether it is safe) on every block item. */
    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent e) {
        if (!(e.getItemStack().getItem() instanceof BlockItem bi)) return;
        String name = ThaiNames.nameOf(bi.getBlock());
        if (name == null) return;
        String ini = ThaiNames.initialOf(name);
        e.getToolTip().add(Component.literal("Thai: " + name + "  [" + ini + "]").withStyle(ChatFormatting.GRAY));
        if (phase >= 1 && phase <= 3 && ini.equals(letter))
            e.getToolTip().add(Component.literal("SAFE - starts with " + letter).withStyle(ChatFormatting.GREEN));
    }

    @Mod.EventBusSubscriber(modid = ThaiBlockHunt.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Overlay {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) { e.register(KEY); }

        @SubscribeEvent
        public static void register(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("hunt", (gui, g, pt, w, h) -> render(g, w));
        }
    }

    private static void render(GuiGraphics g, int w) {
        if (phase == 0) return;
        Font f = Minecraft.getInstance().font;
        int secs = (ticksLeft + 19) / 20;
        boolean urgent = phase == 1 && secs <= 5;
        int cx = w / 2;
        String title; int col;
        switch (phase) {
            case 1 -> { title = "FIND A BLOCK STARTING WITH"; col = urgent ? 0xFF5555 : 0xFFFF55; }
            case 2 -> { title = "CHUNKS ARE VANISHING!"; col = 0xFF5555; }
            case 3 -> { title = "RESTORING IN " + secs + " s"; col = 0xFFAA00; }
            case 4 -> { title = "RESTORING CHUNKS..."; col = 0x55FFFF; }
            default -> { title = "CHUNKS RESTORED!"; col = 0x55FF55; }
        }
        g.drawCenteredString(f, title, cx, 12, col);
        if (phase >= 1 && phase <= 3 && !letter.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(cx, 26, 0);
            g.pose().scale(5f, 5f, 1f);
            g.drawCenteredString(f, letter, 0, 0, col); // the Thai letter you are hunting for
            g.pose().popPose();
        }
        if (phase == 1) g.drawCenteredString(f, secs + " s", cx, 74, col);
        if (phase == 1 || phase == 2 || phase == 4) {
            int bw = 160, x0 = cx - bw / 2, y0 = 88;
            float frac = phase == 4 ? 1f - ticksLeft / (float) totalTicks : ticksLeft / (float) totalTicks;
            if (phase == 2) frac = 1f - frac;
            g.fill(x0 - 1, y0 - 1, x0 + bw + 1, y0 + 7, 0xAA000000);
            g.fill(x0, y0, x0 + (int) (bw * Math.max(0, Math.min(1, frac))), y0 + 6, 0xFF000000 | col);
        }
        if (phase == 1) g.drawCenteredString(f, "Stand on a matching block - hover items to see Thai names", cx, 100, 0xAAAAAA);
        if (phase >= 2 && phase <= 4) g.drawCenteredString(f, "Building is locked", cx, 100, 0xAAAAAA);
    }

    private static final class LoopSound extends AbstractTickableSoundInstance {
        private boolean stop;
        LoopSound(SoundEvent ev, float vol) {
            super(ev, SoundSource.MASTER, SoundInstance.createUnseededRandom());
            this.looping = true; this.delay = 0; this.volume = vol; this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }
        void stopNow() { stop = true; }
        @Override public void tick() { if (stop) stop(); }
    }
}

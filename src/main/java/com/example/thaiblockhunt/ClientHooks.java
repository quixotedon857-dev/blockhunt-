package com.example.thaiblockhunt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ThaiBlockHunt.MODID, value = Dist.CLIENT)
public final class ClientHooks {
    static int phase, ticksLeft, totalTicks = 1;
    static String letter = "";
    private static LoopSound loop;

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
        if (phase == 5) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.0f));
        if (phase == 2) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENDER_DRAGON_GROWL, 1.0f));
    }

    private static void stopLoop() {
        if (loop != null) { loop.stopNow(); loop = null; }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || phase == 0) return;
        if (ticksLeft > 0) ticksLeft--;
        if (phase == 1 && ticksLeft > 0 && ticksLeft <= 100 && ticksLeft % 20 == 0) {
            float pitch = 1.0f + (100 - ticksLeft) / 100f;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch));
        }
        if (phase == 5 && ticksLeft == 0) phase = 0;
    }

    @Mod.EventBusSubscriber(modid = ThaiBlockHunt.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Overlay {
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
        String title; int col = 0xFFFFFF;
        switch (phase) {
            case 1 -> { title = "หาบล็อกที่ขึ้นต้นด้วย"; col = urgent ? 0xFF5555 : 0xFFFF55; }
            case 2 -> { title = "ชังก์กำลังหายไป!"; col = 0xFF5555; }
            case 3 -> { title = "จะคืนสภาพใน " + secs + " วินาที"; col = 0xFFAA00; }
            case 4 -> { title = "กำลังคืนสภาพชังก์..."; col = 0x55FFFF; }
            default -> { title = "คืนสภาพเรียบร้อยแล้ว!"; col = 0x55FF55; }
        }
        g.drawCenteredString(f, title, cx, 12, col);
        if (phase >= 1 && phase <= 3 && !letter.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(cx, 26, 0);
            g.pose().scale(5f, 5f, 1f);
            g.drawCenteredString(f, letter, 0, 0, col);
            g.pose().popPose();
        }
        if (phase == 1) g.drawCenteredString(f, secs + " วินาที", cx, 74, col);
        if (phase == 1 || phase == 2 || phase == 4) {
            int bw = 160, x0 = cx - bw / 2, y0 = 88;
            float frac = phase == 4 ? 1f - ticksLeft / (float) totalTicks : ticksLeft / (float) totalTicks;
            if (phase == 2) frac = 1f - frac;
            g.fill(x0 - 1, y0 - 1, x0 + bw + 1, y0 + 7, 0xAA000000);
            g.fill(x0, y0, x0 + (int) (bw * Math.max(0, Math.min(1, frac))), y0 + 6, 0xFF000000 | col);
        }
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

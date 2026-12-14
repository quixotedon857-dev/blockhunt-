package com.example.thaiblockhunt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.Consumer;

/** หน้าตั้งค่าในเกม (ใช้ได้เต็มที่ตอนเล่นเดี่ยว/LAN ของตัวเอง) */
@OnlyIn(Dist.CLIENT)
public class HuntConfigScreen extends Screen {
    private final Screen parent;

    public HuntConfigScreen(Screen parent) {
        super(Component.literal("Thai Block Hunt - ตั้งค่า"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = 150, h = 20, gap = 24;
        int lx = width / 2 - w - 5, rx = width / 2 + 5;
        int y = 36;

        addRenderableWidget(CycleButton.onOffBuilder(HuntConfig.ENABLED.get())
                .create(lx, y, w, h, Component.literal("เปิดอีเวนต์อัตโนมัติ"), (b, v) -> HuntConfig.ENABLED.set(v)));
        addRenderableWidget(CycleButton.onOffBuilder(HuntConfig.KEEP_BEDROCK.get())
                .create(rx, y, w, h, Component.literal("เก็บเบดร็อกไว้"), (b, v) -> HuntConfig.KEEP_BEDROCK.set(v)));
        y += gap;

        addRenderableWidget(new Slider(lx, y, w, h, "สุ่มน้อยสุด", " นาที", 0.5, 30, 0.5,
                HuntConfig.MIN_INTERVAL_MIN.get(), v -> HuntConfig.MIN_INTERVAL_MIN.set(v)));
        addRenderableWidget(new Slider(rx, y, w, h, "สุ่มมากสุด", " นาที", 0.5, 30, 0.5,
                HuntConfig.MAX_INTERVAL_MIN.get(), v -> HuntConfig.MAX_INTERVAL_MIN.set(v)));
        y += gap;

        addRenderableWidget(new Slider(lx, y, w, h, "เวลาหาบล็อก", " วิ", 3, 120, 1,
                HuntConfig.FIND_SECONDS.get(), v -> HuntConfig.FIND_SECONDS.set(v.intValue())));
        addRenderableWidget(new Slider(rx, y, w, h, "เวลาลบชังก์", " วิ", 1, 30, 1,
                HuntConfig.WIPE_SECONDS.get(), v -> HuntConfig.WIPE_SECONDS.set(v.intValue())));
        y += gap;

        addRenderableWidget(new Slider(lx, y, w, h, "ปล่อยโล่งก่อนคืน", " วิ", 0, 120, 1,
                HuntConfig.HOLD_SECONDS.get(), v -> HuntConfig.HOLD_SECONDS.set(v.intValue())));
        addRenderableWidget(new Slider(rx, y, w, h, "เวลาคืนสภาพ", " วิ", 1, 60, 1,
                HuntConfig.RESTORE_SECONDS.get(), v -> HuntConfig.RESTORE_SECONDS.set(v.intValue())));
        y += gap;

        addRenderableWidget(new Slider(lx, y, w, h, "รัศมีชังก์", " ชังก์", 0, 8, 1,
                HuntConfig.CHUNK_RADIUS.get(), v -> HuntConfig.CHUNK_RADIUS.set(v.intValue())));
        addRenderableWidget(new Slider(rx, y, w, h, "ความดังเพลง", "%", 0, 100, 5,
                HuntConfig.VOLUME.get() * 100, v -> HuntConfig.VOLUME.set(v / 100.0)));
        y += gap;

        addRenderableWidget(CycleButton.onOffBuilder(HuntConfig.PROTECT_PLACED.get())
                .create(lx, y, w, h, Component.literal("บล็อกที่วางไม่ถูกลบ"), (b, v) -> HuntConfig.PROTECT_PLACED.set(v)));
        addRenderableWidget(new Slider(rx, y, w, h, "งบเวลา/tick", " ms", 5, 100, 5,
                HuntConfig.MAX_MS.get(), v -> HuntConfig.MAX_MS.set(v.intValue())));
        y += gap + 10;

        EditBox music = new EditBox(font, lx, y, w * 2 + 10, h, Component.literal("เพลง"));
        music.setMaxLength(120);
        music.setValue(HuntConfig.MUSIC.get());
        music.setResponder(s -> HuntConfig.MUSIC.set(s));
        addRenderableWidget(music);
        y += gap + 6;

        addRenderableWidget(Button.builder(Component.literal("เริ่มทดสอบทันที"), b -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) mc.player.connection.sendCommand("thaihunt start");
            onClose();
        }).bounds(lx, y, w, h).build());
        addRenderableWidget(Button.builder(Component.literal("บันทึกและปิด"), b -> onClose())
                .bounds(rx, y, w, h).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 14, 0xFFFFFF);
        g.drawString(font, "ID เพลงช่วงหาบล็อก (เว้นว่าง = ปิดเพลง)", width / 2 - 155, 36 + 24 * 6 - 2, 0xAAAAAA, false);
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() {
        try { HuntConfig.SPEC.save(); } catch (Exception ignored) {}
        Minecraft.getInstance().setScreen(parent);
    }

    private static final class Slider extends AbstractSliderButton {
        private final String label, unit;
        private final double min, max, step;
        private final Consumer<Double> setter;

        Slider(int x, int y, int w, int h, String label, String unit, double min, double max, double step,
               double cur, Consumer<Double> setter) {
            super(x, y, w, h, Component.empty(), Math.max(0, Math.min(1, (cur - min) / (max - min))));
            this.label = label; this.unit = unit; this.min = min; this.max = max; this.step = step; this.setter = setter;
            updateMessage();
        }

        private double real() {
            return Math.round((min + value * (max - min)) / step) * step;
        }

        @Override protected void updateMessage() {
            double v = real();
            String s = (v == Math.floor(v)) ? String.valueOf((long) v) : String.valueOf(v);
            setMessage(Component.literal(label + ": " + s + unit));
        }

        @Override protected void applyValue() { setter.accept(real()); }
    }
}

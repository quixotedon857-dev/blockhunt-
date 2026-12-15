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
import java.util.function.Function;

/** Settings screen. Edits a copy of the SERVER settings; only the server owner can save. */
@OnlyIn(Dist.CLIENT)
public class HuntConfigScreen extends Screen {
    private final Screen parent;
    private final ConfigData d; // null = informational screen (no server data)

    public HuntConfigScreen(Screen parent, ConfigData d) {
        super(Component.literal("Thai Block Hunt - Settings"));
        this.parent = parent;
        this.d = d;
    }

    @Override
    protected void init() {
        if (d == null) {
            addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
                    .bounds(width / 2 - 50, height / 2 + 20, 100, 20).build());
            return;
        }
        int w = 150, h = 20, gap = 24;
        int lx = width / 2 - w - 5, rx = width / 2 + 5;
        int y = 36;

        addRenderableWidget(CycleButton.onOffBuilder(d.enabled)
                .create(lx, y, w, h, Component.literal("Auto events"), (b, v) -> d.enabled = v));
        addRenderableWidget(CycleButton.onOffBuilder(d.keepBedrock)
                .create(rx, y, w, h, Component.literal("Keep bedrock"), (b, v) -> d.keepBedrock = v));
        y += gap;

        addRenderableWidget(CycleButton.onOffBuilder(d.protectPlaced)
                .create(lx, y, w, h, Component.literal("Placed blocks survive"), (b, v) -> d.protectPlaced = v));
        addRenderableWidget(new Slider(rx, y, w, h, v -> "Tick budget: " + fmt(v) + " ms", 5, 100, 5,
                d.maxMs, v -> d.maxMs = v.intValue()));
        y += gap;

        addRenderableWidget(new Slider(lx, y, w, h, v -> "Min interval: " + fmt(v) + " min", 0.5, 30, 0.5,
                d.minInterval, v -> d.minInterval = v));
        addRenderableWidget(new Slider(rx, y, w, h, v -> "Max interval: " + fmt(v) + " min", 0.5, 30, 0.5,
                d.maxInterval, v -> d.maxInterval = v));
        y += gap;

        addRenderableWidget(new Slider(lx, y, w, h, v -> "Find time: " + fmt(v) + " s", 3, 120, 1,
                d.find, v -> d.find = v.intValue()));
        addRenderableWidget(new Slider(rx, y, w, h, v -> "Wipe time: " + fmt(v) + " s", 1, 30, 1,
                d.wipe, v -> d.wipe = v.intValue()));
        y += gap;

        addRenderableWidget(new Slider(lx, y, w, h, v -> "Hold empty: " + fmt(v) + " s", 0, 120, 1,
                d.hold, v -> d.hold = v.intValue()));
        addRenderableWidget(new Slider(rx, y, w, h, v -> "Restore time: " + fmt(v) + " s", 1, 60, 1,
                d.restore, v -> d.restore = v.intValue()));
        y += gap;

        addRenderableWidget(new Slider(lx, y, w, h, v -> {
            int n = (int) (v * 2 + 1);
            return "Chunk radius: " + fmt(v) + " (" + n + "x" + n + ")";
        }, 0, 8, 1, d.radius, v -> d.radius = v.intValue()));
        addRenderableWidget(new Slider(rx, y, w, h, v -> "Music volume: " + fmt(v) + "%", 0, 100, 5,
                d.volume * 100, v -> d.volume = v / 100.0));
        y += gap + 10;

        EditBox music = new EditBox(font, lx, y, w * 2 + 10, h, Component.literal("Music"));
        music.setMaxLength(120);
        music.setValue(d.music);
        music.setResponder(s -> d.music = s);
        addRenderableWidget(music);
        y += gap + 6;

        int bw = 100, bg = 5, bx = width / 2 - (bw * 3 + bg * 2) / 2;
        addRenderableWidget(Button.builder(Component.literal("Save & Start"), b -> {
            save();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) mc.player.connection.sendCommand("thaihunt start");
            Minecraft.getInstance().setScreen(parent);
        }).bounds(bx, y, bw, h).build());
        addRenderableWidget(Button.builder(Component.literal("Save & Close"), b -> {
            save();
            Minecraft.getInstance().setScreen(parent);
        }).bounds(bx + bw + bg, y, bw, h).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(bx + (bw + bg) * 2, y, bw, h).build());
    }

    private void save() {
        Net.CHANNEL.sendToServer(new ConfigPackets.Update(d));
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 14, 0xFFFFFF);
        if (d == null) {
            g.drawCenteredString(font, "Settings live on the server and can only be changed by its owner.", width / 2, height / 2 - 20, 0xFFFFFF);
            g.drawCenteredString(font, "Join a world and press K (owner only).", width / 2, height / 2 - 6, 0xAAAAAA);
        } else {
            g.drawString(font, "Music sound ID (empty = no music)", width / 2 - 155, 36 + 24 * 6 - 2, 0xAAAAAA, false);
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    private static final class Slider extends AbstractSliderButton {
        private final Function<Double, String> text;
        private final double min, max, step;
        private final Consumer<Double> setter;

        Slider(int x, int y, int w, int h, Function<Double, String> text, double min, double max, double step,
               double cur, Consumer<Double> setter) {
            super(x, y, w, h, Component.empty(), Math.max(0, Math.min(1, (cur - min) / (max - min))));
            this.text = text; this.min = min; this.max = max; this.step = step; this.setter = setter;
            updateMessage();
        }

        private double real() {
            return Math.round((min + value * (max - min)) / step) * step;
        }

        @Override protected void updateMessage() { setMessage(Component.literal(text.apply(real()))); }
        @Override protected void applyValue() { setter.accept(real()); }
    }
}

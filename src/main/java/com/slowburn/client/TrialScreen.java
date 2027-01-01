package com.slowburn.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** What the AI says to a dozen things, one under another, and whether the game could do anything with it. */
final class TrialScreen extends Screen {
    private final Screen back;
    private Button go, copy;
    private int copied;
    private double down;
    private boolean follow = true;

    TrialScreen(Screen back) {
        super(Component.translatable("slowburn.trial"));
        this.back = back;
    }

    private int w() {
        return Math.min(400, this.width - 16);
    }

    private int left() {
        return (this.width - w()) / 2;
    }

    @Override
    protected void init() {
        int y = this.height - 26, x = left(), b = (w() - 8) / 3;
        this.go = addRenderableWidget(Button.builder(Component.translatable("slowburn.trial.start"), k -> {
            if (Ai.trying >= 0) {
                Ai.stop();
            } else {
                this.follow = true;
                this.down = 0;
                Ai.trials();
            }
        }).bounds(x, y, b, 20).build());
        this.copy = addRenderableWidget(Button.builder(Component.translatable("slowburn.trial.copy"), k -> {
            this.minecraft.keyboardHandler.setClipboard(Ai.told());
            this.copied = 40;
        }).bounds(x + b + 4, y, b, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("slowburn.trial.done"), k -> onClose()).bounds(x + b * 2 + 8, y, b, 20).build());
        tick();
    }

    @Override
    public void tick() {
        Ai.load();
        this.copied = Math.max(0, this.copied - 1);
        this.go.setMessage(Component.translatable(Ai.trying >= 0 ? "slowburn.trial.stop" : "slowburn.trial.start"));
        this.go.active = Ai.on && !(Ai.key.isEmpty() && Ai.url.contains("groq.com"));
        this.copy.active = !Ai.TRIED.isEmpty();
        this.copy.setMessage(Component.translatable(this.copied > 0 ? "slowburn.trial.copied" : "slowburn.trial.copy"));
    }

    @Override
    public void onClose() {
        Ai.stop();
        this.minecraft.setScreen(this.back);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double by) {
        this.down -= by * 18;
        this.follow = false;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record Row(FormattedCharSequence text, int colour, int in) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = left(), w = w(), top = 24, end = this.height - 32;
        g.drawString(this.font, this.title, x, 9, 0xFFFFDDE4, true);
        List<Ai.Tried> all = List.copyOf(Ai.TRIED);
        long good = all.stream().filter(Ai.Tried::good).count();
        Component c = Ai.trying >= 0 ? Component.literal(Ai.pausing.isEmpty() ? "" : Ai.pausing + "  ").append(Component.translatable("slowburn.trial.busy", Ai.trying + 1, com.slowburn.love.Trial.size())) : all.isEmpty() ? Component.empty() : Component.translatable("slowburn.trial.sum", good, all.size());
        g.drawString(this.font, c, x + w - this.font.width(c), 9, Ai.trying >= 0 ? 0xFFFFD28A : good == all.size() ? 0xFF8FE0A8 : 0xFFFFB0A0, true);
        g.fill(x - 2, top - 2, x + w + 2, end + 2, 0xB01A0E16);
        List<Row> rows = new ArrayList<>();
        if (all.isEmpty()) {
            for (FormattedCharSequence l : this.font.split(Component.translatable(this.go.active ? "slowburn.trial.about" : "slowburn.trial.nokey"), w - 12)) {
                rows.add(new Row(l, 0xFFE8D8DC, 4));
            }
        }
        for (Ai.Tried t : all) {
            rows.add(new Row(Component.literal((t.good() ? "\u2714 " : "\u2718 ") + t.what()).getVisualOrderText(), t.good() ? 0xFF8FE0A8 : 0xFFFF9A8A, 4));
            add(rows, "You: " + t.said(), 0xFFFFF1D6, w);
            if (!t.say().isEmpty()) {
                add(rows, t.who() + ": " + t.say(), 0xFF000000 | t.colour(), w);
            }
            add(rows, t.why() + (t.model().isEmpty() ? "" : String.format(java.util.Locale.ROOT, "  (%s, %.1f s)", t.model().substring(t.model().indexOf('/') + 1), t.took())), 0xFF9A8A94, w);
            rows.add(new Row(FormattedCharSequence.EMPTY, 0, 0));
        }
        int most = Math.max(0, rows.size() * 10 - (end - top));
        if (this.follow) {
            this.down = most;
        }
        this.down = Mth.clamp(this.down, 0, most);
        g.enableScissor(x - 2, top, x + w + 2, end);
        for (int i = 0; i < rows.size(); i++) {
            int y = top + 2 + i * 10 - (int) this.down;
            if (y > top - 10 && y < end) {
                g.drawString(this.font, rows.get(i).text, x + rows.get(i).in, y, rows.get(i).colour, false);
            }
        }
        g.disableScissor();
        super.render(g, mx, my, pt);
    }

    private void add(List<Row> rows, String s, int colour, int w) {
        for (FormattedCharSequence l : this.font.split(Component.literal(s), w - 20)) {
            rows.add(new Row(l, colour, 12));
        }
    }
}

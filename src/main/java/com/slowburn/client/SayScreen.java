package com.slowburn.client;

import com.slowburn.net.AskMsg;
import com.slowburn.net.Net;
import com.slowburn.net.TextMsg;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** One line to say something on, and nothing else in front of their face; unless you'd like some ideas. */
final class SayScreen extends Screen {
    private static final int ENTER = 257, KEYPAD_ENTER = 335, TAB = 258, UP = 265, DOWN = 264;
    private final String who, last;
    private final int colour;
    private final boolean pass;
    private final List<String> ideas;
    private EditBox box;
    private int age, at = -1;
    private boolean show;

    SayScreen(String who, int colour, String last, boolean pass, List<String> ideas, boolean show) {
        super(Component.translatable("slowburn.say", who));
        this.who = who;
        this.colour = colour;
        this.last = last;
        this.pass = pass;
        this.ideas = ideas;
        this.show = show;
    }

    @Override
    protected void init() {
        int w = Math.min(320, this.width - 24);
        String was = this.box == null ? "" : this.box.getValue();
        this.box = new EditBox(this.font, (this.width - w) / 2, this.height - 19, w, 15, this.title);
        this.box.setMaxLength(240);
        this.box.setValue(was);
        addRenderableWidget(this.box);
        setInitialFocus(this.box);
    }

    @Override
    public void tick() {
        this.age++;
        this.box.tick();
        if (!Hud.talking || Hud.isNear() || Hud.dancing || !Hud.turn && Hud.answers == 0) {
            this.minecraft.setScreen(null);
        }
    }

    /** Whether the list can be seen, and a number means one of its lines. */
    private boolean list() {
        return this.show && !this.ideas.isEmpty() && this.box.getValue().isEmpty();
    }

    private void take(int i) {
        this.minecraft.setScreen(null);
        Hud.answers = 0;
        Keys.ask(AskMsg.IDEA, i + 1);
    }

    /** How wide the list is: it stands at the side, where it's in front of nobody's face and nobody's words. */
    private int wide() {
        int w = 60;
        for (String s : this.ideas) {
            w = Math.max(w, this.font.width(s) + 26);
        }
        return Math.min(w, Math.max(120, this.width / 2 - 12));
    }

    private List<FormattedCharSequence> lines(int i) {
        return this.font.split(Component.literal(this.ideas.get(i)), wide() - 24);
    }

    /** Where each of them begins, and where the last one ends. */
    private int[] tops() {
        int n = this.ideas.size();
        int[] y = new int[n + 1];
        for (int i = 0; i < n; i++) {
            y[i + 1] = y[i] + lines(i).size() * 10 + 3;
        }
        int up = this.height - 26 - y[n];
        for (int i = 0; i <= n; i++) {
            y[i] += up;
        }
        return y;
    }

    private int under(double x, double y) {
        if (list() && x >= this.width - wide() - 4 && x < this.width - 4) {
            int[] t = tops();
            for (int i = 0; i < this.ideas.size(); i++) {
                if (y >= t[i] && y < t[i + 1]) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int i = under(x, y);
        if (i >= 0 && button == 0) {
            take(i);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        // a number is the one that it stands for, as long as nothing else has been typed
        int i = c - '1';
        if (list() && i >= 0 && i < this.ideas.size()) {
            if (this.age > 3) {
                take(i);
            }
            return true;
        }
        return super.charTyped(c, mods);
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        String s = this.box.getValue().trim();
        if (k == TAB && !this.ideas.isEmpty()) {
            this.show = !this.show || !s.isEmpty();
            this.box.setValue("");
            this.at = -1;
            return true;
        }
        if (list() && (k == UP || k == DOWN)) {
            int n = this.ideas.size();
            this.at = this.at < 0 ? k == UP ? n - 1 : 0 : Math.floorMod(this.at + (k == UP ? -1 : 1), n);
            return true;
        }
        if (k == ENTER || k == KEYPAD_ENTER) {
            if (!s.isEmpty()) {
                this.minecraft.setScreen(null);
                Hud.answers = 0;
                Net.CHANNEL.sendToServer(new TextMsg(TextMsg.SAID, 0, s));
            } else if (list() && this.at >= 0) {
                take(this.at);
            }
            return true;
        }
        if (k == GLFW.GLFW_KEY_SPACE && this.pass && this.age > 25 && this.box.getValue().isEmpty() && Hud.turn) {
            this.minecraft.setScreen(null);
            Keys.ask(AskMsg.NEXT, 0);
            return true;
        }
        return super.keyPressed(k, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int x = this.box.getX(), w = this.box.getWidth(), y = this.box.getY(), up = y - 14;
        if (list()) {
            int[] t = tops();
            int over = under(mx, my), lw = wide(), lx = this.width - lw - 4, n = this.ideas.size();
            g.fill(lx - 1, t[0] - 4, lx + lw + 1, t[n] + 2, 0xC05A2A3A);
            g.fill(lx, t[0] - 3, lx + lw, t[n] + 1, 0xC81A0E16);
            for (int i = 0; i < n; i++) {
                boolean on = i == over || over < 0 && i == this.at;
                if (on) {
                    g.fill(lx, t[i] - 1, lx + lw, t[i + 1] - 1, 0x60FF9DB6);
                }
                g.drawString(this.font, String.valueOf(i + 1), lx + 6, t[i] + 1, 0xFF000000 | this.colour, true);
                int yy = t[i] + 1;
                for (FormattedCharSequence l : lines(i)) {
                    g.drawString(this.font, l, lx + 18, yy, on ? 0xFFFFFFFF : 0xFFFFD28A, true);
                    yy += 10;
                }
            }
        }
        // by now the chat has faded, and it's hard to answer what you can't read any more
        if (this.age > 170 && !this.last.isEmpty()) {
            List<FormattedCharSequence> l = this.font.split(Component.literal(this.last), w - 12);
            int h = l.size() * 10 + 16, a = Math.min(255, (this.age - 170) * 12);
            if (a > 8) {
                g.fill(x, up - h, x + w, up, a * 5 / 9 << 24 | 0x1A0E16);
                g.drawString(this.font, this.who, x + 6, up - h + 4, a << 24 | this.colour, true);
                for (int i = 0; i < l.size(); i++) {
                    g.drawString(this.font, l.get(i), x + 6, up - h + 15 + i * 10, a << 24 | 0xFFFFFF, true);
                }
            }
        }
        Component c = Component.translatable(list() ? "slowburn.say.pick" : this.pass && Hud.turn ? "slowburn.say.pass" : "slowburn.say", this.who);
        g.drawString(this.font, c, x + w - this.font.width(c), y - 11, 0xC0FFDDE4, true);
        if (!list() && !this.ideas.isEmpty()) {
            g.drawString(this.font, Component.translatable("slowburn.say.ideas"), x, y - 11, 0xC0FFDDE4, true);
        }
        super.render(g, mx, my, pt);
    }
}

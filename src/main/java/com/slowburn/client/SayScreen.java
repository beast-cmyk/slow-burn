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

/** One line to say something on, and nothing else in front of their face. */
final class SayScreen extends Screen {
    private static final int ENTER = 257, KEYPAD_ENTER = 335;
    private final String who, last;
    private final int colour;
    private final boolean pass;
    private EditBox box;
    private int age;

    SayScreen(String who, int colour, String last, boolean pass) {
        super(Component.translatable("slowburn.say", who));
        this.who = who;
        this.colour = colour;
        this.last = last;
        this.pass = pass;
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
        if (!Hud.talking || Hud.isNear() || Hud.dancing || !Hud.turn) {
            this.minecraft.setScreen(null);
        }
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        String s = this.box.getValue().trim();
        if (k == ENTER || k == KEYPAD_ENTER) {
            if (!s.isEmpty()) {
                this.minecraft.setScreen(null);
                Net.CHANNEL.sendToServer(new TextMsg(TextMsg.SAID, 0, s));
            }
            return true;
        }
        if (k == GLFW.GLFW_KEY_SPACE && this.pass && this.age > 25 && this.box.getValue().isEmpty()) {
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
        int x = this.box.getX(), w = this.box.getWidth(), y = this.box.getY();
        // by now the chat has faded, and it's hard to answer what you can't read any more
        if (this.age > 170 && !this.last.isEmpty()) {
            List<FormattedCharSequence> l = this.font.split(Component.literal(this.last), w - 12);
            int h = l.size() * 10 + 16, a = Math.min(255, (this.age - 170) * 12);
            if (a > 8) {
                g.fill(x, y - h - 14, x + w, y - 14, a * 5 / 9 << 24 | 0x1A0E16);
                g.drawString(this.font, this.who, x + 6, y - h - 10, a << 24 | this.colour, true);
                for (int i = 0; i < l.size(); i++) {
                    g.drawString(this.font, l.get(i), x + 6, y - h + 1 + i * 10, a << 24 | 0xFFFFFF, true);
                }
            }
        }
        Component c = Component.translatable(this.pass ? "slowburn.say.pass" : "slowburn.say", this.who);
        g.drawString(this.font, c, x + w - this.font.width(c), y - 11, 0xC0FFDDE4, true);
        super.render(g, mx, my, pt);
    }
}

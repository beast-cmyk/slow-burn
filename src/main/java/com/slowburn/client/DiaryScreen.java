package com.slowburn.client;

import com.slowburn.Reg;
import com.slowburn.love.Bond;
import com.slowburn.net.AskMsg;
import com.slowburn.person.Wear;
import com.slowburn.person.Who;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Your diary: everybody you've met and how things stand, and what's in the wardrobe. */
public class DiaryScreen extends Screen {
    private final CompoundTag t;
    private int tab, who = -1, age;
    private EditBox key;
    private final java.util.List<Button> buttons = new java.util.ArrayList<>();
    private final Doll doll = new Doll();
    private final Pose pose = new Pose();

    private DiaryScreen(CompoundTag t) {
        super(Component.translatable("slowburn.diary"));
        this.t = t;
    }

    static void open(CompoundTag t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null || mc.screen instanceof DiaryScreen) {
            Ai.load();
            DiaryScreen d = new DiaryScreen(t);
            if (mc.screen instanceof DiaryScreen o) {
                d.tab = o.tab;
                d.who = o.who;
                d.age = o.age;
            } else {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(Reg.PAGE.get(), 1));
            }
            mc.setScreen(d);
        }
    }

    @Override
    protected void init() {
        this.buttons.clear();
        int x = left() + 14, y = top() + 86, w = w() - 28;
        this.key = new EditBox(this.font, x, y, w - 62, 16, Component.translatable("slowburn.ai.key"));
        this.key.setMaxLength(240);
        this.key.setHint(Component.translatable(Ai.key.isEmpty() ? "slowburn.ai.key" : "slowburn.ai.kept"));
        // nobody looking over your shoulder needs to see it
        this.key.setFormatter((s, i) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
        addRenderableWidget(this.key);
        button(x + w - 58, y - 2, 58, "slowburn.ai.paste", b -> this.key.setValue(this.minecraft.keyboardHandler.getClipboard().trim()));
        button(x, y + 22, 112, "slowburn.ai.save", b -> {
            if (!this.key.getValue().isBlank()) {
                Ai.key = Ai.tidy(this.key.getValue());
                this.key.setValue("");
                this.key.setHint(Component.translatable("slowburn.ai.kept"));
            }
            Ai.on = true;
            Ai.save();
            Ai.test(ok -> {
            });
        });
        button(x + 116, y + 22, 96, "slowburn.ai.page", b -> net.minecraft.Util.getPlatform().openUri("https://console.groq.com/keys"));
        button(x + 216, y + 22, w - 216, Ai.on ? "slowburn.ai.off" : "slowburn.ai.on", b -> {
            Ai.on = !Ai.on;
            Ai.save();
            Ai.last = Component.translatable(Ai.on ? "slowburn.ai.ison" : "slowburn.ai.isoff").getString();
            b.setMessage(Component.translatable(Ai.on ? "slowburn.ai.off" : "slowburn.ai.on"));
        });
        button(x, y + 44, 112, "slowburn.ai.trial", b -> this.minecraft.setScreen(new TrialScreen(this)));
        page();
    }

    private void button(int x, int y, int w, String text, Button.OnPress does) {
        Button b = Button.builder(Component.translatable(text), does).bounds(x, y, w, 20).build();
        this.buttons.add(addRenderableWidget(b));
    }

    /** Only what belongs to this page can be seen. */
    private void page() {
        this.key.visible = this.tab == 2;
        this.key.setFocused(false);
        this.buttons.forEach(b -> b.visible = this.tab == 2);
    }

    private void ai(GuiGraphics g, int x, int y, int w) {
        int yy = y + 28;
        for (int i = 1; i <= 2; i++) {
            for (FormattedCharSequence l : this.font.split(Component.translatable("slowburn.ai." + i), w - 28)) {
                g.drawString(this.font, l, x + 14, yy, i == 1 ? 0xFF5A2A3A : 0xFF7A5A5A, false);
                yy += 10;
            }
            yy += 3;
        }
        String s = Ai.last.isEmpty() ? Component.translatable(Ai.ready() ? "slowburn.ai.ison" : "slowburn.ai.none").getString() : Ai.last;
        yy = y + 156;
        for (FormattedCharSequence l : this.font.split(Component.literal(s), w - 28)) {
            g.drawString(this.font, l, x + 14, yy, Ai.fine ? 0xFF2F7A4A : 0xFF9A2F4A, false);
            yy += 10;
        }
        yy += 4;
        for (FormattedCharSequence l : this.font.split(Component.translatable("slowburn.ai.4"), w - 28)) {
            g.drawString(this.font, l, x + 14, yy, 0xFF9A8A88, false);
            yy += 10;
        }
    }

    private int w() {
        return Math.min(360, this.width - 16);
    }

    private int h() {
        return Math.min(216, this.height - 16);
    }

    private int left() {
        return (this.width - w()) / 2;
    }

    private int top() {
        return (this.height - h()) / 2 + 4;
    }

    /** Where a card is: x, y, width, height. */
    private int[] card(int i, int across, int down) {
        int cw = (w() - 16) / across, ch = (h() - 34) / down;
        return new int[] { left() + 8 + i % across * cw, top() + 26 + i / across * ch, cw - 4, ch - 4 };
    }

    private static boolean in(int[] c, double x, double y) {
        return x >= c[0] && x < c[0] + c[2] && y >= c[1] && y < c[1] + c[3];
    }

    @Override
    public void tick() {
        this.age++;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = left(), y = top(), w = w(), h = h();
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0xFF3A1E2A);
        g.fill(x, y, x + w, y + h, 0xFFF6E9D8);
        g.fill(x, y, x + w, y + 20, 0xFFE9CFC0);
        for (int i = 0; i < 3; i++) {
            boolean on = this.tab == i;
            int tx = x + 8 + i * 92;
            g.fill(tx, y + 3, tx + 86, y + 20, on ? 0xFFF6E9D8 : 0xFFD9B8AC);
            g.drawCenteredString(this.font, Component.translatable("slowburn.tab" + i), tx + 43, y + 8, on ? 0xFF9A2F4A : 0xFF7A5A5A);
        }
        if (this.tab == 0) {
            if (this.who >= 0) {
                one(g, x, y, w, h, pt);
            } else {
                everyone(g, mx, my, pt);
            }
        } else if (this.tab == 1) {
            wardrobe(g, mx, my, pt);
        } else {
            ai(g, x, y, w);
        }
        super.render(g, mx, my, pt);
    }

    private void everyone(GuiGraphics g, int mx, int my, float pt) {
        for (Who k : Who.values()) {
            int[] c = card(k.ordinal(), 5, 2);
            CompoundTag b = this.t.getCompound(k.id());
            boolean met = b.getBoolean("met"), over = in(c, mx, my);
            g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], over ? 0xFFFFF6EA : 0xFFEEDDCB);
            g.enableScissor(c[0], c[1], c[0] + c[2], c[1] + c[3] - 26);
            draw(g, k, met ? k.day : null, c[0] + c[2] / 2, c[1] + c[3] + 10, Math.min(c[2] * 0.8f, (c[3] + 6) / 2.12f), pt, met);
            g.disableScissor();
            g.drawCenteredString(this.font, met ? k.first() : "?", c[0] + c[2] / 2, c[1] + c[3] - 23, met ? 0xFF5A2A3A : 0xFF9A8A88);
            if (met) {
                hearts(g, b, c[0] + c[2] / 2, c[1] + c[3] - 12);
            }
        }
    }

    private void hearts(GuiGraphics g, CompoundTag b, int mid, int y) {
        int love = b.getInt("love"), state = b.getInt("state");
        if (state == Bond.State.EX.ordinal()) {
            Hud.blit(g, mid - 5, y - 1, 10, 5, 0.55f, 0.4f, 0.48f, 1);
            return;
        }
        for (int i = 0; i < 5; i++) {
            boolean full = love >= com.slowburn.love.Talk.HEARTS[i];
            Hud.blit(g, mid - 25 + i * 10, y, 9, full ? 0 : 7, full ? 0.86f : 0.7f, full ? 0.22f : 0.55f, full ? 0.36f : 0.56f, 1);
        }
        if (state >= Bond.State.ENGAGED.ordinal()) {
            Hud.blit(g, mid + 26, y - 1, 11, 6, 0.85f, 0.65f, 0.25f, 1);
        }
    }

    private void one(GuiGraphics g, int x, int y, int w, int h, float pt) {
        Who k = Who.at(this.who);
        CompoundTag b = this.t.getCompound(k.id());
        g.fill(x + 8, y + 26, x + 108, y + h - 8, 0xFFEEDDCB);
        draw(g, k, b.getInt("state") >= Bond.State.DATING.ordinal() && b.getInt("state") != Bond.State.EX.ordinal() ? k.evening : k.day, x + 58, y + h - 18, Math.min(h * 0.36f, 74), pt, true);
        int tx = x + 118, ty = y + 30;
        g.drawString(this.font, k.full, tx, ty, 0xFF9A2F4A, false);
        g.drawString(this.font, k.age + ", " + k.job, tx, ty + 11, 0xFF7A5A5A, false);
        hearts(g, b, tx + 25, ty + 25);
        g.drawString(this.font, Component.translatable("slowburn.state." + Bond.State.values()[b.getInt("state")].name().toLowerCase(java.util.Locale.ROOT)), tx, ty + 39, 0xFF5A2A3A, false);
        int kisses = b.getInt("kisses");
        if (kisses > 0) {
            g.drawString(this.font, Component.translatable(kisses == 1 ? "slowburn.kiss" : "slowburn.kisses", kisses), tx, ty + 50, 0xFF5A2A3A, false);
        }
        int yy = ty + 66;
        for (FormattedCharSequence l : this.font.split(Component.literal(b.getString("note")), w - 128)) {
            g.drawString(this.font, l, tx, yy, 0xFF4A3A3A, false);
            yy += 10;
        }
        g.drawString(this.font, Component.translatable("slowburn.back"), x + w - 8 - this.font.width(Component.translatable("slowburn.back")), y + h - 14, 0xFF9A7A7A, false);
    }

    private void wardrobe(GuiGraphics g, int mx, int my, float pt) {
        int now = this.t.getInt("wear");
        for (int i = 0; i <= Wear.FOR_YOU.length; i++) {
            int[] c = card(i, 7, 2);
            Wear k = i == 0 ? null : Wear.FOR_YOU[i - 1];
            boolean on = k == null ? now < 0 : now == k.ordinal(), over = in(c, mx, my);
            g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], on ? 0xFFF2BFC6 : over ? 0xFFFFF6EA : 0xFFEEDDCB);
            this.pose.clear();
            Body.stand(this.pose, 0, 0, this.age + pt, i * 7, false);
            draw(g, k, c[0] + c[2] / 2, c[1] + c[3] - 14, Math.min(c[2] * 0.62f, (c[3] - 18) / 2.1f));
            String n = k == null ? Component.translatable("slowburn.own").getString() : k.title;
            int j = 0;
            for (FormattedCharSequence l : this.font.split(Component.literal(n), (int) ((c[2] - 2) / 0.6f))) {
                g.pose().pushPose();
                g.pose().translate(c[0] + c[2] / 2f, c[1] + c[3] - 12 + j * 6, 0);
                g.pose().scale(0.6f, 0.6f, 1);
                g.drawString(this.font, l, -this.font.width(l) / 2, 0, 0xFF5A2A3A, false);
                g.pose().popPose();
                j++;
            }
        }
    }

    /** One of the town's people, standing on this spot. */
    private void draw(GuiGraphics g, Who k, Wear wear, int x, int y, float size, float pt, boolean known) {
        this.pose.clear();
        Body.stand(this.pose, 0, 0, this.age + pt, k.ordinal() * 13, k.her);
        Body.blink(this.pose, this.age + pt, k.ordinal() * 13);
        this.pose.v[Pose.SMILE] = k == Who.CASS ? 0 : 0.5f;
        this.doll.is(k.id(), k.her).solve(this.pose);
        begin(g, x, y, size * k.tall);
        MultiBufferSource.BufferSource to = g.bufferSource();
        int light = known ? LightTexture.FULL_BRIGHT : LightTexture.pack(0, 1);
        Painter.lod = size > 60 ? 0 : 1;
        if (known) {
            Painter.folk(k, wear, this.doll, this.pose, g.pose(), to, light, OverlayTexture.NO_OVERLAY, 0, 0, 0);
        } else {
            Painter.shadow(k, this.doll, this.pose, g.pose(), to, LightTexture.FULL_BRIGHT);
        }
        Painter.lod = 0;
        finish(g);
    }

    /** You, in something else. */
    private void draw(GuiGraphics g, Wear k, int x, int y, float size) {
        You.shape(this.doll, this.minecraft.player);
        Painter.lod = size > 60 ? 0 : 1;
        this.doll.solve(this.pose);
        begin(g, x, y, size);
        int id = this.minecraft.player.getId();
        Wear had = You.of(id);
        You.wears(id, k);
        You.draw(this.minecraft.player, this.doll, this.pose, g.pose(), g.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0, 0, 0, false, true);
        You.wears(id, had);
        Painter.lod = 0;
        finish(g);
    }

    private static void begin(GuiGraphics g, int x, int y, float size) {
        g.flush();
        g.pose().pushPose();
        g.pose().translate(x, y, 100);
        float k = size / 16;
        g.pose().scale(k, -k, k);
        g.pose().mulPose(com.mojang.math.Axis.XP.rotationDegrees(6));
        g.pose().mulPose(com.mojang.math.Axis.YP.rotationDegrees(-16));
        // the light in menus comes from the other side
        g.pose().last().normal().scaleLocal(1, 1, -1);
        com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
    }

    private static void finish(GuiGraphics g) {
        g.flush();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        for (int i = 0; i < 3; i++) {
            if (in(new int[] { left() + 8 + i * 92, top() + 3, 86, 17 }, mx, my)) {
                this.tab = i;
                this.who = -1;
                page();
                click();
                return true;
            }
        }
        if (this.tab == 0) {
            if (this.who >= 0) {
                this.who = -1;
                click();
                return true;
            }
            for (Who k : Who.values()) {
                if (in(card(k.ordinal(), 5, 2), mx, my) && this.t.getCompound(k.id()).getBoolean("met")) {
                    this.who = k.ordinal();
                    click();
                    return true;
                }
            }
        } else if (this.tab == 1) {
            for (int i = 0; i <= Wear.FOR_YOU.length; i++) {
                if (in(card(i, 7, 2), mx, my)) {
                    int w = i == 0 ? -1 : Wear.FOR_YOU[i - 1].ordinal();
                    this.t.putInt("wear", w);
                    Keys.ask(AskMsg.DRESS, w);
                    click();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, b);
    }

    private void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1f));
    }

    @Override
    public boolean keyPressed(int k, int scan, int mods) {
        if (Keys.DIARY.matches(k, scan) && !this.key.isFocused()) {
            onClose();
            return true;
        }
        return super.keyPressed(k, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

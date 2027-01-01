package com.slowburn.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.slowburn.SlowBurn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What's laid over the screen: a heart that beats in the edges of it, the steps of a dance, the dark between two places. */
@Mod.EventBusSubscriber(modid = SlowBurn.ID, value = Dist.CLIENT)
public final class Hud {
    static final ResourceLocation ART = new ResourceLocation(SlowBurn.ID, "textures/gui/hud.png"), EDGE = new ResourceLocation(SlowBurn.ID, "textures/gui/edge.png");
    /** How many answers can be picked just now. */
    static int answers;
    /** Fresh from a beat, and warm from a kiss. */
    static float beat, warm;
    private static float beatO, warmO, heat;
    private static boolean near, nigh;
    private static int nearFor, steps, stepOf, dir, left, whole;
    private static float good, bad;
    static boolean dancing;
    /** Whether you're in the middle of a conversation. */
    static boolean talking;
    /** Whether they're waiting for you to say something. */
    static boolean turn;
    private static String thinker;
    private static int thinkFor;

    static void thinks(String who, int c) {
        thinker = who;
        thinkFor = 0;
        if (who != null) {
            colour = c;
        }
    }

    private static Component note;
    private static int noteFor;

    /** Something small in the corner, where the chat isn't. */
    static void note(Component c) {
        note = c;
        noteFor = 100;
    }

    private static int dark = -1;
    private static String said = "";

    // how things stand with whoever you're talking to
    private static String whose = "", how = "";
    private static int colour, hearts, shown;

    static void bond(String who, int c, int full, String s) {
        whose = who;
        colour = c;
        hearts = full;
        how = s;
        shown = 110;
    }

    /** How hot it is between you: what it's going to be, what it is, and how long it's still shown for. */
    private static float want, hot, hotO, flare;
    private static int hotFor;

    static void hot(int h) {
        float to = h / 100f;
        if (to > want + 0.01f) {
            flare = 1;
        }
        want = to;
        hotFor = 240;
    }

    static float hot() {
        return want;
    }

    /** The last quarter of it can't be had for words. */
    private static float level() {
        Stage.Scene s = Stage.on() ? Stage.mine() : null;
        float base = 0.75f * want;
        return s == null || s.lead == null ? base : base + (1 - base) * Mth.clamp(s.lead.tension, 0, 1);
    }

    private static final int[] HEAT = { 0xFF7C5BA6, 0xFFD3568F, 0xFFFF5470, 0xFFFF8A42, 0xFFFFD98A };

    private static int mix(float t) {
        float p = Mth.clamp(t, 0, 0.9999f) * (HEAT.length - 1);
        int i = (int) p, a = HEAT[i], b = HEAT[i + 1];
        float f = p - i;
        return 0xFF000000 | (int) Mth.lerp(f, a >> 16 & 255, b >> 16 & 255) << 16 | (int) Mth.lerp(f, a >> 8 & 255, b >> 8 & 255) << 8 | (int) Mth.lerp(f, a & 255, b & 255);
    }

    private static void meter(GuiGraphics g, Font font, int w, int h, float pt) {
        Stage.Scene s = Stage.on() ? Stage.mine() : null;
        boolean kiss = s != null && s.lead != null, gone = kiss && s.lead.gone > 0;
        if (!com.slowburn.Conf.HEAT.get() || hotFor <= 0 && !kiss) {
            return;
        }
        float k = kiss ? 1 : Math.min(1, hotFor / 20f), v = Mth.lerp(pt, hotO, hot), b = Mth.lerp(pt, beatO, beat);
        int a = (int) (k * 255), tall = Math.min(110, h / 2 - 20), wide = 7, x = 14, y0 = h / 2 + tall / 2, y1 = y0 - tall, top = y0 - Math.round(tall * v);
        if (a < 8) {
            return;
        }
        float glow = Math.min(1, 0.18f + 0.5f * v * v + 0.5f * b * v + 0.4f * flare + (gone ? 0.35f : 0));
        for (int i = 4; i > 0; i--) {
            g.fill(x - i, top - i, x + wide + i, y0 + i, (int) (a * glow * 0.11f) << 24 | mix(v) & 0xFFFFFF);
        }
        g.fill(x - 1, y1 - 1, x + wide + 1, y0 + 1, a * 3 / 4 << 24 | 0x1A0E16);
        for (int y = y0 - 1; y >= top; y--) {
            float at = (y0 - y) / (float) tall;
            // it isn't still: it licks at the edges, the hotter the quicker
            float flick = 0.86f + 0.14f * Mth.sin((ticks + pt) * (0.16f + 0.3f * v) + y * 0.45f);
            int c = gone ? 0xFFFFF0E4 : mix(at);
            g.fill(x, y, x + wide, y + 1, a << 24 | (int) ((c >> 16 & 255) * flick) << 16 | (int) ((c >> 8 & 255) * flick) << 8 | (int) ((c & 255) * flick));
        }
        // where words stop, and where there's no way back
        g.fill(x - 3, y0 - Math.round(tall * 0.75f), x, y0 - Math.round(tall * 0.75f) + 1, a * 2 / 3 << 24 | 0xFFDDE4);
        g.fill(x - 3, y1 - 1, x + wide + 3, y1, a << 24 | (gone ? 0xFFFFFF : 0xFFB0A0));
        int size = 15 + Math.round(5 * b + 3 * flare);
        blit(g, x + wide / 2 - size / 2 + 1, y0 + 11 - size / 2, size, 0, 1, 0.3f + 0.35f * v, 0.45f - 0.15f * v, k);
        String n = Math.round(v * 100) + "%";
        g.drawString(font, n, x + wide + 6, Mth.clamp(top - 4, y1, y0 - 8), a << 24 | mix(v) & 0xFFFFFF, true);
        if (kiss || hotFor > 60 || flare > 0) {
            String word = "slowburn.heat." + (gone ? s.lead.airless() ? 6 : 5 : v >= 0.88f ? 4 : v >= 0.62f ? 3 : v >= 0.38f ? 2 : v >= 0.15f ? 1 : 0);
            g.drawString(font, Component.translatable(word), x - 4, y1 - 13, a << 24 | (gone ? 0xFFFFFF : 0xFFDDE4), true);
        }
    }

    private static int ticks;

    static void near(int h, boolean n) {
        near = true;
        nigh = n;
        nearFor = 0;
        heat = h / 100f;
    }

    static boolean isNear() {
        return near;
    }

    /** Whether this is the moment for it: they've looked at your mouth. */
    static boolean ripe() {
        if (near && nigh) {
            return nearFor > 24;
        }
        int t = nearFor % 100;
        return near && nearFor > 24 && t >= 22 && t <= 72;
    }

    static void met() {
        near = false;
        dancing = false;
    }

    static void step(int d, int l, int n, int of) {
        dancing = true;
        dir = d;
        left = whole = l;
        steps = n;
        stepOf = of;
    }

    static void danced(boolean ok) {
        if (ok) {
            good = 1;
        } else {
            bad = 1;
        }
        left = 0;
    }

    static void fade(String s) {
        dark = 0;
        said = s;
    }

    static void forget() {
        met();
        talking = turn = false;
        hotFor = 0;
        want = 0;
        thinker = null;
        answers = 0;
        dark = -1;
        beat = warm = 0;
    }

    static void tick() {
        beatO = beat;
        warmO = warm;
        beat = Math.max(0, beat - 0.09f);
        ticks++;
        hotO = hot;
        hot += (level() - hot) * 0.14f;
        flare = Math.max(0, flare - 0.05f);
        if (hotFor > 0 && !(talking && hotFor <= 60)) {
            hotFor--;
        }
        warm = Math.max(0, warm - 0.006f);
        good = Math.max(0, good - 0.08f);
        bad = Math.max(0, bad - 0.08f);
        if (near) {
            nearFor++;
        }
        if (left > 0) {
            left--;
        }
        if (shown > 0) {
            shown--;
        }
        if (noteFor > 0) {
            noteFor--;
        }
        if (thinker != null) {
            thinkFor++;
        }
        if (dark >= 0 && ++dark > 46) {
            dark = -1;
        }
    }

    @SubscribeEvent
    public static void over(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        GuiGraphics g = e.getGuiGraphics();
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        draw(g, mc.font, w, h, e.getPartialTick());
    }

    /** While something's happening, only the chat is left on the screen. */
    @SubscribeEvent
    public static void under(RenderGuiOverlayEvent.Pre e) {
        if (Stage.on() && GONE.contains(e.getOverlay().id().getPath())) {
            e.setCanceled(true);
        }
    }

    /** And that goes down to where the hotbar was, out of the way of a face. */
    @SubscribeEvent
    public static void words(net.minecraftforge.client.event.CustomizeGuiOverlayEvent.Chat e) {
        if (Stage.on() && Minecraft.getInstance().screen == null) {
            e.setPosY(e.getPosY() + 30);
        }
    }

    private static final java.util.Set<String> GONE = java.util.Set.of("hotbar", "crosshair", "player_health", "armor_level", "food_level", "air_level", "experience_bar", "item_name", "jump_bar", "mount_health", "potion_icons");

    /** What's between you and the world goes under the chat, so that there's something to read when your eyes are shut. */
    @SubscribeEvent
    public static void first(RenderGuiEvent.Pre e) {
        if (Minecraft.getInstance().player != null) {
            behind(e.getGuiGraphics(), e.getWindow().getGuiScaledWidth(), e.getWindow().getGuiScaledHeight(), e.getPartialTick());
        }
    }

    static void behind(GuiGraphics g, int w, int h, float pt) {
        float b = Mth.lerp(pt, beatO, beat), k = Mth.lerp(pt, warmO, warm);
        float rose = near ? 0.25f + heat * 0.2f + Math.min(0.2f, nearFor / 900f) + b * 0.42f : b * 0.4f;
        rose = Math.max(rose, k * 0.75f);
        Stage.Scene led = Stage.on() ? Stage.mine() : null;
        if (led != null && led.lead != null) {
            // it closes in from the edges
            float t = Mth.clamp(led.lead.tension, 0, 1);
            rose = Math.max(rose, 0.20f * t * t + (led.lead.gone > 0 ? 0.14f : 0) + b * (0.2f + 0.24f * t));
        }
        if (rose > 0.01f) {
            RenderSystem.enableBlend();
            g.setColor(1, 0.36f + 0.2f * k, 0.46f + 0.1f * k, Math.min(1, rose));
            g.blit(EDGE, 0, 0, w, h, 0, 0, 128, 128, 128, 128);
            g.setColor(1, 1, 1, 1);
        }
        lids(g, w, h, Stage.shut(pt));
        Wall.draw(g, w, h, pt);
        if (Stage.on() && !Stage.inside) {
            // the dark above and below that a film has
            g.fill(0, 0, w, h / 14, 0xE8000000);
            g.fill(0, h - h / 14, w, h, 0xE8000000);
        }
    }

    static void draw(GuiGraphics g, Font font, int w, int h, float pt) {
        float b = Mth.lerp(pt, beatO, beat);
        if (near) {
            int s = 18 + Math.round(b * 7);
            blit(g, w / 2 - s / 2, h / 14 + 20 - s / 2, s, 0, 1, 0.35f, 0.45f, 0.95f);
            centre(g, font, Component.translatable(nigh ? "slowburn.nigh" : "slowburn.near"), w / 2, h / 14 + 36, 0xFFFFDDE4);
            centre(g, font, Component.translatable(nigh ? "slowburn.nigh.back" : "slowburn.near.back"), w / 2, h / 14 + 47, 0x90FFDDE4);
        }
        if (noteFor > 4 && note != null) {
            g.drawString(font, note, w - 8 - font.width(note), h - h / 14 - 14, Math.min(255, noteFor * 12) << 24 | 0xFFDDE4, true);
        }
        Stage.Scene yours = Stage.on() ? Stage.mine() : null;
        if (yours != null && yours.lead != null) {
            yours.lead.draw(g, font, w, h, pt);
        }
        meter(g, font, w, h, pt);
        int top = h / 14 + 4;
        if (thinker != null && !near && !dancing) {
            String s = thinker + " " + ".".repeat(1 + thinkFor / 7 % 3);
            int wide = font.width(thinker + " ..."), y = Stage.on() ? top + 4 : 8;
            g.fill((w - wide) / 2 - 6, y - 5, (w + wide) / 2 + 6, y + 13, 0x901A0E16);
            g.drawString(font, s, (w - wide) / 2, y, 0xFF000000 | colour, true);
        } else if (shown > 0 && !near && !dancing) {
            int a = Math.min(255, shown * 12), wide = font.width(whose) + 6 + com.slowburn.love.Talk.HEARTS.length * 11 + (how.isEmpty() ? 0 : font.width(how) + 6), x = (w - wide) / 2, y = Stage.on() ? top + 4 : 8;
            g.fill(x - 6, y - 5, x + wide + 6, y + 13, a * 5 / 9 << 24 | 0x1A0E16);
            if (a > 8) {
                g.drawString(font, whose, x, y, a << 24 | colour, true);
                x += font.width(whose) + 6;
                for (int i = 0; i < com.slowburn.love.Talk.HEARTS.length; i++) {
                    boolean full = i < hearts;
                    blit(g, x, y - 1, 10, full ? 0 : 7, full ? 1 : 0.75f, full ? 0.3f : 0.6f, full ? 0.45f : 0.65f, a / 255f);
                    x += 11;
                }
                g.drawString(font, how, x + 6, y, a << 24 | 0xF2B8CA, true);
            }
        }
        if (dancing) {
            for (int i = 0; i < stepOf; i++) {
                g.fill(w / 2 - stepOf * 5 + i * 10, top + 38, w / 2 - stepOf * 5 + i * 10 + 7, top + 40, i < steps - 1 ? 0xFFFFD28A : i == steps - 1 ? 0xFFFFFFFF : 0x60FFFFFF);
            }
            float t = whole == 0 ? 0 : left / (float) whole;
            if (left > 0) {
                int s = 26;
                blit(g, w / 2 - s / 2, top + 4, s, 1 + dir, 1, 0.92f, 0.8f, 1);
                g.fill(w / 2 - 20, top + 33, w / 2 - 20 + Math.round(40 * t), top + 35, 0xFFFF9DB6);
            }
            if (good > 0) {
                blit(g, w / 2 - 14, top + 3 - Math.round((1 - good) * 4), 28, 0, 1, 0.5f, 0.6f, good);
            }
            if (bad > 0) {
                centre(g, font, Component.translatable("slowburn.oops"), w / 2, top + 14, (int) (bad * 255) << 24 | 0xB8B0C0);
            }
        }
        if (dark >= 0) {
            float t = dark + pt, a = Mth.clamp(Math.min(t / 9, (46 - t) / 14), 0, 1);
            g.fill(0, 0, w, h, (int) (a * 255) << 24 | 0x0B060E);
            if (a > 0.4f && !said.isEmpty()) {
                centre(g, font, Component.literal(said), w / 2, h / 2 - 4, (int) (a * 255) << 24 | 0xFFDDE4);
            }
        }
    }

    /** Your own eyelids: dark, warm, and not quite straight along the edge. */
    private static void lids(GuiGraphics g, int w, int h, float shut) {
        if (shut < 0.02f) {
            return;
        }
        int n = 40, soft = h / 6;
        for (int i = 0; i < n; i++) {
            float x = (i + 0.5f) / n * 2 - 1, k = Math.min(1.25f, shut * (1.2f + 0.55f * x * x * (1 - shut)));
            int x0 = w * i / n, x1 = w * (i + 1) / n, top = Math.round((h * 0.56f + soft) * k) - soft, low = h - Math.round((h * 0.50f + soft) * k) + soft;
            if (top > 0) {
                g.fill(x0, 0, x1, top, 0xFF17080D);
            }
            g.fillGradient(x0, top, x1, top + soft, 0xFF17080D, 0x0017080D);
            if (low < h) {
                g.fill(x0, low, x1, h, 0xFF17080D);
            }
            g.fillGradient(x0, low - soft, x1, low, 0x0017080D, 0xFF17080D);
        }
    }

    private static void centre(GuiGraphics g, Font f, Component c, int x, int y, int colour) {
        g.drawString(f, c, x - f.width(c) / 2, y, colour, true);
    }

    /** A picture from the sheet: 0 heart, 1 up, 2 right, 3 down, 4 left, 5 broken heart, 6 ring, 7 empty heart. */
    static void blit(GuiGraphics g, int x, int y, int s, int n, float r, float gr, float b, float a) {
        RenderSystem.enableBlend();
        g.setColor(r, gr, b, a);
        g.blit(ART, x, y, s, s, n % 4 * 32, n / 4 * 32, 32, 32, 128, 64);
        g.setColor(1, 1, 1, 1);
    }

    private Hud() {
    }
}

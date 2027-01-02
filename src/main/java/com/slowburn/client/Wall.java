package com.slowburn.client;

import com.slowburn.Conf;
import com.slowburn.Reg;
import com.slowburn.SlowBurn;
import com.slowburn.net.AskMsg;
import com.slowburn.person.Person;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenshotEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import java.time.LocalTime;

/**
 * There's a pane of glass between you and them, and here they reach through it: a kiss that lands on you, somebody to breathe with, and
 * the few things about your side that they can notice. Those are the clock, and the keys that you press in the game. Nothing else is
 * looked at, and none of it goes anywhere.
 */
@Mod.EventBusSubscriber(modid = SlowBurn.ID, value = Dist.CLIENT)
public final class Wall {
    static boolean on() {
        return Conf.WALL.get();
    }

    // ------------------------------------------------------------------ a kiss that you can feel

    /**
     * A slow one goes at the speed of somebody who's breathing quietly: anybody who's near enough falls in with that after a while, without
     * thinking about it. It lands as they breathe out, so that it's your own warm breath that goes over your own lips just then.
     * When it first lands, how long a breath is, when they breathe in again, and when your eyes are shut.
     */
    static final int FIRST = 170, EACH = 80, AGAIN = 50, DARK = 396, OPEN = 640;

    /** How far up a chest is, from 0 to 1. */
    static float chest(float t) {
        float u = ((t - FIRST) % EACH + EACH) % EACH;
        return u < AGAIN ? 0.5f + 0.5f * Mth.cos(Mth.PI * u / AGAIN) : 0.5f - 0.5f * Mth.cos(Mth.PI * (u - AGAIN) / (EACH - AGAIN));
    }

    /** How much their lips press on yours: it comes up in half a second, stays for a second and a half, and goes away as slowly as it came. */
    static float press(float t) {
        if (t < FIRST || t > OPEN) {
            return 0;
        }
        float u = (t - FIRST) % EACH, k = Mth.clamp(Math.min(u / 11, (58 - u) / 18), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** The same thing in any kiss: in the others it comes and goes as their lips do. And in all of them, it's half up to you. */
    static float press(Stage.Scene s, float t) {
        if (s.lead != null) {
            return s.lead.warm();
        }
        float near = Mth.clamp((s.clip.at(0, Pose.PUCKER, Math.min(t, s.clip.ticks)) - 0.6f) / 0.4f, 0, 1), you = Stage.given(s) * near * (Stage.given(s) > 0 ? 2.6f : 1.5f);
        // they never do quite all of it: the last quarter is yours
        return Mth.clamp((s.name.equals("kiss.slow") ? press(t) : theirs(near, t)) * 0.76f + you, 0, 1);
    }

    private static float theirs(float near, float t) {
        float k = Mth.clamp((Live.parts(t, true) - 0.55f) / 0.35f, 0, 1);
        return near * k * k * (3 - 2 * k);
    }

    private static float pressed, held;
    private static int breathed, parted;
    private static boolean side;

    /** What it does to you, at the moment when it lands and at the moment when it lets go. */
    private static void kissed(Stage.Scene s) {
        float k = press(s, s.age);
        boolean slow = s.name.equals("kiss.slow");
        breathed++;
        parted++;
        if (k > 0.6f && pressed <= 0.6f) {
            beat(0.9f, 0.3f);
        } else if (k > 0.6f && s.age % 24 == 0) {
            beat(0.3f + 0.3f * k, 0.08f + 0.18f * k);
        }
        float near = Mth.clamp(s.clip.at(0, Pose.PUCKER, Math.min(s.age, s.clip.ticks)), 0, 1);
        if ((k < 0.4f && pressed >= 0.4f || near < 0.6f && held >= 0.6f) && parted > 16) {
            // lips that have to let go of each other
            parted = 0;
            sound(Reg.KISS.get(), 0.94f + 0.12f * (float) Math.random(), slow ? 0.85f : 0.75f);
        }
        held = near;
        if (!slow && k < 0.4f && pressed >= 0.4f && breathed > 34) {
            breathed = 0;
            // they've only gone as far as a breath
            side = !side;
            sound(side ? who(Reg.NEAR_LEFT, Reg.HIS_LEFT) : who(Reg.NEAR_RIGHT, Reg.HIS_RIGHT), 1, 0.65f);
        }
        pressed = k;
    }

    // ------------------------------------------------------------------ somebody to breathe with

    /** Four seconds in, and five seconds out. */
    static final int IN = 80, BREATH = 180;

    /** How full their lungs are. */
    static float breath(float t) {
        float u = t % BREATH;
        return u < IN ? 0.5f - 0.5f * Mth.cos(Mth.PI * u / IN) : 0.5f + 0.5f * Mth.cos(Mth.PI * (u - IN) / (BREATH - IN));
    }

    // ------------------------------------------------------------------ every tick

    private static String title = "";
    private static boolean quiet;
    private static int next;

    /** Everybody breathes like themselves. */
    private static boolean his;

    private static SoundEvent who(RegistryObject<SoundEvent> her, RegistryObject<SoundEvent> him) {
        return (his ? him : her).get();
    }

    /** One that goes on for a while, and has to stop when they do. */
    private static SoundInstance going;
    private static String during = "";

    static void sound(SoundEvent e, float pitch, float loud) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, loud));
    }

    private static void sound(SoundEvent e, float loud, Stage.Scene s) {
        hush();
        going = SimpleSoundInstance.forUI(e, 1, loud);
        during = s.name;
        Minecraft.getInstance().getSoundManager().play(going);
    }

    private static void hush() {
        if (going != null) {
            Minecraft.getInstance().getSoundManager().stop(going);
            going = null;
        }
    }

    /** Whether it's a time for listening to somebody breathe. */
    static boolean quiet() {
        return quiet;
    }

    /**
     * What a pair of earphones can do: every one of these comes from a place, a few inches from your head. Their fingers by your left ear,
     * their breath across your face, their hands in your hair.
     */
    private static void around(Stage.Scene s, int t) {
        switch (s.name) {
            case "kiss.slow" -> {
                switch (t) {
                    case 3 -> sound(Reg.CLOSER.get(), 1, 0.8f);
                    case 26 -> sound(Reg.TOUCH.get(), 1, 0.9f);
                    case 300 -> sound(who(Reg.CROSS, Reg.HIS_CROSS), 1, 0.85f);
                    case 336 -> sound(Reg.HAIR.get(), 1, 0.8f);
                    // while your eyes are shut
                    case 410 -> sound(Reg.FINGERS.get(), 0.95f, s);
                    default -> {
                    }
                }
            }
            case "kiss.deep" -> {
                switch (t) {
                    case 3 -> sound(Reg.CLOSER.get(), 1, 0.7f);
                    case 206 -> sound(Reg.HAIR.get(), 1, 0.7f);
                    case 424 -> sound(Reg.FINGERS.get(), 0.7f, s);
                    default -> {
                    }
                }
            }
            case "kiss.first", "kiss.rain", "kiss.goodnight" -> {
                if (t == 3) {
                    sound(Reg.CLOSER.get(), 1, 0.7f);
                } else if (t == (s.name.equals("kiss.goodnight") ? 152 : 38)) {
                    sound(Reg.TOUCH.get(), 1, 0.8f);
                }
            }
            case "hug.held", "hug", "hug.long" -> {
                if (t == 2) {
                    sound(Reg.ROUND.get(), 1, 0.85f);
                } else if (!s.name.equals("hug") && t > 100 && t % 360 == 200) {
                    sound(Reg.RUB.get(), 0.8f, s);
                }
            }
            default -> {
            }
        }
    }

    static void tick(Minecraft mc, Stage.Scene s) {
        quiet = s != null && (s.name.equals("almost") || s.name.equals("hug.held") || s.name.startsWith("kiss") || s.name.equals("glass"));
        title(mc, s);
        if (quiet && s.age < 3) {
            // the game's own music can wait
            mc.getMusicManager().stopPlaying();
        }
        if (s == null || !s.name.equals(during)) {
            hush();
        }
        if (s == null) {
            pressed = held = 0;
            return;
        }
        int t = s.age;
        his = mc.level.getEntity(mc.player != null && s.a == mc.player.getId() ? s.b : s.a) instanceof Person p && !p.who().her;
        around(s, t);
        if (s.lead != null) {
            // they breathe, whatever you do
            int pace = s.lead.airless() ? 24 : s.lead.gone > 0 ? 44 : 92, u = t % pace * 92 / pace, step = 92 / pace + 1;
            if (u >= 20 && u < 20 + step) {
                sound(who(Reg.NEAR_IN, Reg.HIS_NEAR_IN), 1, 0.6f);
            } else if (u >= 50 && u < 50 + step) {
                side = !side;
                sound(side ? who(Reg.NEAR_LEFT, Reg.HIS_LEFT) : who(Reg.NEAR_RIGHT, Reg.HIS_RIGHT), 1, 0.7f);
            }
            // your heart knows it first
            int quick = s.lead.gone > 0 ? 8 : Math.round(22 - 11 * s.lead.tension);
            if ((s.lead.warm() > 0.4f || s.lead.gone > 30) && t >= next || next - t > 60) {
                next = t + quick;
                beat(0.3f + 0.3f * s.lead.warm() + 0.25f * s.lead.tension, 0.14f + 0.07f * s.lead.tension);
            }
        } else if (s.name.equals("almost")) {
            // there's nothing to hear but the two of you, trying not to breathe too fast
            int u = t % 62;
            if (u == 8) {
                sound(who(Reg.NEAR_IN, Reg.HIS_NEAR_IN), 1, 0.75f);
            } else if (u == 38) {
                side = !side;
                sound(side ? who(Reg.NEAR_LEFT, Reg.HIS_LEFT) : who(Reg.NEAR_RIGHT, Reg.HIS_RIGHT), 1, 0.6f);
            }
        } else if (Stage.kiss(s) && !s.name.equals("kiss.forehead")) {
            if (s.name.equals("kiss.slow") && t > 4) {
                int u = ((t - FIRST) % EACH + EACH) % EACH;
                if (u == 0) {
                    // on one of your cheeks, and after they've turned their head, on the other
                    sound(t < FIRST + 2 * EACH ? who(Reg.NEAR_RIGHT, Reg.HIS_RIGHT) : who(Reg.NEAR_LEFT, Reg.HIS_LEFT), 0.94f, 0.95f);
                } else if (u == AGAIN && t < OPEN) {
                    sound(who(Reg.NEAR_IN, Reg.HIS_NEAR_IN), 1, 0.8f);
                }
            }
            kissed(s);
        } else if (s.name.equals("hug.held")) {
            int u = t % BREATH;
            if (u == 1) {
                sound(who(Reg.BREATH_IN, Reg.HIS_IN), 1, 0.8f);
            } else if (u == IN) {
                sound(who(Reg.BREATH_OUT, Reg.HIS_OUT), 1, 0.9f);
            }
            // your heart finds out that there's no hurry
            if (t == 1 || t >= next || next - t > 60) {
                next = t + 17 + Math.min(11, t / 45);
                beat(0.35f, 0.32f - Math.min(0.1f, t * 0.0002f));
            }
        } else if (s.name.equals("glass") && t % 26 == 0) {
            beat(0.4f, 0.28f);
        }
    }

    static void beat(float seen, float heard) {
        Hud.beat = Math.max(Hud.beat, seen);
        sound(Reg.HEART.get(), 0.95f, heard);
    }

    /** Even the window says so. */
    private static void title(Minecraft mc, Stage.Scene s) {
        String want = "";
        if (s != null && on()) {
            Entity e = mc.level.getEntity(mc.player != null && s.a == mc.player.getId() ? s.b : s.a);
            String who = e instanceof Person p ? p.who().first() : e == null ? "" : e.getName().getString();
            String key = s.name.equals("almost") ? "almost" : s.name.startsWith("kiss") ? "kiss" : s.name.startsWith("hug") || s.name.equals("sleep") ? "hold" : s.name.startsWith("dance") ? "dance" : s.name.equals("glass") ? "glass" : s.name.equals("hands") ? "hands" : "";
            want = key.isEmpty() || who.isEmpty() ? "" : Component.translatable("slowburn.title." + key, who).getString();
        }
        if (!want.equals(title)) {
            title = want;
            if (want.isEmpty()) {
                mc.updateTitle();
            } else {
                mc.getWindow().setTitle(want);
            }
        }
    }

    /** The world goes on without the two of you for a while. Anything that would hurt you can still be heard. */
    @SubscribeEvent
    public static void hush(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (!quiet || s == null) {
            return;
        }
        switch (s.getSource()) {
            case WEATHER, BLOCKS, NEUTRAL, AMBIENT, MUSIC -> e.setSound(null);
            default -> {
            }
        }
    }

    static void forget() {
        quiet = false;
        hush();
        if (!title.isEmpty()) {
            title = "";
            Minecraft.getInstance().updateTitle();
        }
    }

    // ------------------------------------------------------------------ what's laid over the screen

    static void draw(GuiGraphics g, int w, int h, float pt) {
        Stage.Scene s = Stage.on() ? Stage.mine() : null;
        if (s == null) {
            return;
        }
        float t = s.age + pt;
        if (Stage.kiss(s) && !s.name.equals("kiss.forehead")) {
            float k = press(s, t), dark = Mth.clamp(Stage.shut(pt), 0, 1);
            if (k > 0.01f && Stage.inside) {
                // it comes from below, because that's where your mouth is; and it comes through your eyelids when they're shut
                int a = (int) (255 * k * Mth.lerp(dark, 0.40f, 0.72f)), top = (int) (h * Mth.lerp(dark, 0.42f, 0.05f));
                g.fillGradient(0, top, w, h, 0x00FF8E78, a << 24 | 0xFF8E78);
            }
        } else if (s.name.equals("hug.held")) {
            glow(g, w, h, 0.05f + 0.13f * breath(t));
        } else if (s.name.equals("glass")) {
            // a little breath on the pane
            g.fillGradient(0, 0, w, h / 3, (int) (40 + 14 * Mth.sin(t * 0.06f)) << 24 | 0xFFFFFF, 0x00FFFFFF);
            g.fillGradient(0, h * 2 / 3, w, h, 0x00FFFFFF, (int) (34 + 12 * Mth.sin(t * 0.06f + 1)) << 24 | 0xFFFFFF);
        }
    }

    private static void glow(GuiGraphics g, int w, int h, float k) {
        int a = (int) (Mth.clamp(k, 0, 0.75f) * 255);
        g.fillGradient(0, 0, w, h / 2, a / 3 << 24 | 0xFF8A70, a << 24 | 0xFF9C82);
        g.fillGradient(0, h / 2, w, h, a << 24 | 0xFF9C82, a / 3 << 24 | 0xFF8A70);
    }

    // ------------------------------------------------------------------ what they notice

    public static final int PHOTO = 0, BACK = 1, LATE = 2, NUMBERS = 3, STILL = 4;
    /** Once each, and never two of them close together: anybody who remarks on everything is hard to live with. */
    private static final boolean[] SAID = new boolean[5];
    private static long last, paused, tried;
    private static int still, been;
    private static float turned;

    /** Something's happened on your side. Whoever's near enough, and knows you well enough, may have something to say about it. */
    private static void notice(int what) {
        long now = System.currentTimeMillis();
        if (on() && !SAID[what] && now - last > 150000 && now - tried > 4000 && Minecraft.getInstance().player != null) {
            tried = now;
            Keys.ask(AskMsg.NOTICE, what);
        }
    }

    /** They did. */
    static void said(int what) {
        SAID[Mth.clamp(what, 0, 4)] = true;
        last = System.currentTimeMillis();
    }

    static void arrive() {
        java.util.Arrays.fill(SAID, false);
        last = System.currentTimeMillis() - 90000;
        paused = 0;
        still = been = 0;
    }

    /** Twenty times a second, even when the game is standing still. */
    static void watch(Minecraft mc) {
        if (mc.isPaused()) {
            if (paused == 0) {
                paused = System.currentTimeMillis();
            }
            return;
        }
        if (paused != 0) {
            if (System.currentTimeMillis() - paused > 60000) {
                notice(BACK);
            }
            paused = 0;
        }
        if (++been % 1200 == 0 && LocalTime.now().getHour() < 5) {
            notice(LATE);
        }
        if (mc.options.renderDebug && been % 40 == 0) {
            notice(NUMBERS);
        }
        float to = mc.player.getYRot() + mc.player.getXRot();
        still = to == turned && mc.screen == null && !Stage.on() && mc.player.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4 ? still + 1 : 0;
        turned = to;
        if (still > 2400 && still % 200 == 0) {
            notice(STILL);
        }
    }

    @SubscribeEvent
    public static void photo(ScreenshotEvent e) {
        notice(PHOTO);
    }

    /** A line with your own time in it. It's filled in here, so that nobody else ever has to know what time it is where you are. */
    static void clock(CompoundTag t) {
        Component c = Component.Serializer.fromJson(t.getString("line").replace("{clock}", time(LocalTime.now())));
        if (c != null) {
            Minecraft.getInstance().gui.getChat().addMessage(c);
        }
    }

    private static final String[] HOURS = { "twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven" };

    static String time(LocalTime now) {
        int h = now.getHour(), m = now.getMinute();
        String hour = HOURS[h % 12], then = HOURS[(h + 1) % 12];
        String s = m < 3 ? hour + " o'clock" : m < 12 ? "just gone " + hour : m < 22 ? "about a quarter past " + hour : m < 38 ? "about half past " + hour : m < 52 ? "about a quarter to " + then : "nearly " + then;
        return s + (h < 12 ? " in the morning" : h < 17 ? " in the afternoon" : h < 21 ? " in the evening" : " at night");
    }

    private Wall() {
    }
}

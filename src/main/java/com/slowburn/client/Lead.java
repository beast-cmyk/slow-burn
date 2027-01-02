package com.slowburn.client;

import com.slowburn.Reg;
import com.slowburn.net.AskMsg;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A kiss that's yours: where it goes, how close you are, what your lips do and where your hands are. They aren't a doll, though. They
 * kiss you back in their own time, and turn a cheek to your mouth or to your hand, and come after you when you draw away.
 */
final class Lead {
    /** Where on their face your mouth is, counted from theirs; how far off it is; how your head is tilted; how far your lips have closed, and theirs. */
    static final int X = 0, Y = 1, GAP = 2, TILT = 3, LIPS = 4, THEIRS = 5;
    /** For each hand: how far round their head it is, from the cheek to the back; how high; whether it's there at all; whether it's holding on. */
    static final int ROUND = 6, HIGH = 7, THERE = 8, GRIP = 9, HAND = 4;
    /** Which way each hand is moving, as it's felt by hair; and how far they've opened their eyes. */
    static final int DRAG = 14, EYES = 18;
    /** How far you've both gone up or down together, how they've tilted their own head, whether they're staying where they are, how much the two of you rock from foot to foot, and where in it you are. */
    static final int NOD = 19, HERS = 20, STAY = 21, SWAY = 22, BEAT = 23;
    /** How hard they've got hold of your collar, how little either of you is thinking about it any more, and how far your foreheads rest on each other. */
    static final int GRAB = 24, GONE = 25, BROWS = 26;
    /** How far they've got your face in both their hands, and how far everybody's knees have given way. */
    static final int FACE = 27, SINK = 28, N = 29;
    /** Whether only you move, or both of you, mouth on mouth. It's remembered from one kiss to the next. */
    static boolean together;
    /** How quickly the two of you are turning round. */
    float turning;

    private final float[] to = new float[N], is = new float[N], was = new float[N];
    private float lastX, lastY, moved;
    private int age, still, turn, place = -1, closed, lent, asked, hung, there, quiet = 99;
    private final int[] hand = { -1, -1 };
    private boolean first = true, kissing, theirs, grip;
    private final int[] rest = new int[2];
    private final Stroke[] strokes = new Stroke[2];

    /** When somebody last asked for a kiss that nobody's careful in. */
    private static long eager;

    static void eager() {
        eager = System.currentTimeMillis();
    }

    /** How near they are to the moment when they stop holding back, and how long ago that was; how often it's happened in this kiss. */
    float tension;
    int gone;
    private int storms, back;
    private float side = 1;
    /** When they only look at you; when they pull you in; when there's no air left; when that doesn't matter; and when it's over. */
    private static final int PULL = 22, AIR = 236, MORE = 292, AIR_TOO = 446, AGAIN = 490, CALM = 738;
    static final int RETURN = 15, AIRLESS = 16, ONCE_MORE = 17, AFTER = 18, LET_GO = 19, WILDLY = 20, KNEES = 21, NOT_ENOUGH = 22;

    /** From nothing, a few inches away; or out of a kiss that was going on already. */
    Lead(boolean near) {
        this.to[GAP] = near ? 0.05f : 2.6f;
        this.to[TILT] = this.to[HERS] = 0.8f;
        this.to[STAY] = together ? 0 : 1;
        this.to[SWAY] = together ? 0.6f : 0;
        this.to[EYES] = near ? 0 : 1;
        for (int h = 0; h < 2; h++) {
            this.to[ROUND + h * HAND] = 0.16f;
            this.to[HIGH + h * HAND] = 0.33f;
        }
        if (eager > 0 && System.currentTimeMillis() - eager < 4000) {
            this.tension = 0.6f;
            // there isn't much patience left in either of you
            this.to[GAP] = Math.min(this.to[GAP], 0.8f);
        }
        System.arraycopy(this.to, 0, this.is, 0, N);
        this.is[SWAY] = 0;
        System.arraycopy(this.is, 0, this.was, 0, N);
    }

    float[] at(float pt) {
        float[] o = new float[N];
        for (int i = 0; i < N; i++) {
            o[i] = Mth.lerp(pt, this.was[i], this.is[i]);
        }
        return o;
    }

    /** Whether your mouth is on them, from 0 to 1. */
    static float on(float[] l) {
        float k = Mth.clamp(1 - l[GAP] / 0.5f, 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Whether it's on their lips, from 0 to 1. */
    static float lips(float[] l) {
        float k = Mth.clamp(1.35f - (float) Math.sqrt(l[X] * l[X] * 0.8f + l[Y] * l[Y] * 1.4f), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** How much of a kiss there is at this moment. */
    float warm() {
        return on(this.is) * Mth.clamp(0.62f * this.is[LIPS] + 0.5f * this.is[THEIRS] * lips(this.is), 0, 1);
    }

    /** Places that a mouth finds by itself when it's nearly there: lips, their corners, cheeks, the nose, the forehead, eyelids, the chin. */
    private static final float[][] SPOTS = { { 0, 0, 0 }, { 0.95f, 0.02f, 1 }, { -0.95f, 0.02f, 1 }, { 2.15f, 0.9f, 2 }, { -2.15f, 0.9f, 2 }, { 0, 1.15f, 3 }, { 0, 4.7f, 4 }, { 1.25f, 2.75f, 5 }, { -1.25f, 2.75f, 5 }, { 0, -1.05f, 6 } };
    static final int LIPS_ = 0, CHEEK = 2, FACE_ = 7, EAR = 8, HAIR = 9, BACK = 10, HOLD = 11, AWAY = 12, CHIN = 13, ALMOST = 14;

    void tick(Minecraft mc) {
        float dx = this.first ? 0 : Mth.wrapDegrees(mc.player.getYRot() - this.lastX), dy = this.first ? 0 : mc.player.getXRot() - this.lastY;
        if (this.first) {
            this.lastX = mc.player.getYRot();
            this.lastY = Mth.clamp(mc.player.getXRot(), -30, 30);
            this.first = false;
        }
        // your own head stays where it is, so there's always room for your hand to go on
        mc.player.setYRot(this.lastX);
        mc.player.setXRot(this.lastY);
        if (Math.abs(dx) > 60) {
            dx = dy = 0;
        }
        boolean free = mc.screen == null, right = free && mc.options.keyShift.isDown(), left = free && !right && mc.options.keySprint.isDown();
        go(dx, dy, free && mc.options.keyAttack.isDown(), free && mc.options.keyUse.isDown(), right ? 0 : left ? 1 : -1, free ? axis(mc.options.keyUp.isDown(), mc.options.keyDown.isDown()) : 0, free ? axis(mc.options.keyRight.isDown(), mc.options.keyLeft.isDown()) : 0);
    }

    /** Your own feet have turned as well. */
    void round(Minecraft mc, float by) {
        this.lastX += by;
        mc.player.setYRot(mc.player.getYRot() + by);
    }

    private static int axis(boolean more, boolean less) {
        return (more ? 1 : 0) - (less ? 1 : 0);
    }

    /** One moment of it: how far your hand has slid, what's held down, which hand it's for, closer or back, and which way to tilt. */
    void go(float dx, float dy, boolean click, boolean other, int hand, int closer, int tilt) {
        System.arraycopy(this.is, 0, this.was, 0, N);
        this.age++;
        float slid = (float) Math.sqrt(dx * dx + dy * dy);
        this.still = slid > 0.15f || click || other || closer != 0 || hand >= 0 ? 0 : this.still + 1;
        this.moved = Math.max(slid > 0.15f ? 1 : 0, this.moved - 0.04f);
        float[] t = this.to;
        if (hand >= 0) {
            int o = hand * HAND;
            // the right hand is on the left side of their face, which is on your right
            float out = (hand == 0 ? 1 : -1) * dx;
            if (t[THERE + o] == 0) {
                t[THERE + o] = 1;
            }
            t[ROUND + o] = Mth.clamp(t[ROUND + o] + out * 0.011f, 0, 1);
            t[HIGH + o] = Mth.clamp(t[HIGH + o] - dy * 0.011f, -0.3f, 1);
            // down past the chin, and it lets go of them
            if (t[HIGH + o] < -0.22f) {
                t[THERE + o] = 0;
                t[HIGH + o] = 0.1f;
                this.hand[hand] = -1;
            } else if (slid < 0.15f) {
                t[HIGH + o] = Math.max(t[HIGH + o], 0);
            }
            t[GRIP + o] = click ? 1 : 0;
            click = false;
        } else {
            // sliding goes across their face, and it's slower where there's something to stay for
            float k = 0.085f * (click ? 0.45f : 1);
            if (together) {
                // wherever you go, they come along, and their lips stay on yours
                t[X] *= 0.8f;
                t[Y] *= 0.8f;
                this.turning += (Mth.clamp(dx * 0.55f, -7, 7) - this.turning) * 0.35f;
                t[TILT] = Mth.clamp(t[TILT] + dx * 0.014f, -1, 1);
                t[NOD] = Mth.clamp(t[NOD] * 0.985f - dy * 0.045f, -1, 1);
                dx = dy = 0;
            }
            t[X] = Mth.clamp(t[X] + dx * k, -2.7f, 2.7f);
            t[Y] = Mth.clamp(t[Y] - dy * k, -1.3f, 5.4f);
            if (slid < 0.3f) {
                float[] s = spot(t[X], t[Y]);
                float d = (float) Math.sqrt((s[0] - t[X]) * (s[0] - t[X]) + (s[1] - t[Y]) * (s[1] - t[Y]));
                if (d < 1.1f) {
                    t[X] += (s[0] - t[X]) * 0.09f;
                    t[Y] += (s[1] - t[Y]) * 0.09f;
                }
            }
        }
        if (!together || hand >= 0) {
            this.turning *= 0.7f;
        }
        for (int h = 0; h < 2; h++) {
            if (hand != h) {
                t[GRIP + h * HAND] *= 0.8f;
                t[HIGH + h * HAND] = Math.max(t[HIGH + h * HAND], 0);
            }
        }
        // the lightest click is a whole kiss, however far there is to go for it
        if (click) {
            this.lent = hand >= 0 ? 0 : 1;
        } else if (this.lent > 0 && hand < 0 && closer >= 0 && this.lent < 40) {
            this.lent = on(this.is) > 0.85f && this.is[LIPS] > 0.85f ? 0 : this.lent + 1;
            click = this.lent > 0;
        } else {
            this.lent = 0;
        }
        // closer, or back. A kiss gets there by itself
        if (together) {
            if (t[GAP] < 0.5f) {
                // there's no getting away from them like this. You rock them in your arms instead, more or less
                t[SWAY] = Mth.clamp(t[SWAY] + closer * 0.022f, 0, 1);
                closer = 0;
            }
        } else {
            t[SWAY] *= 0.92f;
            t[NOD] *= 0.9f;
        }
        float gap = t[GAP] - closer * 0.16f;
        if (click || other) {
            gap = Math.min(gap, 0) * 0.5f + Math.max(0, gap - 0.45f);
        } else if (this.still > 90 && gap > 0.16f && gap < 3.6f) {
            // you've drawn away, and you're waiting. They come to you
            gap = Math.max(0.16f, gap - 0.045f);
            t[X] *= 0.96f;
            t[Y] *= 0.96f;
        } else if (closer == 0 && gap < 0.16f) {
            gap += (0.16f - gap) * 0.08f;
        }
        t[GAP] = Mth.clamp(gap, closer > 0 ? -0.12f : 0, 5);
        t[TILT] = Mth.clamp(t[TILT] + tilt * 0.09f, -1, 1);
        t[HERS] = together ? t[HERS] + (t[TILT] - t[HERS]) * 0.25f : Math.abs(t[HERS]) < 0.5f ? t[HERS] + 0.05f : t[HERS];
        if (together && t[STAY] > 0.5f) {
            // as soon as the two of you move as one, you do
            t[SWAY] = 0.6f;
        }
        t[STAY] = together ? 0 : 1;
        // the more of it there is, the slower it goes
        t[BEAT] += Mth.TWO_PI / (Pair.BEAT - 8 + 14 * this.is[SWAY]);
        t[LIPS] = click ? 1 : 0;
        lead(click, other);
        storm(closer, tilt);
        // how quickly each of them gets there
        for (int i = 0; i < N; i++) {
            float q = switch (i) {
                case X, Y -> 0.34f;
                case GAP -> this.gone >= PULL ? 0.34f : 0.20f;
                case GRAB -> 0.20f;
                case FACE -> 0.17f;
                case SINK -> 0.24f;
                case BROWS -> 0.16f;
                case GONE -> 0.12f;
                case TILT, HERS -> 0.16f;
                case NOD -> 0.14f;
                case SWAY -> 0.06f;
                case BEAT -> 1;
                case STAY -> 0.1f;
                case LIPS -> click ? 0.30f : 0.42f;
                case THEIRS -> 0.24f;
                case EYES -> 0.12f;
                default -> i >= DRAG ? 0.5f : (i - ROUND) % HAND == 2 ? 0.13f : 0.30f;
            };
            this.is[i] += (t[i] - this.is[i]) * q;
        }
        for (int h = 0; h < 2; h++) {
            int o = h * HAND;
            float k = this.is[THERE + o];
            t[DRAG + h * 2] = Mth.clamp((this.is[ROUND + o] - this.was[ROUND + o]) * 26 * k, -1, 1);
            t[DRAG + h * 2 + 1] = Mth.clamp((this.is[HIGH + o] - this.was[HIGH + o]) * 26 * k, -1, 1);
        }
        tell();
        sounds();
        if (this.still == 400 && t[GAP] >= 3.6f) {
            // you've let go of them a while ago
            Keys.ask(AskMsg.NEXT, 0);
        }
    }

    /**
     * A kiss that goes on for long enough gets to where neither of you is holding back any more, and quicker with a hand in their hair.
     * First they stop, and look at you. Then they've got you by the collar. It stays a kiss; it's only that nobody's in charge of it.
     */
    private void storm(int closer, int tilt) {
        float[] t = this.to;
        float near = on(this.is) * lips(this.is);
        if (this.gone == 0) {
            float hands = (this.is[THERE] + this.is[THERE + HAND]) / 2;
            if (near > 0.5f && warm() > 0.3f) {
                this.tension += (1 + 0.7f * hands + 0.3f * this.is[SWAY] + 0.7f * Hud.hot()) * (this.storms > 0 ? 0.55f : 1) / 330;
            } else if (this.is[GAP] < 1.3f && lips(this.is) > 0.4f) {
                // a breath away is nearly as bad
                this.tension += this.tension < 0.85f ? 1 / 700f : 0;
            } else {
                this.tension = Math.max(0, this.tension - 1 / 260f);
            }
            t[GRAB] = 0;
            t[GONE] *= 0.97f;
            if (this.tension >= 1 && near > 0.5f) {
                this.tension = 1;
                this.gone = 1;
                this.back = 0;
                this.side = t[TILT] < 0 ? -1 : 1;
                Keys.ask(AskMsg.TOUCH, RETURN);
            }
            return;
        }
        int g = this.gone++;
        // and still, whoever draws back is let go of at once
        this.back = closer < 0 ? this.back + 1 : 0;
        if (this.back > 8) {
            calm(0.3f);
            t[GAP] = Math.max(t[GAP], 0.9f);
            Keys.ask(AskMsg.TOUCH, LET_GO);
            return;
        }
        t[X] *= 0.75f;
        t[Y] *= 0.75f;
        t[BROWS] = airless() ? 1 : 0;
        t[SINK] = 0;
        if (g < PULL) {
            // everything stops
            t[GAP] = 0.42f;
            t[LIPS] = t[THEIRS] = 0;
            t[EYES] = 0.75f;
            t[GRAB] = g > 12 ? 1 : 0;
            t[SWAY] *= 0.9f;
            if (g == 7) {
                Wall.beat(1, 0.55f);
            }
        } else if (g < AIR || g >= MORE && g < AIR_TOO) {
            wild(g < AIR ? g - PULL : g - MORE, g < AIR, tilt);
        } else if (g >= AGAIN && g < CALM) {
            deep(g - AGAIN, tilt);
        } else if (g < CALM) {
            // there's no air left. Foreheads together, and nobody lets go
            boolean first = g < MORE;
            int u = g - (first ? AIR : AIR_TOO);
            t[GAP] = 0.5f;
            t[LIPS] = t[THEIRS] = 0;
            t[EYES] = u < 26 ? 0.1f : 0.6f;
            t[NOD] = 0;
            t[GRAB] = 0;
            t[FACE] = first ? 0 : 1;
            t[GONE] = first ? 0.9f : 0;
            t[HERS] = 0.15f * this.side;
            if (tilt == 0) {
                t[TILT] += (0.15f * this.side - t[TILT]) * 0.15f;
            }
            if (u == 6) {
                Keys.ask(AskMsg.TOUCH, first ? AIRLESS : NOT_ENOUGH);
            }
        } else {
            calm(0.2f);
            t[GAP] = 0.2f;
            Keys.ask(AskMsg.TOUCH, AFTER);
        }
    }

    /** How long each of them lasts, and how long you're apart for after it; and whether your heads have changed sides by the next. Nobody's counting. */
    private static final int[][] WILD = { { 29, 4, 0 }, { 9, 3, 0 }, { 8, 7, 1 }, { 25, 4, 0 }, { 7, 3, 0 }, { 8, 3, 0 }, { 33, 7, 1 }, { 10, 3, 0 }, { 14, 7, 1 }, { 30, 4, 0 }, { 6, 3, 0 } };

    /** As if somebody had said that there's only a minute left. */
    private void wild(int u, boolean first, int tilt) {
        float[] t = this.to;
        // it starts somewhere else the second time, and it's quicker
        int k = first ? 0 : 4, at = first ? u : u + u / 7;
        while (at >= WILD[k][0] + WILD[k][1]) {
            at -= WILD[k][0] + WILD[k][1];
            k = (k + 1) % WILD.length;
        }
        int off = at - WILD[k][0];
        boolean on = off < 0, turns = WILD[k][2] == 1;
        if (turns && off == 0) {
            this.side = -this.side;
        }
        float press = on ? 0.5f + 0.5f * Mth.sin(Math.min(1, at / 7f) * Mth.HALF_PI) : 0;
        t[THEIRS] = on ? 1 : 0.2f;
        t[LIPS] = on ? 1 : Math.min(t[LIPS], 0.35f);
        t[GAP] = on ? -0.07f - 0.06f * press : turns ? 0.13f : 0.05f;
        t[HERS] = (0.82f + 0.1f * Mth.sin(u * 0.19f)) * this.side;
        if (tilt == 0) {
            t[TILT] += (0.86f * this.side - t[TILT]) * 0.3f;
        }
        t[NOD] = 0.42f * Mth.sin(u * 0.21f) + 0.2f * Mth.sin(u * 0.083f + 1);
        // their hands can't make up their minds: your collar, your face, your hair; anything, as long as it's you
        int held = first ? u < 52 ? 0 : u < 104 ? 1 : u < 172 ? 2 : 1 : u < 34 ? 0 : u < 104 ? 2 : 1;
        t[GRAB] = held == 0 ? 1 : 0;
        t[FACE] = held == 1 ? 1 : 0;
        t[GONE] = held == 2 ? 1 : 0;
        t[EYES] = 0;
        t[SWAY] += ((first ? 0.45f : 0.6f) - t[SWAY]) * 0.06f;
        // and nobody's knees are made for this
        t[SINK] = first && u >= 126 && u < 142 || !first && u >= 88 && u < 102 ? 1 : 0;
        if (u == 1) {
            Wall.beat(1, 0.6f);
            if (!first) {
                Keys.ask(AskMsg.TOUCH, ONCE_MORE);
            }
        } else if (first && u == 64) {
            Keys.ask(AskMsg.TOUCH, WILDLY);
        } else if (first && u == 134) {
            Keys.ask(AskMsg.TOUCH, KNEES);
        }
    }

    /** And then it's slow, and that's the worst of all. */
    private void deep(int u, int tilt) {
        float[] t = this.to;
        int k = u % 62, n = u / 62;
        boolean on = k < 54;
        if (k == 54 && n % 2 == 1) {
            this.side = -this.side;
        }
        t[THEIRS] = on ? 1 : 0.25f;
        t[LIPS] = on ? 1 : Math.min(t[LIPS], 0.4f);
        t[GAP] = on ? -0.10f - 0.03f * Mth.sin(Mth.PI * k / 54) : 0.08f;
        t[HERS] = 0.9f * this.side;
        if (tilt == 0) {
            t[TILT] += (0.88f * this.side - t[TILT]) * 0.2f;
        }
        t[NOD] = 0.22f * Mth.sin(u * 0.08f);
        t[GRAB] = 0;
        t[FACE] = u < 70 ? 1 : 0;
        t[GONE] = u < 70 ? 0 : 1;
        t[EYES] = 0;
        t[SWAY] += (0.9f - t[SWAY]) * 0.05f;
        t[SINK] = u >= 96 && u < 112 ? 0.7f : 0;
        if (u == 1) {
            Wall.beat(1, 0.6f);
        }
    }

    private void calm(float left) {
        this.gone = 0;
        this.storms++;
        this.tension = left;
        this.to[GRAB] = this.to[FACE] = this.to[SINK] = this.to[BROWS] = 0;
        this.to[NOD] *= 0.3f;
        this.to[GONE] = 0.75f;
    }

    /** Whether you're both out of breath. */
    boolean airless() {
        return this.gone >= AIR && this.gone < MORE || this.gone >= AIR_TOO && this.gone < AGAIN;
    }

    private static float[] spot(float x, float y) {
        float[] best = SPOTS[0];
        float d = 99;
        for (float[] s : SPOTS) {
            float e = (s[0] - x) * (s[0] - x) + (s[1] - y) * (s[1] - y);
            if (e < d) {
                d = e;
                best = s;
            }
        }
        return best;
    }

    /** What they do about it. */
    private void lead(boolean click, boolean other) {
        float near = on(this.is) * lips(this.is);
        this.closed = click ? this.closed + 1 : 0;
        if (this.turn > 0) {
            this.turn--;
        }
        this.asked = other ? this.asked + 1 : 0;
        if (near < 0.4f && !other) {
            this.to[THEIRS] = 0;
            this.turn = 30;
        } else if (other) {
            // theirs, for as long as you like. One kiss goes into the next, as they do
            this.to[THEIRS] = near < 0.4f || this.asked % 52 > 42 ? 0.1f : 1;
            this.turn = 40;
        } else if (click) {
            // yours first, and then theirs; and their lips don't keep still inside a long one
            this.to[THEIRS] = this.closed <= 7 ? 0.25f : this.closed % 46 > 36 ? 0.35f : 0.85f;
            this.turn = 40;
        } else if (this.turn == 0) {
            // you've stopped, and they haven't
            this.turn = 80;
        } else {
            // they let go a little after you do
            this.to[THEIRS] = this.turn > 48 || this.turn > 34 && this.turn <= 40 && this.to[THEIRS] > 0.5f ? Math.max(0.85f, this.to[THEIRS]) : 0;
        }
        this.to[EYES] = this.is[GAP] > 1.3f ? 1 : this.is[GAP] > 0.7f ? 0.4f : 0;
    }

    // ------------------------------------------------------------------ what's said about it, and what it sounds like

    private void tell() {
        for (int h = 0; h < 2; h++) {
            int o = h * HAND;
            float round = this.is[ROUND + o];
            int at = this.is[THERE + o] < 0.7f ? -1 : this.is[GRIP + o] > 0.6f ? round > 0.36f ? HOLD : CHIN : round < 0.38f ? FACE_ : round < 0.56f ? EAR : round < 0.84f ? HAIR : BACK;
            if (at >= 0 && at != this.hand[h]) {
                // once it's stayed there for a moment
                if (++this.rest[h] > 9) {
                    this.hand[h] = at;
                    this.rest[h] = 0;
                    Keys.ask(AskMsg.TOUCH, at);
                }
            } else {
                this.rest[h] = 0;
            }
        }
        if (on(this.is) > 0.6f && this.is[LIPS] > 0.7f) {
            int p = (int) spot(this.is[X], this.is[Y])[2];
            if (p != this.place && ++this.there > 3) {
                this.place = p;
                this.there = 0;
                Keys.ask(AskMsg.TOUCH, p);
            }
        } else if (this.is[GAP] > 0.45f && this.is[GAP] < 1.5f && lips(this.is) > 0.5f && this.place != ALMOST && this.age > 40) {
            // a breath away from it, and staying there
            if (++this.hung > 24) {
                this.hung = 0;
                this.place = ALMOST;
                Keys.ask(AskMsg.TOUCH, ALMOST);
            }
        } else if (this.is[GAP] > 2.2f && this.place >= 0 && this.age > 60) {
            this.place = -1;
            Keys.ask(AskMsg.TOUCH, AWAY);
        }
    }

    private void sounds() {
        float on = on(this.was);
        this.quiet++;
        boolean now = this.is[LIPS] > 0.62f && on(this.is) > 0.5f, back = this.is[THEIRS] > 0.62f && on(this.is) * lips(this.is) > 0.5f;
        if (now && !this.kissing) {
            Wall.beat(0.9f, 0.3f);
        }
        if (this.kissing && (this.is[LIPS] < 0.45f || on < 0.5f)) {
            Wall.sound(Reg.KISS.get(), 0.94f + 0.12f * (float) Math.random(), 0.85f);
            this.quiet = 0;
            now = false;
        } else if (this.kissing) {
            now = true;
        }
        if (this.theirs && this.is[THEIRS] < 0.45f && on > 0.4f) {
            // one sound, if you both let go at once
            if (this.quiet > 9) {
                Wall.sound(Reg.KISS.get(), 0.94f + 0.12f * (float) Math.random(), 0.6f);
                this.quiet = 0;
            }
            back = false;
        } else if (this.theirs) {
            back = this.is[THEIRS] >= 0.45f;
        }
        this.kissing = now;
        this.theirs = back;
        for (int h = 0; h < 2; h++) {
            int o = h * HAND;
            float fast = this.is[THERE + o] * (float) Math.hypot(this.is[DRAG + h * 2], this.is[DRAG + h * 2 + 1]), hair = Mth.clamp((this.is[ROUND + o] - 0.40f) * 6 + Math.max(0, this.is[HIGH + o] - 0.62f) * 6, 0, 1);
            if (fast > 0.04f && (this.strokes[h] == null || this.strokes[h].isStopped())) {
                this.strokes[h] = new Stroke();
                Minecraft.getInstance().getSoundManager().play(this.strokes[h].hair);
                Minecraft.getInstance().getSoundManager().play(this.strokes[h].skin);
            }
            if (this.strokes[h] != null) {
                this.strokes[h].hair.want = Math.min(1, fast * 1.7f) * hair;
                this.strokes[h].skin.want = Math.min(0.8f, fast * 1.2f) * (1 - hair);
            }
        }
    }

    void over() {
        for (Stroke s : this.strokes) {
            if (s != null) {
                s.hair.want = s.skin.want = -1;
            }
        }
    }

    /** A hand going over hair, or over a cheek: as loud as it's quick. */
    private static final class Stroke {
        final Rub hair = new Rub(Reg.COMB.get()), skin = new Rub(Reg.SKIN.get());

        boolean isStopped() {
            return this.hair.isStopped();
        }
    }

    private static final class Rub extends AbstractTickableSoundInstance {
        float want;

        Rub(SoundEvent e) {
            super(e, SoundSource.PLAYERS, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.001f;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            this.volume += (Math.max(0, this.want) - this.volume) * 0.3f;
            if (this.want < 0 && this.volume < 0.01f) {
                stop();
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }

    // ------------------------------------------------------------------ bodies

    /** What their face does, and yours. */
    static void face(Pose q, float[] l, boolean you, float t) {
        float[] v = q.v;
        float on = on(l), mouth = lips(l), near = Mth.clamp(1.2f - l[GAP] * 0.9f, 0, 1), k = you ? l[LIPS] : l[THEIRS], slow = 0.5f + 0.5f * Mth.sin(t * 0.07f + (you ? 0 : 2));
        float held = Math.max(l[THERE], l[THERE + HAND]);
        if (you) {
            v[Pose.PUCKER] = Mth.clamp(near * (0.45f + 0.55f * k), 0, 1);
            v[Pose.OPEN] = near * 0.34f * (1 - k) * (0.6f + 0.4f * slow);
            v[Pose.PRESS] = 0.5f * k * on;
            v[Pose.LID] = Math.max(Math.max(0.9f * on, 0.25f), 0.92f * l[BROWS]);
            v[Pose.SMILE] = 0.3f * (1 - near);
            return;
        }
        float with = near * mouth;
        v[Pose.PUCKER] = Mth.clamp(with * (0.42f + 0.58f * k), 0, 1);
        v[Pose.OPEN] = with * 0.36f * (1 - k) * (0.5f + 0.5f * slow) + (1 - with) * (0.05f + 0.07f * slow * held);
        v[Pose.PRESS] = with * 0.5f * k;
        v[Pose.TUCK] = with * 0.35f * Math.max(0, Mth.sin(t * 0.09f + 1)) * (1 - k);
        v[Pose.SMILE] = (1 - with) * (0.34f + 0.26f * on + 0.12f * held);
        v[Pose.LID] = Mth.lerp(l[EYES], 1, 0.16f + 0.34f * held * (1 - l[EYES] * 0.4f));
        v[Pose.BLUSH] = Math.min(1.15f, 0.75f + 0.25f * on + 0.15f * held);
        v[Pose.BROW] = 0.18f + 0.3f * on * slow + 0.15f * Math.max(l[GRIP], l[GRIP + HAND]);
        v[Pose.FROWN] = -0.35f * Math.max(on, held) * slow;
        v[Pose.GY] = l[GAP] > 1.3f && Mth.sin(t * 0.05f) > 0.2f ? -1 : 0;
    }

    /** How they hold their head: a cheek for a kiss, a forehead for another, and the side of a face for a hand. */
    static void head(Pose q, float[] l, float t) {
        float near = Mth.clamp(1.5f - l[GAP] * 0.5f, 0, 1), side = Mth.clamp(l[X] / 2.1f, -1, 1), up = Mth.clamp(l[Y] / 4.7f, -0.3f, 1), mouth = lips(l);
        // whoever's cheek it is turns it to you
        float give = 1 - 0.72f * l[STAY];
        q.v[Pose.HT] += near * 27 * side * (1 - 0.6f * mouth) * give - 14 * l[HERS] * near * mouth;
        q.v[Pose.HB] += near * (20 * Math.max(0, up) + 9 * Math.min(0, up)) * give - 2 - 17 * l[NOD];
        q.v[Pose.HS] += near * 15 * l[HERS] * mouth;
        for (int h = 0; h < 2; h++) {
            int o = h * HAND;
            float s = h == 0 ? 1 : -1, there = l[THERE + o], cheek = there * Mth.clamp(1.6f - l[ROUND + o] * 2, 0, 1);
            // into the palm
            q.v[Pose.HS] -= s * (7 * cheek + 3 * there * (1 - cheek)) * (1 - 0.7f * mouth * near);
            q.v[Pose.HT] -= s * 4 * cheek * (1 - mouth * near);
            q.v[Pose.HB] -= 5 * l[GRIP + o] * there;
        }
        q.v[Pose.HB] += 1.2f * Mth.sin(t * 0.083f);
        q.v[Pose.HS] += 1.4f * Mth.sin(t * 0.052f);
    }

    /** Where on their head a hand is, in the space of that head. */
    static Vector3f hand(float[] l, int h) {
        int o = h * HAND;
        float a = Mth.lerp(Mth.clamp(l[ROUND + o], 0, 1), 28, 164) * Mth.DEG_TO_RAD, y = -0.7f + Math.max(-0.1f, l[HIGH + o]) * 8.2f, k = (float) Math.sqrt(Math.max(0.12f, 1 - Math.max(0, y - 3.6f) * Math.max(0, y - 3.6f) / 26)), c = Mth.cos(a);
        k *= 1 - 0.10f * Mth.clamp(1.4f - y, 0, 2);
        return new Vector3f((h == 0 ? 1 : -1) * 3.75f * Mth.sin(a) * k, y, -0.5f + c * k * (c > 0 ? 3.9f : 4.5f));
    }

    /** Which way is out of their head there, and which way fingers go: back, along the side of it, and a little upwards. */
    static Vector3f out(float[] l, int h) {
        Vector3f p = hand(l, h);
        return new Vector3f(p.x / 14, Math.max(0, p.y - 3.6f) / 26, (p.z + 0.5f) / (p.z > -0.5f ? 15.2f : 20.2f)).normalize();
    }

    static Vector3f along(float[] l, int h) {
        float r = Mth.clamp(l[ROUND + h * HAND], 0, 1), a = Mth.lerp(r, 28, 164) * Mth.DEG_TO_RAD, s = h == 0 ? 1 : -1;
        return new Vector3f(s * 3.75f * Mth.cos(a), Mth.lerp(r, 3.6f, 1.6f), -4.2f * Mth.sin(a)).normalize();
    }

    /** Which way that hand pulls at hair. */
    static Vector3f drag(float[] l, int h) {
        int o = h * HAND;
        float a = Mth.lerp(Mth.clamp(l[ROUND + o], 0, 1), 28, 164) * Mth.DEG_TO_RAD, r = l[DRAG + h * 2] * 0.9f, s = h == 0 ? 1 : -1;
        return new Vector3f(s * Mth.cos(a) * r, l[DRAG + h * 2 + 1] * 0.8f, -Mth.sin(a) * r);
    }

    // ------------------------------------------------------------------ how it's done, in the corner

    private static boolean help = true;
    private static int seen;

    static void help() {
        help = !help;
        seen = 0;
    }

    private static final String[] HOW = { "slide", "click", "other", "near", "tilt", "right", "left", "grip", "end", "hide", "mode" };

    /** Only you, or the two of you. */
    static void change() {
        together = !together;
        Hud.note(Component.translatable(together ? "slowburn.yours.both.on" : "slowburn.yours.only.on"));
    }

    void draw(GuiGraphics g, Font f, int w, int h, float pt) {
        float[] l = at(pt);
        if (Stage.inside && l[GAP] > 0.75f) {
            // a little warmth on their face, where your mouth would go
            float[] p = Stage.seen(this, l, pt, w, h);
            float k = Mth.clamp((l[GAP] - 0.75f) * 2, 0, 1) * (0.25f + 0.75f * this.moved);
            if (p != null && k > 0.03f) {
                int r = Math.max(3, Math.round(h / 42f));
                for (int i = 0; i < r; i++) {
                    int a = (int) (k * 34), half = (int) Math.sqrt(r * r - i * i), x = Math.round(p[0]), y = Math.round(p[1]);
                    g.fill(x - half, y - i - 1, x + half, y - i, a << 24 | 0xFF8C9C);
                    g.fill(x - half, y + i, x + half, y + i + 1, a << 24 | 0xFF8C9C);
                }
            }
        }
        if (!help) {
            return;
        }
        int a = (int) (255 * Mth.clamp(Math.min(this.age / 12f, 1), 0, 1)), y = h / 14 + 6;
        for (String s : HOW) {
            Component c = Component.translatable("slowburn.yours." + (s.equals("mode") ? together ? "both" : "only" : s.equals("near") && together ? "sway" : s.equals("tilt") && together ? "turn" : s));
            g.drawString(f, c, w - 8 - f.width(c), y, a * 3 / 4 << 24 | 0xFFE2E8, true);
            y += 11;
        }
    }

    /** Nobody needs telling for ever. */
    void taught() {
        if (help && this.age > 420 && seen++ == 0) {
            help = false;
        }
    }
}

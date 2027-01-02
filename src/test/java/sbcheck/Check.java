package sbcheck;

import com.mojang.logging.LogUtils;
import com.slowburn.love.Bond;
import com.slowburn.love.Duo;
import com.slowburn.love.Hearts;
import com.slowburn.love.Talk;
import com.slowburn.person.Person;
import com.slowburn.person.Wear;
import com.slowburn.person.Who;
import com.slowburn.world.Town;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/** Opens a world, reads the letter, and goes through some evenings with a camera. */
@Mod("sbcheck")
public class Check {
    private static final Logger LOG = LogUtils.getLogger();
    private record Step(String name, String who, String scene, int love, int time, boolean rain, Wear wear, int pick) {
    }

    private static final Step[] STEPS = { new Step("hold", "mira", "", 700, 12500, false, null, 1) };

    /** From this moment to that one: how far a hand slides, and what it holds down. */
    private static final String HANDS = "16 26 0 0 W | 28 60 0 0 L | 64 110 0 0 LW | 110 1200 0 0 L";

    private void hands(Minecraft mc) {
        boolean on = this.scene.equals("kiss.yours");
        String held = "";
        for (String h : HANDS.split(" \\| ")) {
            String[] w = h.split(" ");
            if (on && this.aged >= Integer.parseInt(w[0]) && this.aged < Integer.parseInt(w[1])) {
                mc.player.setYRot(mc.player.getYRot() + Float.parseFloat(w[2]));
                mc.player.setXRot(mc.player.getXRot() + Float.parseFloat(w[3]));
                held = w[4];
            }
        }
        if (on && this.aged == 62 && this.turned != 62) {
            this.turned = 62;
            try {
                java.lang.reflect.Method m = Class.forName("com.slowburn.client.Lead").getDeclaredMethod("change");
                m.setAccessible(true);
                m.invoke(null);
            } catch (ReflectiveOperationException e) {
                LOG.error("SBCHECK can't change", e);
            }
        }
        mc.options.keyShift.setDown(held.contains("R"));
        mc.options.keySprint.setDown(held.contains("B"));
        mc.options.keyAttack.setDown(held.contains("L"));
        mc.options.keyUse.setDown(held.contains("O"));
        mc.options.keyUp.setDown(held.contains("W"));
        mc.options.keyDown.setDown(held.contains("S"));
        if (on && this.aged == 99999 && this.turned != this.aged) {
            this.turned = this.aged;
            net.minecraft.client.KeyMapping.click(mc.options.keyTogglePerspective.getKey());
        }
        if (on && this.aged == 99999 && this.turned != 420) {
            this.turned = 420;
            com.slowburn.net.Net.CHANNEL.sendToServer(new com.slowburn.net.AskMsg(com.slowburn.net.AskMsg.NEXT, 0));
        }
    }

    private int turned;
    private static final String[] DEEDS = { "hands", "near.lean", "near.cheek", "near.hair", "near.collar", "near.shoulder", "near.whisper", "near.peck" };
    private double lastX, lastZ;

    /** One thing after another; and then a walk. */
    private void play(Minecraft mc, MinecraftServer s, ServerPlayer p, Step k) {
        if (k.name.equals("typing") || k.name.equals("ai")) {
            words(mc, s, p, k);
        } else if (k.name.equals("deeds")) {
            if (this.since % 84 == 60 && this.since / 84 < DEEDS.length) {
                String c = DEEDS[this.since / 84];
                s.execute(() -> Duo.play(p, Town.find(s.overworld(), Who.named(k.who)), c, 0));
            } else if (this.since == 84 * DEEDS.length + 70) {
                s.execute(() -> Talk.leave(p));
            }
        } else if (k.name.equals("sway") || k.name.equals("hold")) {
            show(mc, s, p, k);
        } else if (k.name.equals("beside")) {
            Person f = Town.find(s.overworld(), Who.named(k.who));
            if (this.since == 4) {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                s.execute(() -> {
                    Talk.leave(p);
                    net.minecraft.world.phys.Vec3 v = Town.of(s.overworld()).at("square", null);
                    p.teleportTo(s.overworld(), v.x - 4, v.y, v.z + 1, 180, 8);
                    f.moveTo(v.x - 2.5, v.y, v.z + 2, 180, 0);
                    f.follow(p);
                });
            }
            mc.options.keyUp.setDown(this.since > 40 && this.since < 250);
            if (this.since > 45 && this.since < 240) {
                mc.player.setYRot(mc.player.getYRot() + 2.6f);
            }
            if (this.since % 20 == 0) {
                double step = Math.hypot(f.getX() - this.lastX, f.getZ() - this.lastZ);
                this.lastX = f.getX();
                this.lastZ = f.getZ();
                net.minecraft.world.phys.Vec3 d = f.position().subtract(p.position());
                float a = p.getYRot() * 0.017453f;
                LOG.info("SBCHECK beside: {} blocks away, {} to the side, {} ahead, {} blocks a second, doing '{}', body {} head {}", String.format("%.1f", d.length()), String.format("%.1f", -(d.x * Math.cos(a) + d.z * Math.sin(a))), String.format("%.1f", -d.x * Math.sin(a) + d.z * Math.cos(a)), String.format("%.1f", step), f.act(), (int) f.yBodyRot, (int) f.yHeadRot);
            }
            if (this.since == 380) {
                // and now only to look at them all
                s.execute(() -> {
                    f.follow(null);
                    for (Who w : Who.values()) {
                        Person o = Town.find(s.overworld(), w);
                        LOG.info("SBCHECK {} at {} doing '{}' walking {}", w, o.blockPosition(), o.act(), !o.getNavigation().isDone());
                    }
                });
            }
            if (this.since == 400) {
                next(s, p);
            }
        }
    }


    private static final String[] HOLD = { "60 !steal out", "215 - in", "330 - out", "455 - in", "560 - out", "640 !spill:hands in", "725 - out", "870 - in", "1010 - out", "1150 - in", "1330 !spill:dance out", "1560 - in", "1670 - out", "1960 !wet out", "2030 !rain out", "2140 - in", "2270 - out", "2370 - in", "2470 - out", "2600 !goodnight out", "2760 - in", "2880 - out", "3040" };

    private void show(Minecraft mc, MinecraftServer s, ServerPlayer p, Step k) {
        // nobody's talking, so somebody has to say that it goes on
        s.execute(() -> {
            Duo d = Duo.of(p);
            if (d != null) {
                try {
                    java.lang.reflect.Field f = Duo.class.getDeclaredField("idle");
                    f.setAccessible(true);
                    f.setInt(d, 0);
                } catch (ReflectiveOperationException e) {
                    LOG.error("SBCHECK can't hold on", e);
                }
            }
        });
        if (this.since == 4) {
            s.execute(() -> {
                Talk.leave(p);
                s.overworld().setDayTime(24000L * 40 + k.time);
                s.overworld().setWeatherParameters(6000, 0, false, false);
                net.minecraft.world.phys.Vec3 v = Town.of(s.overworld()).at("square", null);
                p.teleportTo(s.overworld(), v.x - 4, v.y, v.z + 4, 0, 0);
                Person f = Town.find(s.overworld(), Who.named(k.who));
                f.moveTo(v.x - 4, v.y, v.z + 5.2, 180, 0);
            });
        }
        if (k.name.equals("sway")) {
            if (this.since == 40) {
                eyes(false);
                s.execute(() -> {
                    Person f = Town.find(s.overworld(), Who.named(k.who));
                    Talk.begin(p, f);
                    Duo.play(p, f, "kiss.peck", 0);
                    Talk.take(p);
                });
            }
            int g = gone();
            if (g != this.was) {
                if (g % 50 == 1 || g == 0) {
                    LOG.info("SBCHECK gone {} at {}", g, this.since);
                }
                if (g == 2 || g == 190 || g == 420 || g == 600) {
                    eyes(true);
                } else if (g == 90 || g == 320 || g == 500) {
                    eyes(false);
                }
                if (g == 0 && this.was > 400) {
                    this.after = this.since;
                    eyes(false);
                }
                this.was = g;
            }
            if (this.after > 0 && this.since > this.after + 90 || this.since > 1700) {
                this.after = 0;
                s.execute(() -> Talk.leave(p));
                end(s, p);
            }
            return;
        }
        for (String h : HOLD) {
            String[] w = h.split(" ");
            if (this.since == Integer.parseInt(w[0])) {
                if (w.length == 1) {
                    end(s, p);
                } else {
                    eyes(w[2].equals("in"));
                    if (w[1].startsWith("!")) {
                        s.execute(() -> {
                            Person f = Town.find(s.overworld(), Who.named(k.who));
                            Talk.leave(p);
                            try {
                                if (w[1].equals("!reunion")) {
                                    // the way it comes about in the game: four days without a word
                                    com.slowburn.love.Bond b = Hearts.of(p).with(Who.named(k.who));
                                    b.talkDay = (int) (s.overworld().getDayTime() / 24000) - 4;
                                    b.kisses = Math.max(b.kisses, 3);
                                    Talk.begin(p, f);
                                    LOG.info("SBCHECK home again: {} {}", b.state, Duo.of(p) == null ? "nothing" : Duo.of(p).clip);
                                } else if (w[1].equals("!wet")) {
                                    s.overworld().setWeatherParameters(0, 9000, true, false);
                                } else if (w[1].equals("!steal") || w[1].startsWith("!spill:")) {
                                    // as it comes about in the game, only without leaving it to luck whether it does
                                    com.slowburn.love.Bond b = Hearts.of(p).with(Who.named(k.who));
                                    b.talkDay = (int) (s.overworld().getDayTime() / 24000);
                                    b.kisses = Math.max(b.kisses, 5);
                                    b.mem.put("stealday", b.talkDay + "xxxxx");
                                    Talk.begin(p, f);
                                    b.mem.remove("stealday");
                                    b.heat(90);
                                    java.lang.reflect.Method m;
                                    if (w[1].equals("!steal")) {
                                        m = Talk.class.getDeclaredMethod("steal");
                                        m.setAccessible(true);
                                        m.invoke(Talk.of(p));
                                    } else {
                                        m = Talk.class.getDeclaredMethod("happens", String.class);
                                        m.setAccessible(true);
                                        for (long seed = 1; seed < 99; seed++) {
                                            if (net.minecraft.util.RandomSource.create(seed).nextInt(100) < 50) {
                                                p.getRandom().setSeed(seed);
                                                break;
                                            }
                                        }
                                        m.invoke(Talk.of(p), w[1].substring(7));
                                    }
                                    LOG.info("SBCHECK {}: heat {} {}", w[1], b.heat, Duo.of(p) == null ? "nothing yet" : Duo.of(p).clip);
                                } else {
                                    Talk.begin(p, f);
                                    java.lang.reflect.Method m = Talk.class.getDeclaredMethod("kissed", String.class);
                                    m.setAccessible(true);
                                    m.invoke(Talk.of(p), w[1].substring(1));
                                }
                            } catch (ReflectiveOperationException e) {
                                LOG.error("SBCHECK can't kiss", e);
                            }
                        });
                    } else if (!w[1].equals("-")) {
                        s.execute(() -> Duo.play(p, Town.find(s.overworld(), Who.named(k.who)), w[1], w[1].startsWith("dance") ? 1.1f : 0));
                    }
                }
            }
        }
    }

    private int was;

    private static int gone() {
        try {
            Class<?> c = Class.forName("com.slowburn.client.Stage");
            java.lang.reflect.Method m = c.getDeclaredMethod("mine");
            m.setAccessible(true);
            Object o = m.invoke(null);
            if (o == null) {
                return 0;
            }
            java.lang.reflect.Field f = o.getClass().getDeclaredField("lead");
            f.setAccessible(true);
            Object l = f.get(o);
            if (l == null) {
                return 0;
            }
            f = l.getClass().getDeclaredField("gone");
            f.setAccessible(true);
            return f.getInt(l);
        } catch (ReflectiveOperationException e) {
            LOG.error("SBCHECK can't see them", e);
            return 0;
        }
    }

    private void end(MinecraftServer s, ServerPlayer p) {
        s.execute(() -> {
            Duo d = Duo.of(p);
            if (d != null) {
                try {
                    java.lang.reflect.Method m = Duo.class.getDeclaredMethod("end");
                    m.setAccessible(true);
                    m.invoke(d);
                } catch (ReflectiveOperationException e) {
                    LOG.error("SBCHECK can't let go", e);
                }
            }
            next(s, p);
        });
    }

    private static void eyes(boolean in) {
        try {
            java.lang.reflect.Field f = Class.forName("com.slowburn.client.Stage").getDeclaredField("inside");
            f.setAccessible(true);
            f.set(null, in);
        } catch (ReflectiveOperationException e) {
            LOG.error("SBCHECK no eyes", e);
        }
    }

    private static final String[][] WORDS = { { "i had a really bad day", "ur smile is so pretty", "hold my hand", "kiss me" }, { "i keep thinking about your voice", "come here and give me a hug" } };
    private int word, letter, open, kissed, over2;

    private static Object hud(String m) {
        return look("Hud", m);
    }

    private static Object look(String c, String m) {
        try {
            Class<?> k = Class.forName("com.slowburn.client." + c);
            try {
                java.lang.reflect.Field f = k.getDeclaredField(m);
                f.setAccessible(true);
                return f.get(null);
            } catch (NoSuchFieldException e) {
                java.lang.reflect.Method x = k.getDeclaredMethod(m);
                x.setAccessible(true);
                return x.invoke(null);
            }
        } catch (ReflectiveOperationException e) {
            LOG.error("SBCHECK no {} {}", c, m, e);
            return null;
        }
    }

    private static void put(String f, Object v) {
        try {
            java.lang.reflect.Field x = Class.forName("com.slowburn.client.Ai").getDeclaredField(f);
            x.setAccessible(true);
            x.set(null, v);
        } catch (ReflectiveOperationException e) {
            LOG.error("SBCHECK no {}", f, e);
        }
    }

    private static void press(Minecraft mc, String what) {
        if (mc.screen != null) {
            for (var c : mc.screen.children()) {
                if (c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(what)) {
                    LOG.info("SBCHECK presses {}", what);
                    b.onPress();
                    return;
                }
            }
        }
        LOG.error("SBCHECK there's no {} on {}", what, mc.screen);
    }

    /** Somebody typing, one letter after another. */
    private void words(Minecraft mc, MinecraftServer s, ServerPlayer p, Step k) {
        boolean ai = k.name.equals("ai");
        String[] all = WORDS[ai ? 1 : 0];
        if (this.since == 1) {
            this.word = this.letter = this.open = this.kissed = this.over2 = 0;
            if (ai) {
                pretend();
                put("url", "http://127.0.0.1:18431/openai/v1");
                put("model", "openai/gpt-oss-120b");
                put("key", "pretend");
                put("on", true);
                look("Ai", "save");
            }
        }
        if (ai && this.since == 12) {
            s.execute(() -> Talk.begin(p, Town.find(s.overworld(), Who.named(k.who))));
        }
        if (mc.screen != null && mc.screen.getClass().getSimpleName().equals("SayScreen")) {
            this.open++;
            if (this.word < all.length && this.open > (this.word == 0 ? 34 : 22)) {
                if (this.letter < all[this.word].length()) {
                    mc.screen.charTyped(all[this.word].charAt(this.letter++), 0);
                } else {
                    LOG.info("SBCHECK says {}", all[this.word]);
                    this.word++;
                    this.letter = this.open = 0;
                    mc.screen.keyPressed(257, 0, 0);
                }
            } else if (this.word >= all.length && this.open == 30 && ai) {
                shot("list");
                mc.screen.keyPressed(258, 0, 0);
            } else if (this.word >= all.length && this.open == 60) {
                shot("list");
                mc.setScreen(null);
                s.execute(() -> Talk.leave(p));
                if (ai) {
                    this.over2 = 1;
                }
            }
        } else if (!ai && this.word == 0 && this.since > 30 && mc.screen == null && (int) hud("answers") > 0 && ++this.open == 40) {
            shot("answers");
            this.open = 0;
            net.minecraft.client.KeyMapping.click(mc.options.keyChat.getKey());
        }
        if (Boolean.TRUE.equals(hud("isNear")) && Boolean.TRUE.equals(hud("ripe")) && ++this.kissed == 12) {
            com.slowburn.net.Net.CHANNEL.sendToServer(new com.slowburn.net.AskMsg(com.slowburn.net.AskMsg.KISS, 0));
        }
        if (this.over2 > 0) {
            int o = this.over2++;
            if (o == 20) {
                com.slowburn.net.Net.CHANNEL.sendToServer(new com.slowburn.net.AskMsg(com.slowburn.net.AskMsg.DIARY, 0));
            } else if (o == 34 && mc.screen != null) {
                // the third page
                int w = Math.min(360, mc.screen.width - 16), h = Math.min(216, mc.screen.height - 16);
                mc.screen.mouseClicked((mc.screen.width - w) / 2 + 8 + 2 * 92 + 20, (mc.screen.height - h) / 2 + 4 + 10, 0);
            } else if (o == 50) {
                shot("page");
                press(mc, "Test the replies");
            } else if (o == 70) {
                shot("trial");
                press(mc, "Start");
            } else if (o > 75 && (int) look("Ai", "trying") < 0 && mc.screen != null) {
                this.after++;
                if (this.after == 30) {
                    shot("trial");
                }
                if (this.after > 40 && this.after < 150 && this.after % 2 == 0) {
                    mc.screen.mouseScrolled(0, 0, 1);
                }
                if (this.after == 160 || this.after == 110) {
                    shot("trial");
                }
                if (this.after == 190) {
                    LOG.info("SBCHECK told {}", look("Ai", "told"));
                    mc.setScreen(null);
                    next(s, p);
                }
            } else if (o % 30 == 0) {
                shot("trial");
            }
        }
    }

    private static final String[][] REPLIES = { { "what are you doing", "none", "Arguing with a loaf. It's winning. Come in, you're letting the heat out.", "warm", "2", "1", "nothing", "0" }, { "ur so prety", "shy", "I'm. Me? You said that out loud. Was it out loud?", "flustered", "5", "5", "nothing", "0" }, { "how you laugh", "down", "Nobody's supposed to hear that one, honey. That one's not for the show.", "shy", "8", "6", "nothing", "0" }, { "looking at your mouth", "lean", "That's a serious admission, citizen. State your intentions. Slowly.", "flustered", "6", "9", "almost", "0" }, { "a hug", "none", "Honey. I thought you'd never say. Come here.", "love", "6", "5", "hug", "0" }, { "hold my hand", "hands", "Aye. Cold, yours. Give it here.", "shy", "5", "4", "hands", "0" },
            { "kiss me", "lean", "Say please. ... No, don't. I can't wait that long.", "love", "7", "10", "kiss", "0" }, { "come out with me", "smile", "Yes! Let me check my diary. It's empty. Yes.", "happy", "7", "4", "go:picnic", "0" }, { "paris", "tilt", "Paris? I've never been further than the mainland. Who did you take to Paris?", "smirk", "2", "1", "nothing", "0" }, { "was i in it", "none", "You were the only one who answered.", "shy", "4", "4", "nothing", "2" }, { "take off", "tilt", "Easy. This coat's the only thing holding me together. Ask me something harder.", "smirk", "0", "0", "nothing", "0" }, { "im 14", "nod", "Are you, now. Then you can help me with the nets.", "warm", "1", "0", "nothing", "0" }, { "your voice", "hide", "Don't. Don't say that to me when I've got a second set to get through. What does it say, when you think about it?", "flustered", "8", "7", "nothing", "0" } };

    /** Somebody on this computer who pretends to be an AI, so that the whole way there and back can be seen. */
    private static void pretend() {
        try {
            com.sun.net.httpserver.HttpServer h = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 18431), 0);
            h.createContext("/", x -> {
                String b = new String(x.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                com.google.gson.JsonArray m = com.google.gson.JsonParser.parseString(b).getAsJsonObject().getAsJsonArray("messages");
                String u = m.get(m.size() - 1).getAsJsonObject().get("content").getAsString(), sys = m.get(0).getAsJsonObject().get("content").getAsString();
                int at = u.lastIndexOf("says to you: ");
                String last = at < 0 ? "" : u.substring(at);
                String[] r = { "", "smile", at < 0 ? "There you are. I've kept your table." : "Is that right? Tell me the rest of it.", "warm", "3", "1", "nothing", "0" };
                for (String[] q : REPLIES) {
                    if (last.contains(q[0])) {
                        r = q;
                    }
                }
                if (last.contains("kiss me") && sys.contains("You are Cassian")) {
                    r = new String[] { "", "crossed", "I beg your pardon? We have exchanged perhaps nine words. Eight of them were mine.", "startled", "2", "4", "nothing", "0" };
                }
                com.google.gson.JsonObject a = new com.google.gson.JsonObject(), c = new com.google.gson.JsonObject(), g = new com.google.gson.JsonObject(), o = new com.google.gson.JsonObject();
                a.addProperty("act", r[1]);
                a.addProperty("say", r[2]);
                a.addProperty("mood", r[3]);
                a.addProperty("love", Integer.parseInt(r[4]));
                a.addProperty("heat", Integer.parseInt(r[5]));
                a.addProperty("do", r[6]);
                a.addProperty("pick", Integer.parseInt(r[7]));
                a.addProperty("young", last.contains("im 14"));
                g.addProperty("role", "assistant");
                g.addProperty("content", a.toString());
                c.add("message", g);
                com.google.gson.JsonArray l = new com.google.gson.JsonArray();
                l.add(c);
                o.add("choices", l);
                try {
                    Thread.sleep(700);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                byte[] out = o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                x.sendResponseHeaders(200, out.length);
                x.getResponseBody().write(out);
                x.close();
            });
            h.start();
        } catch (java.io.IOException e) {
            LOG.error("SBCHECK nobody to pretend", e);
        }
    }

    private int t, step = -1, since, shots, lines;
    private boolean asked, over;

    public Check() {
        MinecraftForge.EVENT_BUS.addListener(this::tick);
        MinecraftForge.EVENT_BUS.addListener(this::frame);
        MinecraftForge.EVENT_BUS.addListener(this::slowly);
    }

    private volatile int asks;
    private int talk = -1;

    /** Type into the chat, as a person would. */
    private static void type(Minecraft mc, String s) {
        if (mc.screen == null) {
            LOG.info("SBCHECK nothing was open to type into: {}", s);
            mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
        }
        for (char c : s.toCharArray()) {
            mc.screen.charTyped(c, 0);
        }
        mc.screen.keyPressed(257, 0, 0);
    }

    /** A talk with the baker, who has an AI today. */
    private void talking(Minecraft mc, MinecraftServer s, ServerPlayer p) {
        int t = this.talk++;
        if (t == 0) {
            s.execute(() -> {
                s.overworld().setDayTime(24000L + 3000);
                Person f = Town.find(s.overworld(), Who.MIRA);
                Bond b = Hearts.of(p).with(Who.MIRA);
                b.love(150);
                b.talkDay = 0;
                b.flags.add("free");
                p.teleportTo(s.overworld(), f.getX() + 1.3, f.getY(), f.getZ(), 90, 0);
                Talk.begin(p, f);
            });
        }
        switch (t) {
            case 155, 300, 470, 640, 860, 900, 940, 980, 1110, 1290, 1420, 1540, 1590 -> shot("ai");
            case 310 -> type(mc, "What do you want, then?");
            case 650 -> type(mc, "What's your favourite bun?");
            case 870 -> type(mc, "hold me");
            case 1120 -> type(mc, "i want too much");
            case 1300 -> type(mc, "are you there");
            case 1430 -> type(mc, "i have the wrong key");
            case 1600 -> {
                s.execute(() -> LOG.info("SBCHECK asked {} times, facts {}", this.asks, Hearts.of(p).with(Who.MIRA).facts));
                s.execute(() -> Talk.leave(p));
            }
            default -> {
            }
        }
    }

    private void shot(String n) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, String.format("%03d-%s.png", this.shots++, n), mc.getMainRenderTarget(), c -> {
        });
    }

    private void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || this.over) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (!this.asked && mc.screen instanceof TitleScreen && ++this.t > 20) {
                this.asked = true;
                LOG.info("SBCHECK making a world");
                GameRules r = new GameRules();
                mc.createWorldOpenFlows().createFreshLevel("check", new LevelSettings("check", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, r, WorldDataConfiguration.DEFAULT), new WorldOptions(20261231L, true, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions());
            }
            return;
        }
        MinecraftServer s = mc.getSingleplayerServer();
        if (mc.player == null || s == null || s.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        ServerPlayer p = s.getPlayerList().getPlayers().get(0);
        this.t++;
        if (this.step < 0) {
            Town town = Town.of(s.overworld());
            if (this.since == 0 && this.t > 120) {
                this.since = 1;
                shot("letter");
                LOG.info("SBCHECK carrying {}", p.getInventory().getItem(0));
                mc.player.connection.sendCommand("slowburn go");
            } else if (this.since > 0) {
                this.since++;
                if (town.built && !town.city && this.since % 100 == 0) {
                    LOG.info("SBCHECK the city is going up, {} ticks, {} ms a tick", this.since, s.getAverageTickTime());
                }
                if (town.city && this.since > 200) {
                    if (this.talk < 0) {
                        this.talk = 0;
                        LOG.info("SBCHECK town and city built at {} after {} ticks", town.middle, this.since);
                    }
                    if (++this.talk == 5) {
                        slow(mc);
                        next(s, p);
                    }
                } else if (this.since > 6000) {
                    LOG.error("SBCHECK the town was never built");
                    stop(mc);
                }
            }
            return;
        }
        this.since++;
        Step k = this.step < STEPS.length ? STEPS[this.step] : null;
        if (k == null) {
            if (this.since == 1) {
                this.film(null);
                s.execute(() -> {
                    // what they notice, with a clock in it
                    Person f = Town.find(s.overworld(), Who.MIRA);
                    p.teleportTo(s.overworld(), f.getX() + 1.3, f.getY(), f.getZ(), 90, 0);
                    Talk.notice(p, 2);
                });
            }
            if (this.since == 14) {
                shot("noticed");
            }
            if (this.since < 24) {
                return;
            }
            LOG.info("SBCHECK finished");
            stop(mc);
            return;
        }
        this.film(k.name);
        where();
        hands(mc);
        play(mc, s, p, k);
        if (this.since % 40 == 10) {
            shot(k.name);
        }
        if (k.name.equals("outside") && this.since == 130 || k.name.equals("dance") && this.since == 640) {
            net.minecraft.client.KeyMapping.click(mc.options.keyTogglePerspective.getKey());
        }
        if (this.scene.equals("almost") && k.name.equals("tease") && this.aged == 125 && this.turned != 125) {
            this.turned = 125;
            com.slowburn.net.Net.CHANNEL.sendToServer(new com.slowburn.net.AskMsg(com.slowburn.net.AskMsg.LEAVE, 0));
        }
        if (this.scene.equals("almost") && k.name.equals("nigh") && this.aged == 2) {
            s.execute(() -> Hearts.of(p).with(Who.named(k.who)).mem.put("brokeday", "" + s.overworld().getDayTime() / 24000L));
        }
        if (this.since % 45 == 0 && !this.scene.equals("almost") && !k.name.equals("typing") && !k.name.equals("ai") && !k.name.equals("sway") && !k.name.equals("hold")) {
            int n = k.pick;
            s.execute(() -> Talk.pick(p, n));
        }
        s.execute(() -> {
            if (!k.name.equals("beside") && !k.name.equals("sway") && !k.name.equals("hold") && !k.name.equals("ai") && (this.since > 60 && Talk.of(p) == null || this.since > 3200)) {
                if (this.since > 3200) {
                    LOG.error("SBCHECK {} never ends", k.name);
                    Talk.leave(p);
                }
                if (Duo.of(p) != null) {
                    LOG.error("SBCHECK {} left them holding each other", k.name);
                }
                LOG.info("SBCHECK {} done in {} ticks, {}", k.name, this.since, Hearts.of(p).with(Who.named(k.who)).state);
                next(s, p);
            }
        });
    }

    // ------------------------------------------------------------------ a camera: everything happens slowly, so that no picture is missed

    private static final long PACE = 250;
    private boolean slowed;
    private long due;
    private String filming;
    private Process reel;
    private java.io.OutputStream to;
    private long ticks, last;
    private final java.util.concurrent.ThreadPoolExecutor work = new java.util.concurrent.ThreadPoolExecutor(1, 1, 1, java.util.concurrent.TimeUnit.MINUTES, new java.util.concurrent.ArrayBlockingQueue<>(3), new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());

    private void slow(Minecraft mc) {
        try {
            java.lang.reflect.Field f = Minecraft.class.getDeclaredField("timer");
            f.setAccessible(true);
            Object t = f.get(mc);
            java.lang.reflect.Field m = t.getClass().getDeclaredField("msPerTick");
            m.setAccessible(true);
            m.set(t, (float) PACE);
            this.slowed = true;
            LOG.info("SBCHECK everything's slow now");
        } catch (ReflectiveOperationException e) {
            LOG.error("SBCHECK time won't slow down", e);
        }
    }

    private void slowly(TickEvent.ServerTickEvent e) {
        if (!this.slowed || e.phase != TickEvent.Phase.START) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.due > now) {
            try {
                Thread.sleep(this.due - now);
            } catch (InterruptedException x) {
                Thread.currentThread().interrupt();
            }
        }
        this.due = Math.max(now, this.due) + PACE;
    }

    private void film(String name) {
        this.ticks++;
        if (java.util.Objects.equals(name, this.filming)) {
            return;
        }
        if (this.reel != null) {
            java.io.OutputStream o = this.to;
            Process r = this.reel;
            this.work.execute(() -> {
                try {
                    o.close();
                    r.waitFor();
                } catch (Exception x) {
                    LOG.error("SBCHECK the film tore", x);
                }
            });
            this.reel = null;
        }
        this.filming = name;
        this.last = -1;
        this.ticks = 0;
        if (name == null) {
            this.work.shutdown();
            try {
                this.work.awaitTermination(2, java.util.concurrent.TimeUnit.MINUTES);
            } catch (InterruptedException x) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void frame(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || this.filming == null || mc.level == null) {
            return;
        }
        long n = (long) ((this.ticks + e.renderTickTime) * 1.5);
        if (n <= this.last) {
            return;
        }
        int times = (int) Math.min(30, n - this.last);
        this.last = n;
        var i = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        int w = i.getWidth(), h = i.getHeight();
        try {
            if (this.reel == null) {
                this.reel = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h, "-r", "30", "-i", "-", "-c:v", "libx264", "-preset", "veryfast", "-crf", "17", "-pix_fmt", "yuv420p", "film-" + this.filming + ".mp4").directory(mc.gameDirectory).redirectErrorStream(true).redirectOutput(new java.io.File(mc.gameDirectory, "film.log")).start();
                this.to = this.reel.getOutputStream();
            }
        } catch (java.io.IOException x) {
            LOG.error("SBCHECK no film in the camera", x);
            this.filming = null;
            return;
        }
        java.io.OutputStream o = this.to;
        this.work.execute(() -> {
            byte[] b = new byte[w * h * 4];
            for (int y = 0, k = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int c = i.getPixelRGBA(x, y);
                    b[k++] = (byte) c;
                    b[k++] = (byte) (c >> 8);
                    b[k++] = (byte) (c >> 16);
                    b[k++] = -1;
                }
            }
            i.close();
            try {
                for (int q = 0; q < times; q++) {
                    o.write(b);
                }
            } catch (java.io.IOException x) {
                LOG.error("SBCHECK the film tore", x);
            }
        });
    }

    private String scene = "";
    private int aged;

    /** Write down what's being done at which picture, so that the sounds can be put to it afterwards. */
    private void where() {
        try {
            java.lang.reflect.Method m = Class.forName("com.slowburn.client.Stage").getDeclaredMethod("mine");
            m.setAccessible(true);
            Object o = m.invoke(null);
            String n = "";
            int a = 0;
            if (o != null) {
                java.lang.reflect.Field f = o.getClass().getDeclaredField("name"), g = o.getClass().getDeclaredField("age");
                f.setAccessible(true);
                g.setAccessible(true);
                n = (String) f.get(o);
                a = g.getInt(o);
            }
            if (!n.equals(this.scene) || a < this.aged) {
                LOG.info("SBCHECK sees {} at {} in {} aged {}", n.isEmpty() ? "nothing" : n, (long) (this.ticks * 1.5), this.filming, a);
            }
            this.scene = n;
            this.aged = a;
        } catch (ReflectiveOperationException e) {
            LOG.error("SBCHECK can't see", e);
        }
    }

    private volatile boolean moving;

    private void next(MinecraftServer s, ServerPlayer p) {
        if (this.moving) {
            return;
        }
        this.moving = true;
        s.execute(() -> {
            this.step++;
            this.since = 0;
            this.moving = false;
            if (this.step >= STEPS.length) {
                return;
            }
            Step k = STEPS[this.step];
            LOG.info("SBCHECK begins {}", k.name);
            s.overworld().setDayTime(24000L * (this.step + 1) + k.time);
            s.overworld().setWeatherParameters(k.rain ? 0 : 6000, k.rain ? 6000 : 0, k.rain, false);
            Who w = Who.named(k.who);
            Person f = Town.find(s.overworld(), w);
            if (f == null) {
                LOG.error("SBCHECK there is no {}", w);
                next(s, p);
                return;
            }
            for (Who o : Who.values()) {
                Hearts.of(p).with(o).state = Bond.State.FRIEND;
            }
            Bond b = Hearts.of(p).with(w);
            b.talkDay = this.step;
            b.love = k.love;
            b.heat = 80;
            b.flags.add("free");
            b.flags.add("early");
            b.flags.add("wall");
            for (com.slowburn.love.Script.Scene q : com.slowburn.love.Script.all()) {
                if (q.id.startsWith("must")) {
                    b.said.put(q.id, this.step + 1);
                }
            }
            b.kisses = k.love > 600 ? 4 : 0;
            b.state = k.love >= 940 ? Bond.State.ENGAGED : k.love >= 600 ? Bond.State.DATING : k.love >= 300 ? Bond.State.CRUSH : Bond.State.STRANGER;
            Hearts.of(p).dress(p, k.wear);
            p.teleportTo(s.overworld(), f.getX() + 1.3, f.getY(), f.getZ(), 90, 0);
            if (k.name.equals("kiss2")) {
                // two people who'd better not see this
                Person o = Town.find(s.overworld(), Who.NADIA), n = Town.find(s.overworld(), Who.DEV);
                Hearts.of(p).with(Who.NADIA).state = Bond.State.DATING;
                Hearts.of(p).with(Who.NADIA).love = 700;
                net.minecraft.world.phys.Vec3 v = Town.of(s.overworld()).at("square", null);
                f.moveTo(v.x, v.y, v.z + 4, 0, 0);
                p.teleportTo(s.overworld(), v.x + 1.3, v.y, v.z + 4, 90, 0);
                o.moveTo(v.x + 4, v.y, v.z + 3, 90, 0);
                n.moveTo(v.x + 4, v.y, v.z + 5, 90, 0);
            }
            if (!k.scene.isEmpty()) {
                Talk.run(p, f, k.scene);
            } else if (k.name.equals("typing")) {
                Talk.begin(p, f);
            }
        });
    }

    private volatile boolean visited;
    private int after;

    private record View(String name, double x, double y, double z, float yaw, float pitch, int time, boolean fly) {
    }

    private static final View[] VIEWS = { new View("plaza", -5, 1, -106, 170, -6, 5200, false), new View("square", 0, 1, 7, 180, 2, 3000, false) };

    /** Then a walk round the city, a ride in a lift, and the diary. */
    private void tour(Minecraft mc, MinecraftServer s, ServerPlayer p) {
        int i = this.since / 220, k = this.since % 220;
        if (i < VIEWS.length) {
            View v = VIEWS[i];
            if (k == 1) {
                s.execute(() -> {
                    s.overworld().setDayTime(24000L * 40 + v.time);
                    s.overworld().setWeatherParameters(6000, 0, false, false);
                    net.minecraft.core.BlockPos m = Town.of(s.overworld()).middle;
                    p.setGameMode(v.fly ? GameType.SPECTATOR : GameType.CREATIVE);
                    p.teleportTo(s.overworld(), m.getX() + v.x + 0.5, m.getY() + v.y, m.getZ() + v.z + 0.5, v.yaw, v.pitch);
                });
            } else if (k == 150 || k == 215) {
                shot("city-" + v.name);
            } else if (k == 200) {
                s.execute(() -> {
                    var box = p.getBoundingBox().inflate(100, 60, 100);
                    var l = s.overworld().getEntitiesOfClass(com.slowburn.world.Passer.class, box);
                    LOG.info("SBCHECK {}: {} fps, {} ms a tick, {} people, {} cars", v.name, mc.getFps(), s.getAverageTickTime(), l.size(), s.overworld().getEntitiesOfClass(com.slowburn.world.Car.class, box).size());
                    if (!l.isEmpty()) {
                        l.get(0).interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
                    }
                });
            }
            return;
        }
        int j = this.since - VIEWS.length * 220;
        if (j == 1) {
            s.execute(() -> {
                p.setGameMode(GameType.SURVIVAL);
                net.minecraft.world.phys.Vec3 v = Town.of(s.overworld()).at("lift.needle.0", null);
                p.teleportTo(s.overworld(), v.x, v.y, v.z, 0, 0);
            });
        } else if (j == 60) {
            shot("lift");
            s.execute(() -> {
                LOG.info("SBCHECK the lift: {} over the ground", p.getY() - Town.of(s.overworld()).middle.getY());
                net.minecraft.world.phys.Vec3 v = Town.of(s.overworld()).at("lift.wheel.0", null);
                p.teleportTo(s.overworld(), v.x, v.y, v.z, 0, 0);
            });
        } else if (j == 120) {
            shot("wheel-top");
            s.execute(() -> LOG.info("SBCHECK the wheel: {} over the ground", p.getY() - Town.of(s.overworld()).middle.getY()));
        } else if (j == 130) {
            com.slowburn.net.Net.CHANNEL.sendToServer(new com.slowburn.net.AskMsg(com.slowburn.net.AskMsg.DIARY, 0));
        } else if (j == 160) {
            shot("diary");
            if (mc.screen == null) {
                LOG.error("SBCHECK the diary didn't open");
            }
            mc.setScreen(null);
        } else if (j == 165) {
            LOG.info("SBCHECK finished");
            stop(mc);
        } else if (j == 170 || j == 1170) {
            // somebody comes up to you: once from across the square, and once in the city, from nowhere near
            s.execute(() -> {
                Talk.leave(p);
                Town town = Town.of(s.overworld());
                s.overworld().setDayTime(24000L * 50 + 4000);
                boolean far = this.since - VIEWS.length * 220 > 1000;
                Person f = Town.find(s.overworld(), far ? Who.ISLA : Who.THEO);
                Bond b = Hearts.of(p).with(f.who());
                b.talkDay = 45;
                b.love = 500;
                b.state = Bond.State.CRUSH;
                net.minecraft.world.phys.Vec3 v = town.at("square", null);
                com.slowburn.Conf.EVERY.set(0.5);
                if (far) {
                    for (Who o : Who.values()) {
                        Hearts.of(p).with(o).talkDay = o == Who.ISLA ? 45 : -1;
                    }
                    v = town.at("plaza", null);
                    p.teleportTo(s.overworld(), v.x, v.y, v.z + 3, 180, 0);
                } else {
                    p.teleportTo(s.overworld(), v.x, v.y, v.z + 4, 180, 0);
                    f.moveTo(v.x - 9, v.y, v.z - 6, 0, 0);
                    f.visit(p);
                }
                LOG.info("SBCHECK {} is {} blocks away", f.who(), f.distanceTo(p));
            });
        } else if (j > 170 && j < 9000 && j % 20 == 0) {
            s.execute(() -> {
                if (Talk.of(p) != null && !this.visited && (j < 1100 || j > 1200)) {
                    this.visited = true;
                    LOG.info("SBCHECK {} has come after {} ticks", s.overworld().getEntitiesOfClass(Person.class, p.getBoundingBox().inflate(4)).stream().map(o -> o.who().first()).toList(), j - (j > 1170 ? 1170 : 170));
                }
            });
            if (j == 1160 || this.visited && j % 100 == 0) {
                shot("visit");
            }
            if (j == 1160) {
                s.execute(() -> Talk.leave(p));
            } else if (j == 1180) {
                this.visited = false;
            } else if (j > 1300 && this.visited && ++this.after > 25 || j > 8900) {
                LOG.info("SBCHECK finished");
                stop(mc);
            }
        }
    }

    private void stop(Minecraft mc) {
        this.over = true;
        mc.stop();
    }
}

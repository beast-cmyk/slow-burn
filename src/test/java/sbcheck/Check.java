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

    private static final Step[] STEPS = { new Step("deeds", "mira", "flirt.1", 700, 3000, false, null, 0), new Step("dinner", "theo", "date.dinner", 700, 12600, false, null, 3), new Step("yours", "isla", "yours", 700, 3000, false, null, 2), new Step("beside", "mira", "", 700, 3000, false, null, 0) };

    /** From this moment to that one: how far a hand slides, and what it holds down. */
    private static final String HANDS = "20 30 0 0 W | 34 50 0 0 L | 60 70 2.4 -0.9 - | 74 90 0 0 L | 96 106 -4.6 1.0 - | 110 126 0 0 L | 132 142 2.4 0 - | 146 162 0 0 L | 176 196 0 0 L | 200 236 3.5 0 L | 240 262 -4.5 -1.0 L | 270 296 -2.0 1.6 L | 300 318 0 0 S | 318 336 0 0 W | 340 362 4 -0.5 O | 370 400 0 0 L";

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
        if (on && this.aged == 168 && this.turned != 168) {
            this.turned = 168;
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
        if (on && (this.aged == 250 || this.aged == 330) && this.turned != this.aged) {
            this.turned = this.aged;
            net.minecraft.client.KeyMapping.click(mc.options.keyTogglePerspective.getKey());
        }
        if (on && this.aged == 420 && this.turned != 420) {
            this.turned = 420;
            com.slowburn.net.Net.CHANNEL.sendToServer(new com.slowburn.net.AskMsg(com.slowburn.net.AskMsg.NEXT, 0));
        }
    }

    private int turned;
    private static final String[] DEEDS = { "hands", "near.lean", "near.cheek", "near.hair", "near.collar", "near.shoulder", "near.whisper", "near.peck" };
    private double lastX, lastZ;

    /** One thing after another; and then a walk. */
    private void play(Minecraft mc, MinecraftServer s, ServerPlayer p, Step k) {
        if (k.name.equals("deeds")) {
            if (this.since % 84 == 60 && this.since / 84 < DEEDS.length) {
                String c = DEEDS[this.since / 84];
                s.execute(() -> Duo.play(p, Town.find(s.overworld(), Who.named(k.who)), c, 0));
            } else if (this.since == 84 * DEEDS.length + 70) {
                s.execute(() -> Talk.leave(p));
            }
        } else if (k.name.equals("beside")) {
            Person f = Town.find(s.overworld(), Who.named(k.who));
            if (this.since == 4) {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                s.execute(() -> {
                    Talk.leave(p);
                    net.minecraft.world.phys.Vec3 v = Town.of(s.overworld()).at("square", null);
                    p.teleportTo(s.overworld(), v.x, v.y, v.z + 9, 180, 8);
                    f.moveTo(v.x + 1.5, v.y, v.z + 10, 0, 0);
                    f.follow(p);
                });
            }
            mc.options.keyUp.setDown(this.since > 40 && this.since < 250);
            if (this.since > 120 && this.since < 145) {
                mc.player.setYRot(mc.player.getYRot() - 2);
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
        if (this.since % 45 == 0 && !this.scene.equals("almost")) {
            int n = k.pick;
            s.execute(() -> Talk.pick(p, n));
        }
        s.execute(() -> {
            if (!k.name.equals("beside") && (this.since > 60 && Talk.of(p) == null || this.since > 2600)) {
                if (this.since > 2600) {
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

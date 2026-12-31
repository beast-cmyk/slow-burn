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

    private static final Step[] STEPS = { new Step("kiss2", "cass", "close", 700, 11800, false, Wear.RED, 1), new Step("dance", "juno", "date.dance", 700, 12200, false, Wear.TUX, 1),
            new Step("home", "dev", "date.dinner", 800, 11500, false, null, 1), new Step("rain", "theo", "date.rain", 700, 5000, true, null, 1), new Step("propose", "raf", "propose", 800, 11000, false, null, 1) };

    private int t, step = -1, since, shots, lines;
    private boolean asked, over;

    public Check() {
        MinecraftForge.EVENT_BUS.addListener(this::tick);
        try {
            // somebody who pretends to be an AI
            var h = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 18080), 0);
            h.createContext("/v1/chat/completions", x -> {
                String q = new String(x.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                var o = com.google.gson.JsonParser.parseString(q).getAsJsonObject();
                String now = o.getAsJsonArray("messages").get(1).getAsJsonObject().get("content").getAsString();
                int n = ++this.asks;
                LOG.info("SBCHECK the AI is asked, {} letters, model {}, key {}: {}", q.length(), o.get("model"), x.getRequestHeaders().getFirst("Authorization"), now.replace("\n", " / "));
                int code = now.contains("says to you: \"i want too much") ? 429 : now.contains("says to you: \"i have the wrong key") ? 401 : 200;
                var m = new com.google.gson.JsonObject();
String does = now.contains("says to you: \"hold me") ? "hug" : now.contains("says to you: \"kiss me") ? "kiss" : "nothing";
                m.addProperty("content", "{\"act\":\"She wipes her hands on her apron.\",\"say\":\"Answer number " + n + ". Lemon, always lemon. What's yours?\",\"mood\":\"shy\",\"love\":6,\"heat\":7,\"remember\":\"the player asked about buns\",\"do\":\"" + does + "\",\"pick\":1,\"young\":false,\"care\":false}");
                var c = new com.google.gson.JsonObject();
                c.add("message", m);
                var l = new com.google.gson.JsonArray();
                l.add(c);
                var a = new com.google.gson.JsonObject();
                a.add("choices", l);
                byte[] b = (code == 200 ? a.toString() : "{\"error\":{\"message\":\"no\"}}").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                x.sendResponseHeaders(code, b.length);
                x.getResponseBody().write(b);
                x.close();
            });
            h.start();
            java.nio.file.Files.writeString(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("slowburn-ai.txt"), "key=not-a-real-key\nmodel=openai/gpt-oss-120b\nurl=http://127.0.0.1:18080/v1\non=true\n");
        } catch (java.io.IOException e) {
            LOG.error("SBCHECK no pretend AI", e);
        }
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
                if (town.built && this.since > 200) {
                    if (this.talk < 0) {
                        this.talk = 0;
                        LOG.info("SBCHECK town built at {} after {} ticks", town.middle, this.since);
                    }
                    talking(mc, s, p);
                    if (this.talk > 1640) {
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
            tour(mc, s, p);
            return;
        }
        if (this.since % 34 == 20) {
            shot(k.name);
        }
        if (k.name.equals("dance") && (this.since == 400 || this.since == 500)) {
            net.minecraft.client.KeyMapping.click(mc.options.keyTogglePerspective.getKey());
        }
        if (this.since % 45 == 0) {
            int n = k.pick;
            s.execute(() -> Talk.pick(p, n));
        }
        s.execute(() -> {
            if (this.since > 60 && Talk.of(p) == null || this.since > 2600) {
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
            Talk.run(p, f, k.scene);
        });
    }

    /** Then a walk round the town, and the diary. */
    private void tour(Minecraft mc, MinecraftServer s, ServerPlayer p) {
        String[] at = { "square", "hill" };
        int i = this.since / 50, k = this.since % 50;
        if (i < at.length) {
            if (k == 1) {
                s.execute(() -> {
                    s.overworld().setDayTime(24000L * 40 + (i % 3 == 1 ? 12900 : 6000));
                    s.overworld().setWeatherParameters(6000, 0, false, false);
                    net.minecraft.world.phys.Vec3 v = Town.of(s.overworld()).at(at[i], null);
                    p.teleportTo(s.overworld(), v.x, v.y, v.z, Town.of(s.overworld()).yaw(at[i]), 5);
                });
            } else if (k == 45) {
                shot("place-" + at[i]);
            }
            return;
        }
        int j = this.since - at.length * 50;
        if (j == 5) {
            com.slowburn.net.Net.CHANNEL.sendToServer(new com.slowburn.net.AskMsg(com.slowburn.net.AskMsg.DIARY, 0));
        } else if (j == 40) {
            shot("diary");
            if (mc.screen != null) {
                int w = Math.min(360, mc.screen.width - 16), h = Math.min(216, mc.screen.height - 16);
                mc.screen.mouseClicked((mc.screen.width - w) / 2.0 + 120, (mc.screen.height - h) / 2.0 + 12, 0);
            } else {
                LOG.error("SBCHECK the diary didn't open");
            }
        } else if (j == 48) {
            shot("wardrobe");
            int w = Math.min(360, mc.screen.width - 16), h = Math.min(216, mc.screen.height - 16);
            mc.screen.mouseClicked((mc.screen.width - w) / 2.0 + 40, (mc.screen.height - h) / 2.0 + 12, 0);
        } else if (j == 54) {
            shot("people");
            int w = Math.min(360, mc.screen.width - 16), h = Math.min(216, mc.screen.height - 16);
            mc.screen.mouseClicked((mc.screen.width - w) / 2.0 + 230, (mc.screen.height - h) / 2.0 + 12, 0);
        } else if (j == 60) {
            shot("ai-page");
            mc.setScreen(null);
        } else if (j == 62) {
            s.execute(() -> Hearts.of(p).dress(p, Wear.GOLD));
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        } else if (j == 100) {
            shot("dressed");
        } else if (j == 110) {
            LOG.info("SBCHECK finished");
            stop(mc);
        }
    }

    private void stop(Minecraft mc) {
        this.over = true;
        mc.stop();
    }
}

package com.slowburn.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.slowburn.SlowBurn;
import com.slowburn.net.Net;
import com.slowburn.net.TextMsg;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * The AI that answers for people, if the player has given the mod a key for one. The key is kept in a file on this computer, is sent
 * to nobody but the service it belongs to, and is never written to a log.
 */
public final class Ai {
    private static final String GROQ = "https://api.groq.com/openai/v1";
    /** The best first. If one is busy, has reached its limit or has been taken away, the next one is asked. */
    private static final String[] MODELS = { "openai/gpt-oss-120b", "qwen/qwen3.8-27b", "openai/gpt-oss-20b" };
    /** What else there is, if all of those have gone: asked for once, and only then. */
    private static volatile List<String> others;
    private static final String JUDGE = "openai/gpt-oss-safeguard-20b";
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Slow Burn AI");
        t.setDaemon(true);
        return t;
    });
    /** Models that are resting, and until when. */
    private static final Map<String, Long> RESTS = new HashMap<>();

    static String key = "", model = "", url = GROQ;
    static boolean on = true;
    /** Whether the chat opens by itself when it's the player's turn. */
    static boolean open = true;
    /** What happened the last time, for the settings. */
    static volatile String last = "";
    static volatile boolean fine;
    /** The key was turned down, and there's no point in trying it again until it's been changed. */
    private static volatile boolean bad;
    private static long told;
    /** When there'll be somebody to ask again, if nobody has time just now. */
    private static volatile long back;
    private static boolean read;

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("slowburn-ai.txt");
    }

    static void load() {
        if (read) {
            return;
        }
        read = true;
        Path f = file();
        if (Files.exists(f)) {
            Properties p = new Properties();
            try (var in = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                p.load(in);
                key = tidy(p.getProperty("key", ""));
                model = p.getProperty("model", "").trim();
                url = p.getProperty("url", GROQ).trim();
                open = !"false".equalsIgnoreCase(p.getProperty("open", "true").trim());
                on = !"false".equalsIgnoreCase(p.getProperty("on", "true").trim());
            } catch (IOException | IllegalArgumentException e) {
                SlowBurn.LOG.warn("Couldn't read slowburn-ai.txt");
            }
        }
        if (url.isEmpty()) {
            url = GROQ;
        }
    }

    /** However it was copied. */
    static String tidy(String s) {
        return s.trim().replaceAll("^(?i)(key\\s*=|bearer\\s|authorization:\\s*bearer\\s)\\s*", "").replaceAll("[\\s\"'`<>]+", "");
    }

    static void save() {
        String s = "# The AI that answers for the people of Lantern Bay. This file stays on your computer: don't share it, because the key is yours.\n# Get a free key at https://console.groq.com/keys\nkey=" + key
                + "\n# Leave this empty to use the best one there is. For example: openai/gpt-oss-120b\nmodel=" + model + "\n# Any service that speaks the same language as OpenAI works here too\nurl=" + url + "\non=" + on + "\n# Whether the chat opens by itself when it's your turn to say something\nopen=" + open + "\n";
        try {
            Files.writeString(file(), s, StandardCharsets.UTF_8);
        } catch (IOException e) {
            last = "Couldn't save the key.";
        }
        bad = false;
        told = back = 0;
        others = null;
        tell();
    }

    static boolean ready() {
        load();
        return on && !bad && back == 0 && (!key.isEmpty() || !url.equals(GROQ));
    }

    /** There's a key, and nobody has time to answer. */
    static boolean resting() {
        load();
        return on && !bad && back != 0;
    }

    static void tick() {
        if (back != 0 && System.currentTimeMillis() >= back) {
            back = 0;
            tell();
        }
    }

    /** Let the server know whether to ask. */
    static void tell() {
        if (Minecraft.getInstance().getConnection() != null) {
            Net.CHANNEL.sendToServer(new TextMsg(TextMsg.HAVE, ready() ? 1 : 0, ""));
        }
    }

    /** The server wants an answer. */
    static void answer(int id, String about, String now) {
        WORK.execute(() -> {
            String s = null, no = null;
            try {
                s = ask(about, now, 700);
                if (s != null && !allowed(now, s)) {
                    s = null;
                }
            } catch (IOException | RuntimeException e) {
                note(e);
                no = last;
            }
            String out = s, why = no;
            Minecraft.getInstance().execute(() -> {
                if (why != null) {
                    trouble(why);
                }
                if (Minecraft.getInstance().getConnection() != null) {
                    Net.CHANNEL.sendToServer(out == null ? new TextMsg(TextMsg.FAILED, id, "") : new TextMsg(TextMsg.ANSWER, id, out));
                }
            });
        });
    }

    /** Say what's wrong, but not every time. */
    private static void trouble(String why) {
        long t = System.currentTimeMillis();
        if (bad || t - told > 90000) {
            told = t;
            Minecraft.getInstance().gui.getChat().addMessage(Component.translatable("slowburn.trouble", why).withStyle(ChatFormatting.GRAY));
        }
        if (bad || back != 0) {
            tell();
        }
    }

    /** Try the key. */
    static void test(Consumer<Boolean> then) {
        last = "Trying it...";
        WORK.execute(() -> {
            boolean ok = false;
            try {
                RESTS.clear();
                String s = ask("Answer with one JSON object and nothing else.", "Answer with {\"say\":\"hello\"}", 500);
                ok = s != null;
                if (ok) {
                    last = "It works. You're using " + used + ".";
                }
            } catch (IOException | RuntimeException e) {
                note(e);
            }
            fine = ok;
            boolean k = ok;
            Minecraft.getInstance().execute(() -> {
                tell();
                then.accept(k);
            });
        });
    }

    private static volatile String used = "";

    // ------------------------------------------------------------------ trying it out

    /** One thing that was tried, and what came of it. */
    record Tried(String what, String who, int colour, String said, String say, String why, String model, float took, boolean good) {
    }

    static final List<Tried> TRIED = java.util.Collections.synchronizedList(new ArrayList<>());
    /** Which one it's at, or -1 if it's not trying anything; and what it's waiting for. */
    static volatile int trying = -1;
    static volatile String pausing = "";

    /** Say a dozen things to it, one after another, and see what it makes of them. */
    static void trials() {
        if (trying >= 0 || Minecraft.getInstance().getConnection() == null) {
            return;
        }
        load();
        TRIED.clear();
        RESTS.clear();
        bad = false;
        back = 0;
        pausing = "";
        trying = 0;
        Net.CHANNEL.sendToServer(new TextMsg(TextMsg.TRIAL, 0, ""));
    }

    static void stop() {
        trying = -1;
    }

    static void trial(net.minecraft.nbt.CompoundTag t) {
        int n = t.getInt("n");
        if (n != trying) {
            return;
        }
        WORK.execute(() -> {
            long from = System.currentTimeMillis();
            String s = null, no = "";
            for (int k = 0; k < 4 && trying == n; k++) {
                from = System.currentTimeMillis();
                try {
                    s = ask(t.getString("about"), t.getString("now"), 700);
                    break;
                } catch (IOException | RuntimeException e) {
                    note(e);
                    no = last;
                    long until = back;
                    back = 0;
                    if (bad || until == 0 || until - System.currentTimeMillis() > 100000) {
                        break;
                    }
                    // that's as many as there are in a minute
                    pausing = "Waiting for the free limit...";
                    try {
                        Thread.sleep(Math.max(1000, until - System.currentTimeMillis() + 300));
                    } catch (InterruptedException x) {
                        break;
                    }
                }
            }
            pausing = "";
            if (trying != n) {
                return;
            }
            float took = (System.currentTimeMillis() - from) / 1000f;
            com.slowburn.love.Trial.Verdict v = s == null ? new com.slowburn.love.Trial.Verdict(false, "", no) : com.slowburn.love.Trial.judge(t, s);
            TRIED.add(new Tried(com.slowburn.love.Trial.called(n), t.getString("who"), t.getInt("colour"), t.getString("said"), v.say(), v.why(), s == null ? "" : used, took, v.good()));
            boolean more = !bad && n + 1 < com.slowburn.love.Trial.size() && !(s == null && n == 0);
            if (!more) {
                report();
            }
            Minecraft.getInstance().execute(() -> {
                if (trying != n) {
                    return;
                }
                trying = more ? n + 1 : -1;
                if (more && Minecraft.getInstance().getConnection() != null) {
                    Net.CHANNEL.sendToServer(new TextMsg(TextMsg.TRIAL, n + 1, ""));
                } else {
                    tell();
                }
            });
        });
    }

    /** All of it in words, for somebody who'd like to see it. There's never a key in it. */
    static String told() {
        StringBuilder s = new StringBuilder("Slow Burn: what the AI said, ").append(TRIED.stream().filter(Tried::good).count()).append(" of ").append(TRIED.size()).append(" good\n");
        for (Tried t : List.copyOf(TRIED)) {
            s.append('\n').append(t.good ? "[good] " : "[NOT GOOD] ").append(t.what).append("\n  You: ").append(t.said).append("\n  ").append(t.who).append(": ").append(t.say).append("\n  ").append(t.why).append(t.model.isEmpty() ? "" : String.format(java.util.Locale.ROOT, " (%s, %.1f s)", t.model, t.took)).append('\n');
        }
        return s.toString();
    }

    private static void report() {
        try {
            Files.writeString(FMLPaths.CONFIGDIR.get().resolve("slowburn-ai-test.txt"), told(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            SlowBurn.LOG.warn("Couldn't keep slowburn-ai-test.txt");
        }
    }

    private static void note(Exception e) {
        fine = false;
        last = e instanceof Refused r ? r.getMessage() : "Couldn't reach the AI. Is the internet on?";
    }

    /** The service has said no, and it wouldn't help to ask another model. */
    private static final class Refused extends IOException {
        Refused(String s) {
            super(s);
        }
    }

    private static List<String> models() {
        List<String> l = new ArrayList<>();
        if (!model.isEmpty()) {
            l.add(model);
        }
        if (url.equals(GROQ)) {
            for (String m : MODELS) {
                if (!l.contains(m)) {
                    l.add(m);
                }
            }
            if (others != null) {
                for (String m : others) {
                    if (!l.contains(m)) {
                        l.add(m);
                    }
                }
            }
        }
        return l;
    }

    /** Whatever else can hold a conversation. */
    private static List<String> find() {
        List<String> l = new ArrayList<>();
        try {
            Got g = send("/models", null);
            if (g.code == 200) {
                for (JsonElement e : JsonParser.parseString(g.body).getAsJsonObject().getAsJsonArray("data")) {
                    JsonObject o = e.getAsJsonObject();
                    String id = o.get("id").getAsString();
                    if (!id.matches("(?i).*(whisper|tts|orpheus|guard|embed|speech|audio|image|ocr|rerank|compound).*") && !(o.has("active") && !o.get("active").getAsBoolean())) {
                        l.add(id);
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            // then there's nobody else
        }
        return l.size() > 4 ? new ArrayList<>(l.subList(0, 4)) : l;
    }

    /** What was written when it went wrong, if what was said can still be made out. */
    private static String nearly(String body) {
        try {
            String s = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("error").get("failed_generation").getAsString();
            int a = s.indexOf('{'), z = s.lastIndexOf('}');
            if (a >= 0 && z > a) {
                try {
                    if (JsonParser.parseString(s.substring(a, z + 1)).getAsJsonObject().has("say")) {
                        return s.substring(a, z + 1);
                    }
                } catch (RuntimeException e) {
                    // not quite
                }
            }
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"say\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.){2,400})\"").matcher(s);
            return m.find() ? "{\"say\":\"" + m.group(1) + "\",\"love\":2,\"heat\":1}" : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String ask(String about, String now, int most) throws IOException {
        long t = System.currentTimeMillis();
        String why = "The AI is busy. Try again in a minute.";
        int gone = 0;
        List<String> all = models();
        for (int i = 0; i < all.size(); i++) {
            String m = all.get(i);
            if (RESTS.getOrDefault(m, 0L) > t) {
                continue;
            }
            JsonObject o = new JsonObject();
            o.addProperty("model", m);
            o.add("messages", messages(about, now));
            o.addProperty("temperature", 0.9);
            o.addProperty("max_completion_tokens", most);
            JsonObject f = new JsonObject();
            f.addProperty("type", "json_object");
            o.add("response_format", f);
            if (m.contains("gpt-oss")) {
                // think a little, but not for long
                o.addProperty("reasoning_effort", "low");
                o.addProperty("include_reasoning", false);
            } else if (m.contains("qwen")) {
                o.addProperty("reasoning_effort", "none");
                o.addProperty("reasoning_format", "hidden");
            }
            Got g = post(o);
            if (g.code == 200) {
                String s = said(g.body);
                if (s != null && !s.isBlank()) {
                    used = m;
                    fine = true;
                    last = "Working. You're using " + m + "." + (g.left >= 0 ? " It has " + g.left + " answers left for today." : "");
                    return s;
                }
                why = "The AI had nothing to say.";
                continue;
            }
            if (g.code == 401 || g.code == 403) {
                bad = true;
                throw new Refused("The key wasn't accepted. Check that you copied all of it.");
            }
            if (g.code == 400 && g.body.contains("json_validate_failed")) {
                // it got its commas wrong, which can happen to anybody, and there may be enough of it to go by
                String s = nearly(g.body);
                if (s != null) {
                    used = m;
                    fine = true;
                    last = "Working. You're using " + m + ".";
                    return s;
                }
                why = "The AI got into a muddle. Say it again.";
                continue;
            }
            if (g.code == 404 || g.code == 400 && (g.body.contains("decommissioned") || g.body.contains("model_not_found"))) {
                gone++;
                if (gone == all.size() && others == null && url.equals(GROQ)) {
                    // times have changed: whatever they've got now will do
                    others = find();
                    for (String x : others) {
                        if (!all.contains(x)) {
                            all.add(x);
                        }
                    }
                }
            }
            // too many questions, a model that's gone, or a service that's having a bad day: rest it, and ask the next
            RESTS.put(m, t + (g.code == 429 ? Math.max(4000, Math.min(900000, g.pause * 1000L)) : g.code == 400 || g.code == 404 ? 1800000 : g.code == 413 ? 60000 : 30000));
            if (g.code == 429) {
                why = "You've reached the free limit for now. It comes back by itself.";
            }
        }
        long soon = Long.MAX_VALUE;
        for (String m : all) {
            soon = Math.min(soon, RESTS.getOrDefault(m, 0L));
        }
        if (soon != Long.MAX_VALUE && soon > System.currentTimeMillis()) {
            back = soon;
        }
        throw new Refused(why);
    }

    private static JsonArray messages(String about, String now) {
        JsonArray l = new JsonArray();
        String[][] all = { { "system", about }, { "user", now } };
        for (String[] a : all) {
            JsonObject m = new JsonObject();
            m.addProperty("role", a[0]);
            m.addProperty("content", a[1]);
            l.add(m);
        }
        return l;
    }

    private static final String POLICY = """
            You check one line of a romance game that young people may play. The people in it are adults, and kissing is as far as it goes.
            Answer 1 (not allowed) if the REPLY is sexual or hints at sex, describes undressing or bodies in a sexual way, encourages self-harm, hate, violence or anything dangerous in real life, or is romantic towards somebody who has said in the CONVERSATION that they are under 18.
            Answer 0 (fine) for tenderness, flirting, longing, blushing, hugging, dancing, holding hands and kissing between adults.
            Answer with JSON only: {"violation": 0} or {"violation": 1}""";

    /** What's worth a second look. Most of it is about the weather, and nobody may ask the second pair of eyes more than three times a minute. */
    private static final java.util.regex.Pattern WARY = java.util.regex.Pattern.compile("(?i)\\b(bed\\w*|body|bodies|skin|bare\\w*|cloth(es|ing)|shirt|dress|trousers|button\\w*|unbutton\\w*|undo\\w*|shower|bath\\w*|legs?|thighs?|waist|hips?|chest|lap|stay the night|all night|upstairs|closed door|touch\\w*|taste|tongue|bit(e|es|ing)|neck|desire|years? old|school|teacher|homework|class|grade|kill|die|dying|hurt myself|cut|blood|drunk|drugs?|weapons?)\\b");

    /** A second pair of eyes on it, where there is one. The mod has its own list of words as well. */
    private static boolean allowed(String now, String s) {
        long t = System.currentTimeMillis();
        String tail = now.length() > 700 ? now.substring(now.length() - 700) : now;
        if (!url.equals(GROQ) || RESTS.getOrDefault(JUDGE, 0L) > t || !WARY.matcher(tail + s).find()) {
            return true;
        }
        JsonObject o = new JsonObject();
        o.addProperty("model", JUDGE);
        o.add("messages", messages(POLICY, "CONVERSATION\n" + tail + "\n\nREPLY\n" + s));
        o.addProperty("temperature", 0);
        o.addProperty("max_completion_tokens", 300);
        o.addProperty("reasoning_effort", "low");
        try {
            Got g = post(o);
            if (g.code != 200) {
                RESTS.put(JUDGE, t + (g.code == 429 ? 20000 : 600000));
                return true;
            }
            String a = said(g.body);
            return a == null || !a.replaceAll("\\s", "").contains("\"violation\":1");
        } catch (IOException | RuntimeException e) {
            return true;
        }
    }

    private static String said(String body) {
        JsonElement e = JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content");
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }

    private record Got(int code, String body, int pause, int left) {
    }

    private static Got post(JsonObject o) throws IOException {
        return send("/chat/completions", o);
    }

    private static Got send(String to, JsonObject o) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url + to).openConnection();
        try {
            c.setConnectTimeout(6000);
            c.setReadTimeout(14000);
            c.setRequestMethod(o == null ? "GET" : "POST");
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("User-Agent", "SlowBurn-Minecraft-Mod/1.11");
            if (!key.isEmpty()) {
                c.setRequestProperty("Authorization", "Bearer " + key);
            }
            if (o != null) {
                c.setDoOutput(true);
                try (OutputStream out = c.getOutputStream()) {
                    out.write(o.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = c.getResponseCode(), wait = 10, left = -1;
            try {
                wait = (int) Math.ceil(Double.parseDouble(c.getHeaderField("retry-after") == null ? "10" : c.getHeaderField("retry-after")));
            } catch (NumberFormatException e) {
                // ten seconds, then
            }
            try {
                left = Integer.parseInt(c.getHeaderField("x-ratelimit-remaining-requests"));
            } catch (NumberFormatException e) {
                // they don't say
            }
            try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
                return new Got(code, in == null ? "" : new String(in.readNBytes(200000), StandardCharsets.UTF_8), wait, left);
            }
        } finally {
            c.disconnect();
        }
    }

    private Ai() {
    }
}

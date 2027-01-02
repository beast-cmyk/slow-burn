package com.slowburn.love;

import com.slowburn.SlowBurn;
import com.slowburn.person.Mood;
import com.slowburn.person.Who;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What people make of what you say to them when there's no AI to think about it: what was meant, what they'd say to that, and what
 * comes of it. What there is to know is in data/slowburn/wits.txt, and what only one of them would say is with everything else they say.
 */
final class Wits {
    /** One thing that can be meant. */
    private static final class Meant {
        String key, does = "", deed = "", keep = "";
        final List<String> needs = new ArrayList<>(), lines = new ArrayList<>();
        final List<Pattern> ways = new ArrayList<>();
        Mood mood = Mood.WARM;
        int love, heat;
        boolean weak, last;
    }

    /** Something they'd like to know. */
    private static final class Asked {
        String id, keep = "", fact = "", back = "";
        final List<String> needs = new ArrayList<>(), lines = new ArrayList<>(), any = new ArrayList<>(), yes = new ArrayList<>(), no = new ArrayList<>();
    }

    /** What they're in the middle of, with one person: what was asked, what was said, and what there's been enough of. */
    static final class Thread {
        private String asked = "", before = "", last = "";
        private final Map<String, Integer> often = new HashMap<>();
        private int quiet;
    }

    /** What something you've said is worth, whoever answers it. */
    record Worth(int love, int heat, boolean unkind) {
    }

    private static Map<String, List<Meant>> byKey;
    private static List<Meant> all;
    private static List<Asked> questions;
    private static final Map<String, String> ABOUT = new HashMap<>();
    private static final Map<String, Deque<String>> LATELY = new HashMap<>();
    private static final Random R = new Random();

    // ------------------------------------------------------------------ what's written down

    private static synchronized void load() {
        if (all != null) {
            return;
        }
        List<Meant> l = new ArrayList<>();
        List<Asked> q = new ArrayList<>();
        Map<String, List<Meant>> m = new HashMap<>();
        try (InputStream in = Wits.class.getResourceAsStream("/data/slowburn/wits.txt")) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String s;
            Meant now = null;
            Asked ask = null;
            while ((s = r.readLine()) != null) {
                s = s.trim();
                if (s.isEmpty() || s.startsWith("//")) {
                    continue;
                }
                if (s.startsWith("==")) {
                    now = head(s.substring(2).trim().split("\\s+"));
                    ask = null;
                    l.add(now);
                    m.computeIfAbsent(now.key, k -> new ArrayList<>()).add(now);
                } else if (s.startsWith("??")) {
                    ask = new Asked();
                    now = null;
                    String[] w = s.substring(2).trim().split("\\s+");
                    ask.id = w[0];
                    for (int i = 1; i < w.length; i++) {
                        if (w[i].startsWith("keep:")) {
                            ask.keep = w[i].substring(5);
                        } else if (w[i].startsWith("fact:")) {
                            ask.fact = w[i].substring(5).replace('_', ' ');
                        } else if (w[i].startsWith("needs:")) {
                            ask.needs.add(w[i].substring(6));
                        }
                    }
                    q.add(ask);
                } else if (s.startsWith("about ")) {
                    int e = s.indexOf('=');
                    ABOUT.put(s.substring(6, e).trim(), s.substring(e + 1).trim());
                } else if (ask != null) {
                    (s.startsWith("yes=") ? ask.yes : s.startsWith("no=") ? ask.no : s.startsWith("=") ? ask.any : ask.lines).add(s.substring(s.startsWith("yes=") ? 4 : s.startsWith("no=") ? 3 : s.startsWith("back=") ? 5 : 1).trim());
                    if (s.startsWith("back=")) {
                        ask.back = ask.lines.remove(ask.lines.size() - 1);
                    }
                } else if (now != null && s.charAt(0) == '/') {
                    now.ways.add(Pattern.compile(s.substring(1).trim()));
                } else if (now != null && s.charAt(0) == ':') {
                    now.lines.add(s.substring(1).trim());
                }
            }
        } catch (IOException | RuntimeException e) {
            SlowBurn.LOG.error("Nobody has their wits about them", e);
        }
        byKey = m;
        questions = q;
        all = l;
    }

    private static Meant head(String[] w) {
        Meant m = new Meant();
        m.key = w[0];
        for (int i = 1; i < w.length; i++) {
            String s = w[i];
            if (s.startsWith("mood:")) {
                m.mood = Mood.of(s.substring(5));
            } else if (s.matches("love[+-]\\d+")) {
                m.love = Integer.parseInt(s.substring(4).replace("+", ""));
            } else if (s.matches("heat[+-]\\d+")) {
                m.heat = Integer.parseInt(s.substring(4).replace("+", ""));
            } else if (s.startsWith("do:")) {
                m.does = s.substring(3);
            } else if (s.startsWith("deed:")) {
                m.deed = s.substring(5);
            } else if (s.startsWith("keep:")) {
                m.keep = s.substring(5);
            } else if (s.equals("weak")) {
                m.weak = true;
            } else if (s.equals("noq") || s.startsWith("ask:")) {
                m.last = true;
            } else {
                m.needs.add(s);
            }
        }
        return m;
    }

    private static Meant get(String key) {
        load();
        List<Meant> l = byKey.get(key);
        return l == null ? null : l.get(0);
    }

    // ------------------------------------------------------------------ what was said

    private static final String[][] SHORT = { { "u", "you" }, { "ya", "you" }, { "yu", "you" }, { "ur", "your" }, { "r", "are" }, { "im", "i'm" }, { "iam", "i'm" }, { "ive", "i've" }, { "ill", "i'll" }, { "dont", "don't" }, { "doesnt", "doesn't" }, { "didnt", "didn't" }, { "cant", "can't" }, { "wont", "won't" }, { "isnt", "isn't" }, { "wasnt", "wasn't" },
            { "youre", "you're" }, { "thats", "that's" }, { "whats", "what's" }, { "hows", "how's" }, { "wheres", "where's" }, { "whos", "who's" }, { "its", "it's" }, { "lets", "let's" }, { "luv", "love" }, { "lov", "love" }, { "wanna", "want to" }, { "gonna", "going to" }, { "gotta", "got to" }, { "gimme", "give me" }, { "lemme", "let me" }, { "pls", "please" }, { "plz", "please" }, { "plss", "please" }, { "thx", "thanks" }, { "tysm", "thank you so much" },
            { "ily", "i love you" }, { "ilysm", "i love you so much" }, { "ilu", "i love you" }, { "imy", "i miss you" }, { "idk", "i don't know" }, { "wyd", "what are you doing" }, { "hru", "how are you" }, { "gm", "good morning" }, { "gn", "good night" }, { "bf", "boyfriend" }, { "gf", "girlfriend" }, { "k", "ok" }, { "kk", "ok" }, { "wat", "what" }, { "wht", "what" }, { "wut", "what" }, { "rn", "right now" }, { "bc", "because" }, { "cuz", "because" }, { "coz", "because" }, { "abt", "about" }, { "ppl", "people" },
            { "tmrw", "tomorrow" }, { "2nite", "tonight" }, { "n", "and" }, { "nd", "and" }, { "da", "the" }, { "teh", "the" }, { "y", "why" }, { "yr", "your" }, { "yor", "your" }, { "yore", "your" }, { "btw", "by the way" }, { "fav", "favourite" }, { "fave", "favourite" }, { "msg", "message" }, { "hapy", "happy" }, { "gud", "good" }, { "gr8", "great" }, { "b4", "before" }, { "2", "to" }, { "4", "for" }, { "wid", "with" }, { "wth", "with" }, { "hav", "have" }, { "shud", "should" }, { "cud", "could" }, { "wud", "would" }, { "srry", "sorry" }, { "sry", "sorry" } };
    private static final Map<String, String> QUICK = new HashMap<>();
    /** Words that matter, which a slip of the finger might have been meant to be; and words that are only like them, and mean themselves. */
    private static final Set<String> WORDS = new java.util.LinkedHashSet<>(Arrays.asList(("beautiful gorgeous handsome pretty adorable stunning attractive favourite favorite remember because together forehead shoulder whisper dance dancing cinema picnic aquarium closer tonight tomorrow marry married sorry missed morning goodnight flower flowers hands fingers holding kissing kissed cheek smile smiling laugh laughing voice dress girlfriend boyfriend thinking nervous blushing jealous perfect special amazing wonderful lovely lonely tired happy "
            + "sunset dinner coffee umbrella fishing needle fireworks midnight sunrise secret scared afraid please really something nothing everything nobody someone watch stars").split(" ")));
    private static final Set<String> KNOWN = new HashSet<>(Arrays.asList("stare start starts stats stairs merry carry carried worry worried lorry curry hurry lower slower flavour close closed closet clover loser chance change check cheer cheers creek cheese hear heard heads heart heats where there white write wrote right night light might sight fight think thing things thank thanks house horse mouse press cress hatch match catch fetch batch patch witch missing wishing dishing fishes listen bands lands sands wands handy petty party empty scored shared spared snared stared fired hired wired tried tied dried cried diner winner thinner sinner toffee mourning warning evening moaning singer finger hunger anger danger stranger story store stone stage share shape shore short shirt skirt smell small smart swear sweet sheet dreams dream dressed drive drink doing going being seeing getting putting sitting having making taking baking caking walking talking working cooking looking booking hooking waiting hating dating eating beating meeting melting building built build bought brought fought caught taught laughed smiled singing ringing bringing playing paying saying staying praying passed pissed kicked picked packed locked blocked rushing brushing crushing pushing flushing flashing jewels zealous lively likely lovers loved loves lover liver river never ever every very quiet quite quick quickly sleep sleepy slept table tables stable people purple person perhaps another other others mother father brother sister water after later letter better butter bitter battle bottle little middle riddle puddle needled noodle needles beetle season reason poison prison summer winter spring autumn second seconds minute minutes month months monday friday sunday saturday tuesday wednesday thursday school stool spoon spoons piece place places peace police please pleased pleasure measure treasure market monkey money honey hockey jockey turkey donkey rocket pocket racket jacket basket ticket bucket secrets sacred scarred nearly early yearly nobody anybody somebody everybody anyone someone everyone anything creeper zombie zombies skeleton spider diamond diamonds minecraft village villager castle portal nether dragon pickaxe sword armour armor potion potions planks wooden cobble torch torches furnace chest chests bored boring board bread break broad brave bravery grave gravel travel trouble double bubble simple sample single jingle jungle angle angel angry hungry happen happened happens funny sunny penny pennies twenty thirty country county could would should must shall still skill spill until about above among along alone again against always away today".split(" ")));

    static {
        for (String[] s : SHORT) {
            QUICK.put(s[0], s[1]);
        }
    }

    /** The same thing, as it would be said by somebody with all day to type it. */
    static String plain(String s) {
        s = s.toLowerCase(Locale.ROOT).replace('\u2019', '\'').replace('\u2018', '\'').replaceAll("[{}@|\\u00a7\\\\]", "").replaceAll("([a-z])\\1{2,}", "$1$1").replaceAll("\\s+", " ").trim();
        StringBuilder b = new StringBuilder();
        for (String w : s.split(" ")) {
            Matcher m = Pattern.compile("^([^a-z0-9']*)([a-z0-9']+)(.*)$").matcher(w);
            if (!m.matches()) {
                b.append(w).append(' ');
                continue;
            }
            String word = m.group(2), q = QUICK.get(word);
            b.append(m.group(1)).append(q != null ? q : mend(word)).append(m.group(3)).append(' ');
        }
        return b.toString().trim();
    }

    private static String mend(String w) {
        if (w.length() < 5 || WORDS.contains(w) || KNOWN.contains(w) || !w.matches("[a-z]+")) {
            return w;
        }
        String one = w.replaceAll("([a-z])\\1", "$1");
        for (String k : WORDS) {
            if (k.length() > 3 && k.replaceAll("([a-z])\\1", "$1").equals(one)) {
                return k;
            }
        }
        int most = w.length() >= 8 ? 2 : 1, best = most + 1;
        String found = w;
        for (String k : WORDS) {
            if (k.length() < 5 || Math.abs(k.length() - w.length()) > most) {
                continue;
            }
            if (k.startsWith(w) || w.startsWith(k)) {
                // a longer or a shorter form of it, and not a slip
                return w;
            }
            int d = apart(w, k, most);
            if (d < best) {
                best = d;
                found = k;
            } else if (d == best && best <= most && k.charAt(0) == w.charAt(0) && found.charAt(0) != w.charAt(0)) {
                found = k;
            }
        }
        return found;
    }

    /** How many slips there are between two words; letters that changed places are one. */
    private static int apart(String a, String b, int most) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            for (int k = 0; k <= b.length(); k++) {
                if (i == 0 || k == 0) {
                    d[i][k] = i + k;
                    continue;
                }
                int c = a.charAt(i - 1) == b.charAt(k - 1) ? 0 : 1;
                d[i][k] = Math.min(Math.min(d[i - 1][k] + 1, d[i][k - 1] + 1), d[i - 1][k - 1] + c);
                if (i > 1 && k > 1 && a.charAt(i - 1) == b.charAt(k - 2) && a.charAt(i - 2) == b.charAt(k - 1)) {
                    d[i][k] = Math.min(d[i][k], d[i - 2][k - 2] + 1);
                }
            }
        }
        return Math.min(d[a.length()][b.length()], most + 1);
    }

    /** Somebody who needs more than a game. */
    private static final Pattern TROUBLE = Pattern.compile("\\b(kill(ing)? myself|suicid\\w*|end (my life|it all)|(want|wanted|going|wish i could|ready) to die|(hurt|hurting|cut|cutting|harm|harming) myself|self ?harm|(don't|do not) want to (live|be alive|exist|be here any ?more|wake up)|no (reason|point) (to|in) (live|living|going on)|better off (dead|without me)|nobody would (care|notice|miss me) if i|(he|she|they|my (dad|father|mum|mom|mother|uncle|aunt|brother|husband|wife|boyfriend|girlfriend|teacher|stepdad|stepmum|stepmom|boss)) (hits|hit|beats|beat|hurts|hurt|abuses|abused|touches|touched) me|(being|been|am|i'm|was) (abused|beaten|molested))\\b");

    static boolean trouble(String s) {
        return TROUBLE.matcher(plain(s)).find();
    }

    // ------------------------------------------------------------------ where to

    private static final String[][] DATES = { { "picnic", "picnic|meadow" }, { "stars", "stars?|star ?gaz\\w*|the hill" }, { "dance", "danc\\w*.{0,24}(square|lanterns?)|(square|lanterns?).{0,24}danc\\w*" }, { "fishing", "fish|fishing|the pier" }, { "rain", "umbrella|walk in the rain" }, { "cafe", "caf[e\u00e9]|coffee|lemon cake" }, { "dinner", "dinner|candle ?light|candles?|restaurant|terrace" },
            { "rooftop", "roof ?top|roof|watch ?tower|sunrise" }, { "kitchen", "cook|cooking|bake|my (place|house|home|cottage)|our (place|house|home|cottage)" }, { "fire", "(by|my|the|your) fire|fire ?place|campfire" }, { "newyear", "fireworks|midnight|new year'?s?" }, { "doorway", "long way home|walk (me|you) home" }, { "cinema", "cinema|movies?|films?|the pictures|theatre|theater" }, { "needle", "needle|sky ?scraper|tower|top of the" },
            { "wheel", "(big |ferris )?wheel|fair|fairground" }, { "aquarium", "aquarium" } };
    private static final Pattern GOING = Pattern.compile("\\b(go|going|let's|want to|would you like|shall we|should we|can we|could we|take|come|date|together|with (me|you)|visit|see|watch|how about|what about|have|ride|up for|join me)\\b"), LIKES = Pattern.compile("^(do|did|are|have) you (ever |like|love|enjoy|hungry)");

    /** Where that would be, if it's somewhere. */
    private static String place(String s, boolean sure) {
        if (sure && s.split(" ").length < 6) {
            // they're choosing, and it's only the name of it
            s = "go to " + s;
        }
        if (!GOING.matcher(s).find() || LIKES.matcher(s).find() && !s.contains("with me")) {
            return "";
        }
        for (String[] d : DATES) {
            if (Pattern.compile("\\b(" + d[1] + ")\\b").matcher(s).find()) {
                return d[0];
            }
        }
        return "";
    }

    /** Why not now, if it's only a question of the hour. */
    private static String whyNot(Talk t, String date) {
        Script.Scene s = Script.get(t.who, "date." + date);
        if (s == null) {
            return "@notnow";
        }
        for (String w : s.when) {
            if (w.contains("=") && !w.contains(">=") || w.equals("often") || w.equals("once") || t.is(w)) {
                continue;
            }
            return switch (w) {
                case "night", "late" -> "There? It's got to be dark for that. Ask me again tonight. I'm saying yes now, so that it's settled.";
                case "day" -> "In the dark? We'd fall over it. Ask me in the morning, and I'll be ready before you are.";
                case "evening" -> "That wants an evening. Come and find me when the sun's going down, and I'll say yes.";
                case "dry" -> "In this? We'd have to swim there. When it clears up. I'd really like to, when it clears up.";
                case "rain" -> "It's got to be raining for that one. Wait until it rains, and come and find me.";
                case "city" -> "There isn't one, yet. They keep on saying that they'll build one.";
                default -> "I'd like that. Let's get to know each other a bit first, and then ask me again.";
            };
        }
        return "@notnow";
    }

    // ------------------------------------------------------------------ what it's about

    private static final Map<String, String> SWAP = Map.ofEntries(Map.entry("i", "you"), Map.entry("me", "you"), Map.entry("my", "your"), Map.entry("mine", "yours"), Map.entry("myself", "yourself"), Map.entry("i'm", "you're"), Map.entry("i've", "you've"), Map.entry("i'll", "you'll"), Map.entry("i'd", "you'd"), Map.entry("am", "are"), Map.entry("your", "my"), Map.entry("yours", "mine"), Map.entry("yourself", "myself"),
            Map.entry("you're", "I'm"), Map.entry("you've", "I've"), Map.entry("you'll", "I'll"), Map.entry("you'd", "I'd"), Map.entry("we", "you"), Map.entry("our", "your"), Map.entry("us", "you"));
    private static final Set<String> VERBS = Set.of("are", "were", "was", "have", "had", "do", "did", "can", "could", "will", "would", "should", "look", "make", "made", "said", "know", "like", "love", "seem", "never", "always", "don't", "didn't", "can't", "won't", "need", "want", "feel", "think", "smell", "sound", "got", "came", "went");

    /** The same words from the other side. */
    private static String turned(String s) {
        String[] w = s.split(" ");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            String core = w[i].replaceAll("[,;:]+$", ""), tail = w[i].substring(core.length()), o = SWAP.get(core);
            if (core.equals("you")) {
                String next = i + 1 < w.length ? w[i + 1].replaceAll("[,;:]+$", "") : "";
                o = VERBS.contains(next) ? "I" : "me";
            } else if (core.equals("was") && i > 0 && w[i - 1].equals("i")) {
                o = "were";
            } else if (core.equals("are") && i > 0 && w[i - 1].equals("you")) {
                o = "am";
            }
            b.append(i > 0 ? " " : "").append(o == null ? core : o).append(tail);
        }
        return b.toString();
    }

    private static final Pattern FILLER = Pattern.compile("^(well|um+|uh+|hm+|oh|so|i think|i guess|maybe|probably|definitely|honestly|it's|it is|it was|that's|that would be|it would be|i'd say|i would say|i('d)? (really |also |just )?(like|love|want|prefer|choose|pick|miss|wanted to be)|my favou?rite( \\w+)? (is|would be)|favou?rite|mine('s| is)|to be|the answer is|just|and|a bit of|some|of course),? +");
    private static final Pattern ENDS = Pattern.compile("( (too|as well|so much|a lot|very much|the most|more than anything|today|right now|now|please|though|i think|i guess|lol|haha|of course|with me|to me))+$");

    /** What's left of an answer when everything that isn't the answer has been taken off it. Nothing, if it's too long to say back. */
    private static String gist(String s) {
        s = s.split("(?<=[a-z])[.!?;]+( |$)")[0].replaceAll("[.!?,;:)(\"]+$", "").trim();
        for (int i = 0; i < 4; i++) {
            Matcher m = FILLER.matcher(s);
            if (!m.find() || m.end() >= s.length()) {
                break;
            }
            s = s.substring(m.end());
        }
        s = s.replaceFirst("^to (?=\\w+ )", "");
        s = turned(ENDS.matcher(s).replaceAll("").trim());
        return s.isEmpty() || s.length() > 42 || s.split(" ").length > 7 || Mind.tooFar(s) ? "" : s.replaceAll("\\bi\\b", "I");
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static final Pattern EITHER = Pattern.compile("^(?:so |ok |okay )?(?:would you rather|do you (?:prefer|like)|which(?: one)?(?: is better| do you (?:like|prefer))?,?|what(?:'s| is) better,?|what do you (?:like|prefer)(?: more)?,?)? ?(?:have |be |go |eat |drink )?([\\w' ]{2,24}) or ([\\w' ]{2,24})\\??$"), LIKE = Pattern.compile("\\bdo you (?:really |also |even )?(?:like|love|enjoy|want|fancy|prefer) (?!me\\b)(.{2,40}?)\\??$"), FAV = Pattern.compile("\\b(?:what(?:'s| is| are) your |your |who(?:'s| is) your |do you have a )favou?rite (.{2,30}?)\\??$"), EVER = Pattern.compile("\\b(have you (?:ever )?|did you ever |ever )(.{3,50}?)\\??$"), CAN = Pattern.compile("^(?:so |and |but )?(?:can|could) you (.{3,40}?)\\??$"),
            BELIEVE = Pattern.compile("\\bbelieve in (.{2,30}?)\\??$"), THINK = Pattern.compile("\\bdo you (?:ever |often |still |sometimes )?think about (.{2,40}?)\\??$|\\bwhat do you (?:think|feel|know|say) (?:about|of) (.{2,40}?)\\??$|\\btell me about (.{2,40}?)[.?!]*$|\\b(?:do|did) you know (.{2,30}?)\\??$|\\bhow do you feel about (.{2,40}?)\\??$");

    /** Questions that can be about anything at all. */
    private static Said anything(Talk t, String s) {
        Matcher m = EITHER.matcher(s);
        int whose = t.who.ordinal() * 31;
        if (m.find()) {
            String a = gist(m.group(1)), b = gist(m.group(2));
            if (!a.isEmpty() && !b.isEmpty() && !b.equals("not")) {
                return said(t, "either", ((a + b).hashCode() + whose & 1) == 0 ? a : b);
            }
        }
        m = THINK.matcher(s);
        if (m.find()) {
            String w = "";
            for (int i = 1; i <= m.groupCount(); i++) {
                w = m.group(i) != null ? m.group(i) : w;
            }
            Said of = about(t, w);
            return of != null ? of : said(t, "opinion", gist(w));
        }
        m = FAV.matcher(s);
        if (m.find()) {
            return said(t, "favourite", gist(m.group(1)));
        }
        m = LIKE.matcher(s);
        if (m.find()) {
            Said of = about(t, m.group(1));
            String it = gist(m.group(1));
            return of != null ? of : said(t, Math.floorMod(it.hashCode() * 7 + whose, 4) == 0 ? "dislike" : "like", it);
        }
        m = BELIEVE.matcher(s);
        if (m.find()) {
            return said(t, "believe", gist(m.group(1)));
        }
        m = EVER.matcher(s);
        if (m.find()) {
            return said(t, Math.floorMod(m.group(2).hashCode() + whose, 2) == 0 ? "everyes" : "everno", "");
        }
        m = CAN.matcher(s);
        if (m.find()) {
            return said(t, Math.floorMod(m.group(1).hashCode() + whose, 3) == 0 ? "canno" : "canyes", "");
        }
        return null;
    }

    private static final String[][] THINGS = { { "rain", "the rain|rain|storms?" }, { "sea", "the sea|the ocean|sea|ocean" }, { "city", "the city|the new city|city" }, { "love", "love|romance|falling in love" } };

    /** What's thought of somebody, or of something that everybody here has thought about. */
    private static Said about(Talk t, String s) {
        for (Who w : Who.values()) {
            if (Pattern.compile("\\b(" + w.first().toLowerCase(Locale.ROOT) + "|" + w.full.substring(w.full.indexOf(' ') + 1).toLowerCase(Locale.ROOT) + ")\\b").matcher(s).find()) {
                Meant m = get("about");
                String a = ABOUT.get(w == t.who ? "me" : w.id()), own = Script.own(t.who, "w.about");
                return a == null ? null : new Said(m, (own != null && w != t.who && R.nextInt(3) > 0 ? own + " // " : "") + a, "");
            }
        }
        for (String[] a : THINGS) {
            if (s.trim().replaceAll("[?.!]+$", "").matches("(what('s| is) |what about |and )?(" + a[1] + ")")) {
                return new Said(get("about"), ABOUT.get(a[0]), "");
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ what's said to it

    private record Said(Meant meant, String line, String it) {
    }

    private static Said said(Talk t, String key, String it) {
        Meant m = get(key);
        String l = m == null ? null : line(t, key, it);
        return l == null ? null : new Said(m, l, it);
    }

    /** One of the things that can be said to that, and that hasn't been said lately: as a rule, one that only they would say. */
    private static String line(Talk t, String key, String it) {
        List<String> own = new ArrayList<>(), any = new ArrayList<>();
        String o = Script.own(t.who, "w." + key);
        if (o != null) {
            for (String s : o.split("\\|\\|")) {
                fits(t, s.trim(), it, own);
            }
        }
        load();
        for (Meant m : byKey.getOrDefault(key, List.of())) {
            for (String s : m.lines) {
                fits(t, s, it, any);
            }
        }
        return choose(t, own, any);
    }

    private static void fits(Talk t, String s, String it, List<String> to) {
        if (s.startsWith("[")) {
            int e = s.indexOf(']');
            if (!t.is(s.substring(1, e))) {
                return;
            }
            s = s.substring(e + 1).trim();
        }
        if (it.isEmpty() && (s.contains("{it}") || s.contains("{It}") || s.contains("{Echo}"))) {
            return;
        }
        to.add(s);
    }

    private static String choose(Talk t, List<String> own, List<String> any) {
        Deque<String> lately = LATELY.computeIfAbsent(t.you.getUUID() + t.who.id(), k -> new ArrayDeque<>());
        List<String> a = new ArrayList<>(own), b = new ArrayList<>(any);
        a.removeAll(lately);
        b.removeAll(lately);
        if (a.isEmpty() && b.isEmpty()) {
            a.addAll(own);
            b.addAll(any);
            // the one that was longest ago
            for (String s : lately) {
                if (a.contains(s) || b.contains(s)) {
                    a = new ArrayList<>(List.of(s));
                    b.clear();
                    break;
                }
            }
        }
        List<String> from = !a.isEmpty() && (b.isEmpty() || R.nextInt(100) < 70) ? a : b;
        if (from.isEmpty()) {
            return null;
        }
        String s = from.get(R.nextInt(from.size()));
        lately.remove(s);
        lately.addLast(s);
        while (lately.size() > 70) {
            lately.removeFirst();
        }
        return s;
    }

    /** Sayings that stand for other sayings, and the words that it's all about. */
    private static String full(Talk t, String s, String it) {
        for (int i = 0; i < 3 && s.contains("@"); i++) {
            Matcher m = Pattern.compile("@([\\w.]+)").matcher(s);
            StringBuilder b = new StringBuilder();
            while (m.find()) {
                String o = Script.own(t.who, m.group(1).replaceAll("\\.$", ""));
                m.appendReplacement(b, Matcher.quoteReplacement(o == null ? "" : o));
            }
            m.appendTail(b);
            s = b.toString();
        }
        String job = t.who.job;
        return s.replace("{it}", it).replace("{It}", cap(it)).replace("{Echo}", cap(it)).replace("{age}", "" + t.who.age).replace("{job}", job);
    }

    // ------------------------------------------------------------------ and all of it together

    private static final Set<String> SOFT = Set.of("mylike", "myhate", "myhave", "myfrom", "mydid"), SWEET = Set.of("imean", "withyou", "lookme", "kisstalk", "callyou", "losing", "likeme", "missyou", "didyoumiss", "blush", "jealousq", "staring", "look", "waitme", "heartbeat", "flirty", "eyes", "smile", "hair", "voice", "clothes", "scent", "beauty", "special", "iloveyou", "closer", "flirtme", "single"), FAIR = Set.of("colour", "secret", "fear", "family", "eyes", "smile", "hair", "voice", "clothes", "scent", "kindness", "clever", "beauty", "special", "flirty", "book", "music", "season", "place", "pet", "food", "dream", "job", "real", "reading"), PLAYS = Set.of("joke", "pet", "book", "food", "fear", "laugh", "howday", "dream");
    private static final Pattern ME = Pattern.compile("\\b(you|your|you're|you've|yours|u)\\b"), BID = Pattern.compile("^(please |just |now |then |and |ok |okay |hey |come )*(can you |could you |would you |will you |i want you to |i'd like you to )?(please |just )*(and )?(whisper|murmur|touch|stroke|caress|tuck|fix|straighten|lean|rest|put|pull|lay|smile|laugh|wave|nod|shrug|look (at me|into|in)|hide|tilt|place|press|brush|play with|bring|cup|run|wrap)\\b");

    private static final Pattern QUESTION = Pattern.compile("\\S+ \\S+ \\S+.*\\?$|^(and |so |but )?(where|what|who|why|how|when|which|do you|are you|can you|would you|could you|did you|have you|will you|am i|may i|can i|is it|is there|should i|was it|what's|who's|where's)\\b");

    private static boolean holds(Talk t, List<String> needs) {
        for (String n : needs) {
            if (!t.is(n)) {
                return false;
            }
        }
        return true;
    }

    /** What's meant by it, if it's anything that they know about. */
    private static Meant meant(Talk t, String s, boolean weak, boolean answering, String[] it) {
        load();
        boolean you = ME.matcher(s).find();
        for (Meant m : all) {
            if (m.weak != weak || m.ways.isEmpty() || !holds(t, m.needs)) {
                continue;
            }
            if (!weak && !you && (answering || s.matches("^(but |and |so |yes |no )*(my|the|a|he|she|they|it|that|this|he's|she's|they're|it's|that's|there's|everything|everybody|somebody|nobody)\\b.*")) && FAIR.contains(m.key)) {
                // something lovely, and not them
                continue;
            }
            for (Pattern p : m.ways) {
                Matcher x = p.matcher(s);
                if (x.find()) {
                    if (SOFT.contains(m.key)) {
                        if (answering) {
                            break;
                        }
                        it[0] = gist(x.groupCount() > 0 && !m.key.equals("mydid") ? x.group(x.groupCount()) : "");
                    } else if (m.key.equals("reading") && x.groupCount() > 0) {
                        it[0] = x.group(1);
                    }
                    return m;
                }
            }
        }
        return null;
    }

    /** What it's worth to them, whoever's doing the talking. Less, when it's the same thing over and over. */
    static Worth worth(Talk t, String text) {
        String s = plain(text);
        String[] it = { "" };
        Meant m = place(s, false).isEmpty() ? meant(t, s, false, !t.wits.asked.isEmpty(), it) : get("go");
        if (m == null) {
            m = meant(t, s, true, false, it);
        }
        if (m == null) {
            return new Worth(s.split(" ").length > 3 ? 3 : 2, 1, false);
        }
        int n = t.wits.often.getOrDefault(m.key, 0);
        return m.love < 0 ? new Worth(m.love, m.heat, true) : new Worth(Math.max(2, m.love * 2 / (n + 2)), m.heat * 2 / (n + 2), false);
    }

    /** It's been said, and heard. */
    static void note(Talk t, String text) {
        String[] it = { "" };
        Meant m = meant(t, plain(text), false, false, it);
        if (m != null) {
            t.wits.often.merge(m.key, 1, Integer::sum);
        }
    }

    /** What they say to that, in full: how it's taken, what it's worth, and what comes of it. */
    static Mind.Reply answer(Talk t, String text, boolean midway) {
        load();
        Thread w = t.wits;
        String s = plain(text);
        boolean young = Hearts.of(t.you).young;
        if (young) {
            return friend(t, s);
        }
        java.util.Map<String, String> can = t.can();
        String asked = w.asked, does = "", deed = "", fact = "";
        w.asked = "";
        boolean again = s.equals(w.before) && s.length() > 3;
        w.before = s;
        String[] it = { "" };
        Said a = null;
        Meant m = null;
        String where = place(s, w.last.startsWith("out") || w.last.startsWith("go"));
        Meant first = meant(t, s, false, !asked.isEmpty(), it);
        if (first != null && SOONER.contains(first.key)) {
            m = first;
        } else if (!where.isEmpty() && !midway) {
            m = get("go");
            does = "go:" + where;
            if (!can.containsKey(does)) {
                does = "";
                a = new Said(get("go.no"), t.bond().state == Bond.State.EX ? line(t, "out.no", "") : whyNot(t, where), "");
            }
        } else if (BID.matcher(s).find() && !Deeds.KISS.matcher(s).find() && !Deeds.HUG.matcher(s).find() && Deeds.of(s, Deeds.ALL) != null) {
            Deeds.Deed d = Deeds.of(s, t.deeds());
            a = said(t, d == null ? "deed.no" : "deed", "");
            m = a == null ? null : a.meant;
            deed = d == null ? "" : d.word();
        } else {
            m = first;
        }
        if (m == null && asked.isEmpty() && s.matches("^(what('s| is)|what about) .*")) {
            a = about(t, s);
            m = a == null ? null : a.meant;
        }
        if (again && m == null) {
            a = said(t, "same", "");
            m = a == null ? null : a.meant;
        }
        if (m == null && !asked.isEmpty() && !QUESTION.matcher(s).find()) {
            // it's the answer to what they wanted to know
            for (Asked q : questions) {
                if (q.id.equals(asked)) {
                    return answered(t, q, s);
                }
            }
        }
        if (m == null && !asked.isEmpty()) {
            m = meant(t, s, false, false, it);
        }
        if (a == null && m != null) {
            String key = m.key;
            if (t.bond().hurt >= 40 && !Set.of("sorry", "back", "bye", "insult", "break", "dont", "limit").contains(key)) {
                return new Mind.Reply(R.nextInt(2) == 0 ? "crossed" : "none", full(t, line(t, "cold", ""), ""), Mood.COLD, 0, 0, "", "nothing", 0, false, false);
            }
            if (t.bond().state == Bond.State.EX && SWEET.contains(key)) {
                return new Mind.Reply("down", full(t, line(t, "exes", ""), ""), Mood.SAD, 1, 1, "", "nothing", 0, false, false);
            }
            if (!m.does.isEmpty() && does.isEmpty()) {
                if (midway) {
                    return new Mind.Reply("smile", full(t, line(t, "later", ""), ""), Mood.SMIRK, 1, 2, "", "nothing", 0, false, false);
                }
                does = m.does;
                boolean free = Set.of("stop", "talk", "flirt", "bye").contains(does) || does.equals("out") && t.somewhere();
                if (!free && !can.containsKey(does)) {
                    does = "";
                    List<Meant> no = byKey.get(key + ".no");
                    if (no != null) {
                        m = no.get(0);
                        does = m.does.equals("out") && t.somewhere() ? "out" : "";
                        key = m.key;
                    }
                }
            }
            if (!m.deed.isEmpty()) {
                Deeds.Deed d = Deeds.of(m.deed, t.deeds());
                if (d == null) {
                    Meant no = get(key + ".no");
                    m = no == null ? m : no;
                    key = m.key;
                } else {
                    deed = d.word();
                }
            }
            if ((key.equals("sorry.no") || key.equals("kidding")) && t.bond().hurt > 0) {
                key = "forgive";
                does = key;
                m = get(key);
            }
            String l = line(t, key, it[0]);
            a = l == null ? null : new Said(m, l, it[0]);
            if (!m.keep.isEmpty() && !it[0].isEmpty()) {
                if (m.keep.equals("from")) {
                    // it's the name of somewhere
                    StringBuilder b = new StringBuilder();
                    for (String p : it[0].split(" ")) {
                        b.append(b.length() > 0 ? " " : "").append(p.length() > 3 ? cap(p) : p);
                    }
                    it[0] = b.toString();
                }
                t.bond().mem.put("my." + m.keep, it[0]);
                fact = switch (m.keep) {
                    case "like" -> "the player likes " + it[0];
                    case "hate" -> "the player can't stand " + it[0];
                    case "have" -> "the player has " + it[0];
                    default -> "the player comes from " + it[0];
                };
            }
        }
        if (a == null) {
            a = anything(t, s);
        }
        if (a == null) {
            Meant x = meant(t, s, true, false, it);
            a = x == null ? null : said(t, x.key, it[0]);
        }
        if (a == null) {
            String e = s.replaceAll("[.!,]+$", "");
            int n = e.split(" ").length;
            boolean mine = e.matches("^(i|i'm|i've|i'll|i'd|my|we|we're|it|it's|that|that's|there|there's|he|she|he's|she's|they|this|you|you're|your)\\b.*");
            a = said(t, mine && n > 2 && n < 10 && !e.endsWith("?") && !Mind.tooFar(e) ? "echo" : "lost", mine && n > 2 && n < 10 ? turned(e).replaceAll("\\bi\\b", "I") : "");
        }
        if (a == null) {
            a = said(t, "lost", "");
        }
        m = a.meant;
        w.last = m.key;
        int n = w.often.merge(m.key, 1, Integer::sum) - 1;
        int love = m.love > 0 ? Math.max(1, m.love * 2 / (n + 2)) : m.love, heat = m.heat > 0 ? m.heat * 2 / (n + 2) : m.heat;
        String line = full(t, a.line, a.it);
        if (!m.last && does.isEmpty() && !midway && !line.contains("?")) {
            line += more(t, w);
        } else {
            w.quiet++;
        }
        if (m.key.equals("favourite")) {
            w.asked = "any";
        }
        return new Mind.Reply(m.key.equals("bye") ? "wave" : deed.isEmpty() ? gesture(t, m.mood, love) : deed, line, m.mood, love, heat, fact, does.isEmpty() ? "nothing" : does, 0, false, false);
    }

    /** They go on from there: with something they'd like to know, or something you once told them. */
    private static String more(Talk t, Thread w) {
        int today = Talk.day(t.you);
        Bond b = t.bond();
        if (b.hurt >= 40 || b.state == Bond.State.EX) {
            return "";
        }
        List<Asked> l = new ArrayList<>();
        for (Asked q : questions) {
            String known = q.keep.isEmpty() ? null : b.mem.get("my." + q.keep);
            if (known != null && !q.back.isEmpty() && b.said.getOrDefault("back." + q.id, today - 9) < today - 3 && b.said.getOrDefault("ask." + q.id, today) < today && R.nextInt(3) == 0) {
                // it hasn't been forgotten
                b.said.put("back." + q.id, today);
                return " // " + q.back.replace("{It}", cap(known)).replace("{it}", known);
            }
            if (known == null && !q.id.equals("any") && holds(t, q.needs) && b.said.getOrDefault("ask." + q.id, today - 99) < today - 10) {
                l.add(q);
            }
        }
        if (l.isEmpty() || R.nextInt(100) >= (w.quiet < 1 ? 28 : w.quiet < 2 ? 55 : 80)) {
            w.quiet++;
            return "";
        }
        w.quiet = 0;
        Asked q = l.get(R.nextInt(l.size()));
        b.said.put("ask." + q.id, today);
        w.asked = q.id;
        return " // " + q.lines.get(R.nextInt(q.lines.size()));
    }

    private static final Pattern YES = Pattern.compile("^(oh |well |ok )*(yes|yeah|yep|yup|yea|sure|of course|definitely|absolutely|i do|i am|i was|i would|i can|i will|a (bit|little|lot)|sometimes|always|very|stay|early|probably|i think so|i'd stay)\\b"), NO = Pattern.compile("^(oh |well |um )*(no|nope|nah|never|not|none|nothing|nobody|i don't|i can't|i wasn't|i didn't|i'm not|i wouldn't|i won't|i haven't|run|late|idk|no idea|maybe)\\b");

    private static Mind.Reply answered(Talk t, Asked q, String s) {
        String it = gist(s);
        boolean no = NO.matcher(s).find(), yes = !no && YES.matcher(s).find();
        List<String> from = no && !q.no.isEmpty() ? q.no : yes && !q.yes.isEmpty() ? q.yes : q.any, good = new ArrayList<>();
        for (String l : from) {
            fits(t, l, it, good);
        }
        String l = choose(t, good, List.of());
        if (l == null) {
            l = line(t, "lost", "");
        }
        String fact = "";
        if (!no && !yes && !it.isEmpty() && !q.keep.isEmpty()) {
            t.bond().mem.put("my." + q.keep, it);
            fact = q.fact.replace("{it}", it);
        }
        t.wits.quiet = 0;
        return new Mind.Reply(gesture(t, Mood.WARM, 4), full(t, l, it), no ? Mood.SMIRK : Mood.HAPPY, 4, 2, fact, "nothing", 0, false, false);
    }

    /** With somebody who isn't grown up: a friend, and nothing else. */
    private static Mind.Reply friend(Talk t, String s) {
        String[] it = { "" };
        Meant m = meant(t, s, false, false, it);
        if (m == null) {
            m = meant(t, s, true, false, it);
        }
        String key = m == null ? "friend" : m.key.equals("bye") || PLAYS.contains(m.key) ? m.key : m.key.equals("mysad") || m.key.equals("mytired") || m.key.equals("myscared") ? "friend.sad" : m.key.equals("insult") ? "insult" : Set.of("howareyou", "doing", "hello").contains(m.key) ? "friend.how" : Set.of("why", "whyq", "what", "whatq", "how", "who", "when", "where", "doq", "really").contains(m.key) ? "friend.what" : Set.of("yes", "no", "maybe", "thanks", "laughing").contains(m.key) ? "friend.yes" : SWEET.contains(m.key) || !m.does.isEmpty() && !m.does.equals("talk") || Set.of("limit", "dont").contains(m.key) ? "friend.no" : "friend";
        String l = key.equals("bye") ? "@bye" : line(t, key, "");
        return new Mind.Reply(R.nextInt(3) == 0 ? "smile" : "none", full(t, l == null ? "@limit.young" : l, ""), Mood.WARM, key.equals("insult") ? -2 : 2, 0, "", key.equals("bye") ? "bye" : "nothing", 0, false, false);
    }

    /** What goes with it. More than a smile, when it's like that between you. */
    private static String gesture(Talk t, Mood m, int love) {
        int k = R.nextInt(100);
        Bond b = t.bond();
        if (love >= 3 && b.heat >= 35 && b.hurt < 15 && k < 58) {
            List<String> l = new ArrayList<>();
            for (Deeds.Deed d : t.deeds()) {
                if (d.both() && !d.word().equals("whisper") && (!d.word().equals("pull") || b.heat >= 65)) {
                    l.add(d.word());
                }
            }
            if (!l.isEmpty()) {
                return l.get(R.nextInt(l.size()));
            }
        }
        if (k > 62) {
            return "none";
        }
        String[] l = switch (m) {
            case HAPPY -> new String[] { "smile", "laugh", "nod", "smile" };
            case SHY -> new String[] { "down", "shy", "hide", "neck" };
            case FLUSTERED -> new String[] { "down", "hide", "neck", "heart" };
            case LOVE -> new String[] { "heart", "smile", "down" };
            case SMIRK -> new String[] { "tilt", "crossed", "hips", "smile", "shrug" };
            case SAD -> new String[] { "sigh", "down" };
            case CROSS, COLD -> new String[] { "crossed", "no" };
            case STARTLED -> new String[] { "tilt", "heart" };
            case DREAMY -> new String[] { "think", "sigh", "tilt" };
            default -> new String[] { "smile", "nod", "tilt", "think" };
        };
        return l[R.nextInt(l.length)];
    }

    // ------------------------------------------------------------------ the nearest of several answers

    private static final Set<String> SMALL = new HashSet<>(Arrays.asList("the a an and or but to of in on at it is was be am are i you me my your we us he she they them his her this that for with as so do did don't not just then than there here what who how when if up out let have has had would will can could very really say tell them their".split(" ")));

    private static Set<String> words(String s) {
        Set<String> w = new HashSet<>();
        for (String x : plain(s).replaceAll("[^a-z' ]", " ").split("\\s+")) {
            if (x.length() > 1 && !SMALL.contains(x)) {
                w.add(x.length() > 4 ? x.replaceAll("(ing|ed|ly|es|s)$", "") : x);
            }
        }
        return w;
    }

    /** Which of these is nearest to what was said, counted from one; or none of them. */
    static int nearest(String text, List<String> ways, List<String> leads) {
        String s = plain(text);
        Set<String> w = words(text);
        boolean yes = YES.matcher(s).find() || s.matches("^(please|ok|okay|i love it|let's|good idea|go on)\\b.*|^good[.!]*$"), no = NO.matcher(s).find();
        int best = 0;
        double most = 0.9;
        for (int i = 0; i < ways.size(); i++) {
            String o = plain(ways.get(i).replaceAll("^\\[[^\\]]*\\]", ""));
            double n = 0;
            Set<String> a = words(o), b = words(leads.get(i));
            for (String x : w) {
                n += a.contains(x) ? x.length() > 4 ? 1.5 : 1 : b.contains(x) ? 0.4 : 0;
            }
            boolean against = o.matches("^\"?(no|not|never|nothing|i can't|i couldn't|i don't)\\b.*|.*\\bnever mind\\b.*");
            n += yes && (o.matches("^\"?(yes|yeah|of course|please|always|i do|i will)\\b.*")) || no && against ? 1.5 : yes && against ? -1 : 0;
            if (n > most) {
                most = n;
                best = i + 1;
            }
        }
        if (best == 0 && yes) {
            for (int i = 0; i < ways.size(); i++) {
                if (!plain(ways.get(i)).matches("^\"?(no|not|never)\\b.*")) {
                    return i + 1;
                }
            }
        }
        return best;
    }

    /** What they say when you simply do it: take their hands, or hug them. */
    static Mind.Reply does(Talk t, String what) {
        Meant m = get(what);
        String l = m == null ? null : line(t, what, "");
        return m == null ? new Mind.Reply("none", "", Mood.WARM, 2, 2, "", what, 0, false, false) : new Mind.Reply("none", l == null ? "" : full(t, l, ""), m.mood, m.love, m.heat, "", what, 0, false, false);
    }

    /** Whether it's something that they'd stop for, in the middle of something else. */
    static boolean stops(Talk t, String text) {
        String[] it = { "" };
        Meant m = meant(t, plain(text), false, false, it);
        return m != null && SOONER.contains(m.key);
    }

    /** What's heard before anything else. */
    private static final Set<String> SOONER = Set.of("limit", "rules", "dont", "break", "insult");

    /** Whether it's something that they know how to answer. */
    static boolean matters(Talk t, String text) {
        String[] it = { "" };
        return meant(t, plain(text), false, false, it) != null;
    }

    static void clear() {
        LATELY.clear();
    }

    private Wits() {
    }
}

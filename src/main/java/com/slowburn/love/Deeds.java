package com.slowburn.love;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * What a body can really do in the middle of a conversation. Whoever does the talking, a person who wrote it down or an AI, this is
 * all there is: what's told is always what's seen, and what can't be seen isn't told.
 */
final class Deeds {
    /** A word for it, how it's moved, for how long, whether it takes two, what an AI is told about it, and how it might be put in other words. */
    record Deed(String word, String clip, int ticks, boolean both, String means, Pattern said) {
    }

    private static Deed one(String word, String clip, int ticks, String means, String said) {
        return new Deed(word, clip, ticks, false, means, Pattern.compile("(?i)" + said));
    }

    private static Deed two(String word, String clip, String means, String said) {
        return new Deed(word, clip, 0, true, means, Pattern.compile("(?i)" + said));
    }

    private static final String YOU = "(you|your|yours|the player|the player's|their|theirs|them|him|his|her|hers)";

    /** Those that take two come first: "leans in and smiles" is somebody leaning in. */
    static final List<Deed> ALL = List.of(
            two("whisper", "near.whisper", "come right up beside their face and say it in their ear", "\\b(whisper|murmur|breath)\\w*\\b.{0,24}\\bear\\b|\\b(lips|mouth)\\b.{0,20}\\b(at|to|by|near|against)\\b.{0,12}\\bear\\b"),
            two("hair", "near.hair", "tuck a strand of hair behind their ear", "\\b(tuck|brush|push|smooth|stroke|touch|sweep|play)\\w*\\b.{0,30}\\b(hair|strand|curl|lock)\\b.{0,30}\\b(" + YOU + "|ear)\\b|\\b(tuck|brush|push|smooth|stroke|touch|sweep)\\w*\\b.{0,12}\\byour (hair|fringe)"),
            two("collar", "near.collar", "straighten their collar with both hands, and take your time over it", "\\b(straighten|fix|adjust|tug|smooth|grab|catch|take)\\w*\\b.{0,24}\\b(collar|lapels?|scarf|coat|shirt|jacket|cloak)\\b"),
            two("cheek", "near.cheek", "lay your hand on their cheek", "\\b(hand|palm|fingers?|fingertips|thumb|cup|cups|touch|touches|caress\\w*|stroke\\w*|brush\\w*|trace\\w*)\\b.{0,36}\\b(cheek|cheekbone|face|jaw|chin)\\b"),
            two("forehead", "forehead", "rest your forehead against theirs", "\\bforeheads?\\b.{0,30}\\b(against|to|on|together|touch\\w*|rest\\w*)\\b|\\b(rest|lean|press|touch)\\w*\\b.{0,16}\\bforeheads?\\b"),
            two("hands", "hands", "take both their hands, with your fingers between theirs", "\\b(take|hold|reach|squeeze|lace|thread|interlac|intertwin|slip|grab|catch|find|link)\\w*\\b.{0,30}\\b(hands?|fingers?|palms?)\\b|\\b(hands?|fingers?|fingertips)\\b.{0,30}\\byour (hands?|fingers?|palm|knuckles)\\b"),
            two("pull", "near.pull", "put an arm round their waist and pull them in close, until you're nearly nose to nose", "\\b(pull|draw|tug|drag|bring|gather)\\w*\\b.{0,16}\\b" + YOU + "\\b.{0,20}\\b(close|closer|in|against|towards?|by)\\b|\\b(arm|hand|hands)\\b.{0,20}\\bwaist\\b"),
            two("shoulder", "near.shoulder", "put your hand on their shoulder", "\\b(hand|palm|touch\\w*|pat\\w*|squeez\\w*|nudg\\w*|bump\\w*)\\b.{0,24}\\b(shoulder|arm|sleeve|elbow)\\b"),
            two("lean", "near.lean", "step closer and lean in, and look at them", "\\b(lean|bend|inch|edge|shift|step|move|come|draw|drift|scoot|sway)\\w*\\b.{0,16}\\b(in|closer|nearer|forward|towards? " + YOU + ")\\b|\\bclos(e|es|ing) the (gap|distance|space)\\b"),
            one("hide", "one.hide", 70, "hide your smile behind your hand", "\\b(cover|hide|bur(y|ies)|hand (over|to|in front of))\\w*\\b.{0,24}\\b(face|mouth|eyes|smile|grin|blush)\\b"),
            one("heart", "one.heart", 80, "put your hand on your heart", "\\bhand\\b.{0,20}\\b(heart|chest|breastbone)\\b|\\b(clutch|press)\\w*\\b.{0,16}\\b(heart|chest)\\b"),
            one("neck", "one.neck", 80, "rub the back of your neck", "\\b(rub|scratch|hand|run|rake|push)\\w*\\b.{0,30}\\b(neck|head|hair)\\b"),
            one("think", "one.think", 90, "put a finger to your chin and think about it", "\\b(think|ponder|consider|muse|tap)\\w*\\b|\\bfinger\\b.{0,16}\\b(chin|lips?)\\b"),
            one("laugh", "one.laugh", 40, "laugh", "\\b(laugh|chuckl|giggl|snort|crack\\w* up|burst)\\w*\\b"),
            one("shrug", "one.shrug", 44, "shrug", "\\b(shrug|throw\\w* up|spread)\\w*\\b"),
            one("no", "one.no", 40, "shake your head", "\\bshak\\w*\\b.{0,12}\\bhead\\b"),
            one("nod", "one.nod", 34, "nod", "\\bnod\\w*\\b"),
            one("tilt", "one.tilt", 70, "tilt your head and look at them", "\\b(tilt|cock|tip)\\w*\\b.{0,12}\\bhead\\b|\\b(stud(y|ies)|squint|raise\\w* an eyebrow|narrow)\\w*\\b"),
            one("crossed", "one.crossed", 100, "cross your arms", "\\b(cross|fold)\\w*\\b.{0,12}\\barms\\b"),
            one("hips", "one.hips", 100, "put your hands on your hips", "\\bhands?\\b.{0,16}\\bhips?\\b"),
            one("wave", "one.wave", 40, "wave", "\\bwav(e|es|ing)\\b"),
            one("sigh", "one.sigh", 60, "sigh", "\\b(sigh|exhale|breathe\\w* out|let\\w* out a (long )?breath)\\w*\\b"),
            one("down", "one.down", 70, "look down, and go pink", "\\blook\\w*\\b.{0,12}\\b(down|away|at (the|her|his|my) (floor|feet|hands|boots|shoes))\\b|\\b(blush|flush|go(es)? (pink|red)|colou?rs?)\\w*\\b"),
            one("shy", "one.shy", 60, "fidget with your hands", "\\b(fidget|shuffl|twist|wring|fiddl|play)\\w*\\b"),
            one("look", "one.look", 60, "look round, to see if anybody's listening", "\\b(glanc|look)\\w*\\b.{0,12}\\b(around|round|over (her|his|my) shoulder|about)\\b"),
            one("smile", "one.smile", 70, "smile at them", "\\b(smil|grin|beam|smirk)\\w*\\b|\\bcorners? of\\b.{0,16}\\bmouth\\b"));

    /** Things that belong to what can happen next, and not to what goes with a sentence. */
    static final Pattern KISS = Pattern.compile("(?i)\\bkiss\\w*\\b"), HUG = Pattern.compile("(?i)\\b(hug|embrac|arms (around|round)|pulls? (you|them|him|her) into|holds? (you|them) (close|tight))\\w*\\b"), DANCE = Pattern.compile("(?i)\\b(danc|twirl|waltz|spins? you)\\w*\\b");

    /** The one that's called this, or that's meant by this. Nothing, if there's nothing to be seen of it. */
    static Deed of(String s, List<Deed> can) {
        String w = s.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[.!]+$", "");
        for (Deed d : can) {
            if (d.word.equals(w)) {
                return d;
            }
        }
        if (w.length() < 4 || w.equals("none")) {
            return null;
        }
        for (Deed d : can) {
            if (d.said.matcher(w).find()) {
                return d;
            }
        }
        return null;
    }

    static List<Deed> alone() {
        List<Deed> l = new ArrayList<>();
        for (Deed d : ALL) {
            if (!d.both) {
                l.add(d);
            }
        }
        return l;
    }

    private Deeds() {
    }
}

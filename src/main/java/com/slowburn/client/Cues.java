package com.slowburn.client;

import com.slowburn.Reg;
import com.slowburn.person.Wear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;

/** Whatever the server says should be seen or heard. */
public final class Cues {
    public static void play(String what, CompoundTag t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        switch (what) {
            case "duo" -> Stage.play(t, true);
            case "duo.on" -> Stage.play(t, false);
            case "duo.end" -> Stage.end(t.getInt("a"), t.getInt("b"));
            case "wear" -> You.wears(t.getInt("who"), Wear.at(t.getInt("wear")));
            case "ask" -> {
                Hud.answers = t.getInt("n");
                Keys.ask(t);
            }
            case "voice" -> Live.says(t.getInt("id"), t.getString("s"));
            case "asked" -> {
                Hud.answers = 0;
                Hud.turn = false;
            }
            case "turn" -> Keys.turn(t);
            case "near" -> Hud.near(t.getInt("heat"), t.getBoolean("nigh"));
            case "heat" -> Hud.hot(t.getInt("n"));
            case "eager" -> Lead.eager = true;
            case "beat" -> Hud.beat = 1;
            case "met" -> Hud.met();
            case "step" -> Hud.step(t.getInt("dir"), t.getInt("left"), t.getInt("n"), t.getInt("of"));
            case "bond" -> Hud.bond(t.getString("who"), t.getInt("colour"), t.getInt("full"), t.getString("how"));
            case "trial" -> Ai.trial(t);
            case "ai" -> Ai.answer(t.getInt("id"), t.getString("about"), t.getString("now"));
            case "thinking" -> Hud.thinks(t.getString("who"), t.getInt("colour"));
            case "thought" -> Hud.thinks(null, 0);
            case "right" -> Hud.danced(true);
            case "wrong" -> Hud.danced(false);
            case "swell" -> {
                Hud.warm = 1;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(Reg.SWELL.get(), 1, 0.1f));
            }
            case "chime" -> mc.getSoundManager().play(SimpleSoundInstance.forUI(Reg.CHIME.get(), 1, 0.8f));
            case "tune" -> Tunes.play(t.getString("name"));
            case "clock" -> Wall.clock(t);
            case "noticed" -> Wall.said(t.getInt("what"));
            case "fade" -> Hud.fade(t.getString("say"));
            case "diary" -> DiaryScreen.open(t);
            case "talking" -> Hud.talking = true;
            case "end" -> {
                Hud.talking = false;
                Hud.thinks(null, 0);
                Hud.answers = 0;
                Hud.met();
                Tunes.play("off");
            }
            default -> {
            }
        }
    }

    private Cues() {
    }
}

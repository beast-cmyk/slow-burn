package com.slowburn.client;

import com.slowburn.Reg;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Music for a moment, that comes in softly and goes out the same way. */
final class Tunes {
    private static final class Tune extends AbstractTickableSoundInstance {
        private boolean going;

        Tune(SoundEvent e) {
            super(e, SoundSource.RECORDS, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.02f;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            if (this.going) {
                this.volume -= 0.012f;
                if (this.volume <= 0) {
                    stop();
                }
            } else {
                // it goes nearly out of hearing while there are quieter things to listen to, and it's in no hurry to come back
                this.volume += Mth.clamp((Wall.quiet() ? 0.025f : 0.6f) - this.volume, -0.05f, 0.008f);
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }

    private static Tune now;
    private static String name = "off";

    static void play(String n) {
        if (n.equals(name)) {
            return;
        }
        name = n;
        if (now != null) {
            now.going = true;
            now = null;
        }
        SoundEvent e = switch (n) {
            case "waltz" -> Reg.WALTZ.get();
            case "night" -> Reg.NIGHT.get();
            case "tender" -> Reg.TENDER.get();
            case "wedding" -> Reg.WEDDING.get();
            default -> null;
        };
        if (e != null) {
            Minecraft.getInstance().getMusicManager().stopPlaying();
            now = new Tune(e);
            Minecraft.getInstance().getSoundManager().play(now);
        }
    }

    static void forget() {
        now = null;
        name = "off";
    }

    private Tunes() {
    }
}

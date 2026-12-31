package com.slowburn.person;

/** What a face says: lids, eyes up or down, brows up, frowning (or worried), smiling, blushing. */
public enum Mood {
    CALM(0, 0, 0, 0, 0.1f, 0), WARM(0, 0, 0, 0, 0.5f, 0.15f), HAPPY(0, 0, 0.6f, 0, 0.95f, 0.25f), SHY(0.3f, -1, 0, -0.6f, 0.45f, 0.8f), FLUSTERED(-0.4f, 0, 1, -0.6f, 0.1f, 1), SAD(0.3f, -1, 0, -1, -0.8f, 0),
    CROSS(0.1f, 0, 0, 1, -0.6f, 0.15f), COLD(0.4f, 0, 0, 0.8f, 0, 0), LOVE(0.3f, 0, 0, 0, 0.6f, 0.75f), SLEEPY(0.5f, -1, 0, 0, 0.1f, 0.1f), SMIRK(0.35f, 0, 1.5f, 0, 0.5f, 0.1f), STARTLED(-0.6f, 0, 1, 0, 0, 0.4f), DREAMY(0.35f, 1, 0, 0, 0.3f, 0.2f);

    public final float lid, up, brow, frown, smile, blush;

    Mood(float lid, float up, float brow, float frown, float smile, float blush) {
        this.lid = lid;
        this.up = up;
        this.brow = brow;
        this.frown = frown;
        this.smile = smile;
        this.blush = blush;
    }

    public static Mood of(String s) {
        for (Mood m : values()) {
            if (m.name().equalsIgnoreCase(s)) {
                return m;
            }
        }
        throw new IllegalArgumentException("nobody feels " + s);
    }
}

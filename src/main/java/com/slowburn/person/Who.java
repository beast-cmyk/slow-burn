package com.slowburn.person;

/** The ten people of the town. All of them are grown up, and so is the one you play. */
public enum Who {
    MIRA("Mira Vale", 27, true, "the baker", 0xFFB26B, Wear.BAKER, Wear.RED, 0.955f),
    CASS("Cassian Thorne", 30, false, "your rival", 0x9DB4D8, Wear.RIVAL, Wear.TUX, 1.0f),
    JUNO("Juno Bell", 28, true, "the singer", 0xFF7FA8, Wear.SINGER, Wear.GOLD, 0.965f),
    THEO("Theo Marsh", 31, false, "the fisherman", 0x7FC4D8, Wear.FISHER, Wear.ROLLED, 1.0f),
    ISLA("Isla Winter", 33, true, "the doctor", 0xF2D98A, Wear.DOCTOR, Wear.VELVET, 0.96f),
    RAF("Rafael Cruz", 29, false, "a man with no job anyone can name", 0xE07A6A, Wear.THIEF, Wear.WINE, 0.99f),
    WREN("Wren", 26, true, "the one who lives by the lighthouse", 0xC6B4F2, Wear.ODD, Wear.SILVER, 0.945f),
    DEV("Dev Anand", 32, false, "the blacksmith", 0xD8A070, Wear.SMITH, Wear.NAVY, 1.02f),
    NADIA("Nadia Rahimi", 29, true, "captain of the night watch", 0x6FCFA0, Wear.GUARD, Wear.EMERALD, 0.975f),
    OREN("Oren Finch", 27, false, "the bookseller", 0xE8A050, Wear.BOOKS, Wear.GREEN, 0.985f);

    public final String full, job;
    public final int age, colour;
    public final boolean her;
    public final Wear day, evening;
    public final float tall;

    Who(String full, int age, boolean her, String job, int colour, Wear day, Wear evening, float tall) {
        this.full = full;
        this.age = age;
        this.her = her;
        this.job = job;
        this.colour = colour;
        this.day = day;
        this.evening = evening;
        this.tall = tall;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public String first() {
        int i = this.full.indexOf(' ');
        return i < 0 ? this.full : this.full.substring(0, i);
    }

    public String they() {
        return this.her ? "she" : "he";
    }

    public String them() {
        return this.her ? "her" : "him";
    }

    public String their() {
        return this.her ? "her" : "his";
    }

    public static Who at(int i) {
        return values()[Math.floorMod(i, values().length)];
    }

    public static Who named(String id) {
        for (Who w : values()) {
            if (w.id().equalsIgnoreCase(id) || w.first().equalsIgnoreCase(id)) {
                return w;
            }
        }
        return null;
    }
}

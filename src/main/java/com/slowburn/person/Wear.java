package com.slowburn.person;

/** Something to wear for an evening, or for every day. */
public enum Wear {
    // evening, hers
    RED("Red Satin Gown", true, true), VELVET("Black Velvet Gown", true, true), GOLD("Gold Sequin Gown", true, true), SILVER("Moonlit Gown", true, true), EMERALD("Emerald Gown", true, true),
    // evening, his
    TUX("Black Dinner Suit", false, true), WINE("Wine Velvet Jacket", false, true), ROLLED("Undone Tie", false, true), NAVY("Navy Three-Piece", false, true), GREEN("Green Velvet Jacket", false, true),
    // the day itself
    BRIDE("Wedding Gown", true, true), GROOM("Ivory Wedding Suit", false, true),
    // every day
    BAKER("", true, false), RIVAL("", false, false), SINGER("", true, false), FISHER("", false, false), DOCTOR("", true, false), THIEF("", false, false), ODD("", true, false), SMITH("", false, false), GUARD("", true, false), BOOKS("", false, false);

    public final String title;
    public final boolean gown, evening;

    Wear(String title, boolean gown, boolean evening) {
        this.title = title;
        this.gown = gown;
        this.evening = evening;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** What a player can put on: a gown or a suit, whichever they like. */
    public static final Wear[] FOR_YOU = { RED, VELVET, GOLD, SILVER, EMERALD, TUX, WINE, ROLLED, NAVY, GREEN, BRIDE, GROOM };

    public static Wear at(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}

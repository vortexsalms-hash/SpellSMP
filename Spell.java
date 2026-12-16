package com.lovable.spells;

import java.util.Locale;
import net.kyori.adventure.text.format.NamedTextColor;

/** name, colour, first cooldown (s), second cooldown (s), needs hit charges for the second ability */
public enum Spell {
    AIR(NamedTextColor.WHITE, 5, 20, false),
    SPEED(NamedTextColor.YELLOW, 30, 45, true),
    FIRE(NamedTextColor.RED, 20, 30, false),
    LIGHTNING(NamedTextColor.GOLD, 20, 40, false),
    EARTH(NamedTextColor.GREEN, 20, 30, false),
    SHADOW(NamedTextColor.DARK_GRAY, 20, 40, false),
    REGEN(NamedTextColor.GREEN, 40, 60, true),
    FROST(NamedTextColor.AQUA, 20, 60, true),
    WITHER(NamedTextColor.DARK_PURPLE, 30, 40, false),
    HEART(NamedTextColor.LIGHT_PURPLE, 40, 60, true),
    ARCHER(NamedTextColor.DARK_GREEN, 30, 40, true),
    STRENGTH(NamedTextColor.DARK_RED, 40, 40, true),
    WATER(NamedTextColor.BLUE, 20, 30, false),
    MAGIC(NamedTextColor.DARK_AQUA, 30, 90, true),
    LUCK(NamedTextColor.GREEN, 40, 30, false),
    LIFESTEAL(NamedTextColor.RED, 40, 50, true);

    public final NamedTextColor color;
    public final int first, second;
    public final boolean charged;

    Spell(NamedTextColor color, int first, int second, boolean charged) {
        this.color = color;
        this.first = first;
        this.second = second;
        this.charged = charged;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public String display() { return name().charAt(0) + id().substring(1) + " Spell"; }

    public static Spell byName(String s) {
        for (Spell v : values()) if (v.name().equalsIgnoreCase(s)) return v;
        return null;
    }
}
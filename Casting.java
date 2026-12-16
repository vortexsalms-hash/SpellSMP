package com.lovable.spells;

import static com.lovable.spells.Util.*;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** Input handling: which ability runs, cooldowns and charges. */
public final class Casting {
    private Casting() {}

    /** The dragon abilities always run on their own 40 s cooldown. */
    private static final int DRAGON_CD = 40 * 20;

    /** A dragon egg in the inventory halves every spell cooldown. */
    static int cd(Player p, int seconds) {
        int ticks = seconds * 20;
        return Items.hasDragonEgg(p) ? ticks / 2 : ticks;
    }

    private static boolean ready(Player p, String key) {
        int left = State.left(p.getUniqueId(), key);
        if (left > 0) bar(p, (left + 19) / 20 + "s", NamedTextColor.AQUA);
        return left == 0;
    }

    public static void dragonFireball(Player p) {
        if (!Items.hasDragonEgg(p) || !ready(p, "cdD1")) return;
        Dragon.fireball(p);
        State.start(p.getUniqueId(), "cdD1", DRAGON_CD);
    }

    public static void dragonBreath(Player p) {
        if (!Items.hasDragonEgg(p) || !ready(p, "cdD2")) return;
        Dragon.breath(p);
        State.start(p.getUniqueId(), "cdD2", DRAGON_CD);
    }

    public static void first(Player p) {
        Spell s = State.spell(p.getUniqueId());
        if (s == null) return;
        if (State.on(p.getUniqueId(), "fireCharge")) { Abilities.throwCharged(p); return; }
        if (s == Spell.AIR) { bar(p, "Press jump in the air to double jump.", NamedTextColor.WHITE); return; }
        if (!ready(p, "cd1")) return;
        if (Abilities.first(p, s)) {
            State.start(p.getUniqueId(), "cd1", cd(p, s.first));
            announce(p, AbilityText.first(s), s.color);
        }
    }

    public static void second(Player p) {
        Spell s = State.spell(p.getUniqueId());
        if (s == null) return;
        if (State.on(p.getUniqueId(), "fireCharge")) { bar(p, "Right click to throw your fireball.", NamedTextColor.GOLD); return; }
        if (!ready(p, "cd2")) return;
        if (s.charged && p.getGameMode() != org.bukkit.GameMode.CREATIVE
                && State.CHARGES.getOrDefault(p.getUniqueId(), 0) < State.CHARGES_NEEDED) {
            bar(p, "Charging " + State.CHARGES.getOrDefault(p.getUniqueId(), 0) + "/" + State.CHARGES_NEEDED,
                    NamedTextColor.YELLOW);
            return;
        }
        Spell run = s;
        if (s == Spell.MAGIC) {
            List<Spell> all = new ArrayList<>(List.of(Spell.values()));
            all.remove(Spell.MAGIC);
            run = all.get(p.getRandom().nextInt(all.size()));
            bar(p, "Borrowed " + run.display() + "'s second ability", run.color);
        }
        if (!Abilities.second(p, run)) return;
        if (s.charged) State.CHARGES.put(p.getUniqueId(), 0);
        // the fireball starts its cooldown when thrown
        if (run != Spell.FIRE) State.start(p.getUniqueId(), "cd2", cd(p, s.second));
        announce(p, AbilityText.second(run), run.color);
    }

    public static void doubleJump(Player p) {
        if (!ready(p, "cd1")) return;
        Vector look = p.getLocation().getDirection();
        Vector flat = new Vector(look.getX(), 0, look.getZ());
        if (flat.lengthSquared() > 1.0e-4) flat = flat.normalize();
        Vector moved = p.getVelocity();
        velocity(p, new Vector(moved.getX() * 1.2 + flat.getX() * 0.35, 0.9,
                moved.getZ() * 1.2 + flat.getZ() * 0.35));
        p.setFallDistance(0);
        State.start(p.getUniqueId(), "noFall", 60);
        State.start(p.getUniqueId(), "cd1", cd(p, Spell.AIR.first));
        sound(p.getLocation(), "entity.breeze.jump", 1f, 1.3f);
        particles(p.getLocation(), "cloud", 20, 0.4, 0.1, 0.4, 0.03);
        announce(p, AbilityText.first(Spell.AIR), Spell.AIR.color);
    }
}
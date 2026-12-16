package com.lovable.spells;

import static com.lovable.spells.Util.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** The two extra abilities a dragon egg in the inventory unlocks. */
public final class Dragon {
    private Dragon() {}

    /** How far the breath reaches out of the mouth. */
    static final double RANGE = 3.0;
    /** One normal dragon breath hit. */
    static final float BREATH = 2.0f;
    private static final int TICKS = 200; // 10 s of breath

    /** Ability 1: a dragon fireball whose breath cloud is twice as wide and hits three times as hard. */
    static void fireball(Player p) {
        Abilities.shoot(p, p.getLocation().getDirection().normalize().multiply(1.6), "dragon_breath",
                (at, e) -> cloud(p, e != null ? e.getLocation() : at));
        sound(p.getLocation(), "entity.dragon_fireball.explode", 1.2f, 1.0f);
        bar(p, "Dragon Fireball!", NamedTextColor.LIGHT_PURPLE);
    }

    private static void cloud(Player p, Location at) {
        int[] t = {0};
        repeat(1, 10, () -> {
            if (++t[0] > 20) return false;
            particles(at, "dragon_breath", 30, 3, 1.5, 3, 0.02);
            for (Entity e : at.getWorld().getNearbyEntities(at, 6, 6, 6))
                if (e instanceof LivingEntity le && le != p && le.isAlive()) trueDamage(le, BREATH * 3, p);
            return true;
        });
    }

    /** Ability 2: a straight beam out of the mouth that hurts more the longer someone stands in it. */
    static void breath(Player p) {
        Map<UUID, Integer> inside = new HashMap<>();
        int[] t = {0};
        sound(p.getLocation(), "entity.ender_dragon.ambient", 0.8f, 1.5f);
        bar(p, "Dragon's Breath!", NamedTextColor.LIGHT_PURPLE);
        repeat(1, 1, () -> {
            if (!p.isOnline() || !p.isAlive() || t[0] >= TICKS) return false;
            t[0]++;
            Location from = p.getEyeLocation().add(0, -0.15, 0);
            Vector dir = p.getLocation().getDirection().normalize();
            Set<UUID> seen = new HashSet<>();
            for (double d = 0.5; d <= RANGE + 0.01; d += 0.5) {
                Location at = from.clone().add(dir.clone().multiply(d));
                particles(at, "dragon_breath", 2, 0.12, 0.12, 0.12, 0.01);
                for (Entity e : at.getWorld().getNearbyEntities(at, 0.6, 0.6, 0.6)) {
                    if (!(e instanceof LivingEntity le) || le == p || !le.isAlive()) continue;
                    if (!seen.add(le.getUniqueId())) continue;
                    int ticks = inside.merge(le.getUniqueId(), 1, Integer::sum);
                    if (ticks % 10 != 0) continue;
                    trueDamage(le, BREATH * (1f + Math.min(2f, ticks / 100f)), p);
                    le.setFireTicks(40);
                }
            }
            inside.keySet().retainAll(seen);
            return true;
        });
    }
}
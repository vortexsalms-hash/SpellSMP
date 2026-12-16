package com.lovable.spells;

import static com.lovable.spells.Util.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/** Passives and everything that happens on a hit. */
public final class Combat {
    private Combat() {}

    static final Map<UUID, Integer> SPEED_STACK = new HashMap<>();
    static final Map<UUID, Integer> DAGGERS = new HashMap<>();
    private static final Map<UUID, Integer> COMBO = new HashMap<>();

    private static Spell passive(Player p) {
        return Items.holding(p) ? State.spell(p.getUniqueId()) : null;
    }

    static Player attackerOf(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player p) return p;
        if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) return p;
        return null;
    }

    /** Cancels fall damage the spells prevent, and explosion damage for Fire. */
    static boolean allowDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) return true;
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            if (State.consume(p.getUniqueId(), "noFall") || passive(p) == Spell.AIR) return false;
        }
        boolean explosion = event.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION;
        return !(explosion && passive(p) == Spell.FIRE);
    }

    /** Attacker-side modifiers, applied before armour. */
    static void modify(EntityDamageByEntityEvent event) {
        Entity target = event.getEntity();
        boolean melee = event.getDamager() instanceof Player;
        boolean projectile = event.getDamager() instanceof Projectile;
        if (target instanceof Player victim && projectile && passive(victim) == Spell.ARCHER) {
            event.setDamage(event.getDamage() * 0.5);
        }
        Player a = attackerOf(event);
        if (a == null || a == target || !melee) return;
        boolean crit = a.getFallDistance() > 0 && !onGround(a);
        if (State.on(a.getUniqueId(), "frenzy") && !crit) event.setDamage(event.getDamage() * 1.5);
        Spell s = passive(a);
        if (s == Spell.STRENGTH) {
            int combo = COMBO.merge(a.getUniqueId(), 1, Integer::sum);
            event.setDamage(event.getDamage() * (combo >= 3 ? 1.25 : combo == 2 ? 1.1 : 1));
        }
        if (s == Spell.WITHER && a.getInventory().getItemInMainHand().getType() == Material.STONE_SWORD) {
            event.setDamage(event.getDamage() + 2);
        }
    }

    private static boolean onGround(Player p) {
        return p.getLocation().clone().subtract(0, 0.15, 0).getBlock().getType().isSolid();
    }

    /** Everything that happens once the hit has landed. */
    static void after(EntityDamageByEntityEvent event) {
        Entity target = event.getEntity();
        Player a = attackerOf(event);
        if (a == null || a == target) return;
        boolean melee = event.getDamager() instanceof Player;
        boolean projectile = event.getDamager() instanceof Projectile;
        if (!melee && !projectile) return;
        double taken = event.getFinalDamage();
        Location at = target.getLocation();

        if (target instanceof Player victim) {
            COMBO.remove(victim.getUniqueId());
            charge(a, 2);
            charge(victim, -1);
            if (melee && State.consume(a.getUniqueId(), "witherTouch"))
                effect(victim, "wither", 200, 1, true);
            if (melee && taken > 0 && State.on(a.getUniqueId(), "bloodthirst")) {
                heal(a, taken);
                particles(a.getLocation().add(0, 1.2, 0), "heart", 4, 0.2, 0.3, 0.2, 0.01);
            }
            if (State.consume(a.getUniqueId(), "shadowHit")) {
                effect(victim, "blindness", 300, 0, false);
                effect(victim, "darkness", 300, 0, false);
            }
        }
        if (State.consume(a.getUniqueId(), "frostHit") && target instanceof LivingEntity frozen) {
            Abilities.freeze(frozen, 60);
            bar(a, "Frozen!", NamedTextColor.AQUA);
        }

        Spell s = passive(a);
        if (s == null) return;
        if (projectile) {
            boolean trident = event.getDamager() instanceof Projectile proj
                    && proj.getType() == org.bukkit.entity.EntityType.TRIDENT;
            if (s == Spell.ARCHER && State.on(a.getUniqueId(), "quickDraw") && a.getRandom().nextFloat() < 0.25f)
                reelIn(a, (LivingEntity) target);
            if (s == Spell.WATER && trident && a.getRandom().nextFloat() < 0.15f)
                reelIn(a, (LivingEntity) target);
            return;
        }
        switch (s) {
            case SPEED -> {
                if (State.on(a.getUniqueId(), "speedBurst")) {
                    int n = Math.min(10, SPEED_STACK.getOrDefault(a.getUniqueId(), 1) + 1);
                    SPEED_STACK.put(a.getUniqueId(), n);
                    effect(a, "speed", 300, n - 1, true);
                    bar(a, "Speed " + n, NamedTextColor.YELLOW);
                }
            }
            case LIFESTEAL -> {
                if (a.getRandom().nextFloat() < 0.25f) {
                    heal(a, 1);
                    particles(a.getLocation().add(0, 1.2, 0), "heart", 4, 0.2, 0.3, 0.2, 0.01);
                }
            }
            case LIGHTNING -> {
                if (a.getRandom().nextFloat() < 0.3f) later(1, () -> {
                    if (at.getWorld() == null) return;
                    at.getWorld().strikeLightningEffect(at);
                    if (target instanceof Player v) Abilities.damageArmor(v, 1);
                });
            }
            default -> {}
        }
    }

    static void heal(Player p, double amount) {
        p.setHealth(Math.min(maxHealth(p), p.getHealth() + amount));
    }

    private static void charge(Player p, int amount) {
        Spell s = State.spell(p.getUniqueId());
        if (s == null || !s.charged || amount > 0 && State.on(p.getUniqueId(), "cd2")) return;
        int old = State.CHARGES.getOrDefault(p.getUniqueId(), 0);
        if (old >= State.CHARGES_NEEDED) return;
        State.CHARGES.put(p.getUniqueId(), Math.max(0, Math.min(State.CHARGES_NEEDED, old + amount)));
        State.start(p.getUniqueId(), "chargeKeep", 3600);
    }

    private static void reelIn(Player a, LivingEntity target) {
        int[] t = {0};
        repeat(1, 1, () -> {
            Vector to = a.getLocation().toVector().subtract(target.getLocation().toVector());
            Vector flat = new Vector(to.getX(), 0, to.getZ());
            if (!target.isValid() || flat.lengthSquared() <= 2.25 || target.getWorld() != a.getWorld()) return false;
            Vector pull = flat.normalize().multiply(0.65);
            velocity(target, new Vector(pull.getX(), 0.1, pull.getZ()));
            return ++t[0] < 12;
        });
    }

    /** Runs every tick for each player. */
    static void tick(Player p) {
        UUID id = p.getUniqueId();
        Spell s = State.spell(id);
        if (s == null) return;

        // double jump: allow flight so the client reports the second jump press
        boolean air = s == Spell.AIR && Items.holding(p);
        if (p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR) {
            if (air && !p.getAllowFlight()) {
                p.setAllowFlight(true);
                State.start(id, "jumpGrant", Integer.MAX_VALUE);
            } else if (!air && State.consume(id, "jumpGrant")) {
                p.setAllowFlight(false);
                p.setFlying(false);
            }
        }

        if (!State.on(id, "chargeKeep") && s.charged) State.CHARGES.remove(id);
        if (Util.tick % 10 != 0) return;

        if (p.isOnline() && !Items.has(p)) Items.give(p);
        if (Items.holding(p)) hud(p, s);

        Spell held = passive(p);
        attr(p, Attribute.KNOCKBACK_RESISTANCE, "earth_kb", held == Spell.EARTH ? 0.75 : 0);
        if (held == null) return;
        switch (held) {
            case SPEED -> { if (!State.on(id, "speedBurst")) effect(p, "speed", 40, 1, false); }
            case FIRE -> effect(p, "fire_resistance", 40, 0, false);
            case REGEN -> effect(p, "regeneration", 60, 0, false);
            case FROST -> {
                String biome = p.getWorld().getBiome(p.getLocation()).getKey().getKey();
                if (biome.matches(".*(snow|frozen|ice|cold|taiga|grove).*")) effect(p, "regeneration", 60, 0, false);
            }
            case STRENGTH -> { if (!State.on(id, "frenzy")) effect(p, "strength", 40, 0, false); }
            case WATER -> effect(p, "conduit_power", 40, 0, false);
            case LUCK -> {
                effect(p, "luck", 40, 2, false);
                if (!State.on(id, "fortune")) effect(p, "hero_of_the_village", 40, 0, false);
            }
            default -> {}
        }
    }

    private static void hud(Player p, Spell s) {
        int one = State.left(p.getUniqueId(), "cd1"), two = State.left(p.getUniqueId(), "cd2");
        if (one > Casting.cd(p, s.first) - 40 || two > Casting.cd(p, s.second) - 40) return;
        String first = one == 0 ? "Ready" : (one + 19) / 20 + "s";
        String second = two > 0 ? (two + 19) / 20 + "s"
                : s.charged && p.getGameMode() != GameMode.CREATIVE
                && State.CHARGES.getOrDefault(p.getUniqueId(), 0) < State.CHARGES_NEEDED
                ? "Charging " + State.CHARGES.getOrDefault(p.getUniqueId(), 0) + "/" + State.CHARGES_NEEDED : "Ready";
        String text = first + "     " + second;
        if (Items.hasDragonEgg(p)) {
            int d1 = State.left(p.getUniqueId(), "cdD1"), d2 = State.left(p.getUniqueId(), "cdD2");
            text += "     Dragon " + (d1 == 0 ? "Ready" : (d1 + 19) / 20 + "s")
                    + "/" + (d2 == 0 ? "Ready" : (d2 + 19) / 20 + "s");
        }
        bar(p, text, NamedTextColor.GREEN);
    }

    /** Heart and Luck react to eating. */
    static void ate(Player p, ItemStack food) {
        if (food == null || !food.getType().isEdible()) return;
        if (passive(p) == Spell.HEART) effect(p, "saturation", 20, 0, true);
        Spell s = State.spell(p.getUniqueId());
        if (s == Spell.LUCK || s == Spell.MAGIC) {
            if (State.on(p.getUniqueId(), "fortune") && p.getRandom().nextBoolean()) {
                ItemStack copy = food.clone();
                copy.setAmount(1);
                later(1, () -> {
                    if (!p.getInventory().addItem(copy).isEmpty()) p.getWorld().dropItem(p.getLocation(), copy);
                });
                bar(p, "Fortune bite!", NamedTextColor.GREEN);
            }
        }
    }
}
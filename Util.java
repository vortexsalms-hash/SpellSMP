package com.lovable.spells;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** Scheduler, temporary blocks and small helpers. */
public final class Util {
    private Util() {}

    static SpellAbilitiesPlugin plugin;
    public static long tick;

    // ---- scheduler ----
    private static final class Task {
        long next;
        int period;
        BooleanSupplier body;
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> ADDED = new ArrayList<>();

    /** Runs body after delay ticks, then every period ticks while it returns true. */
    public static void repeat(int delay, int period, BooleanSupplier body) {
        Task t = new Task();
        t.next = tick + Math.max(1, delay);
        t.period = period;
        t.body = body;
        ADDED.add(t);
    }

    public static void later(int delay, Runnable body) {
        repeat(delay, 1, () -> { body.run(); return false; });
    }

    public static void runTasks() {
        tick++;
        TASKS.addAll(ADDED);
        ADDED.clear();
        TASKS.removeIf(t -> {
            if (tick < t.next) return false;
            t.next = tick + t.period;
            return !t.body.getAsBoolean();
        });
        expireTemp();
    }

    static void clearTasks() {
        TASKS.clear();
        ADDED.clear();
    }

    // ---- temporary blocks ----
    private record Key(String world, int x, int y, int z) {}

    private record Temp(BlockData old, long restoreAt) {}

    private static final Map<Key, Temp> TEMP = new HashMap<>();

    private static Key keyOf(Block b) {
        return new Key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }

    public static boolean isTemp(Block b) {
        return TEMP.containsKey(keyOf(b));
    }

    public static void placeTemp(Block b, Material material, int ticks) {
        Key k = keyOf(b);
        if (TEMP.containsKey(k)) return;
        TEMP.put(k, new Temp(b.getBlockData(), tick + ticks));
        b.setType(material, false);
    }

    private static void expireTemp() {
        if (TEMP.isEmpty()) return;
        List<Key> done = null;
        for (Map.Entry<Key, Temp> e : TEMP.entrySet()) {
            if (tick < e.getValue().restoreAt()) continue;
            if (done == null) done = new ArrayList<>();
            done.add(e.getKey());
        }
        if (done == null) return;
        for (Key k : done) {
            Temp t = TEMP.remove(k);
            if (t == null) continue;
            World w = Bukkit.getWorld(k.world());
            if (w == null) continue;
            w.getBlockAt(k.x(), k.y(), k.z()).setBlockData(t.old(), false);
        }
    }

    static void restoreAll() {
        for (Map.Entry<Key, Temp> e : new ArrayList<>(TEMP.entrySet())) {
            World w = Bukkit.getWorld(e.getKey().world());
            if (w == null) continue;
            w.getBlockAt(e.getKey().x(), e.getKey().y(), e.getKey().z()).setBlockData(e.getValue().old(), false);
        }
        TEMP.clear();
    }

    // ---- feedback ----
    public static void bar(Player p, String text, NamedTextColor color) {
        p.sendActionBar(Component.text(text).color(color));
    }

    /** Chat line only the caster sees: "Player used Ability", with the ability name in colour. */
    public static void announce(Player p, String ability, NamedTextColor color) {
        p.sendMessage(Component.text(p.getName() + " used ").color(NamedTextColor.GRAY)
                .append(Component.text(ability).color(color).decorate(TextDecoration.BOLD)));
    }

    public static void sound(Location at, String id, float volume, float pitch) {
        Sound sound = Registry.SOUNDS.get(NamespacedKey.minecraft(id));
        if (sound != null && at.getWorld() != null) at.getWorld().playSound(at, sound, volume, pitch);
    }

    public static Particle particle(String id) {
        return Registry.PARTICLE_TYPE.get(NamespacedKey.minecraft(id));
    }

    public static void particles(Location at, String id, int count, double dx, double dy, double dz, double speed) {
        Particle particle = particle(id);
        if (particle == null || at.getWorld() == null) return;
        at.getWorld().spawnParticle(particle, at, count, dx, dy, dz, speed);
    }

    public static void ring(Location c, String id, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            particles(c.clone().add(Math.cos(a) * radius, 0.2, Math.sin(a) * radius), id, 2, 0.05, 0.05, 0.05, 0.01);
        }
    }

    /** Set while the mod applies effects, so the Magic passive does not double them. */
    public static boolean applyingEffect;

    public static void effect(LivingEntity e, String id, int ticks, int amp, boolean visible) {
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(id));
        if (type == null) return;
        applyingEffect = true;
        try {
            e.addPotionEffect(new PotionEffect(type, ticks, amp, false, visible, true));
        } finally {
            applyingEffect = false;
        }
    }

    public static void velocity(Entity e, Vector v) {
        e.setVelocity(v);
    }

    public static Vector flat(Vector v) {
        Vector f = new Vector(v.getX(), 0, v.getZ());
        return f.lengthSquared() < 0.001 ? new Vector(0, 0, 1) : f.normalize();
    }

    // ---- entities ----
    /** Every other non-spectator player within the radius. */
    public static List<Player> enemies(Player caster, Location at, double radius) {
        List<Player> out = new ArrayList<>();
        if (at.getWorld() == null) return out;
        for (Player o : at.getWorld().getPlayers()) {
            if (o == caster || !o.isAlive() || o.getGameMode() == GameMode.SPECTATOR) continue;
            if (o.getLocation().distanceSquared(at) <= radius * radius) out.add(o);
        }
        return out;
    }

    public static Player lookedAt(Player p, double range) {
        Vector look = p.getLocation().getDirection().normalize();
        Player best = null;
        double bestDot = 0.94;
        for (Player o : enemies(p, p.getLocation(), range)) {
            Vector to = o.getLocation().add(0, 1, 0).toVector().subtract(p.getEyeLocation().toVector());
            if (to.lengthSquared() < 0.01) continue;
            double dot = to.normalize().dot(look);
            if (dot < bestDot || !p.hasLineOfSight(o)) continue;
            bestDot = dot;
            best = o;
        }
        return best;
    }

    public static Player lookedAtOrNearest(Player p, double look, double near) {
        Player target = lookedAt(p, look);
        if (target != null) return target;
        Player best = null;
        for (Player o : enemies(p, p.getLocation(), near))
            if (best == null || o.getLocation().distanceSquared(p.getLocation())
                    < best.getLocation().distanceSquared(p.getLocation())) best = o;
        return best;
    }

    public static double maxHealth(LivingEntity e) {
        AttributeInstance inst = e.getAttribute(Attribute.MAX_HEALTH);
        return inst == null ? e.getHealth() : inst.getValue();
    }

    /** Damage that ignores armour. */
    public static void trueDamage(LivingEntity target, double amount, Player source) {
        if (target == null || !target.isAlive()) return;
        if (target instanceof Player sp && (sp.getGameMode() == GameMode.CREATIVE || sp.getGameMode() == GameMode.SPECTATOR)) return;
        double absorbed = Math.min(target.getAbsorptionAmount(), amount);
        target.setAbsorptionAmount(Math.max(0, target.getAbsorptionAmount() - absorbed));
        double rest = amount - absorbed;
        if (rest <= 0) return;
        double after = target.getHealth() - rest;
        target.setNoDamageTicks(0);
        if (after <= 0) {
            target.setHealth(0);
            if (target instanceof Player victim && source != null) victim.setKiller(source);
        } else {
            target.setHealth(after);
        }
    }

    public static void attr(Player p, Attribute attribute, String name, double amount) {
        AttributeInstance inst = p.getAttribute(attribute);
        if (inst == null) return;
        NamespacedKey key = new NamespacedKey(plugin, name);
        for (AttributeModifier m : new ArrayList<>(inst.getModifiers()))
            if (m.getKey().equals(key)) inst.removeModifier(m);
        if (amount != 0) inst.addModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.ADD_NUMBER));
        double max = maxHealth(p);
        if (p.getHealth() > max) p.setHealth(max);
    }
}
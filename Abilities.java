package com.lovable.spells;

import static com.lovable.spells.Util.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

public final class Abilities {
    private Abilities() {}

    private static final Map<UUID, BossBar> FIRE_BARS = new HashMap<>();
    private static final Vector UP = new Vector(0, 1, 0);

    private static boolean alive(Player p) {
        return p.isOnline() && p.isAlive();
    }

    private static boolean onGround(Player p) {
        return p.getLocation().clone().subtract(0, 0.15, 0).getBlock().getType().isSolid();
    }

    static boolean first(Player p, Spell s) {
        switch (s) {
            case STRENGTH -> {
                effect(p, "strength", 300, 1, true);
                sound(p.getLocation(), "entity.iron_golem.attack", 1f, 0.7f);
                ring(p.getLocation(), "damage_indicator", 1.3, 24);
                bar(p, "Strength 2 for 15s!", NamedTextColor.DARK_RED);
            }
            case SPEED -> {
                effect(p, "haste", 200, 5, true);
                sound(p.getLocation(), "block.beacon.activate", 1f, 1.8f);
                ring(p.getLocation(), "electric_spark", 1.4, 30);
                bar(p, "Haste for 10s!", NamedTextColor.YELLOW);
            }
            case FIRE -> netherZone(p);
            case LIGHTNING -> lightningRide(p);
            case FROST -> {
                State.start(p.getUniqueId(), "frostHit", 300);
                sound(p.getLocation(), "block.glass.break", 1f, 1.6f);
                ring(p.getLocation(), "snowflake", 1.2, 40);
                bar(p, "Frost Charge ready (15s)", NamedTextColor.AQUA);
            }
            case HEART -> {
                Combat.heal(p, 8);
                effect(p, "absorption", 200, 1, true);
                effect(p, "instant_health", 1, 1, true);
                effect(p, "regeneration", 100, 2, true);
                particles(p.getLocation().add(0, 1.2, 0), "heart", 30, 0.6, 0.8, 0.6, 0.02);
                sound(p.getLocation(), "block.beacon.activate", 1f, 1.8f);
                bar(p, "Heartbeat!", NamedTextColor.LIGHT_PURPLE);
            }
            case ARCHER -> grapple(p);
            case MAGIC -> daggers(p);
            case LIFESTEAL -> {
                return drain(p);
            }
            case REGEN -> {
                return campfire(p);
            }
            case SHADOW -> {
                Player t = lookedAtOrNearest(p, 20, 10);
                if (t == null) {
                    bar(p, "No enemy nearby.", NamedTextColor.RED);
                    return false;
                }
                effect(t, "blindness", 200, 0, false);
                effect(t, "darkness", 200, 0, false);
                particles(t.getEyeLocation(), "squid_ink", 40, 0.4, 0.4, 0.4, 0.02);
                bar(p, "Blinded " + t.getName() + "!", NamedTextColor.DARK_GRAY);
            }
            case EARTH -> {
                sound(p.getLocation(), "entity.generic.explode", 1.4f, 0.6f);
                particles(p.getLocation(), "explosion", 6, 1.5, 0.2, 1.5, 0);
                particles(p.getLocation(), "large_smoke", 120, 3, 0.4, 3, 0.1);
                for (Player t : enemies(p, p.getLocation(), 6)) {
                    velocity(t, new Vector(0, 1.1, 0));
                    effect(t, "slowness", 40, 2, true);
                    trueDamage(t, 4, p);
                }
                bar(p, "Ground Slam!", NamedTextColor.GREEN);
            }
            case WITHER -> {
                State.start(p.getUniqueId(), "witherTouch", 600);
                sound(p.getLocation(), "entity.wither.shoot", 0.6f, 1.6f);
                particles(p.getLocation().add(0, 1, 0), "soul_fire_flame", 30, 0.4, 0.6, 0.4, 0.02);
                bar(p, "Your next hit withers the target!", NamedTextColor.DARK_PURPLE);
            }
            case WATER -> wave(p);
            case LUCK -> {
                return luckTools(p);
            }
            case AIR -> {}
        }
        return true;
    }

    static boolean second(Player p, Spell s) {
        Location at = p.getLocation();
        switch (s) {
            case STRENGTH -> {
                State.start(p.getUniqueId(), "frenzy", 300);
                sound(at, "entity.ravager.roar", 0.8f, 1.2f);
                bar(p, "Every hit critical for 15s!", NamedTextColor.DARK_RED);
            }
            case SPEED -> {
                State.start(p.getUniqueId(), "speedBurst", 300);
                Combat.SPEED_STACK.put(p.getUniqueId(), 1);
                effect(p, "speed", 300, 0, true);
                ring(at, "electric_spark", 1.4, 30);
                bar(p, "Speed Burst!", NamedTextColor.YELLOW);
            }
            case FIRE -> startFireCharge(p);
            case LIGHTNING -> storm(p);
            case FROST -> iceDome(p);
            case HEART -> heartBoost(p);
            case ARCHER -> quickDraw(p);
            case LIFESTEAL -> bloodthirst(p);
            case REGEN -> {
                int[] n = {0};
                bar(p, "Healing aura for 10s!", NamedTextColor.GREEN);
                repeat(1, 10, () -> {
                    if (!alive(p)) return false;
                    ring(p.getLocation(), "composter", 3, 30);
                    effect(p, "regeneration", 40, 2, false);
                    return ++n[0] < 20;
                });
            }
            case SHADOW -> {
                State.start(p.getUniqueId(), "vanish", 300);
                State.start(p.getUniqueId(), "shadowHit", 300);
                effect(p, "invisibility", 300, 0, false);
                particles(at.clone().add(0, 1, 0), "smoke", 80, 0.5, 1, 0.5, 0.05);
                bar(p, "Vanish!", NamedTextColor.DARK_GRAY);
            }
            case EARTH -> pillars(p);
            case WITHER -> {
                State.start(p.getUniqueId(), "skulls", 160);
                sound(at, "entity.wither.spawn", 0.45f, 1.4f);
                bar(p, "Wither Barrage! Punch to throw skulls", NamedTextColor.DARK_PURPLE);
            }
            case WATER -> bubble(p);
            case LUCK -> {
                State.start(p.getUniqueId(), "fortune", 300);
                effect(p, "hero_of_the_village", 300, 4, true);
                ring(at, "happy_villager", 1.4, 26);
                bar(p, "Fortune! Food may duplicate", NamedTextColor.GREEN);
            }
            case AIR -> airDash(p);
            case MAGIC -> {}
        }
        return true;
    }

    // ---------------- projectiles (drawn with particles) ----------------

    interface Impact {
        void hit(Location at, LivingEntity entity);
    }

    private static Location segmentHit(Location from, Location to, Location point, double radius) {
        Vector a = from.toVector(), b = to.toVector(), q = point.toVector();
        Vector ab = b.clone().subtract(a);
        double lengthSquared = ab.lengthSquared();
        if (lengthSquared < 1.0e-6) return a.distance(q) <= radius ? from : null;
        double t = Math.max(0, Math.min(1, q.clone().subtract(a).dot(ab) / lengthSquared));
        Vector closest = a.clone().add(ab.multiply(t));
        return closest.distance(q) <= radius ? closest.toLocation(from.getWorld()) : null;
    }

    static void shoot(Player p, Vector velocity, String trail, Impact impact) {
        Location[] pos = {p.getEyeLocation()};
        int[] age = {0};
        repeat(1, 1, () -> {
            if (!alive(p)) return false;
            Location from = pos[0].clone();
            Location to = from.clone().add(velocity);
            Block block = from.getWorld().rayTraceBlocks(from, velocity.clone().normalize(), velocity.length());
            if (block != null) to = block.getLocation().add(0.5, 0.5, 0.5);
            Location mid = from.clone().add(to).multiply(0.5);
            for (Entity e : from.getWorld().getNearbyEntities(mid, velocity.length(), velocity.length(), velocity.length())) {
                if (!(e instanceof LivingEntity le) || le == p || !le.isAlive()) continue;
                Location hit = segmentHit(from, to, le.getLocation().add(0, le.getHeight() / 2, 0), 0.9);
                if (hit != null) {
                    impact.hit(hit, le);
                    return false;
                }
            }
            if (block != null) {
                impact.hit(to, null);
                return false;
            }
            pos[0] = to;
            particles(to, trail, 6, 0.1, 0.1, 0.1, 0.01);
            return ++age[0] < 100;
        });
    }

    // ---------------- air ----------------

    private static void airDash(Player p) {
        boolean glide = p.isGliding();
        double distance = glide ? 12 * 2.2 : 12, falloff = glide ? 0.15 : 0.45;
        int ticks = glide ? 16 : 8;
        Vector dir = p.getLocation().getDirection().normalize();
        double speed = distance / (ticks * 0.775);
        // the dash adds to the speed you already have instead of wiping it out
        Vector momentum = p.getVelocity();
        Set<UUID> hit = new HashSet<>();
        int[] t = {0};
        State.start(p.getUniqueId(), "noFall", 160);
        sound(p.getLocation(), "entity.breeze.shoot", 1f, 1.3f);
        repeat(1, 1, () -> {
            if (!alive(p)) return false;
            Vector v = dir.clone().multiply(speed * (1 - falloff * t[0] / (ticks - 1)));
            if (glide) v = new Vector(v.getX(), v.getY() * 0.35, v.getZ());
            else if (onGround(p) && v.getY() < 0.12) v = new Vector(v.getX(), 0.12, v.getZ());
            velocity(p, momentum.clone().add(v));
            particles(p.getLocation().add(0, 1, 0), "cloud", 8, 0.4, 0.4, 0.4, 0.02);
            for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), 1.8, 1.8, 1.8)) {
                if (!(e instanceof LivingEntity le) || le == p || !le.isAlive()) continue;
                if (!hit.add(le.getUniqueId())) continue;
                le.damage(4, p);
                Vector push = flat(le.getLocation().toVector().subtract(p.getLocation().toVector()))
                        .add(flat(dir)).multiply(0.84);
                velocity(le, new Vector(push.getX(), 0.7, push.getZ()));
            }
            return ++t[0] < ticks;
        });
        bar(p, "Dash!", NamedTextColor.WHITE);
    }

    // ---------------- fire ----------------

    private static void netherZone(Player p) {
        World world = p.getWorld();
        Material[] nether = {Material.NETHERRACK, Material.NETHERRACK, Material.SOUL_SAND, Material.MAGMA_BLOCK,
                Material.CRIMSON_NYLIUM, Material.NETHER_BRICKS, Material.BLACKSTONE};
        Location c = p.getLocation();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            if (x * x + z * z > 12.25) continue;
            for (int y = -3; y <= 2; y++) {
                Block b = world.getBlockAt(c.getBlockX() + x, c.getBlockY() + y, c.getBlockZ() + z);
                if (b.getType() == Material.WATER) {
                    placeTemp(b, Material.AIR, 100);
                } else if (b.getType().isSolid() && b.getRelative(BlockFace.UP).getType().isAir()) {
                    placeTemp(b, nether[p.getRandom().nextInt(nether.length)], 100);
                }
            }
        }
        sound(c, "item.firecharge.use", 1.2f, 0.6f);
        particles(c, "flame", 120, 1.75, 0.5, 1.75, 0.02);
        bar(p, "The Nether rises!", NamedTextColor.RED);
    }

    private static int chargeTicks(Player p) {
        return 1_000_000 - State.left(p.getUniqueId(), "fireCharge");
    }

    private static float charge(Player p) {
        int t = chargeTicks(p) % 600;
        if (t < 400) return t / 400f;
        if (t < 500) return 1f; // stays at 100% for 5 s
        return 1 - (t - 500) / 100f;
    }

    private static void startFireCharge(Player p) {
        BossBar boss = Bukkit.createBossBar("Fireball charge", BarColor.RED, BarStyle.SEGMENTED_10);
        boss.addPlayer(p);
        FIRE_BARS.put(p.getUniqueId(), boss);
        State.start(p.getUniqueId(), "fireCharge", 1_000_000);
        repeat(1, 1, () -> {
            if (FIRE_BARS.get(p.getUniqueId()) != boss) return false;
            if (!alive(p) || State.spell(p.getUniqueId()) == null) {
                endFireCharge(p.getUniqueId());
                return false;
            }
            float c = Math.max(0, Math.min(1, charge(p)));
            boss.setProgress(c);
            boss.setTitle("Fireball charge " + Math.round(c * 100) + "%");
            particles(p.getLocation().add(0, 2.6, 0), "flame", 2 + (int) (c * 8), 0.3, 0.3, 0.3, 0.01);
            return true;
        });
        bar(p, "Charging fireball - right click to throw", NamedTextColor.GOLD);
    }

    static void endFireCharge(UUID id) {
        BossBar boss = FIRE_BARS.remove(id);
        if (boss != null) boss.removeAll();
        State.stop(id, "fireCharge");
    }

    static void throwCharged(Player p) {
        float c = Math.max(0, Math.min(1, charge(p)));
        endFireCharge(p.getUniqueId());
        double damage = 3 + 9 * c;
        float power = (float) (1 + 3 * c);
        shoot(p, p.getLocation().getDirection().normalize().multiply(1.6), "flame",
                (at, e) -> explode(p, at, damage, power));
        sound(p.getLocation(), "entity.blaze.shoot", 1.2f, 0.8f);
        State.start(p.getUniqueId(), "cd2", Casting.cd(p, Spell.FIRE.second));
    }

    /** Breaks blocks like an explosion, but entity damage is the spell's own true damage. */
    private static void explode(Player p, Location at, double damage, float power) {
        World world = at.getWorld();
        Map<LivingEntity, double[]> before = new HashMap<>();
        for (Entity e : world.getNearbyEntities(at, 10, 10, 10))
            if (e instanceof LivingEntity le) before.put(le, new double[]{le.getHealth(), le.getAbsorptionAmount()});
        world.createExplosion(at, power, false, true);
        before.forEach((e, h) -> {
            if (!e.isAlive()) return;
            e.setHealth(Math.min(h[0], maxHealth(e)));
            e.setAbsorptionAmount(h[1]);
        });
        for (Entity e : world.getNearbyEntities(at, 6, 6, 6))
            if (e instanceof LivingEntity le && le != p) {
                trueDamage(le, damage, p);
                le.setFireTicks(60);
            }
        particles(at, "explosion_emitter", 4, 2, 1, 2, 0);
    }

    // ---------------- lightning ----------------

    private static void lightningRide(Player p) {
        int[] t = {0};
        State.start(p.getUniqueId(), "noFall", 140);
        bar(p, "Ride the storm!", NamedTextColor.GOLD);
        repeat(1, 1, () -> {
            if (!alive(p)) return false;
            velocity(p, p.getLocation().getDirection().normalize().multiply(0.9));
            if (t[0] % 8 == 0) p.getWorld().strikeLightningEffect(p.getLocation());
            if (t[0] % 4 == 0) for (Player o : enemies(p, p.getLocation(), 3.5)) {
                Vector away = flat(o.getLocation().toVector().subtract(p.getLocation().toVector())).multiply(1.4);
                velocity(o, new Vector(away.getX(), 0.5, away.getZ()));
            }
            return ++t[0] < 60;
        });
    }

    private static void storm(Player p) {
        int[] n = {0};
        bar(p, "Storm Call!", NamedTextColor.GOLD);
        repeat(1, 20, () -> {
            if (!alive(p)) return false;
            for (Player o : enemies(p, p.getLocation(), 10)) {
                o.getWorld().strikeLightning(o.getLocation());
                damageArmor(o, 1);
            }
            return ++n[0] < 6;
        });
    }

    static void damageArmor(Player p, int amount) {
        ItemStack[] armor = p.getInventory().getArmorContents();
        for (int i = 0; i < armor.length; i++) {
            ItemStack s = armor[i];
            if (s == null || s.getType() == Material.AIR) continue;
            int max = s.getType().getMaxDurability();
            if (max <= 0) continue;
            ItemMeta meta = s.getItemMeta();
            if (!(meta instanceof Damageable d)) continue;
            int damage = d.getDamage() + amount;
            if (damage >= max) {
                armor[i] = null;
            } else {
                d.setDamage(damage);
                s.setItemMeta(meta);
            }
        }
        p.getInventory().setArmorContents(armor);
    }

    // ---------------- frost ----------------

    private static void iceDome(Player p) {
        World world = p.getWorld();
        Location centre = p.getLocation();
        for (int x = -11; x <= 11; x++) for (int y = -11; y <= 11; y++) for (int z = -11; z <= 11; z++) {
            double d = Math.sqrt(x * x + y * y + z * z);
            if (d > 10.5) continue;
            Block b = world.getBlockAt(centre.getBlockX() + x, centre.getBlockY() + y, centre.getBlockZ() + z);
            if (d >= 9.5 && b.getType().isAir()) {
                placeTemp(b, (x + y + z) % 3 == 0 ? Material.BLUE_ICE : Material.PACKED_ICE, 400);
            } else if (d < 9.5 && b.getType() == Material.WATER) {
                placeTemp(b, Material.ICE, 400);
            }
        }
        sound(centre, "block.glass.break", 2f, 0.5f);
        int[] t = {0};
        repeat(1, 1, () -> {
            for (Player o : world.getPlayers())
                if (o != p && o.getLocation().distanceSquared(centre) <= 100) o.setFreezeTicks(140);
            return ++t[0] < 400;
        });
        bar(p, "Ice Dome!", NamedTextColor.AQUA);
    }

    static void freeze(LivingEntity e, int ticks) {
        Location spot = e.getLocation();
        e.setFreezeTicks(ticks + 140);
        effect(e, "slowness", ticks + 20, 6, false);
        int[] t = {0};
        repeat(1, 1, () -> {
            if (!e.isValid()) return false;
            velocity(e, new Vector(0, 0, 0));
            if (e.getLocation().distanceSquared(spot) > 2.25) e.teleport(spot);
            if (t[0] % 4 == 0) particles(e.getLocation().add(0, 1, 0), "snowflake", 6, 0.3, 0.6, 0.3, 0.01);
            return ++t[0] < ticks;
        });
    }

    // ---------------- heart / lifesteal ----------------

    private static void heartBoost(Player p) {
        attr(p, Attribute.MAX_HEALTH, "heart_boost", 40);
        Combat.heal(p, 40);
        particles(p.getLocation().add(0, 1.5, 0), "heart", 30, 0.6, 0.6, 0.6, 0.02);
        later(200, () -> attr(p, Attribute.MAX_HEALTH, "heart_boost", 0));
        bar(p, "+20 hearts for 10s!", NamedTextColor.LIGHT_PURPLE);
    }

    /** Takes 2 hearts from every player within 3 blocks for 20 s. */
    private static boolean drain(Player p) {
        List<Player> targets = enemies(p, p.getLocation(), 3);
        if (targets.isEmpty()) {
            bar(p, "No player within 3 blocks.", NamedTextColor.RED);
            return false;
        }
        attr(p, Attribute.MAX_HEALTH, "lifesteal", 4);
        Combat.heal(p, 4);
        for (Player t : targets) attr(t, Attribute.MAX_HEALTH, "lifesteal", -4);
        later(400, () -> {
            attr(p, Attribute.MAX_HEALTH, "lifesteal", 0);
            for (Player t : targets) attr(t, Attribute.MAX_HEALTH, "lifesteal", 0);
        });
        sound(p.getLocation(), "entity.warden.heartbeat", 0.8f, 1.6f);
        bar(p, "Stole 2 hearts from " + targets.size() + " player" + (targets.size() == 1 ? "" : "s"),
                NamedTextColor.RED);
        return true;
    }

    private static void bloodthirst(Player p) {
        State.start(p.getUniqueId(), "bloodthirst", 300);
        sound(p.getLocation(), "entity.warden.heartbeat", 0.9f, 1.3f);
        ring(p.getLocation(), "damage_indicator", 1.4, 24);
        bar(p, "Bloodthirst: heal what you deal for 15s", NamedTextColor.RED);
    }

    // ---------------- archer ----------------

    private static final String QUICK_KEY = "quick_charge_boost";

    private static Enchantment enchantment(String id) {
        return Registry.ENCHANTMENT.get(NamespacedKey.minecraft(id));
    }

    private static void quickDraw(Player p) {
        Enchantment quickCharge = enchantment("quick_charge");
        int count = 0;
        for (ItemStack s : p.getInventory().getContents()) {
            if (s == null || s.getType() != Material.CROSSBOW) continue;
            ItemMeta meta = s.getItemMeta();
            if (meta == null || meta.getPersistentDataContainer().has(new NamespacedKey(SpellAbilitiesPlugin.get(), QUICK_KEY),
                    PersistentDataType.INTEGER)) continue;
            int old = quickCharge == null ? 0 : meta.getEnchantLevel(quickCharge);
            meta.getPersistentDataContainer().set(new NamespacedKey(SpellAbilitiesPlugin.get(), QUICK_KEY),
                    PersistentDataType.INTEGER, old);
            if (quickCharge != null) meta.addEnchant(quickCharge, 5, true);
            s.setItemMeta(meta);
            count++;
        }
        State.start(p.getUniqueId(), "quickDraw", 200);
        later(200, () -> revertQuickDraw(p));
        sound(p.getLocation(), "item.crossbow.loading_end", 1.1f, 1.35f);
        ring(p.getLocation(), "crit", 1.5, 28);
        bar(p, count > 0 ? "Quick Charge 5, faster arrows, 25% pull for 10s" : "Faster arrows, 25% pull for 10s",
                NamedTextColor.DARK_GREEN);
    }

    static void revertQuickDraw(Player p) {
        Enchantment quickCharge = enchantment("quick_charge");
        for (ItemStack s : p.getInventory().getContents()) {
            if (s == null) continue;
            ItemMeta meta = s.getItemMeta();
            if (meta == null) continue;
            NamespacedKey key = new NamespacedKey(SpellAbilitiesPlugin.get(), QUICK_KEY);
            Integer old = meta.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
            if (old == null) continue;
            if (quickCharge != null) {
                meta.removeEnchant(quickCharge);
                if (old > 0) meta.addEnchant(quickCharge, old, true);
            }
            meta.getPersistentDataContainer().remove(key);
            s.setItemMeta(meta);
        }
    }

    private static void grapple(Player p) {
        Map<UUID, Location> arrows = new HashMap<>();
        Set<UUID> used = new HashSet<>();
        int[] t = {0};
        bar(p, "Grapple bow for 15s!", NamedTextColor.DARK_GREEN);
        repeat(1, 1, () -> {
            if (!alive(p)) return false;
            for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), 8, 8, 8)) {
                if (!(e instanceof Arrow arrow) || !(arrow.getShooter() instanceof Player shooter) || shooter != p) continue;
                if (used.contains(arrow.getUniqueId())) continue;
                Location now = arrow.getLocation();
                Location last = arrows.put(arrow.getUniqueId(), now);
                boolean landed = arrow.isDead()
                        || arrow.getVelocity().lengthSquared() < 0.01 && arrow.getTicksLived() > 2;
                if (last == null || !landed) continue;
                used.add(arrow.getUniqueId());
                Vector to = now.toVector().subtract(p.getLocation().toVector());
                double length = to.length();
                if (length >= 1.5) {
                    velocity(p, to.normalize().multiply(Math.min(3.5, 0.6 + length * 0.11)).add(new Vector(0, 0.35, 0)));
                    State.start(p.getUniqueId(), "noFall", 100);
                }
            }
            return ++t[0] < 300;
        });
    }

    // ---------------- magic / wither ----------------

    private static void daggers(Player p) {
        Combat.DAGGERS.put(p.getUniqueId(), 10);
        State.start(p.getUniqueId(), "daggers", 400);
        int[] t = {0};
        repeat(1, 2, () -> {
            int count = Combat.DAGGERS.getOrDefault(p.getUniqueId(), 0);
            if (!alive(p) || count <= 0 || !State.on(p.getUniqueId(), "daggers")) return false;
            for (int i = 0; i < count; i++) {
                double a = Math.PI * 2 * i / count + t[0] * 0.24;
                particles(p.getEyeLocation().add(Math.cos(a), 0.12, Math.sin(a)), "crit", 1, 0, 0, 0, 0);
            }
            t[0]++;
            return true;
        });
        bar(p, "Spell Daggers ready - punch to throw", NamedTextColor.DARK_AQUA);
    }

    /** Called on arm swing: throws a wither skull or a dagger if one is armed. */
    static boolean punch(Player p) {
        UUID id = p.getUniqueId();
        if (State.on(id, "skulls")) {
            if (State.on(id, "punchDelay")) return true;
            State.start(id, "punchDelay", 8);
            shoot(p, p.getLocation().getDirection().normalize().multiply(1.35), "soul_fire_flame", (at, e) -> {
                if (e != null) {
                    e.damage(8, p);
                    effect(e, "wither", 200, 1, true);
                }
                particles(at, "explosion", 1, 0, 0, 0, 0);
            });
            sound(p.getLocation(), "entity.wither.shoot", 0.85f, 1.15f);
            return true;
        }
        int count = Combat.DAGGERS.getOrDefault(id, 0);
        if (count <= 0 || !State.on(id, "daggers")) {
            // a dragon egg turns your punch into a dragon fireball
            if (Items.hasDragonEgg(p)) Casting.dragonFireball(p);
            return false;
        }
        if (State.on(id, "punchDelay")) return true;
        State.start(id, "punchDelay", 6);
        Combat.DAGGERS.put(id, count - 1);
        Player target = lookedAt(p, 40);
        Vector dir = target == null ? p.getLocation().getDirection()
                : target.getEyeLocation().toVector().subtract(p.getEyeLocation().toVector()).normalize();
        shoot(p, dir.multiply(1.85), "crit", (at, e) -> {
            if (e == null) return;
            trueDamage(e, 4, p);
            if (e instanceof Player sp) damageArmor(sp, 6);
            particles(at, "witch", 10, 0.2, 0.25, 0.2, 0.02);
        });
        sound(p.getLocation(), "item.trident.throw", 0.9f, 1.5f);
        return true;
    }

    // ---------------- regen ----------------

    private static final Map<UUID, Block> CAMPFIRES = new HashMap<>();

    private static boolean campfire(Player p) {
        Block pos = p.getLocation().getBlock();
        if (!pos.getType().isAir()) pos = pos.getRelative(BlockFace.UP);
        if (!pos.getType().isAir()) {
            bar(p, "No room to place the campfire.", NamedTextColor.RED);
            return false;
        }
        removeCampfire(p.getUniqueId());
        CAMPFIRES.put(p.getUniqueId(), pos);
        placeTemp(pos, Material.CAMPFIRE, 3600);
        Location at = pos.getLocation().add(0.5, 0.5, 0.5);
        int[] n = {0};
        repeat(1, 10, () -> {
            if (CAMPFIRES.get(p.getUniqueId()) != pos || pos.getType() != Material.CAMPFIRE) return false;
            ring(at, "composter", 3, 30);
            if (alive(p) && p.getLocation().distanceSquared(at) <= 12.25) effect(p, "regeneration", 40, 2, false);
            return ++n[0] < 360;
        });
        bar(p, "Spell Campfire lit!", NamedTextColor.GREEN);
        return true;
    }

    private static void removeCampfire(UUID id) {
        Block old = CAMPFIRES.remove(id);
        if (old != null && old.getType() == Material.CAMPFIRE) old.setType(Material.AIR, false);
    }

    // ---------------- earth / water ----------------

    private static void pillars(Player p) {
        World world = p.getWorld();
        Location origin = p.getLocation();
        Set<UUID> hit = new HashSet<>();
        for (int ring = 0; ring < 2; ring++) {
            double r = 2.5 + ring * 1.5;
            later(1 + ring * 4, () -> {
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * 2 * i / 12 + r;
                    Block base = world.getBlockAt(origin.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r));
                    for (int y = 0; y < 3; y++) {
                        Block b = base.getRelative(BlockFace.UP, y);
                        if (b.getType().isAir()) placeTemp(b, y == 2 ? Material.COARSE_DIRT : Material.DIRT, 70);
                    }
                }
                sound(origin, "block.rooted_dirt.break", 1.5f, 0.6f);
                for (Player t : enemies(p, origin, r + 1)) {
                    if (!hit.add(t.getUniqueId())) continue;
                    trueDamage(t, 5, p);
                    velocity(t, new Vector(0, 0.9, 0));
                }
            });
        }
        bar(p, "Earth Pillars!", NamedTextColor.GREEN);
    }

    private static void wave(Player p) {
        World world = p.getWorld();
        Vector dir = flat(p.getLocation().getDirection());
        Vector side = dir.clone().crossProduct(UP).normalize();
        Location start = p.getLocation().clone().add(dir.clone().multiply(2));
        int[] step = {0};
        sound(p.getLocation(), "entity.generic.splash", 1.4f, 0.6f);
        repeat(1, 2, () -> {
            Location row = start.clone().add(dir.clone().multiply(step[0]));
            for (int w = -15; w <= 15; w++) for (int h = 0; h < 10; h++) {
                Location at = row.clone().add(side.clone().multiply(w)).add(0, h, 0);
                Block b = world.getBlockAt(at);
                if (b.getType().isAir()) placeTemp(b, Material.WATER, 12);
            }
            particles(row.clone().add(0, 2, 0), "splash", 40, 7.5, 2, 0.4, 0.05);
            for (Player o : enemies(p, row, 15))
                velocity(o, dir.clone().multiply(0.6).add(new Vector(0, 0.12, 0)));
            return ++step[0] < 30;
        });
        bar(p, "Tidal Wave!", NamedTextColor.BLUE);
    }

    private static void bubble(Player p) {
        World world = p.getWorld();
        Location centre = p.getLocation().add(0, 1, 0);
        for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) for (int z = -3; z <= 3; z++) {
            double d = Math.sqrt(x * x + y * y + z * z);
            if (d < 2 || d > 3) continue;
            Block b = world.getBlockAt(centre.clone().add(x, y, z));
            if (b.getType().isAir()) placeTemp(b, Material.WATER, 200);
        }
        int[] n = {0};
        repeat(1, 10, () -> {
            for (Player o : enemies(p, centre, 4)) {
                Vector away = flat(o.getLocation().toVector().subtract(centre.toVector())).multiply(0.9);
                velocity(o, new Vector(away.getX(), 0.25, away.getZ()));
            }
            return ++n[0] < 20;
        });
        bar(p, "Bubble shield for 10s!", NamedTextColor.BLUE);
    }

    // ---------------- luck ----------------

    private static final String LUCK_KEY = "luck_boost";

    private static boolean luckTools(Player p) {
        Enchantment looting = enchantment("looting"), fortune = enchantment("fortune");
        int count = 0;
        for (ItemStack s : p.getInventory().getContents()) {
            if (s == null) continue;
            String name = s.getType().name();
            if (!name.matches(".*_(SWORD|AXE|PICKAXE|SHOVEL|HOE)")) continue;
            ItemMeta meta = s.getItemMeta();
            if (meta == null) continue;
            NamespacedKey key = new NamespacedKey(SpellAbilitiesPlugin.get(), LUCK_KEY);
            if (meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) continue;
            int oldLooting = looting == null ? 0 : meta.getEnchantLevel(looting);
            int oldFortune = fortune == null ? 0 : meta.getEnchantLevel(fortune);
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, oldLooting + ":" + oldFortune);
            if (looting != null) meta.addEnchant(looting, 10, true);
            if (fortune != null) meta.addEnchant(fortune, 10, true);
            s.setItemMeta(meta);
            count++;
        }
        if (count == 0) {
            bar(p, "You have no tools to enchant.", NamedTextColor.RED);
            return false;
        }
        State.start(p.getUniqueId(), "luckTools", 300);
        later(300, () -> revertLuck(p));
        bar(p, "Looting & Fortune 10 for 15s!", NamedTextColor.GREEN);
        return true;
    }

    static void revertLuck(Player p) {
        Enchantment looting = enchantment("looting"), fortune = enchantment("fortune");
        for (ItemStack s : p.getInventory().getContents()) {
            if (s == null) continue;
            ItemMeta meta = s.getItemMeta();
            if (meta == null) continue;
            NamespacedKey key = new NamespacedKey(SpellAbilitiesPlugin.get(), LUCK_KEY);
            String old = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (old == null) continue;
            String[] parts = old.split(":");
            int oldLooting = Integer.parseInt(parts[0]);
            int oldFortune = Integer.parseInt(parts[1]);
            if (looting != null) {
                meta.removeEnchant(looting);
                if (oldLooting > 0) meta.addEnchant(looting, oldLooting, true);
            }
            if (fortune != null) {
                meta.removeEnchant(fortune);
                if (oldFortune > 0) meta.addEnchant(fortune, oldFortune, true);
            }
            meta.getPersistentDataContainer().remove(key);
            s.setItemMeta(meta);
        }
    }

    static void shutdown() {
        new ArrayList<>(FIRE_BARS.keySet()).forEach(Abilities::endFireCharge);
        new ArrayList<>(CAMPFIRES.keySet()).forEach(Abilities::removeCampfire);
    }
}
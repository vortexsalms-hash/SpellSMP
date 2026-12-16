package com.lovable.spells;

import static com.lovable.spells.Util.*;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Five blood traders standing near spawn. Their trades are set with /blood edit. */
public final class Traders {
    private Traders() {}

    static final int COUNT = 5;
    static final int SLOTS = 3;

    private static NamespacedKey key() {
        return new NamespacedKey(SpellAbilitiesPlugin.get(), "blood_trader");
    }

    private static FileConfiguration config() {
        return SpellAbilitiesPlugin.get().getConfig();
    }

    // ---------------- storage ----------------

    static void load() {
        if (config().contains("trade.1.1")) return;
        defaults();
        SpellAbilitiesPlugin.get().saveConfig();
    }

    private static void defaults() {
        put(1, 1, "minecraft:rotten_flesh", 16, "minecraft:emerald", 1);
        put(1, 2, "minecraft:emerald", 1, "minecraft:golden_apple", 1);
        put(2, 1, "minecraft:bone", 8, "minecraft:emerald", 1);
        put(2, 2, "minecraft:emerald", 1, "minecraft:ender_pearl", 1);
        put(3, 1, "minecraft:string", 8, "minecraft:emerald", 1);
        put(3, 2, "minecraft:emerald", 1, "minecraft:blaze_rod", 1);
        put(4, 1, "minecraft:spider_eye", 8, "minecraft:emerald", 1);
        put(4, 2, "minecraft:emerald", 1, "minecraft:ghast_tear", 1);
        put(5, 1, "minecraft:gold_ingot", 8, "minecraft:emerald", 1);
        put(5, 2, "minecraft:emerald", 1, "minecraft:experience_bottle", 4);
    }

    private static String path(int trader, int slot) {
        return "trade." + trader + "." + slot;
    }

    static String get(int trader, int slot) {
        return config().getString(path(trader, slot));
    }

    static void set(int trader, int slot, String value) {
        config().set(path(trader, slot), value);
        SpellAbilitiesPlugin.get().saveConfig();
    }

    private static void put(int trader, int slot, String price, int priceCount, String result, int resultCount) {
        config().set(path(trader, slot), price + "|" + priceCount + "|" + result + "|" + resultCount);
    }

    static String pretty(String entry) {
        String[] p = entry.split("\\|");
        if (p.length != 4) return entry;
        return p[1] + "x " + p[0] + " -> " + p[3] + "x " + p[2];
    }

    // ---------------- the traders ----------------

    static boolean isTrader(Entity e) {
        return e.getPersistentDataContainer().has(key(), PersistentDataType.INTEGER);
    }

    static int indexOf(Entity e) {
        Integer index = e.getPersistentDataContainer().get(key(), PersistentDataType.INTEGER);
        return index == null ? 0 : index;
    }

    /** Places the traders once, the first time the server starts. */
    static void ensure() {
        if (config().getBoolean("placed", false)) return;
        World world = SpellAbilitiesPlugin.get().getServer().getWorlds().get(0);
        respawn(world, world.getSpawnLocation());
        config().set("placed", true);
        SpellAbilitiesPlugin.get().saveConfig();
    }

    /** Replaces every trader with five fresh ones in a row around the spot. */
    static void respawn(World world, Location centre) {
        for (Villager old : world.getEntitiesByClass(Villager.class)) if (isTrader(old)) old.remove();
        for (int i = 1; i <= COUNT; i++) spawn(world, i, centre);
    }

    private static void spawn(World world, int index, Location centre) {
        // a plain row on the ground at the spot: nothing is built around them
        int x = centre.getBlockX() + (index - (COUNT + 1) / 2) * 2;
        int z = centre.getBlockZ();
        int y = world.getHighestBlockYAt(x, z) + 1;
        Location at = new Location(world, x + 0.5, y, z + 0.5);
        Villager v = world.spawn(at, Villager.class);
        v.customName(Component.text("Blood Trader " + index)
                .color(NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD));
        v.setCustomNameVisible(true);
        v.setPersistent(true);
        v.setRemoveWhenFarAway(false);
        v.setInvulnerable(true);
        v.setAI(false);
        v.getPersistentDataContainer().set(key(), PersistentDataType.INTEGER, index);
    }

    // ---------------- trading ----------------

    static void trade(Player p, int index) {
        for (int slot = 1; slot <= SLOTS; slot++) {
            String entry = get(index, slot);
            if (entry == null) continue;
            String[] parts = entry.split("\\|");
            if (parts.length != 4) continue;
            ItemStack price = stack(parts[0], parseInt(parts[1]));
            ItemStack result = stack(parts[2], parseInt(parts[3]));
            if (price == null || result == null) continue;
            if (!take(p, price)) continue;
            if (!p.getInventory().addItem(result).isEmpty()) p.getWorld().dropItem(p.getLocation(), result);
            sound(p.getLocation(), "entity.villager.yes", 1f, 1.1f);
            bar(p, "Traded " + price.getAmount() + "x " + name(price) + " for "
                    + result.getAmount() + "x " + name(result), NamedTextColor.GOLD);
            return;
        }
        bar(p, "Nothing you carry is wanted here.", NamedTextColor.RED);
    }

    private static boolean take(Player p, ItemStack price) {
        ItemStack main = p.getInventory().getItemInMainHand();
        if (main.getType() == price.getType() && main.getAmount() >= price.getAmount()) {
            main.setAmount(main.getAmount() - price.getAmount());
            p.getInventory().setItemInMainHand(main.getAmount() <= 0 ? null : main);
            return true;
        }
        ItemStack off = p.getInventory().getItemInOffHand();
        if (off.getType() == price.getType() && off.getAmount() >= price.getAmount()) {
            off.setAmount(off.getAmount() - price.getAmount());
            p.getInventory().setItemInOffHand(off.getAmount() <= 0 ? null : off);
            return true;
        }
        return false;
    }

    static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static ItemStack stack(String id, int count) {
        Material material = Material.matchMaterial(id);
        if (material == null || count <= 0) return null;
        return new ItemStack(material, Math.min(64, count));
    }

    private static String name(ItemStack stack) {
        return stack.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
    }
}
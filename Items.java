package com.lovable.spells;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** The spell item: a tagged nether star. */
public final class Items {
    private Items() {}

    private static NamespacedKey key() {
        return new NamespacedKey(SpellAbilitiesPlugin.get(), "spell_star");
    }

    public static ItemStack star(Spell s) {
        ItemStack stack = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(key(), PersistentDataType.STRING, s.name());
        meta.displayName(Component.text(s.display()).color(s.color)
                .decorate(TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        meta.lore(lore(s));
        stack.setItemMeta(meta);
        return stack;
    }

    private static List<Component> lore(Spell s) {
        List<Component> lines = new ArrayList<>();
        lines.add(header("Passive", NamedTextColor.DARK_GRAY));
        lines.add(body(AbilityText.passive(s)));
        lines.add(gap());
        lines.add(header("First ability (" + AbilityText.first(s) + ")", s.color));
        lines.add(body(AbilityText.firstDesc(s)));
        lines.add(gap());
        lines.add(header("Second ability (" + AbilityText.second(s) + ")", s.color));
        lines.add(body(AbilityText.secondDesc(s)));
        lines.add(gap());
        lines.add(body(s == Spell.AIR ? "Double jump in the air: first ability." : "Shift + Right Click: first ability."));
        lines.add(body("Shift + Swap Offhand (F): second ability."));
        lines.add(body("Dragon Egg: right click = breath, left click = fireball."));
        return lines;
    }

    private static Component header(String text, NamedTextColor color) {
        return Component.text(text).color(color).decorate(TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false);
    }

    private static Component body(String text) {
        return Component.text(text).color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    }

    private static Component gap() {
        return Component.text(" ");
    }

    public static boolean isStar(ItemStack stack) {
        if (stack == null || stack.getType() != Material.NETHER_STAR) return false;
        ItemMeta meta = stack.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(key(), PersistentDataType.STRING);
    }

    public static boolean holding(Player p) {
        return isStar(p.getInventory().getItemInMainHand()) || isStar(p.getInventory().getItemInOffHand());
    }

    /** Removes old spell items and gives the one for the player's spell. */
    public static void give(Player p) {
        Spell s = State.spell(p.getUniqueId());
        if (s == null) return;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) if (isStar(inv.getItem(i))) inv.setItem(i, null);
        Map<Integer, ItemStack> left = inv.addItem(star(s));
        if (!left.isEmpty()) p.sendMessage(Component.text("Free an inventory slot for your spell.")
                .color(NamedTextColor.RED));
    }

    /** A dragon egg anywhere in the inventory halves cooldowns and unlocks the dragon abilities. */
    public static boolean hasDragonEgg(Player p) {
        return p.getInventory().contains(Material.DRAGON_EGG);
    }

    public static boolean has(Player p) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) if (isStar(inv.getItem(i))) return true;
        return false;
    }
}
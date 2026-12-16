package com.lovable.spells;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public final class SpellAbilitiesPlugin extends JavaPlugin implements Listener {
    private static SpellAbilitiesPlugin instance;
    private BukkitTask ticker;

    public static SpellAbilitiesPlugin get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        Util.plugin = this;
        getDataFolder().mkdirs();
        State.load();
        Traders.load();
        getServer().getPluginManager().registerEvents(this, this);
        ticker = getServer().getScheduler().runTaskTimer(this, () -> {
            Util.runTasks();
            for (Player p : getServer().getOnlinePlayers()) Combat.tick(p);
        }, 1L, 1L);
        Traders.ensure();
        getLogger().info("SpellAbilities ready (Paper 26.2).");
    }

    @Override
    public void onDisable() {
        if (ticker != null) ticker.cancel();
        for (Player p : getServer().getOnlinePlayers()) {
            Abilities.endFireCharge(p.getUniqueId());
            Abilities.revertLuck(p);
            Abilities.revertQuickDraw(p);
        }
        Abilities.shutdown();
        Util.restoreAll();
        Util.clearTasks();
        State.reset();
    }

    // ---------------- items and casting ----------------

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player p = event.getPlayer();
        if (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK) {
            if (Items.holding(p)) Abilities.punch(p);
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!Items.isStar(event.getItem())) return;
        event.setCancelled(true);
        // one click can fire both the block and item events
        if (State.on(p.getUniqueId(), "useDelay")) return;
        State.start(p.getUniqueId(), "useDelay", 4);
        if (State.on(p.getUniqueId(), "fireCharge") || p.isSneaking()) Casting.first(p);
        else Casting.dragonBreath(p);
    }

    /** Sneak + swap offhand (F) = second ability. */
    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        Player p = event.getPlayer();
        if (!p.isSneaking() || !Items.holding(p)) return;
        event.setCancelled(true);
        Casting.second(p);
    }

    /** Double jump: the client reports a jump press while flight is allowed. */
    @EventHandler
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player p = event.getPlayer();
        if (!event.isFlying()) return;
        if (State.spell(p.getUniqueId()) != Spell.AIR || !Items.holding(p)) return;
        event.setCancelled(true);
        Casting.doubleJump(p);
    }

    @EventHandler
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (!State.on(p.getUniqueId(), "quickDraw")) return;
        Vector boosted = event.getProjectile().getVelocity().multiply(1.5);
        event.getProjectile().setVelocity(boosted);
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        Player p = event.getPlayer();
        ItemStack item = event.getItem();
        Combat.ate(p, item);
        if (!Items.holding(p) || State.spell(p.getUniqueId()) != Spell.MAGIC) return;
        if (item.getType() != Material.POTION) return;
        if (!(item.getItemMeta() instanceof PotionMeta meta) || meta.getBasePotionType() == null) return;
        for (PotionEffect effect : meta.getBasePotionType().getPotionEffects()) {
            later(1, () -> p.addPotionEffect(effect));
        }
    }

    // ---------------- combat ----------------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!Combat.allowDamage(event)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        Player attacker = Combat.attackerOf(event);
        if (attacker != null && event.getDamager() == attacker && Items.holding(attacker)
                && (State.on(attacker.getUniqueId(), "skulls")
                || State.on(attacker.getUniqueId(), "daggers")
                && Combat.DAGGERS.getOrDefault(attacker.getUniqueId(), 0) > 0)) {
            event.setCancelled(true);
            Abilities.punch(attacker);
            return;
        }
        Combat.modify(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitAfter(EntityDamageByEntityEvent event) {
        Combat.after(event);
    }

    // ---------------- traders ----------------

    @EventHandler
    public void onInteractTrader(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Entity clicked = event.getRightClicked();
        if (!Traders.isTrader(clicked)) return;
        event.setCancelled(true);
        Traders.trade(event.getPlayer(), Traders.indexOf(clicked));
    }

    // ---------------- world protection and lifecycle ----------------

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (Util.isTemp(event.getBlock()) && event.getBlock().getType() != Material.CAMPFIRE) {
            event.setCancelled(true);
        }
    }

    /** Spell items never exist on the ground. */
    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (Items.isStar(event.getItemDrop().getItemStack())) event.setCancelled(true);
    }

    @EventHandler
    public void onItemSpawn(EntitySpawnEvent event) {
        if (event.getEntity() instanceof Item item && Items.isStar(item.getItemStack())) event.setCancelled(true);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        Abilities.revertLuck(p);
        Abilities.revertQuickDraw(p);
        State.stop(p.getUniqueId(), "jumpGrant");
        if (State.spell(p.getUniqueId()) != null
                && p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR) {
            p.setAllowFlight(false);
            p.setFlying(false);
        }
        Items.give(p);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        State.stop(p.getUniqueId(), "jumpGrant");
        later(1, () -> Items.give(p));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        Abilities.endFireCharge(p.getUniqueId());
        Abilities.revertLuck(p);
        Abilities.revertQuickDraw(p);
    }

    // ---------------- commands ----------------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("givespell") || name.equals("givesoul")) return giveSpell(sender, args);
        if (name.equals("blood")) return blood(sender, args);
        return false;
    }

    private boolean giveSpell(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /givespell <player> <spell>"));
            return true;
        }
        Player target = getServer().getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(Component.text("No such player.").color(NamedTextColor.RED));
            return true;
        }
        Spell spell = Spell.byName(args[1]);
        if (spell == null) {
            sender.sendMessage(Component.text("Unknown spell.").color(NamedTextColor.RED));
            return true;
        }
        Abilities.endFireCharge(target.getUniqueId());
        State.CHARGES.remove(target.getUniqueId());
        State.setSpell(target.getUniqueId(), spell);
        Items.give(target);
        sender.sendMessage(Component.text("Gave the " + spell.display() + " to " + target.getName())
                .color(NamedTextColor.GREEN));
        return true;
    }

    private boolean blood(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("/blood spawn"));
            sender.sendMessage(Component.text("/blood edit <1-5>"));
            sender.sendMessage(Component.text("/blood edit <1-5> clear"));
            sender.sendMessage(Component.text("/blood edit <1-5> <slot> <price item> <count> <result item> <count>"));
            return true;
        }
        if (args[0].equalsIgnoreCase("spawn")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage(Component.text("Players only.").color(NamedTextColor.RED));
                return true;
            }
            Traders.respawn(p.getWorld(), p.getLocation());
            getConfig().set("placed", true);
            saveConfig();
            sender.sendMessage(Component.text("Blood traders placed around you.").color(NamedTextColor.GREEN));
            return true;
        }
        if (!args[0].equalsIgnoreCase("edit")) {
            sender.sendMessage(Component.text("Usage: /blood spawn  or  /blood edit <1-5> ..."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /blood edit <1-5> [clear | <slot> <item> <count> <item> <count>]"));
            return true;
        }
        int trader = Traders.parseInt(args[1]);
        if (trader < 1 || trader > Traders.COUNT) {
            sender.sendMessage(Component.text("Trader must be 1-" + Traders.COUNT + ".").color(NamedTextColor.RED));
            return true;
        }
        if (args.length == 2) {
            List<String> lines = new ArrayList<>();
            for (int slot = 1; slot <= Traders.SLOTS; slot++) {
                String entry = Traders.get(trader, slot);
                if (entry != null) lines.add(slot + ") " + Traders.pretty(entry));
            }
            if (lines.isEmpty()) {
                sender.sendMessage(Component.text("Blood Trader " + trader + " has no trades."));
            } else {
                sender.sendMessage(Component.text("Blood Trader " + trader + ": " + String.join("   ", lines)));
            }
            return true;
        }
        if (args[2].equalsIgnoreCase("clear")) {
            for (int slot = 1; slot <= Traders.SLOTS; slot++) Traders.set(trader, slot, null);
            sender.sendMessage(Component.text("Cleared Blood Trader " + trader + "'s trades.")
                    .color(NamedTextColor.GREEN));
            return true;
        }
        if (args.length < 7) {
            sender.sendMessage(Component.text("Usage: /blood edit " + trader
                    + " <slot> <price item> <count> <result item> <count>"));
            return true;
        }
        int slot = Traders.parseInt(args[2]);
        Material price = Material.matchMaterial(args[3]);
        int priceCount = Traders.parseInt(args[4]);
        Material result = Material.matchMaterial(args[5]);
        int resultCount = Traders.parseInt(args[6]);
        if (slot < 1 || slot > Traders.SLOTS || price == null || result == null
                || priceCount < 1 || priceCount > 64 || resultCount < 1 || resultCount > 64) {
            sender.sendMessage(Component.text("Slot 1-" + Traders.SLOTS + ", real items, counts 1-64.")
                    .color(NamedTextColor.RED));
            return true;
        }
        String entry = price.getKey() + "|" + priceCount + "|" + result.getKey() + "|" + resultCount;
        Traders.set(trader, slot, entry);
        sender.sendMessage(Component.text("Blood Trader " + trader + " slot " + slot + ": "
                + Traders.pretty(entry)).color(NamedTextColor.GREEN));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (name.equals("givespell") || name.equals("givesoul")) {
            if (args.length == 1) for (Player p : getServer().getOnlinePlayers()) out.add(p.getName());
            else if (args.length == 2) for (Spell s : Spell.values()) out.add(s.id());
        } else if (name.equals("blood")) {
            if (args.length == 1) {
                out.add("spawn");
                out.add("edit");
            } else if (args.length == 2) {
                for (int i = 1; i <= Traders.COUNT; i++) out.add(String.valueOf(i));
            } else if (args.length == 3) {
                out.add("clear");
                for (int i = 1; i <= Traders.SLOTS; i++) out.add(String.valueOf(i));
            }
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
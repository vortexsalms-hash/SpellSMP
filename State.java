package com.lovable.spells;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;

/** Saved spell choices plus all short-lived per-player timers. */
public final class State {
    private State() {}

    private static final Map<String, Long> TIMERS = new HashMap<>();
    public static final Map<UUID, Integer> CHARGES = new HashMap<>();
    public static final int CHARGES_NEEDED = 50;

    private static File file;
    private static YamlConfiguration data;

    static void load() {
        file = new File(SpellAbilitiesPlugin.get().getDataFolder(), "players.yml");
        data = YamlConfiguration.loadConfiguration(file);
    }

    static void save() {
        try {
            data.save(file);
        } catch (IOException e) {
            SpellAbilitiesPlugin.get().getLogger().warning("Could not save players.yml: " + e.getMessage());
        }
    }

    public static Spell spell(UUID id) {
        return data == null ? null : Spell.byName(data.getString(id.toString(), ""));
    }

    public static void setSpell(UUID id, Spell s) {
        data.set(id.toString(), s.name());
        save();
    }

    public static void start(UUID id, String key, int ticks) {
        TIMERS.put(id + key, Util.tick + ticks);
    }

    public static int left(UUID id, String key) {
        return (int) Math.max(0, TIMERS.getOrDefault(id + key, 0L) - Util.tick);
    }

    public static boolean on(UUID id, String key) {
        return left(id, key) > 0;
    }

    public static void stop(UUID id, String key) {
        TIMERS.remove(id + key);
    }

    /** Returns true once if the timer was still running. */
    public static boolean consume(UUID id, String key) {
        boolean was = on(id, key);
        stop(id, key);
        return was;
    }

    static void reset() {
        TIMERS.clear();
        CHARGES.clear();
    }
}
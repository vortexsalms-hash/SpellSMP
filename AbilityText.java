package com.lovable.spells;

/** Ability names and descriptions used by the chat announcement and the spell item tooltip. */
public final class AbilityText {
    private AbilityText() {}

    public static String passive(Spell s) {
        return switch (s) {
            case STRENGTH -> "Landing hits in a row hits harder, up to +25%.";
            case SPEED -> "Speed II while you hold the spell.";
            case FIRE -> "Fire resistance and immunity to explosion damage.";
            case LIGHTNING -> "Hits have a 30% chance to call down lightning and damage armour.";
            case FROST -> "Regenerate in cold biomes.";
            case HEART -> "Eating gives instant saturation.";
            case ARCHER -> "Take 50% less projectile damage.";
            case MAGIC -> "Potions you drink are applied twice.";
            case LIFESTEAL -> "25% chance to heal half a heart on every hit.";
            case REGEN -> "Constant regeneration while holding the spell.";
            case SHADOW -> "No passive effect.";
            case EARTH -> "75% knockback resistance.";
            case WITHER -> "Stone swords deal 2 extra damage.";
            case WATER -> "Conduit Power, and trident hits can pull enemies in.";
            case LUCK -> "Luck II and Hero of the Village while holding the spell.";
            case AIR -> "No fall damage.";
        };
    }

    public static String first(Spell s) {
        return switch (s) {
            case STRENGTH -> "Power Strike";
            case SPEED -> "Swift Hands";
            case FIRE -> "Nether Domain";
            case LIGHTNING -> "Ride the Lightning";
            case FROST -> "Frostbite";
            case HEART -> "Life Force";
            case ARCHER -> "Grappler";
            case MAGIC -> "Daggers";
            case LIFESTEAL -> "Heart Stealer";
            case REGEN -> "Campfire";
            case SHADOW -> "Blackout";
            case EARTH -> "Ground Slam";
            case WITHER -> "Withering Touch";
            case WATER -> "Tidal Wave";
            case LUCK -> "Lucky Strike";
            case AIR -> "Double Jump";
        };
    }

    public static String firstDesc(Spell s) {
        return switch (s) {
            case STRENGTH -> "Strength II for 15s.";
            case SPEED -> "Haste VI for 10s.";
            case FIRE -> "Turns the ground around you into nether blocks.";
            case LIGHTNING -> "Ride a bolt forward for 3s, striking what you pass.";
            case FROST -> "Your next hit freezes the target in place.";
            case HEART -> "Heal 4 hearts, plus absorption and regeneration.";
            case ARCHER -> "Arrows you shoot pull you to where they land for 15s.";
            case MAGIC -> "10 spell daggers: punch to throw, 4 damage and armour damage each.";
            case LIFESTEAL -> "Steal 2 hearts from every player within 3 blocks for 20s.";
            case REGEN -> "Place a spell campfire that heals nearby players for 3 minutes.";
            case SHADOW -> "Blind and darken the enemy you are looking at.";
            case EARTH -> "Knock up and damage everything within 6 blocks.";
            case WITHER -> "Your next hit withers the target.";
            case WATER -> "Send a wall of water forward.";
            case LUCK -> "Looting and Fortune 10 on your tools for 15s.";
            case AIR -> "Jump again in mid air.";
        };
    }

    public static String second(Spell s) {
        return switch (s) {
            case STRENGTH -> "Unstoppable";
            case SPEED -> "Speed Burst";
            case FIRE -> "Fireball";
            case LIGHTNING -> "Thunderstorm";
            case FROST -> "Ice Dome";
            case HEART -> "Vital Spark";
            case ARCHER -> "Fast Charge";
            case MAGIC -> "-";
            case LIFESTEAL -> "Bloodthirst";
            case REGEN -> "Healing Aura";
            case SHADOW -> "Vanish";
            case EARTH -> "Earth Pillars";
            case WITHER -> "Wither Barrage";
            case WATER -> "Bubble Trap";
            case LUCK -> "Fortune";
            case AIR -> "Wind Dash";
        };
    }

    public static String secondDesc(Spell s) {
        return switch (s) {
            case STRENGTH -> "Every hit you land for 15s counts as a critical.";
            case SPEED -> "Each hit raises your Speed level, up to Speed X for 15s.";
            case FIRE -> "Hold to charge, right click to throw: bigger charge, bigger blast.";
            case LIGHTNING -> "Lightning strikes every enemy within 10 blocks for 6s.";
            case FROST -> "A dome of ice for 20s that freezes anyone inside.";
            case HEART -> "Gain 20 extra hearts for 10s.";
            case ARCHER -> "Quick Charge 5 on your crossbow and faster arrows for 10s.";
            case MAGIC -> "Borrows a random spell's second ability.";
            case LIFESTEAL -> "Heal for all the damage you deal for 15s.";
            case REGEN -> "A healing aura around you for 10s.";
            case SHADOW -> "Turn invisible for 15s; your hits blind the target.";
            case EARTH -> "Erupt two rings of earth pillars around you.";
            case WITHER -> "Punch to throw wither skulls for 8s.";
            case WATER -> "A water bubble shield that pushes enemies away for 10s.";
            case LUCK -> "Food you eat may duplicate for 15s.";
            case AIR -> "Dash forward, damaging and knocking back what you pass.";
        };
    }
}
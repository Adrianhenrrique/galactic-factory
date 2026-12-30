package br.com.fabricagalactica;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Config de servidor: fica em config/, vale para todos os jogadores e pode ser trocada por mundo em serverconfig/. */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue SPEED = BUILDER
            .comment("Machine speed multiplier (2.0 is twice as fast).")
            .defineInRange("machineSpeed", 1.0, 0.1, 20.0);
    public static final ModConfigSpec.DoubleValue ENERGY_COST = BUILDER
            .comment("Multiplier for the energy machines use per tick.")
            .defineInRange("machineEnergyCost", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue STELLAR_SPEED = BUILDER
            .comment("How many times faster a level II (Stellar) machine is.")
            .defineInRange("stellarSpeed", 2.0, 1.0, 50.0);
    public static final ModConfigSpec.DoubleValue GALACTIC_SPEED = BUILDER
            .comment("How many times faster a level III (Galactic) machine is.")
            .defineInRange("galacticSpeed", 4.0, 1.0, 50.0);
    public static final ModConfigSpec.IntValue SOLAR_DAY = BUILDER
            .comment("FE per tick from the Stellar Panel during the day.")
            .defineInRange("solarDay", 40, 0, 100_000);
    public static final ModConfigSpec.IntValue SOLAR_NIGHT = BUILDER
            .comment("FE per tick from the Stellar Panel during the night.")
            .defineInRange("solarNight", 80, 0, 100_000);
    public static final ModConfigSpec.IntValue REACTOR = BUILDER
            .comment("FE per tick from the Galactic Reactor.")
            .defineInRange("reactor", 2_000, 0, 1_000_000);

    public static final ModConfigSpec.IntValue CABLE_TRANSFER = BUILDER
            .comment("FE per tick that one network of Stellar Cables can carry.")
            .defineInRange("cableTransfer", 10_000, 1, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue DUCT_ITEMS = BUILDER
            .comment("Items that one output end of a Stellar Duct pulls every half second.")
            .defineInRange("ductItems", 16, 1, 64);

    public static final ModConfigSpec.DoubleValue STAR_POWER = BUILDER
            .comment("Multiplier for the energy produced by the Star Chamber.")
            .defineInRange("starPower", 1.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue SHOWER_CHANCE = BUILDER
            .comment("Chance of a meteor shower each night (0 turns them off).")
            .defineInRange("meteorShowerChance", 0.2, 0.0, 1.0);
    public static final ModConfigSpec.IntValue SHOWER_INTERVAL = BUILDER
            .comment("Ticks between the meteorites that fall near each player during a shower.")
            .defineInRange("meteorShowerInterval", 240, 20, 6000);
    public static final ModConfigSpec.DoubleValue GEODE_CHANCE = BUILDER
            .comment("Chance of a falling meteorite being a Star Geode.")
            .defineInRange("geodeChance", 0.12, 0.0, 1.0);
    public static final ModConfigSpec.IntValue CRYSTAL_INTERVAL = BUILDER
            .comment("Ticks a Crystal Accelerator takes to make a crystal grow one stage.")
            .defineInRange("crystalInterval", 100, 1, 72_000);
    public static final ModConfigSpec.IntValue BLESSING_MINUTES = BUILDER
            .comment("Minutes that the gift of a constellation lasts.")
            .defineInRange("blessingMinutes", 10, 1, 1_000);

    public static final ModConfigSpec.IntValue GREENHOUSE_TICKS = BUILDER
            .comment("Ticks a Star Greenhouse takes to grow and harvest its flowers.")
            .defineInRange("greenhouseTicks", 800, 4, 72_000);
    public static final ModConfigSpec.IntValue ORBIT_HEIGHT = BUILDER
            .comment("Height of the platform built by the Orbital Elevator.")
            .defineInRange("orbitHeight", 260, -64, 2_000);
    public static final ModConfigSpec.DoubleValue ORBIT_SPEED = BUILDER
            .comment("How many times faster a Star Collector works at height 200 or more.")
            .defineInRange("orbitCollectorSpeed", 2.0, 1.0, 50.0);

    public static final ModConfigSpec.IntValue PIPE_TRANSFER = BUILDER
            .comment("mB per tick that one network of Cosmic Pipes can carry.")
            .defineInRange("pipeTransfer", 2_000, 1, 1_000_000);
    public static final ModConfigSpec.IntValue PLASMA_POWER = BUILDER
            .comment("FE that the Plasma Generator makes from each mB. It burns 1 mB per tick.")
            .defineInRange("plasmaPower", 300, 0, 30_000);

    static {
        BUILDER.comment("Star Antenna and Star Controller.").push("wireless");
    }

    public static final ModConfigSpec.IntValue ANTENNA_ENERGY = BUILDER
            .comment("FE per tick used by each Star Antenna.")
            .defineInRange("antennaEnergy", 100, 0, 1_000_000);
    public static final ModConfigSpec.BooleanValue ANTENNA_LOADS = BUILDER
            .comment("Star Antennas keep the area of their network loaded, so it answers from afar.")
            .define("antennaKeepsLoaded", true);
    public static final ModConfigSpec.IntValue ANTENNA_CHUNKS = BUILDER
            .comment("How many chunks each Star Antenna can keep loaded.")
            .defineInRange("antennaChunks", 32, 1, 1_024);

    static {
        BUILDER.pop();
        BUILDER.comment("The ores of the mod. Veins per chunk, 0 turns the ore off. Only new chunks change.",
                "Size and height of the veins are in data/fabrica_galactica/worldgen, for a datapack.").push("ores");
    }

    public static final ModConfigSpec.IntValue STARDUST_VEINS = BUILDER
            .comment("Stardust Ore veins per chunk in the Overworld.")
            .defineInRange("stardustOreVeins", 7, 0, 128);
    public static final ModConfigSpec.IntValue SOLAR_VEINS = BUILDER
            .comment("Solar Ore veins per chunk in the Nether.")
            .defineInRange("solarOreVeins", 8, 0, 128);
    public static final ModConfigSpec.IntValue VOID_VEINS = BUILDER
            .comment("Void Ore veins per chunk in the End.")
            .defineInRange("voidOreVeins", 7, 0, 128);

    static {
        BUILDER.pop();
        BUILDER.comment("The Star Guardian, boss of the abandoned Observatory in the End.",
                "Damage is in half hearts, on Normal difficulty and before armor. Easy lowers it and Hard raises it, as with any mob.").push("guardian");
    }

    public static final ModConfigSpec.BooleanValue GUARDIAN = BUILDER
            .comment("Whether the Guardian appears. Without him, lighting the pedestals already frees the prize.")
            .define("guardianEnabled", true);
    public static final ModConfigSpec.DoubleValue GUARDIAN_HEALTH = BUILDER
            .comment("Health of the Guardian. Changes here are for the ones who wake up from now on.")
            .defineInRange("guardianHealth", 300.0, 1.0, 1_000_000.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_HEALTH_PER_PLAYER = BUILDER
            .comment("Extra health for each other player near him when he wakes up, up to 5 players.")
            .defineInRange("guardianHealthPerPlayer", 120.0, 0.0, 1_000_000.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_ARMOR = BUILDER
            .comment("Armor points. Changes here are for the ones who wake up from now on.")
            .defineInRange("guardianArmor", 10.0, 0.0, 30.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_PUNCH = BUILDER
            .comment("Damage of the punch.")
            .defineInRange("guardianPunchDamage", 14.0, 0.0, 10_000.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_SHARD = BUILDER
            .comment("Damage of each crystal shard. He shoots three at a time.")
            .defineInRange("guardianShardDamage", 8.0, 0.0, 10_000.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_RAY = BUILDER
            .comment("Damage of the ray, every half second. Ignores armor.")
            .defineInRange("guardianRayDamage", 5.0, 0.0, 10_000.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_STAR = BUILDER
            .comment("Damage of each falling star. Ignores armor.")
            .defineInRange("guardianStarDamage", 9.0, 0.0, 10_000.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_PULSE = BUILDER
            .comment("Damage of the pulse next to him. At the edge of the ring it is half. Ignores armor.")
            .defineInRange("guardianPulseDamage", 12.0, 0.0, 10_000.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_SPEED = BUILDER
            .comment("Multiplier for how fast he flies.")
            .defineInRange("guardianSpeed", 1.0, 0.1, 5.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_PAUSE = BUILDER
            .comment("Multiplier for the rest between his attacks. 0.5 attacks more often, 2.0 less.")
            .defineInRange("guardianPause", 1.0, 0.0, 20.0);
    public static final ModConfigSpec.DoubleValue GUARDIAN_RAGE = BUILDER
            .comment("Part of his health at which he gets angry and gains the falling stars and the pulse. 0.5 is half, 1.0 is from the start, 0 is never.")
            .defineInRange("guardianRageAt", 0.5, 0.0, 1.0);
    public static final ModConfigSpec.BooleanValue GUARDIAN_HEALS = BUILDER
            .comment("Whether he heals when nobody fights him for 10 seconds.")
            .define("guardianHeals", true);
    public static final ModConfigSpec.IntValue GUARDIAN_XP = BUILDER
            .comment("Experience points he drops.")
            .defineInRange("guardianExperience", 200, 0, 1_000_000);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}

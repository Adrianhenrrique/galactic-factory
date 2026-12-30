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
        BUILDER.comment("Constellation Armor and its modules. The worn pieces share their energy.").push("armor");
    }

    public static final ModConfigSpec.IntValue ARMOR_ENERGY = BUILDER
            .comment("FE that each piece holds.")
            .defineInRange("armorEnergy", 1_000_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue ARMOR_ENERGY_MODULE = BUILDER
            .comment("Extra FE in a piece with the Energy Module.")
            .defineInRange("armorEnergyModule", 3_000_000, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.DoubleValue ARMOR_COST = BUILDER
            .comment("Multiplier for the energy all modules use. 0 makes them free, but the armor still needs some charge.")
            .defineInRange("armorEnergyCost", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue ARMOR_FLIGHT = BUILDER
            .comment("Whether the Flight Module works.")
            .define("armorFlight", true);
    public static final ModConfigSpec.IntValue ARMOR_FLIGHT_COST = BUILDER
            .comment("FE per tick while flying with the Flight Module.")
            .defineInRange("armorFlightEnergyPerTick", 1_000, 0, 1_000_000);
    public static final ModConfigSpec.DoubleValue ARMOR_SPEED = BUILDER
            .comment("Extra speed for each level of the Speed Module. 0.25 is 25%.")
            .defineInRange("armorSpeedPerLevel", 0.25, 0.0, 5.0);
    public static final ModConfigSpec.DoubleValue ARMOR_DEFENSE = BUILDER
            .comment("Part of the damage left after armor that each Defense Module holds back. Four modules at 0.15 hold 60%.")
            .defineInRange("armorDefensePerModule", 0.15, 0.0, 1.0);
    public static final ModConfigSpec.IntValue ARMOR_DEFENSE_COST = BUILDER
            .comment("FE for each half heart held back by the Defense Modules.")
            .defineInRange("armorDefenseEnergy", 2_000, 0, 10_000_000);
    public static final ModConfigSpec.IntValue ARMOR_HEAL_TICKS = BUILDER
            .comment("Ticks the Regeneration Module takes to heal half a heart.")
            .defineInRange("armorRegenerationTicks", 40, 1, 72_000);
    public static final ModConfigSpec.IntValue ARMOR_DAY = BUILDER
            .comment("FE per tick from the Sunlight Module under the open sky during the day.")
            .defineInRange("armorSunlightDay", 150, 0, 1_000_000);
    public static final ModConfigSpec.IntValue ARMOR_NIGHT = BUILDER
            .comment("FE per tick from the Sunlight Module under the stars.")
            .defineInRange("armorSunlightNight", 300, 0, 1_000_000);
    public static final ModConfigSpec.IntValue ARMOR_BATTERY = BUILDER
            .comment("FE per tick that a Stellar Battery gives to the armor of each player within 4 blocks. 0 turns it off.")
            .defineInRange("armorBatteryCharge", 10_000, 0, 1_000_000);
    public static final ModConfigSpec.BooleanValue ARMOR_POWERS = BUILDER
            .comment("Whether the full set, with a module in every star, gives the Light Dash and the Star Burst.")
            .define("armorPowers", true);
    public static final ModConfigSpec.IntValue ARMOR_DASH_COST = BUILDER
            .comment("FE for each Light Dash.")
            .defineInRange("armorDashEnergy", 40_000, 0, 1_000_000_000);
    public static final ModConfigSpec.IntValue ARMOR_BURST_COST = BUILDER
            .comment("FE for each Star Burst.")
            .defineInRange("armorBurstEnergy", 500_000, 0, 1_000_000_000);
    public static final ModConfigSpec.DoubleValue ARMOR_BURST_DAMAGE = BUILDER
            .comment("Damage of the Star Burst next to you, in half hearts. At the edge it is half.")
            .defineInRange("armorBurstDamage", 24.0, 0.0, 10_000.0);
    public static final ModConfigSpec.IntValue ARMOR_BURST_SECONDS = BUILDER
            .comment("Seconds before the Star Burst is ready again.")
            .defineInRange("armorBurstCooldown", 20, 1, 3_600);
    public static final ModConfigSpec.DoubleValue ARMOR_STAR_DAMAGE = BUILDER
            .comment("Damage of each shot of the Orbit Module, in half hearts.")
            .defineInRange("armorOrbitDamage", 4.0, 0.0, 1_000.0);
    public static final ModConfigSpec.BooleanValue ARMOR_HORIZON = BUILDER
            .comment("Whether the Horizon Module catches arrows and fireballs and sends them back.")
            .define("armorHorizon", true);
    public static final ModConfigSpec.IntValue ARMOR_REWIND_SECONDS = BUILDER
            .comment("Seconds before the Rewind Module can save the player again. 0 turns the module off.")
            .defineInRange("armorRewindCooldown", 300, 0, 86_400);
    public static final ModConfigSpec.IntValue ARMOR_REWIND_COST = BUILDER
            .comment("FE for each time the Rewind Module saves the player.")
            .defineInRange("armorRewindEnergy", 1_000_000, 0, 1_000_000_000);
    public static final ModConfigSpec.BooleanValue ARMOR_PATH = BUILDER
            .comment("Whether the Star Trail Module makes a path of light over gaps.")
            .define("armorStarTrail", true);
    public static final ModConfigSpec.DoubleValue ARMOR_METEOR_DAMAGE = BUILDER
            .comment("Multiplier for the damage of the Meteor Module.")
            .defineInRange("armorMeteorDamage", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue ARMOR_SKIES = BUILDER
            .comment("Whether certain modules together wake up a constellation, with a gift of its own.")
            .define("armorConstellations", true);

    static {
        BUILDER.pop();
        BUILDER.comment("Constellation Pickaxe, Sword and Bow. They hold energy and use the modules put in them.").push("tools");
    }

    public static final ModConfigSpec.IntValue TOOL_ENERGY = BUILDER
            .comment("FE that each tool holds.")
            .defineInRange("toolEnergy", 1_000_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.DoubleValue TOOL_COST = BUILDER
            .comment("Multiplier for the energy the tools use. 0 makes them free, but they still need some charge.")
            .defineInRange("toolEnergyCost", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue TOOL_DIG_COST = BUILDER
            .comment("FE for each block the pickaxe breaks.")
            .defineInRange("toolDigEnergy", 100, 0, 1_000_000);
    public static final ModConfigSpec.IntValue TOOL_VEIN = BUILDER
            .comment("Most blocks the Vein Module breaks at once, with the first one. 1 turns it off.")
            .defineInRange("toolVeinSize", 64, 1, 1_024);
    public static final ModConfigSpec.IntValue TOOL_AREA = BUILDER
            .comment("Largest area of the Area Module: 2 is 5 by 5, 1 is 3 by 3, 0 turns it off.")
            .defineInRange("toolAreaMost", 2, 0, 2);
    public static final ModConfigSpec.IntValue TOOL_SMELT_COST = BUILDER
            .comment("FE for each drop the Smelting Module melts.")
            .defineInRange("toolSmeltEnergy", 400, 0, 1_000_000);
    public static final ModConfigSpec.DoubleValue TOOL_SLASH_DAMAGE = BUILDER
            .comment("Damage of the wave of the Light Slash Module at level 1, in half hearts. Each level adds 25%.")
            .defineInRange("toolSlashDamage", 8.0, 0.0, 1_000.0);
    public static final ModConfigSpec.IntValue TOOL_SLASH_COST = BUILDER
            .comment("FE for each wave of the Light Slash Module.")
            .defineInRange("toolSlashEnergy", 1_500, 0, 10_000_000);
    public static final ModConfigSpec.IntValue TOOL_BLINK_COST = BUILDER
            .comment("FE for each jump of the Blink Module.")
            .defineInRange("toolBlinkEnergy", 10_000, 0, 10_000_000);
    public static final ModConfigSpec.IntValue TOOL_SIPHON_COST = BUILDER
            .comment("FE for each heal of the Siphon Module.")
            .defineInRange("toolSiphonEnergy", 1_000, 0, 10_000_000);
    public static final ModConfigSpec.DoubleValue TOOL_ARROW_DAMAGE = BUILDER
            .comment("Base damage of the arrows of light. A common arrow has 2. The speed of the arrow multiplies it.")
            .defineInRange("toolArrowDamage", 3.0, 0.0, 1_000.0);
    public static final ModConfigSpec.IntValue TOOL_ARROW_COST = BUILDER
            .comment("FE for each shot of the bow.")
            .defineInRange("toolArrowEnergy", 1_000, 0, 10_000_000);
    public static final ModConfigSpec.IntValue TOOL_RAIN_COST = BUILDER
            .comment("FE for each rain of the Rain Module.")
            .defineInRange("toolRainEnergy", 4_000, 0, 10_000_000);
    public static final ModConfigSpec.IntValue TOOL_WELL_COST = BUILDER
            .comment("FE for each well of the Gravity Module.")
            .defineInRange("toolGravityEnergy", 6_000, 0, 10_000_000);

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
        BUILDER.comment("Dwarf Star Reactor.").push("dwarfReactor");
    }

    public static final ModConfigSpec.DoubleValue REACTOR_POWER = BUILDER
            .comment("Multiplier for the energy it produces.")
            .defineInRange("reactorPower", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue REACTOR_IGNITION = BUILDER
            .comment("FE it takes to light the star.")
            .defineInRange("reactorIgnition", 5_000_000, 0, 200_000_000);
    public static final ModConfigSpec.BooleanValue REACTOR_MELTDOWN = BUILDER
            .comment("Whether a star that loses all its stability explodes. Off: it only goes out and loses its fuel.")
            .define("reactorMeltdown", true);
    public static final ModConfigSpec.DoubleValue REACTOR_BLAST = BUILDER
            .comment("Strength of that explosion. TNT is 4.")
            .defineInRange("reactorBlast", 10.0, 1.0, 50.0);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}

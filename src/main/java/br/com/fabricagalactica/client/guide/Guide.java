package br.com.fabricagalactica.client.guide;

import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.GeneratorTier;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.registry.ModFluids;
import br.com.fabricagalactica.registry.ModEntities;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.tool.ToolKind;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** O que há no livro. Os textos ficam nos arquivos de idioma, em guide.fabrica_galactica.*. */
final class Guide {
    static final String KEY = "guide.fabrica_galactica.";

    /** Um pedaço de página. {@code data} depende do tipo. */
    record Part(Kind kind, Object data) {}

    enum Kind { TEXT, CRAFT, PROCESS, LINE, STAGES, FUELS, CHAMBER, REACTOR, MELTS, LORE }

    /** {@code named}: o título é o nome do próprio item. */
    record Entry(String id, ItemStack icon, boolean named, List<Part> parts) {}

    record Chapter(String id, ItemStack icon, List<Entry> entries) {}

    /** Os capítulos de um mesmo assunto, juntos em uma aba. */
    record Group(String id, ItemStack icon, List<Chapter> chapters) {}

    static final List<Chapter> CHAPTERS = build();
    static final List<Group> GROUPS = List.of(
            group("basics", ModRegistry.GUIDE_BOOK, "start", "materials", "help"),
            group("factory", machine(MachineType.PLASMA_FURNACE), "machines", "upgrades", "fluids", "storage"),
            group("power", ModRegistry.STAR_CHAMBER, "energy", "chamber", "dwarf"),
            group("explore", gadget(GadgetBlock.Kind.TELESCOPE), "sky", "ores", "observatory"),
            group("gear", ModRegistry.ARMOR.get(ArmorItem.Type.CHESTPLATE), "armor", "star_tools", "tools"));

    private Guide() {}

    private static List<Chapter> build() {
        List<Chapter> all = new ArrayList<>();
        all.add(chapter("start", ModRegistry.GUIDE_BOOK, List.of(
                topic("welcome", ModRegistry.GALACTIC_CORE, text("welcome")),
                topic("line", machine(MachineType.STAR_COLLECTOR), text("line"), new Part(Kind.LINE, null), text("line2")),
                topic("steps", Items.WRITABLE_BOOK, text("steps")),
                topic("jade", Items.SPYGLASS, text("jade")))));

        List<Entry> machines = new ArrayList<>();
        for (MachineType type : MachineType.values()) {
            String id = type.getSerializedName();
            machines.add(new Entry(id, new ItemStack(machine(type)), true,
                    List.of(text(id), text(id + ".tip"), craft(id), new Part(Kind.PROCESS, type))));
        }
        all.add(chapter("machines", machine(MachineType.PLASMA_FURNACE), machines));

        all.add(chapter("energy", ModRegistry.GENERATORS.get(GeneratorTier.STELLAR_PANEL), List.of(
                item("stellar_panel", ModRegistry.GENERATORS.get(GeneratorTier.STELLAR_PANEL)),
                item("galactic_reactor", ModRegistry.GENERATORS.get(GeneratorTier.GALACTIC_REACTOR)),
                item("stellar_battery", ModRegistry.BATTERY),
                item("stellar_cable", ModRegistry.CABLE),
                item("stellar_duct", ModRegistry.DUCT),
                topic("sharing", Items.REDSTONE, text("sharing")),
                topic("other_mods", Items.COPPER_INGOT, text("other_mods")))));

        all.add(chapter("chamber", ModRegistry.STAR_CHAMBER, List.of(
                topic("chamber_view", ModRegistry.NEBULA_GLASS, text("chamber_view"), new Part(Kind.CHAMBER, null)),
                topic("chamber_build", ModRegistry.STELLAR_FRAME, text("chamber_build"), craft("star_chamber"), craft("stellar_frame"), craft("nebula_glass")),
                topic("chamber_fuel", ModRegistry.STELLAR_BLOCK, text("chamber_fuel"), new Part(Kind.FUELS, null), text("chamber_fuel2")),
                topic("chamber_stages", ModRegistry.STAR_LAMP, text("chamber_stages"), new Part(Kind.STAGES, null)),
                topic("black_hole", ModRegistry.DARK_MATTER, text("black_hole")))));

        all.add(chapter("dwarf", ModRegistry.DWARF_REACTOR, List.of(
                topic("dwarf_view", ModRegistry.REACTOR_RING, text("dwarf_view"), new Part(Kind.REACTOR, null)),
                topic("dwarf_build", ModRegistry.DWARF_REACTOR, text("dwarf_build"), craft("dwarf_reactor"), craft("reactor_plating"), craft("reactor_ring"),
                        craft("reactor_pillar"), craft("reactor_port"), craft("reactor_joint"), craft("reactor_crystal")),
                topic("dwarf_light", ModRegistry.STELLAR_BLOCK, text("dwarf_light"), new Part(Kind.FUELS, null)),
                topic("dwarf_heat", ModRegistry.REACTOR_CRYSTAL, text("dwarf_heat")),
                topic("dwarf_safety", ModRegistry.REACTOR_PORT, text("dwarf_safety")))));

        all.add(chapter("storage", device(DeviceBlock.Kind.ARCHIVE), List.of(
                topic("storage_start", device(DeviceBlock.Kind.TERMINAL), text("storage_start")),
                topic("storage_craft", ModRegistry.STAR_PATTERN, text("storage_craft")),
                topic("storage_keep", Items.CHEST, text("storage_keep")),
                topic("storage_liquids", Items.WATER_BUCKET, text("storage_liquids")),
                topic("item_data", Items.ENCHANTED_BOOK, text("item_data")),
                item("star_archive", device(DeviceBlock.Kind.ARCHIVE)),
                item("memory_crystal_1", ModRegistry.MEMORY_CRYSTAL_1),
                item("memory_crystal_2", ModRegistry.MEMORY_CRYSTAL_2),
                item("memory_crystal_3", ModRegistry.MEMORY_CRYSTAL_3),
                item("star_terminal", device(DeviceBlock.Kind.TERMINAL)),
                item("crafting_terminal", device(DeviceBlock.Kind.CRAFTING_TERMINAL)),
                item("pattern_engraver", device(DeviceBlock.Kind.ENGRAVER)),
                item("storage_link", device(DeviceBlock.Kind.LINK)),
                item("star_importer", device(DeviceBlock.Kind.IMPORTER)),
                item("star_exporter", device(DeviceBlock.Kind.EXPORTER)),
                item("star_weaver", device(DeviceBlock.Kind.WEAVER)),
                topic("wireless", ModRegistry.ENTANGLED_STAR, text("wireless")),
                item("star_antenna", device(DeviceBlock.Kind.ANTENNA)),
                made("entangled_star", ModRegistry.ENTANGLED_STAR, MachineType.SINGULARITY_FORGE),
                item("star_controller", ModRegistry.STAR_CONTROLLER),
                item("blank_pattern", ModRegistry.BLANK_PATTERN),
                item("data_cable", ModRegistry.DATA_CABLE))));

        all.add(chapter("sky", gadget(GadgetBlock.Kind.TELESCOPE), List.of(
                topic("shower", ModRegistry.METEORITE, text("shower")),
                new Entry("star_geode", new ItemStack(ModRegistry.STAR_GEODE.get()), true, List.of(text("star_geode"))),
                new Entry("star_crystal", new ItemStack(ModRegistry.STAR_CRYSTAL.get()), true, List.of(text("star_crystal"))),
                item("crystal_accelerator", gadget(GadgetBlock.Kind.ACCELERATOR)),
                item("telescope", gadget(GadgetBlock.Kind.TELESCOPE)),
                topic("constellations", Items.NETHER_STAR, text("constellations")),
                item("star_seed", ModRegistry.STAR_SEED),
                item("star_greenhouse", gadget(GadgetBlock.Kind.GREENHOUSE)),
                item("zero_gravity", gadget(GadgetBlock.Kind.ZERO_GRAVITY)),
                item("orbital_elevator", gadget(GadgetBlock.Kind.ELEVATOR)))));

        all.add(chapter("observatory", ModRegistry.SINGULARITY_RELIC, List.of(
                topic("observatory_find", Items.ENDER_PEARL, text("observatory_find")),
                item("star_chart", ModRegistry.STAR_CHART),
                topic("observatory_wake", ModRegistry.PEDESTAL, text("observatory_wake")),
                new Entry("star_guardian", new ItemStack(ModEntities.STAR_GUARDIAN_SPAWN_EGG.get()), false, List.of(text("star_guardian"))),
                topic("lost_pages", ModRegistry.LOST_PAGE, text("lost_pages"), new Part(Kind.LORE, 1), new Part(Kind.LORE, 2), new Part(Kind.LORE, 3),
                        new Part(Kind.LORE, 4), new Part(Kind.LORE, 5)),
                new Entry("singularity_relic", new ItemStack(ModRegistry.SINGULARITY_RELIC.get()), true, List.of(text("singularity_relic"))),
                topic("observatory_blocks", ModRegistry.VOID_BRICKS, text("observatory_blocks"), craft("void_bricks"), craft("gilded_bricks"), craft("cyan_neon_bricks"),
                        craft("magenta_neon_bricks"), craft("rune_pillar"), craft("ancient_nebula_glass"), craft("azure_crystal_lantern"), craft("rose_crystal_lantern"), craft("azure_crystal_spire"), craft("rose_crystal_spire"), craft("star_map")))));

        all.add(chapter("ores", ModRegistry.SOLAR_ORE, List.of(
                topic("ores_where", ModRegistry.DEEPSLATE_STARDUST_ORE, text("ores_where")),
                new Entry("stardust_ore", new ItemStack(ModRegistry.STARDUST_ORE.get()), true, List.of(text("stardust_ore"))),
                new Entry("solar_ore", new ItemStack(ModRegistry.SOLAR_ORE.get()), true, List.of(text("solar_ore"))),
                new Entry("void_ore", new ItemStack(ModRegistry.VOID_ORE.get()), true, List.of(text("void_ore"))),
                new Entry("solar_ember", new ItemStack(ModRegistry.SOLAR_EMBER.get()), true, List.of(text("solar_ember"))),
                new Entry("void_shard", new ItemStack(ModRegistry.VOID_SHARD.get()), true, List.of(text("void_shard"))),
                made("eclipse_ingot", ModRegistry.ECLIPSE_INGOT, MachineType.ORBITAL_ASSEMBLER),
                item("eclipse_pickaxe", ModRegistry.ECLIPSE_PICKAXE),
                item("eclipse_sword", ModRegistry.ECLIPSE_SWORD),
                item("eclipse_block", ModRegistry.ECLIPSE_BLOCK))));

        all.add(chapter("fluids", gadget(GadgetBlock.Kind.TANK), List.of(
                item("cosmic_condenser", gadget(GadgetBlock.Kind.CONDENSER)),
                new Entry("plasma_bucket", new ItemStack(ModFluids.PLASMA.bucket.get()), true, List.of(text("plasma_bucket"), new Part(Kind.MELTS, ModFluids.PLASMA.still.get()))),
                new Entry("nebula_bucket", new ItemStack(ModFluids.NEBULA.bucket.get()), true, List.of(text("nebula_bucket"), new Part(Kind.MELTS, ModFluids.NEBULA.still.get()))),
                item("plasma_generator", gadget(GadgetBlock.Kind.PLASMA_GENERATOR)),
                item("cosmic_tank", gadget(GadgetBlock.Kind.TANK)),
                topic("big_tanks", gadget(GadgetBlock.Kind.SINGULARITY_TANK), text("big_tanks"), craft("stellar_tank"), craft("eclipse_tank"), craft("galactic_tank"), craft("singularity_tank")),
                item("cosmic_pipe", ModRegistry.COSMIC_PIPE))));

        all.add(chapter("upgrades", ModRegistry.STELLAR_KIT, List.of(
                topic("tiers", machine(MachineType.PLASMA_FURNACE), text("tiers")),
                item("stellar_kit", ModRegistry.STELLAR_KIT),
                item("galactic_kit", ModRegistry.GALACTIC_KIT),
                item("speed_upgrade", ModRegistry.SPEED_UPGRADE),
                item("efficiency_upgrade", ModRegistry.EFFICIENCY_UPGRADE),
                topic("combining", Items.COMPARATOR, text("combining")))));

        all.add(chapter("tools", ModRegistry.STELLAR_HAMMER, List.of(
                item("stellar_wrench", ModRegistry.STELLAR_WRENCH),
                item("stellar_hammer", ModRegistry.STELLAR_HAMMER),
                item("meteor_caller", ModRegistry.METEOR_CALLER),
                item("gravity_magnet", ModRegistry.GRAVITY_MAGNET))));

        List<Entry> armor = new ArrayList<>(List.of(
                topic("armor_start", ModRegistry.ARMOR.get(ArmorItem.Type.CHESTPLATE), text("armor_start")),
                topic("armor_custom", ModRegistry.MODULE_ITEMS.get(ArmorModule.FLIGHT), text("armor_custom")),
                topic("armor_look", ModRegistry.NEBULA_GLASS, text("armor_look")),
                topic("armor_skies", ModRegistry.MODULE_ITEMS.get(ArmorModule.ORBIT), text("armor_skies")),
                topic("armor_energy", ModRegistry.BATTERY, text("armor_energy")),
                topic("armor_pieces", ModRegistry.ARMOR.get(ArmorItem.Type.HELMET), text("armor_pieces"), craft("constellation_helmet"), craft("constellation_chestplate"),
                        craft("constellation_leggings"), craft("constellation_boots")),
                topic("armor_powers", ModRegistry.GALACTIC_CORE, text("armor_powers")),
                item("empty_module", ModRegistry.EMPTY_MODULE)));
        List<Entry> tools = new ArrayList<>(List.of(
                topic("tools_start", ModRegistry.TOOLS.get(ToolKind.PICKAXE), text("tools_start")),
                topic("tools_pieces", ModRegistry.TOOLS.get(ToolKind.SWORD), text("tools_pieces"), craft("constellation_pickaxe"), craft("constellation_sword"), craft("constellation_bow")),
                topic("tools_skies", ModRegistry.TOOLS.get(ToolKind.BOW), text("tools_skies"))));
        ModRegistry.MODULE_ITEMS.forEach((module, item) -> (module.tools().isEmpty() ? armor : tools).add(item(module.itemId(), item)));
        all.add(chapter("armor", ModRegistry.ARMOR.get(ArmorItem.Type.CHESTPLATE), armor));
        all.add(chapter("star_tools", ModRegistry.TOOLS.get(ToolKind.PICKAXE), tools));

        all.add(chapter("materials", ModRegistry.STARDUST, List.of(
                made("raw_stardust", ModRegistry.RAW_STARDUST, MachineType.STAR_COLLECTOR),
                made("stardust", ModRegistry.STARDUST, MachineType.METEOR_CRUSHER),
                made("stellar_ingot", ModRegistry.STELLAR_INGOT, MachineType.PLASMA_FURNACE),
                made("stellar_plate", ModRegistry.STELLAR_PLATE, MachineType.GRAVITY_PRESS),
                made("nebula_circuit", ModRegistry.NEBULA_CIRCUIT, MachineType.ORBITAL_ASSEMBLER),
                made("stellar_core", ModRegistry.STELLAR_CORE, MachineType.ORBITAL_ASSEMBLER),
                made("galactic_core", ModRegistry.GALACTIC_CORE, MachineType.SINGULARITY_FORGE),
                new Entry("dark_matter", new ItemStack(ModRegistry.DARK_MATTER.get()), true, List.of(text("dark_matter"))),
                made("cosmic_alloy", ModRegistry.COSMIC_ALLOY, MachineType.SINGULARITY_FORGE),
                item("stellar_block", ModRegistry.STELLAR_BLOCK),
                item("star_lamp", ModRegistry.STAR_LAMP),
                new Entry("meteorite", new ItemStack(ModRegistry.METEORITE.get()), true, List.of(text("meteorite"))))));

        all.add(chapter("help", Items.LANTERN, List.of(
                topic("help_idle", Items.BARRIER, text("help_idle")),
                topic("help_power", Items.REDSTONE_TORCH, text("help_power")),
                topic("sides", Items.CHEST_MINECART, text("sides")),
                topic("help_output", Items.CHEST, text("help_output")),
                topic("help_pipes", Items.HOPPER, text("help_pipes")),
                topic("compat", Items.ENDER_EYE, text("compat")),
                topic("help_language", Items.NAME_TAG, text("help_language")))));
        return List.copyOf(all);
    }

    private static ItemLike machine(MachineType type) {
        return ModRegistry.MACHINES.get(type);
    }

    private static ItemLike device(DeviceBlock.Kind kind) {
        return ModRegistry.DEVICES.get(kind);
    }

    private static ItemLike gadget(GadgetBlock.Kind kind) {
        return ModRegistry.GADGETS.get(kind);
    }

    private static Group group(String id, ItemLike icon, String... chapters) {
        return new Group(id, new ItemStack(icon), Arrays.stream(chapters)
                .map(name -> CHAPTERS.stream().filter(chapter -> chapter.id().equals(name)).findFirst().orElseThrow()).toList());
    }

    static Group groupOf(Chapter chapter) {
        return GROUPS.stream().filter(group -> group.chapters().contains(chapter)).findFirst().orElseThrow();
    }

    private static Chapter chapter(String id, ItemLike icon, List<Entry> entries) {
        return new Chapter(id, new ItemStack(icon), entries);
    }

    private static Entry topic(String id, ItemLike icon, Part... parts) {
        return new Entry(id, new ItemStack(icon), false, List.of(parts));
    }

    /** Item com texto e receita de bancada, os dois com o nome do item. */
    private static Entry item(String id, ItemLike icon) {
        return new Entry(id, new ItemStack(icon), true, List.of(text(id), craft(id)));
    }

    private static Entry made(String id, ItemLike icon, MachineType machine) {
        return new Entry(id, new ItemStack(icon), true, List.of(text(id), new Part(Kind.PROCESS, new Made(machine, icon.asItem()))));
    }

    /** Só as receitas da máquina que fazem este item. */
    record Made(MachineType machine, Item product) {}

    private static Part text(String id) {
        return new Part(Kind.TEXT, KEY + id + ".text");
    }

    private static Part craft(String recipe) {
        return new Part(Kind.CRAFT, recipe);
    }

    /** A página que explica o item, ou nulo. */
    static Entry about(ItemStack stack) {
        for (Chapter chapter : CHAPTERS) {
            for (Entry entry : chapter.entries()) {
                if (entry.named() && stack.is(entry.icon().getItem())) {
                    return entry;
                }
            }
        }
        return null;
    }

    static Chapter chapterOf(Entry entry) {
        return CHAPTERS.stream().filter(chapter -> chapter.entries().contains(entry)).findFirst().orElse(CHAPTERS.getFirst());
    }
}

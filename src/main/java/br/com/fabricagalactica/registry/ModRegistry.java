package br.com.fabricagalactica.registry;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorModuleItem;
import br.com.fabricagalactica.armor.ArmorSign;
import br.com.fabricagalactica.armor.ConstellationArmorItem;
import br.com.fabricagalactica.armor.Installed;
import br.com.fabricagalactica.block.BatteryBlock;
import br.com.fabricagalactica.block.CableBlock;
import br.com.fabricagalactica.block.CrystalClusterBlock;
import br.com.fabricagalactica.block.DataCableBlock;
import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.DuctBlock;
import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.GalacticOreBlock;
import br.com.fabricagalactica.block.GeneratorBlock;
import br.com.fabricagalactica.block.GeneratorTier;
import br.com.fabricagalactica.block.GeodeBlock;
import br.com.fabricagalactica.block.MachineBlock;
import br.com.fabricagalactica.block.MachineTier;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.block.MeteoriteBlock;
import br.com.fabricagalactica.block.NebulaGlassBlock;
import br.com.fabricagalactica.block.PedestalBlock;
import br.com.fabricagalactica.block.PipeFluidBlock;
import br.com.fabricagalactica.block.SingularityBlock;
import br.com.fabricagalactica.block.StarMapBlock;
import br.com.fabricagalactica.block.StarBloomBlock;
import br.com.fabricagalactica.block.StarChamberBlock;
import br.com.fabricagalactica.block.StarPathBlock;
import br.com.fabricagalactica.block.StellarFrameBlock;
import br.com.fabricagalactica.block.entity.AcceleratorBlockEntity;
import br.com.fabricagalactica.block.entity.AntennaBlockEntity;
import br.com.fabricagalactica.block.entity.ArchiveBlockEntity;
import br.com.fabricagalactica.block.entity.BatteryBlockEntity;
import br.com.fabricagalactica.block.entity.CableBlockEntity;
import br.com.fabricagalactica.block.entity.CondenserBlockEntity;
import br.com.fabricagalactica.block.entity.DuctBlockEntity;
import br.com.fabricagalactica.block.entity.ElevatorBlockEntity;
import br.com.fabricagalactica.block.entity.EngraverBlockEntity;
import br.com.fabricagalactica.block.entity.GeneratorBlockEntity;
import br.com.fabricagalactica.block.entity.GreenhouseBlockEntity;
import br.com.fabricagalactica.block.entity.LinkBlockEntity;
import br.com.fabricagalactica.block.entity.PortBlockEntity;
import br.com.fabricagalactica.block.entity.MachineBlockEntity;
import br.com.fabricagalactica.block.entity.NetworkNodeBlockEntity;
import br.com.fabricagalactica.block.entity.PipeBlockEntity;
import br.com.fabricagalactica.block.entity.PlasmaGeneratorBlockEntity;
import br.com.fabricagalactica.block.entity.SingularityBlockEntity;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.block.entity.TankBlockEntity;
import br.com.fabricagalactica.block.entity.TelescopeBlockEntity;
import br.com.fabricagalactica.block.entity.TerminalBlockEntity;
import br.com.fabricagalactica.block.entity.WeaverBlockEntity;
import br.com.fabricagalactica.block.entity.ZeroGravityBlockEntity;
import br.com.fabricagalactica.item.EclipsePickaxeItem;
import br.com.fabricagalactica.item.EclipseSwordItem;
import br.com.fabricagalactica.item.EntangledStarItem;
import br.com.fabricagalactica.item.GravityMagnetItem;
import br.com.fabricagalactica.item.GuideBookItem;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.item.LostPageItem;
import br.com.fabricagalactica.item.MachineItem;
import br.com.fabricagalactica.item.MachineKitItem;
import br.com.fabricagalactica.item.MemoryCrystalItem;
import br.com.fabricagalactica.item.MeteorCallerItem;
import br.com.fabricagalactica.item.StarChartItem;
import br.com.fabricagalactica.item.StarControllerItem;
import br.com.fabricagalactica.item.StarPatternItem;
import br.com.fabricagalactica.item.StellarHammerItem;
import br.com.fabricagalactica.item.StellarWrenchItem;
import br.com.fabricagalactica.item.TooltipItem;
import br.com.fabricagalactica.menu.AcceleratorMenu;
import br.com.fabricagalactica.menu.AntennaMenu;
import br.com.fabricagalactica.menu.ArchiveMenu;
import br.com.fabricagalactica.menu.ArmorMenu;
import br.com.fabricagalactica.menu.CondenserMenu;
import br.com.fabricagalactica.menu.DuctMenu;
import br.com.fabricagalactica.menu.EnergyMenu;
import br.com.fabricagalactica.menu.EngraverMenu;
import br.com.fabricagalactica.menu.GreenhouseMenu;
import br.com.fabricagalactica.menu.LinkMenu;
import br.com.fabricagalactica.menu.MachineMenu;
import br.com.fabricagalactica.menu.PanelMenu;
import br.com.fabricagalactica.menu.PortMenu;
import br.com.fabricagalactica.menu.StarMenu;
import br.com.fabricagalactica.menu.TelescopeMenu;
import br.com.fabricagalactica.menu.TerminalMenu;
import br.com.fabricagalactica.menu.WeaverMenu;
import br.com.fabricagalactica.recipe.ProcessingRecipe;
import br.com.fabricagalactica.recipe.TankRecipe;
import br.com.fabricagalactica.storage.PatternData;
import br.com.fabricagalactica.reactor.DwarfReactorBlock;
import br.com.fabricagalactica.reactor.DwarfReactorBlockEntity;
import br.com.fabricagalactica.reactor.DwarfReactorMenu;
import br.com.fabricagalactica.reactor.ReactorCrystalBlock;
import br.com.fabricagalactica.reactor.ReactorPortBlock;
import br.com.fabricagalactica.reactor.ReactorPortBlockEntity;
import br.com.fabricagalactica.reactor.ReactorRingBlock;
import com.mojang.serialization.Codec;
import br.com.fabricagalactica.tool.StarBowItem;
import br.com.fabricagalactica.tool.StarPickaxeItem;
import br.com.fabricagalactica.tool.StarSwordItem;
import br.com.fabricagalactica.tool.ToolKind;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(FabricaGalactica.ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FabricaGalactica.ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, FabricaGalactica.ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, FabricaGalactica.ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, FabricaGalactica.ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, FabricaGalactica.ID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, FabricaGalactica.ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FabricaGalactica.ID);

    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, FabricaGalactica.ID);

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, FabricaGalactica.ID);
    public static final Supplier<DataComponentType<Boolean>> ENABLED = COMPONENTS.registerComponentType("enabled",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Carga guardada em uma bateria recolhida. */
    public static final Supplier<DataComponentType<Integer>> ENERGY = COMPONENTS.registerComponentType("energy",
            builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Receita gravada em um Padrão Estelar. */
    public static final Supplier<DataComponentType<PatternData>> PATTERN = COMPONENTS.registerComponentType("pattern",
            builder -> builder.persistent(PatternData.CODEC).networkSynchronized(PatternData.STREAM_CODEC).cacheEncoding());
    /** O líquido de um tanque recolhido. */
    public static final Supplier<DataComponentType<SimpleFluidContent>> FLUID = COMPONENTS.registerComponentType("fluid",
            builder -> builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));
    /** Qual Cristal de Memória é este, e quanto havia nele da última vez. O conteúdo fica no mundo. */
    public static final Supplier<DataComponentType<UUID>> CRYSTAL = COMPONENTS.registerComponentType("crystal",
            builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));
    public static final Supplier<DataComponentType<Long>> STORED = COMPONENTS.registerComponentType("stored",
            builder -> builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    /** O que está nas estrelas de uma peça da armadura. */
    public static final Supplier<DataComponentType<List<Installed>>> MODULES = COMPONENTS.registerComponentType("modules",
            builder -> builder.persistent(Installed.CODEC).networkSynchronized(Installed.STREAM_CODEC).cacheEncoding());
    /** As cores, as asas e a aura que o dono da armadura escolheu. */
    public static final Supplier<DataComponentType<ArmorLook>> LOOK = COMPONENTS.registerComponentType("armor_look",
            builder -> builder.persistent(ArmorLook.CODEC).networkSynchronized(ArmorLook.STREAM_CODEC).cacheEncoding());
    /** De que par é uma Estrela Entrelaçada. */
    public static final Supplier<DataComponentType<UUID>> PAIR = COMPONENTS.registerComponentType("pair",
            builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));
    /** O terminal que um Controle Estelar abre. */
    public static final Supplier<DataComponentType<GlobalPos>> TERMINAL_AT = COMPONENTS.registerComponentType("terminal_at",
            builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));
    /** Qual página do diário é esta. */
    public static final Supplier<DataComponentType<Integer>> PAGE = COMPONENTS.registerComponentType("page",
            builder -> builder.persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredItem<Item> GUIDE_BOOK =
            ITEMS.registerItem("guide_book", GuideBookItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    // Materiais, na ordem da linha de produção.
    public static final DeferredItem<Item> RAW_STARDUST = ITEMS.registerSimpleItem("raw_stardust");
    public static final DeferredItem<Item> STARDUST = ITEMS.registerSimpleItem("stardust");
    public static final DeferredItem<Item> STELLAR_INGOT = ITEMS.registerSimpleItem("stellar_ingot");
    public static final DeferredItem<Item> STELLAR_PLATE = ITEMS.registerSimpleItem("stellar_plate");
    public static final DeferredItem<Item> NEBULA_CIRCUIT = ITEMS.registerSimpleItem("nebula_circuit");
    public static final DeferredItem<Item> STELLAR_CORE = ITEMS.registerSimpleItem("stellar_core");
    public static final DeferredItem<Item> GALACTIC_CORE = ITEMS.registerSimpleItem("galactic_core");
    public static final DeferredItem<Item> DARK_MATTER =
            ITEMS.registerItem("dark_matter", TooltipItem::new, new Item.Properties().rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> COSMIC_ALLOY =
            ITEMS.registerSimpleItem("cosmic_alloy", new Item.Properties().rarity(Rarity.RARE).fireResistant());

    // O que sai dos minérios do Nether e do End, e o metal que nasce dos dois.
    public static final DeferredItem<Item> SOLAR_EMBER = ITEMS.registerItem("solar_ember", TooltipItem::new, new Item.Properties().fireResistant());
    public static final DeferredItem<Item> VOID_SHARD = ITEMS.registerItem("void_shard", TooltipItem::new);
    public static final DeferredItem<Item> ECLIPSE_INGOT =
            ITEMS.registerSimpleItem("eclipse_ingot", new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());

    public static final DeferredItem<Item> STAR_CRYSTAL = ITEMS.registerItem("star_crystal", TooltipItem::new, new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final DeferredItem<Item> SPEED_UPGRADE = ITEMS.registerItem("speed_upgrade", TooltipItem::new);
    public static final DeferredItem<Item> EFFICIENCY_UPGRADE = ITEMS.registerItem("efficiency_upgrade", TooltipItem::new);

    public static final DeferredItem<Item> STELLAR_KIT = ITEMS.registerItem("stellar_kit",
            properties -> new MachineKitItem(MachineTier.STELLAR, properties), new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> GALACTIC_KIT = ITEMS.registerItem("galactic_kit",
            properties -> new MachineKitItem(MachineTier.GALACTIC, properties), new Item.Properties().rarity(Rarity.EPIC).fireResistant());

    // Rede de armazenamento.
    public static final DeferredItem<Item> MEMORY_CRYSTAL_1 = crystal("memory_crystal_1", 16_384, Rarity.COMMON);
    public static final DeferredItem<Item> MEMORY_CRYSTAL_2 = crystal("memory_crystal_2", 262_144, Rarity.UNCOMMON);
    public static final DeferredItem<Item> MEMORY_CRYSTAL_3 = crystal("memory_crystal_3", 4_194_304, Rarity.EPIC);
    public static final DeferredItem<Item> ENTANGLED_STAR = ITEMS.registerItem("entangled_star", EntangledStarItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<Item> STAR_CONTROLLER = ITEMS.registerItem("star_controller", StarControllerItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<Item> BLANK_PATTERN = ITEMS.registerItem("blank_pattern", TooltipItem::new);
    /** Só existe dentro da rede: é como ela conta líquidos. */
    public static final DeferredItem<LiquidItem> LIQUID = ITEMS.registerItem("stored_liquid", LiquidItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> STAR_PATTERN = ITEMS.registerItem("star_pattern", StarPatternItem::new, new Item.Properties().stacksTo(1));

    private static final Tier COSMIC_TIER = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 4_000, 10, 4, 18,
            () -> Ingredient.of(ModRegistry.COSMIC_ALLOY.get()));
    public static final DeferredItem<Item> STELLAR_WRENCH =
            ITEMS.registerItem("stellar_wrench", StellarWrenchItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> GRAVITY_MAGNET =
            ITEMS.registerItem("gravity_magnet", GravityMagnetItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> METEOR_CALLER =
            ITEMS.registerItem("meteor_caller", MeteorCallerItem::new, new Item.Properties().durability(32));
    public static final DeferredItem<Item> STELLAR_HAMMER =
            ITEMS.registerItem("stellar_hammer", properties -> new StellarHammerItem(COSMIC_TIER, properties),
                    new Item.Properties().rarity(Rarity.RARE).fireResistant().attributes(PickaxeItem.createAttributes(COSMIC_TIER, 3, -3)));

    private static final Tier ECLIPSE_TIER = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2_400, 9.5F, 4, 20,
            () -> Ingredient.of(ModRegistry.ECLIPSE_INGOT.get()));
    public static final DeferredItem<Item> ECLIPSE_PICKAXE = ITEMS.registerItem("eclipse_pickaxe", properties -> new EclipsePickaxeItem(ECLIPSE_TIER, properties),
            new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant().attributes(PickaxeItem.createAttributes(ECLIPSE_TIER, 1, -2.8F)));
    public static final DeferredItem<Item> ECLIPSE_SWORD = ITEMS.registerItem("eclipse_sword", properties -> new EclipseSwordItem(ECLIPSE_TIER, properties),
            new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant().attributes(SwordItem.createAttributes(ECLIPSE_TIER, 4, -2.4F)));

    // Armadura das Constelações: cada peça tem uma constelação, e algumas estrelas dela recebem módulos.
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> CONSTELLATION_MATERIAL = ARMOR_MATERIALS.register("constellation",
            () -> new ArmorMaterial(Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3), 20,
                    SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(ModRegistry.ECLIPSE_INGOT.get()),
                    List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "constellation"))), 3, 0.1F));
    public static final Map<ArmorItem.Type, DeferredItem<ConstellationArmorItem>> ARMOR = new EnumMap<>(ArmorItem.Type.class);
    public static final DeferredItem<Item> EMPTY_MODULE = ITEMS.registerItem("empty_module", TooltipItem::new);
    public static final Map<ArmorModule, DeferredItem<ArmorModuleItem>> MODULE_ITEMS = new EnumMap<>(ArmorModule.class);

    static {
        armor("constellation_helmet", ArmorItem.Type.HELMET, ArmorSign.ORION);
        armor("constellation_chestplate", ArmorItem.Type.CHESTPLATE, ArmorSign.PEGASUS);
        armor("constellation_leggings", ArmorItem.Type.LEGGINGS, ArmorSign.CASSIOPEIA);
        armor("constellation_boots", ArmorItem.Type.BOOTS, ArmorSign.HARE);
        for (ArmorModule module : ArmorModule.values()) {
            MODULE_ITEMS.put(module, ITEMS.registerItem(module.itemId(), properties -> new ArmorModuleItem(module, properties),
                    new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant()));
        }
    }

    // Ferramentas das Constelações: os mesmos módulos, a mesma tela e a mesma energia da armadura.
    public static final Map<ToolKind, DeferredItem<Item>> TOOLS = new EnumMap<>(ToolKind.class);

    static {
        TOOLS.put(ToolKind.PICKAXE, ITEMS.registerItem("constellation_pickaxe", StarPickaxeItem::new,
                tool().component(DataComponents.TOOL, ECLIPSE_TIER.createToolProperties(StarPickaxeItem.MINES)).attributes(PickaxeItem.createAttributes(ECLIPSE_TIER, 1, -2.8F))));
        TOOLS.put(ToolKind.SWORD, ITEMS.registerItem("constellation_sword", StarSwordItem::new,
                tool().component(DataComponents.TOOL, SwordItem.createToolProperties()).attributes(SwordItem.createAttributes(ECLIPSE_TIER, 5, -2.4F))));
        TOOLS.put(ToolKind.BOW, ITEMS.registerItem("constellation_bow", StarBowItem::new, tool()));
    }

    public static final DeferredItem<Item> STAR_CHART =
            ITEMS.registerItem("star_chart", StarChartItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> LOST_PAGE =
            ITEMS.registerItem("lost_page", LostPageItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final Map<MachineType, DeferredBlock<MachineBlock>> MACHINES = new EnumMap<>(MachineType.class);
    public static final Map<GeneratorTier, DeferredBlock<GeneratorBlock>> GENERATORS = new EnumMap<>(GeneratorTier.class);

    public static final DeferredBlock<CableBlock> CABLE = BLOCKS.register("stellar_cable",
            () -> new CableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE).strength(0.5F).sound(SoundType.METAL).noOcclusion()));

    public static final DeferredBlock<DuctBlock> DUCT = BLOCKS.register("stellar_duct",
            () -> new DuctBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE).strength(0.5F).sound(SoundType.COPPER).noOcclusion()));

    public static final DeferredBlock<BatteryBlock> BATTERY = BLOCKS.register("stellar_battery", () -> new BatteryBlock(properties(7)));

    public static final DeferredBlock<DataCableBlock> DATA_CABLE = BLOCKS.register("data_cable",
            () -> new DataCableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_MAGENTA).strength(0.5F).sound(SoundType.METAL).noOcclusion()));
    public static final Map<DeviceBlock.Kind, DeferredBlock<DeviceBlock>> DEVICES = new EnumMap<>(DeviceBlock.Kind.class);

    // Câmara Estelar, o multibloco.
    public static final DeferredBlock<StarChamberBlock> STAR_CHAMBER = BLOCKS.register("star_chamber",
            () -> new StarChamberBlock(properties(0).lightLevel(state -> state.getValue(StarChamberBlock.LIT) ? 15 : 0)));
    public static final DeferredBlock<StellarFrameBlock> STELLAR_FRAME =
            BLOCKS.register("stellar_frame", () -> new StellarFrameBlock(properties(0)));
    public static final DeferredBlock<NebulaGlassBlock> NEBULA_GLASS = BLOCKS.register("nebula_glass",
            () -> new NebulaGlassBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1, 1200)
                    .sound(SoundType.GLASS).noOcclusion().isValidSpawn((state, level, pos, type) -> false)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)));

    // Reator de Estrela Anã, o multibloco grande.
    public static final DeferredBlock<DwarfReactorBlock> DWARF_REACTOR = BLOCKS.register("dwarf_reactor",
            () -> new DwarfReactorBlock(properties(0).lightLevel(state -> state.getValue(DwarfReactorBlock.LIT) ? 12 : 4)));
    public static final DeferredBlock<ReactorRingBlock> REACTOR_RING = BLOCKS.register("reactor_ring", () -> new ReactorRingBlock(properties(3)));
    public static final DeferredBlock<Block> REACTOR_JOINT = BLOCKS.register("reactor_joint", () -> new Block(properties(8).noOcclusion()));
    public static final DeferredBlock<Block> REACTOR_PILLAR = BLOCKS.register("reactor_pillar", () -> new Block(properties(6).noOcclusion()));
    public static final DeferredBlock<ReactorPortBlock> REACTOR_PORT = BLOCKS.register("reactor_port", () -> new ReactorPortBlock(properties(4).noOcclusion()));
    public static final DeferredBlock<Block> REACTOR_PLATING = BLOCKS.register("reactor_plating", () -> new Block(properties(0)));
    public static final DeferredBlock<ReactorCrystalBlock> REACTOR_CRYSTAL = BLOCKS.register("reactor_crystal",
            () -> new ReactorCrystalBlock(properties(10).noOcclusion().sound(SoundType.AMETHYST)));
    public static final DeferredBlock<Block> STAR_LAMP = BLOCKS.register("star_lamp",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(0.5F)
                    .sound(SoundType.GLASS).lightLevel(state -> 15)));
    public static final DeferredBlock<Block> STELLAR_BLOCK = BLOCKS.register("stellar_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(5, 6)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<MeteoriteBlock> METEORITE = BLOCKS.register("meteorite",
            () -> new MeteoriteBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3, 1200)
                    .sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().lightLevel(state -> 7)));

    // Um minério para cada dimensão.
    public static final DeferredBlock<GalacticOreBlock> STARDUST_ORE =
            ore("stardust_ore", ParticleTypes.END_ROD, 1, 4, MapColor.STONE, SoundType.STONE, 3, 3, 4);
    public static final DeferredBlock<GalacticOreBlock> DEEPSLATE_STARDUST_ORE =
            ore("deepslate_stardust_ore", ParticleTypes.END_ROD, 1, 4, MapColor.DEEPSLATE, SoundType.DEEPSLATE, 4.5F, 3, 4);
    public static final DeferredBlock<GalacticOreBlock> SOLAR_ORE =
            ore("solar_ore", ParticleTypes.SMALL_FLAME, 2, 5, MapColor.NETHER, SoundType.NETHER_ORE, 3, 3, 8);
    public static final DeferredBlock<GalacticOreBlock> VOID_ORE =
            ore("void_ore", ParticleTypes.REVERSE_PORTAL, 3, 7, MapColor.SAND, SoundType.STONE, 4, 9, 5);
    public static final DeferredBlock<Block> ECLIPSE_BLOCK = BLOCKS.register("eclipse_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(6, 1200)
                    .sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().lightLevel(state -> 6)));

    public static final DeferredBlock<GeodeBlock> STAR_GEODE = BLOCKS.register("star_geode",
            () -> new GeodeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_MAGENTA).strength(4, 1200).randomTicks()
                    .sound(SoundType.AMETHYST).requiresCorrectToolForDrops().lightLevel(state -> 9)));
    /** Não tem item: só cresce no Geodo. */
    public static final DeferredBlock<CrystalClusterBlock> STAR_CRYSTAL_CLUSTER = BLOCKS.register("star_crystal_cluster",
            () -> new CrystalClusterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1).noOcclusion().forceSolidOn()
                    .sound(SoundType.AMETHYST_CLUSTER).pushReaction(PushReaction.DESTROY).lightLevel(state -> 4 + state.getValue(CrystalClusterBlock.AGE) * 3)));
    public static final DeferredBlock<StarBloomBlock> STAR_BLOOM = BLOCKS.register("star_bloom",
            () -> new StarBloomBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_MAGENTA).noCollission().randomTicks().instabreak()
                    .sound(SoundType.CROP).pushReaction(PushReaction.DESTROY).lightLevel(state -> state.getValue(StarBloomBlock.AGE) * 3)));
    public static final DeferredItem<ItemNameBlockItem> STAR_SEED =
            ITEMS.registerItem("star_seed", properties -> new ItemNameBlockItem(STAR_BLOOM.get(), properties));
    public static final DeferredBlock<PipeFluidBlock> COSMIC_PIPE = BLOCKS.register("cosmic_pipe",
            () -> new PipeFluidBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(0.5F).sound(SoundType.COPPER).noOcclusion()));
    /** Só o Elevador coloca. Não solta nada, para não virar material de graça. */
    public static final DeferredBlock<Block> ORBITAL_PLATE = BLOCKS.register("orbital_plate",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1, 1200).sound(SoundType.METAL)
                    .noLootTable().lightLevel(state -> 6).isValidSpawn((state, level, pos, type) -> false)));
    public static final Map<GadgetBlock.Kind, DeferredBlock<GadgetBlock>> GADGETS = new EnumMap<>(GadgetBlock.Kind.class);

    // Observatório abandonado: blocos de construção, que também têm receita.
    /** O chão que a Trilha Estelar abre no ar. */
    public static final DeferredBlock<StarPathBlock> STAR_PATH = BLOCKS.register("star_path", () -> new StarPathBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE)
            .instabreak().sound(SoundType.AMETHYST_CLUSTER).noLootTable().noOcclusion().replaceable().pushReaction(PushReaction.DESTROY).lightLevel(state -> 11)
            .isValidSpawn((state, level, pos, type) -> false)));
    public static final DeferredBlock<Block> VOID_BRICKS = BLOCKS.register("void_bricks", () -> new Block(bricks()));
    public static final DeferredBlock<Block> CRACKED_VOID_BRICKS = BLOCKS.register("cracked_void_bricks", () -> new Block(bricks()));
    public static final DeferredBlock<StairBlock> VOID_BRICK_STAIRS =
            BLOCKS.register("void_brick_stairs", () -> new StairBlock(VOID_BRICKS.get().defaultBlockState(), bricks()));
    public static final DeferredBlock<SlabBlock> VOID_BRICK_SLAB = BLOCKS.register("void_brick_slab", () -> new SlabBlock(bricks()));
    public static final DeferredBlock<Block> GILDED_BRICKS = BLOCKS.register("gilded_bricks", () -> new Block(gilded()));
    public static final DeferredBlock<StairBlock> GILDED_BRICK_STAIRS =
            BLOCKS.register("gilded_brick_stairs", () -> new StairBlock(GILDED_BRICKS.get().defaultBlockState(), gilded()));
    public static final DeferredBlock<SlabBlock> GILDED_BRICK_SLAB = BLOCKS.register("gilded_brick_slab", () -> new SlabBlock(gilded()));
    public static final DeferredBlock<RotatedPillarBlock> CYAN_NEON_BRICKS =
            BLOCKS.register("cyan_neon_bricks", () -> new RotatedPillarBlock(bricks().lightLevel(state -> 12)));
    public static final DeferredBlock<RotatedPillarBlock> MAGENTA_NEON_BRICKS =
            BLOCKS.register("magenta_neon_bricks", () -> new RotatedPillarBlock(bricks().lightLevel(state -> 12)));
    public static final DeferredBlock<RotatedPillarBlock> RUNE_PILLAR =
            BLOCKS.register("rune_pillar", () -> new RotatedPillarBlock(bricks().lightLevel(state -> 8)));
    public static final DeferredBlock<TransparentBlock> ANCIENT_NEBULA_GLASS = BLOCKS.register("ancient_nebula_glass",
            () -> new TransparentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1, 6)
                    .sound(SoundType.GLASS).noOcclusion().lightLevel(state -> 5).isValidSpawn((state, level, pos, type) -> false)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)));
    public static final DeferredBlock<Block> AZURE_CRYSTAL_LANTERN = BLOCKS.register("azure_crystal_lantern", () -> lantern(MapColor.COLOR_CYAN));
    /** O mesmo cristal com dois blocos de altura. */
    public static final DeferredBlock<Block> AZURE_CRYSTAL_SPIRE = BLOCKS.register("azure_crystal_spire", () -> lantern(MapColor.COLOR_CYAN));
    public static final DeferredBlock<Block> ROSE_CRYSTAL_LANTERN = BLOCKS.register("rose_crystal_lantern", () -> lantern(MapColor.COLOR_MAGENTA));
    public static final DeferredBlock<Block> ROSE_CRYSTAL_SPIRE = BLOCKS.register("rose_crystal_spire", () -> lantern(MapColor.COLOR_MAGENTA));
    public static final DeferredBlock<StarMapBlock> STAR_MAP = BLOCKS.register("star_map", () -> new StarMapBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1).sound(SoundType.WOOD).noOcclusion().noCollission().lightLevel(state -> 6)));
    /** Fazem parte do desafio, então ninguém quebra. */
    public static final DeferredBlock<PedestalBlock> PEDESTAL = BLOCKS.register("crystal_pedestal",
            () -> new PedestalBlock(sealed().sound(SoundType.METAL).lightLevel(state -> state.getValue(PedestalBlock.LIT) ? 14 : 4)));
    public static final DeferredBlock<SingularityBlock> SINGULARITY = BLOCKS.register("captive_singularity",
            () -> new SingularityBlock(false, sealed().sound(SoundType.AMETHYST).lightLevel(state -> 13)));
    public static final DeferredBlock<SingularityBlock> SINGULARITY_RELIC = BLOCKS.register("singularity_relic",
            () -> new SingularityBlock(true, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1, 1200)
                    .sound(SoundType.METAL).noOcclusion().lightLevel(state -> 11)));

    static {
        for (DeferredBlock<?> block : List.of(VOID_BRICKS, CRACKED_VOID_BRICKS, VOID_BRICK_STAIRS, VOID_BRICK_SLAB, GILDED_BRICKS, GILDED_BRICK_STAIRS,
                GILDED_BRICK_SLAB, CYAN_NEON_BRICKS, MAGENTA_NEON_BRICKS, RUNE_PILLAR, ANCIENT_NEBULA_GLASS, AZURE_CRYSTAL_LANTERN, ROSE_CRYSTAL_LANTERN, AZURE_CRYSTAL_SPIRE, ROSE_CRYSTAL_SPIRE, STAR_MAP, PEDESTAL, SINGULARITY)) {
            ITEMS.registerSimpleBlockItem(block);
        }
        ITEMS.registerSimpleBlockItem(SINGULARITY_RELIC, new Item.Properties().rarity(Rarity.EPIC).fireResistant());
        ITEMS.registerSimpleBlockItem(CABLE);
        ITEMS.registerSimpleBlockItem(DUCT);
        ITEMS.registerSimpleBlockItem(BATTERY);
        ITEMS.registerSimpleBlockItem(STAR_CHAMBER);
        ITEMS.registerSimpleBlockItem(STELLAR_FRAME);
        for (DeferredBlock<?> part : List.of(DWARF_REACTOR, REACTOR_RING, REACTOR_JOINT, REACTOR_PILLAR, REACTOR_PORT, REACTOR_PLATING, REACTOR_CRYSTAL)) {
            ITEMS.registerSimpleBlockItem(part);
        }
        ITEMS.registerSimpleBlockItem(NEBULA_GLASS);
        ITEMS.registerSimpleBlockItem(STAR_LAMP);
        ITEMS.registerSimpleBlockItem(STELLAR_BLOCK);
        for (DeferredBlock<?> block : List.of(STARDUST_ORE, DEEPSLATE_STARDUST_ORE, SOLAR_ORE, VOID_ORE)) {
            ITEMS.registerSimpleBlockItem(block);
        }
        ITEMS.registerSimpleBlockItem(ECLIPSE_BLOCK, new Item.Properties().fireResistant());
        ITEMS.registerSimpleBlockItem(METEORITE);
        ITEMS.registerSimpleBlockItem(STAR_GEODE);
        ITEMS.registerSimpleBlockItem(COSMIC_PIPE);
        for (GadgetBlock.Kind kind : GadgetBlock.Kind.values()) {
            DeferredBlock<GadgetBlock> block = BLOCKS.register(kind.getSerializedName(),
                    () -> new GadgetBlock(kind, properties(0).lightLevel(state -> state.getValue(GadgetBlock.LIT) ? 8 : 0)));
            GADGETS.put(kind, block);
            if (kind != GadgetBlock.Kind.DOCK) {
                ITEMS.registerSimpleBlockItem(block, switch (kind) {
                    case GALACTIC_TANK -> new Item.Properties().rarity(Rarity.RARE).fireResistant();
                    case SINGULARITY_TANK -> new Item.Properties().rarity(Rarity.EPIC).fireResistant();
                    default -> new Item.Properties();
                });
            }
        }
        for (DeviceBlock.Kind kind : DeviceBlock.Kind.values()) {
            DeferredBlock<DeviceBlock> block = BLOCKS.register(kind.getSerializedName(),
                    () -> new DeviceBlock(kind, properties(0).lightLevel(state -> state.getValue(DeviceBlock.LIT) ? 8 : 0)));
            DEVICES.put(kind, block);
            ITEMS.registerSimpleBlockItem(block);
        }
        ITEMS.registerSimpleBlockItem(DATA_CABLE);
        for (GeneratorTier tier : GeneratorTier.values()) {
            DeferredBlock<GeneratorBlock> block =
                    BLOCKS.register(tier.getSerializedName(), () -> new GeneratorBlock(tier, properties(tier.light())));
            GENERATORS.put(tier, block);
            ITEMS.registerSimpleBlockItem(block);
        }
        for (MachineType type : MachineType.values()) {
            DeferredBlock<MachineBlock> block =
                    BLOCKS.register(type.getSerializedName(), () -> new MachineBlock(type, properties(0)
                            .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 10 : 0)));
            MACHINES.put(type, block);
            ITEMS.registerItem(type.getSerializedName(), properties -> new MachineItem(block.get(), properties));
        }
    }

    public static final Supplier<BlockEntityType<MachineBlockEntity>> MACHINE_BE = BLOCK_ENTITIES.register("machine",
            () -> BlockEntityType.Builder.of(MachineBlockEntity::new,
                    MACHINES.values().stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    public static final Supplier<BlockEntityType<GeneratorBlockEntity>> GENERATOR_BE = BLOCK_ENTITIES.register("generator",
            () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new,
                    GENERATORS.values().stream().map(Supplier::get).toArray(Block[]::new)).build(null));

    public static final Supplier<BlockEntityType<BatteryBlockEntity>> BATTERY_BE = BLOCK_ENTITIES.register("battery",
            () -> BlockEntityType.Builder.of(BatteryBlockEntity::new, BATTERY.get()).build(null));
    public static final Supplier<BlockEntityType<CableBlockEntity>> CABLE_BE = BLOCK_ENTITIES.register("cable",
            () -> BlockEntityType.Builder.of(CableBlockEntity::new, CABLE.get()).build(null));
    public static final Supplier<BlockEntityType<DuctBlockEntity>> DUCT_BE = BLOCK_ENTITIES.register("duct",
            () -> BlockEntityType.Builder.of(DuctBlockEntity::new, DUCT.get()).build(null));
    public static final Supplier<BlockEntityType<StarChamberBlockEntity>> STAR_CHAMBER_BE = BLOCK_ENTITIES.register("star_chamber",
            () -> BlockEntityType.Builder.of(StarChamberBlockEntity::new, STAR_CHAMBER.get()).build(null));
    public static final Supplier<BlockEntityType<DwarfReactorBlockEntity>> DWARF_REACTOR_BE = BLOCK_ENTITIES.register("dwarf_reactor",
            () -> BlockEntityType.Builder.of(DwarfReactorBlockEntity::new, DWARF_REACTOR.get()).build(null));
    public static final Supplier<BlockEntityType<ReactorPortBlockEntity>> REACTOR_PORT_BE = BLOCK_ENTITIES.register("reactor_port",
            () -> BlockEntityType.Builder.of(ReactorPortBlockEntity::new, REACTOR_PORT.get()).build(null));

    public static final Supplier<BlockEntityType<SingularityBlockEntity>> SINGULARITY_BE = BLOCK_ENTITIES.register("singularity",
            () -> BlockEntityType.Builder.of(SingularityBlockEntity::new, SINGULARITY.get(), SINGULARITY_RELIC.get()).build(null));

    public static final Supplier<BlockEntityType<NetworkNodeBlockEntity>> DATA_CABLE_BE = BLOCK_ENTITIES.register("data_cable",
            () -> BlockEntityType.Builder.of((pos, state) -> new NetworkNodeBlockEntity(pos, state), DATA_CABLE.get()).build(null));
    public static final Supplier<BlockEntityType<ArchiveBlockEntity>> ARCHIVE_BE = BLOCK_ENTITIES.register("star_archive",
            () -> BlockEntityType.Builder.of(ArchiveBlockEntity::new, device(DeviceBlock.Kind.ARCHIVE)).build(null));
    public static final Supplier<BlockEntityType<TerminalBlockEntity>> TERMINAL_BE = BLOCK_ENTITIES.register("star_terminal",
            () -> BlockEntityType.Builder.of(TerminalBlockEntity::new, device(DeviceBlock.Kind.TERMINAL), device(DeviceBlock.Kind.CRAFTING_TERMINAL)).build(null));
    public static final Supplier<BlockEntityType<EngraverBlockEntity>> ENGRAVER_BE = BLOCK_ENTITIES.register("pattern_engraver",
            () -> BlockEntityType.Builder.of(EngraverBlockEntity::new, device(DeviceBlock.Kind.ENGRAVER)).build(null));
    public static final Supplier<BlockEntityType<AntennaBlockEntity>> ANTENNA_BE = BLOCK_ENTITIES.register("star_antenna",
            () -> BlockEntityType.Builder.of(AntennaBlockEntity::new, device(DeviceBlock.Kind.ANTENNA)).build(null));
    public static final Supplier<BlockEntityType<LinkBlockEntity>> LINK_BE = BLOCK_ENTITIES.register("storage_link",
            () -> BlockEntityType.Builder.of(LinkBlockEntity::new, device(DeviceBlock.Kind.LINK)).build(null));
    public static final Supplier<BlockEntityType<PortBlockEntity>> PORT_BE = BLOCK_ENTITIES.register("star_port",
            () -> BlockEntityType.Builder.of(PortBlockEntity::new, device(DeviceBlock.Kind.IMPORTER), device(DeviceBlock.Kind.EXPORTER)).build(null));
    public static final Supplier<BlockEntityType<WeaverBlockEntity>> WEAVER_BE = BLOCK_ENTITIES.register("star_weaver",
            () -> BlockEntityType.Builder.of(WeaverBlockEntity::new, device(DeviceBlock.Kind.WEAVER)).build(null));

    public static final Supplier<BlockEntityType<TelescopeBlockEntity>> TELESCOPE_BE = BLOCK_ENTITIES.register("telescope",
            () -> BlockEntityType.Builder.of(TelescopeBlockEntity::new, GADGETS.get(GadgetBlock.Kind.TELESCOPE).get()).build(null));
    public static final Supplier<BlockEntityType<AcceleratorBlockEntity>> ACCELERATOR_BE = BLOCK_ENTITIES.register("crystal_accelerator",
            () -> BlockEntityType.Builder.of(AcceleratorBlockEntity::new, GADGETS.get(GadgetBlock.Kind.ACCELERATOR).get()).build(null));

    public static final Supplier<BlockEntityType<GreenhouseBlockEntity>> GREENHOUSE_BE = BLOCK_ENTITIES.register("star_greenhouse",
            () -> BlockEntityType.Builder.of(GreenhouseBlockEntity::new, GADGETS.get(GadgetBlock.Kind.GREENHOUSE).get()).build(null));
    public static final Supplier<BlockEntityType<ZeroGravityBlockEntity>> ZERO_GRAVITY_BE = BLOCK_ENTITIES.register("zero_gravity",
            () -> BlockEntityType.Builder.of(ZeroGravityBlockEntity::new, GADGETS.get(GadgetBlock.Kind.ZERO_GRAVITY).get()).build(null));
    public static final Supplier<BlockEntityType<ElevatorBlockEntity>> ELEVATOR_BE = BLOCK_ENTITIES.register("orbital_elevator",
            () -> BlockEntityType.Builder.of(ElevatorBlockEntity::new, GADGETS.get(GadgetBlock.Kind.ELEVATOR).get(), GADGETS.get(GadgetBlock.Kind.DOCK).get()).build(null));

    public static final Supplier<BlockEntityType<CondenserBlockEntity>> CONDENSER_BE = BLOCK_ENTITIES.register("cosmic_condenser",
            () -> BlockEntityType.Builder.of(CondenserBlockEntity::new, GADGETS.get(GadgetBlock.Kind.CONDENSER).get()).build(null));
    public static final Supplier<BlockEntityType<PlasmaGeneratorBlockEntity>> PLASMA_GENERATOR_BE = BLOCK_ENTITIES.register("plasma_generator",
            () -> BlockEntityType.Builder.of(PlasmaGeneratorBlockEntity::new, GADGETS.get(GadgetBlock.Kind.PLASMA_GENERATOR).get()).build(null));
    public static final Supplier<BlockEntityType<TankBlockEntity>> TANK_BE = BLOCK_ENTITIES.register("cosmic_tank",
            () -> BlockEntityType.Builder.of(TankBlockEntity::new, GadgetBlock.Kind.tanks().stream().map(kind -> GADGETS.get(kind).get()).toArray(Block[]::new)).build(null));
    public static final Supplier<BlockEntityType<PipeBlockEntity>> PIPE_BE = BLOCK_ENTITIES.register("cosmic_pipe",
            () -> BlockEntityType.Builder.of(PipeBlockEntity::new, COSMIC_PIPE.get()).build(null));

    /** Grão de luz dos itens. Só o cliente cria. */
    public static final Supplier<SimpleParticleType> PIXEL = PARTICLES.register("pixel", () -> new SimpleParticleType(false));

    public static final Supplier<MenuType<MachineMenu>> MACHINE_MENU =
            MENUS.register("machine", () -> IMenuTypeExtension.create(MachineMenu::new));

    public static final Supplier<MenuType<StarMenu>> STAR_MENU =
            MENUS.register("star_chamber", () -> IMenuTypeExtension.create(StarMenu::new));

    public static final Supplier<MenuType<DwarfReactorMenu>> DWARF_REACTOR_MENU =
            MENUS.register("dwarf_reactor", () -> IMenuTypeExtension.create(DwarfReactorMenu::new));

    public static final Supplier<MenuType<DuctMenu>> DUCT_MENU =
            MENUS.register("duct", () -> IMenuTypeExtension.create(DuctMenu::new));

    public static final Supplier<MenuType<EnergyMenu>> ENERGY_MENU =
            MENUS.register("energy", () -> IMenuTypeExtension.create(EnergyMenu::new));

    public static final Supplier<MenuType<TerminalMenu>> TERMINAL_MENU =
            MENUS.register("star_terminal", () -> IMenuTypeExtension.create(TerminalMenu::new));
    public static final Supplier<MenuType<ArchiveMenu>> ARCHIVE_MENU =
            MENUS.register("star_archive", () -> IMenuTypeExtension.create(ArchiveMenu::new));
    public static final Supplier<MenuType<ArmorMenu>> ARMOR_MENU =
            MENUS.register("constellation_armor", () -> IMenuTypeExtension.create(ArmorMenu::new));
    public static final Supplier<MenuType<AntennaMenu>> ANTENNA_MENU =
            MENUS.register("star_antenna", () -> IMenuTypeExtension.create(AntennaMenu::new));
    public static final Supplier<MenuType<LinkMenu>> LINK_MENU =
            MENUS.register("storage_link", () -> IMenuTypeExtension.create(LinkMenu::new));
    public static final Supplier<MenuType<PortMenu>> PORT_MENU =
            MENUS.register("star_port", () -> IMenuTypeExtension.create(PortMenu::new));
    public static final Supplier<MenuType<WeaverMenu>> WEAVER_MENU =
            MENUS.register("star_weaver", () -> IMenuTypeExtension.create(WeaverMenu::new));
    public static final Supplier<MenuType<EngraverMenu>> ENGRAVER_MENU =
            MENUS.register("pattern_engraver", () -> IMenuTypeExtension.create(EngraverMenu::new));

    public static final Supplier<MenuType<TelescopeMenu>> TELESCOPE_MENU =
            MENUS.register("telescope", () -> IMenuTypeExtension.create(TelescopeMenu::new));
    public static final Supplier<MenuType<AcceleratorMenu>> ACCELERATOR_MENU =
            MENUS.register("crystal_accelerator", () -> IMenuTypeExtension.create(AcceleratorMenu::new));

    public static final Supplier<MenuType<GreenhouseMenu>> GREENHOUSE_MENU =
            MENUS.register("star_greenhouse", () -> IMenuTypeExtension.create(GreenhouseMenu::new));
    public static final Supplier<MenuType<PanelMenu>> ZERO_GRAVITY_MENU = MENUS.register("zero_gravity", () -> PanelMenu.type(ModRegistry.ZERO_GRAVITY_MENU));
    public static final Supplier<MenuType<PanelMenu>> ELEVATOR_MENU = MENUS.register("orbital_elevator", () -> PanelMenu.type(ModRegistry.ELEVATOR_MENU));

    public static final Supplier<MenuType<PanelMenu>> TANK_MENU = MENUS.register("cosmic_tank", () -> PanelMenu.type(ModRegistry.TANK_MENU));
    public static final Supplier<MenuType<PanelMenu>> PLASMA_GENERATOR_MENU = MENUS.register("plasma_generator", () -> PanelMenu.type(ModRegistry.PLASMA_GENERATOR_MENU));
    public static final Supplier<MenuType<CondenserMenu>> CONDENSER_MENU =
            MENUS.register("cosmic_condenser", () -> IMenuTypeExtension.create(CondenserMenu::new));

    public static final Supplier<RecipeType<ProcessingRecipe>> PROCESSING =
            RECIPE_TYPES.register("processing", id -> RecipeType.simple(id));
    public static final Supplier<RecipeSerializer<ProcessingRecipe>> PROCESSING_SERIALIZER =
            RECIPE_SERIALIZERS.register("processing", () -> new ProcessingRecipe.Serializer());
    /** Um tipo de receita por máquina, com o mesmo id do bloco. */
    /** Junta tanques em um maior sem perder o líquido. */
    public static final Supplier<RecipeSerializer<TankRecipe>> TANK_SERIALIZER = RECIPE_SERIALIZERS.register("tank_upgrade", TankRecipe.Serializer::new);
    public static final Map<MachineType, Supplier<RecipeSerializer<ProcessingRecipe>>> MACHINE_SERIALIZERS = new EnumMap<>(MachineType.class);

    static {
        for (MachineType machine : MachineType.values()) {
            MACHINE_SERIALIZERS.put(machine, RECIPE_SERIALIZERS.register(machine.getSerializedName(), () -> new ProcessingRecipe.Serializer(machine)));
        }
    }

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.fabrica_galactica"))
            .icon(() -> GALACTIC_CORE.get().getDefaultInstance())
            .displayItems((params, output) -> ITEMS.getEntries().forEach(entry -> {
                // Um padrão sem receita não serve para nada.
                if (entry.get() == STAR_PATTERN.get() || entry.get() == LIQUID.get()) {
                    return;
                }
                if (entry.get() == LOST_PAGE.get()) {
                    for (int page = 1; page <= LostPageItem.PAGES; page++) {
                        output.accept(LostPageItem.of(page));
                    }
                    return;
                }
                output.accept(entry.get());
                if (entry.get() instanceof MachineItem machine) {
                    output.accept(MachineTier.STELLAR.stack(machine));
                    output.accept(MachineTier.GALACTIC.stack(machine));
                }
                if (entry.get() == STAR_CHART.get()) {
                    output.accept(ModEntities.STAR_GUARDIAN_SPAWN_EGG.get());
                }
            }))
            .build());

    private ModRegistry() {}

    private static DeferredItem<Item> crystal(String id, long capacity, Rarity rarity) {
        return ITEMS.registerItem(id, properties -> new MemoryCrystalItem(capacity, properties), new Item.Properties().stacksTo(1).rarity(rarity).fireResistant());
    }

    private static void armor(String id, ArmorItem.Type type, ArmorSign sign) {
        ARMOR.put(type, ITEMS.registerItem(id, properties -> new ConstellationArmorItem(CONSTELLATION_MATERIAL, type, sign, properties),
                new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    }

    private static Item.Properties tool() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant();
    }

    private static DeferredBlock<GalacticOreBlock> ore(String id, ParticleOptions spark, int leastXp, int mostXp, MapColor color, SoundType sound,
            float hardness, float resistance, int light) {
        return BLOCKS.register(id, () -> new GalacticOreBlock(spark, leastXp, mostXp, BlockBehaviour.Properties.of().mapColor(color)
                .strength(hardness, resistance).sound(sound).requiresCorrectToolForDrops().lightLevel(state -> light)));
    }

    private static Block device(DeviceBlock.Kind kind) {
        return DEVICES.get(kind).get();
    }

    private static BlockBehaviour.Properties bricks() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.5F, 9).sound(SoundType.DEEPSLATE_BRICKS).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties gilded() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(2.5F, 9).sound(SoundType.COPPER).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties sealed() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1, 3_600_000).noLootTable().noOcclusion()
                .pushReaction(PushReaction.BLOCK).isValidSpawn((state, level, pos, type) -> false);
    }

    private static Block lantern(MapColor color) {
        VoxelShape shape = Block.box(3, 0, 3, 13, 15, 13);
        return new Block(BlockBehaviour.Properties.of().mapColor(color).strength(0.5F).sound(SoundType.AMETHYST).noOcclusion().lightLevel(state -> 14)) {
            @Override
            protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return shape;
            }
        };
    }

    private static BlockBehaviour.Properties properties(int light) {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(3.5F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .lightLevel(state -> light)
                .noOcclusion();
    }

    public static void register(IEventBus bus) {
        ModFluids.register(bus);
        COMPONENTS.register(bus);
        ARMOR_MATERIALS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
        PARTICLES.register(bus);
        ModSounds.register(bus);
        TABS.register(bus);
    }
}

package br.com.fabricagalactica;

import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.armor.ArmorGifts;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.block.entity.AntennaBlockEntity;
import br.com.fabricagalactica.block.entity.SingularityBlockEntity;
import br.com.fabricagalactica.entity.StarGuardian;
import br.com.fabricagalactica.armor.ConstellationArmorItem;
import br.com.fabricagalactica.block.LooseParts;
import br.com.fabricagalactica.block.StarStructure;
import br.com.fabricagalactica.block.entity.ElevatorBlockEntity;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.block.entity.StarFuel;
import br.com.fabricagalactica.fluid.Condensing;
import br.com.fabricagalactica.item.StellarWrenchItem;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.quest.QuestRewards;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModEntities;
import br.com.fabricagalactica.world.OreVeins;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.sky.MeteorShower;
import br.com.fabricagalactica.sky.Observatory;
import br.com.fabricagalactica.sky.ZeroGravity;
import br.com.fabricagalactica.tool.ToolDig;
import br.com.fabricagalactica.tool.ToolFight;
import br.com.fabricagalactica.tool.Tools;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

@Mod(FabricaGalactica.ID)
public class FabricaGalactica {
    public static final String ID = "fabrica_galactica";

    public FabricaGalactica(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        Quests.register(modBus);
        ModEntities.register(modBus);
        OreVeins.register(modBus);
        StarGuardian.onFallen = SingularityBlockEntity::guardianFell;
        modBus.addListener(FabricaGalactica::registerCapabilities);
        modBus.addListener(Packets::register);
        modBus.addListener((RegisterTicketControllersEvent event) -> event.register(AntennaBlockEntity.TICKETS));
        modBus.addListener((RegisterDataMapTypesEvent event) -> event.register(StarFuel.MASS));
        modBus.addListener((RegisterDataMapTypesEvent event) -> event.register(Condensing.MAP));
        NeoForge.EVENT_BUS.addListener(LooseParts::tick);
        NeoForge.EVENT_BUS.addListener(StellarWrenchItem::otherWrench);
        NeoForge.EVENT_BUS.addListener(MeteorShower::tick);
        NeoForge.EVENT_BUS.addListener(MeteorShower::joined);
        NeoForge.EVENT_BUS.addListener(MeteorShower::travelled);
        NeoForge.EVENT_BUS.addListener(MeteorShower::commands);
        NeoForge.EVENT_BUS.addListener(ZeroGravity::tick);
        NeoForge.EVENT_BUS.addListener(ArmorSuit::tick);
        NeoForge.EVENT_BUS.addListener(ArmorSuit::damaged);
        NeoForge.EVENT_BUS.addListener(ArmorSuit::jumped);
        NeoForge.EVENT_BUS.addListener(ArmorSuit::landed);
        NeoForge.EVENT_BUS.addListener(ArmorSuit::left);
        NeoForge.EVENT_BUS.addListener(ArmorGifts::impact);
        NeoForge.EVENT_BUS.addListener(ArmorGifts::landed);
        NeoForge.EVENT_BUS.addListener(ArmorGifts::serverTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ArmorGifts::dying);
        NeoForge.EVENT_BUS.addListener(Tools::tick);
        NeoForge.EVENT_BUS.addListener(ToolDig::speed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ToolDig::mined);
        NeoForge.EVENT_BUS.addListener(ToolDig::drops);
        NeoForge.EVENT_BUS.addListener(ToolFight::hurting);
        NeoForge.EVENT_BUS.addListener(ToolFight::hurt);
        NeoForge.EVENT_BUS.addListener(ToolFight::experience);
        NeoForge.EVENT_BUS.addListener(ToolFight::serverTick);
        NeoForge.EVENT_BUS.addListener(ToolFight::left);
        NeoForge.EVENT_BUS.addListener(ElevatorBlockEntity::jumped);
        NeoForge.EVENT_BUS.addListener(Quests::joined);
        NeoForge.EVENT_BUS.addListener(Quests::tick);
        NeoForge.EVENT_BUS.addListener(QuestRewards::starting);
        NeoForge.EVENT_BUS.addListener(QuestRewards::synced);
        NeoForge.EVENT_BUS.addListener(Observatory::tick);
        NeoForge.EVENT_BUS.addListener(StarGuardian::damaged);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            MeteorShower.reset();
            ZeroGravity.reset();
            AntennaBlockEntity.reset();
            ArmorSuit.reset();
            ToolFight.reset();
        });
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.MACHINE_BE.get(), (be, side) -> be.automation(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.BATTERY_BE.get(), (be, side) -> be.energy(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.MACHINE_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.GENERATOR_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.CABLE_BE.get(), (be, side) -> be.energy(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.DUCT_BE.get(), (be, side) -> be.items(side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.STAR_CHAMBER_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.STAR_CHAMBER_BE.get(), (be, side) -> be.automation());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.DWARF_REACTOR_BE.get(), (be, side) -> be.outside());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.DWARF_REACTOR_BE.get(), (be, side) -> be.automation());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.DWARF_REACTOR_BE.get(), (be, side) -> be.inlet());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.REACTOR_PORT_BE.get(), (be, side) -> be.reactor() == null ? null : be.reactor().outside());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.REACTOR_PORT_BE.get(), (be, side) -> be.reactor() == null ? null : be.reactor().automation());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.REACTOR_PORT_BE.get(), (be, side) -> be.reactor() == null ? null : be.reactor().inlet());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.ARCHIVE_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.ARCHIVE_BE.get(), (be, side) -> be.items());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.WEAVER_BE.get(), (be, side) -> be.items());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.ARCHIVE_BE.get(), (be, side) -> be.liquids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.WEAVER_BE.get(), (be, side) -> be.liquids());
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new LiquidItem.Handler(stack), ModRegistry.LIQUID);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.ACCELERATOR_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.ACCELERATOR_BE.get(), (be, side) -> be.output());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.GREENHOUSE_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.GREENHOUSE_BE.get(), (be, side) -> be.automation());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.ZERO_GRAVITY_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.ELEVATOR_BE.get(), (be, side) -> be.dock() ? null : be.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.CONDENSER_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.CONDENSER_BE.get(), (be, side) -> be.items());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.CONDENSER_BE.get(), (be, side) -> be.output());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.PLASMA_GENERATOR_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.PLASMA_GENERATOR_BE.get(), (be, side) -> be.tank());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.TANK_BE.get(), (be, side) -> be.tank());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.PIPE_BE.get(), (be, side) -> be.fluids(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.GREENHOUSE_BE.get(), (be, side) -> be.nebula());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModRegistry.ACCELERATOR_BE.get(), (be, side) -> be.nebula());
        for (DeferredItem<ConstellationArmorItem> piece : ModRegistry.ARMOR.values()) {
            event.registerItem(Capabilities.EnergyStorage.ITEM,
                    (stack, context) -> new ComponentEnergyStorage(stack, ModRegistry.ENERGY.get(), ArmorSuit.capacity(stack), ArmorSuit.TRANSFER, 0), piece);
        }
        for (DeferredItem<Item> tool : ModRegistry.TOOLS.values()) {
            event.registerItem(Capabilities.EnergyStorage.ITEM,
                    (stack, context) -> new ComponentEnergyStorage(stack, ModRegistry.ENERGY.get(), ArmorSuit.capacity(stack), ArmorSuit.TRANSFER, 0), tool);
        }
        // Montada, a câmara inteira é uma máquina só: canos e cabos ligam em qualquer bloco dela.
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> {
            StarChamberBlockEntity chamber = StarStructure.chamberOf(level, pos, state);
            return chamber == null ? null : chamber.automation();
        }, ModRegistry.STELLAR_FRAME.get(), ModRegistry.NEBULA_GLASS.get());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> {
            StarChamberBlockEntity chamber = StarStructure.chamberOf(level, pos, state);
            return chamber == null ? null : chamber.energy();
        }, ModRegistry.STELLAR_FRAME.get(), ModRegistry.NEBULA_GLASS.get());
    }
}

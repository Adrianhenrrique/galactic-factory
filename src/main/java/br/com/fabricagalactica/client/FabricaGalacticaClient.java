package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.MachineTier;
import br.com.fabricagalactica.client.armor.ArmorClient;
import br.com.fabricagalactica.client.guardian.GuardianClient;
import br.com.fabricagalactica.client.guide.GuideScreen;
import br.com.fabricagalactica.client.guide.QuestToast;
import br.com.fabricagalactica.item.GuideBookItem;
import br.com.fabricagalactica.item.LostPageItem;
import br.com.fabricagalactica.quest.QuestPackets;
import br.com.fabricagalactica.menu.TerminalMenu;
import br.com.fabricagalactica.registry.ModFluids;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/** Só carrega no cliente, então o servidor dedicado nunca toca em classes de tela. */
@Mod(value = FabricaGalactica.ID, dist = Dist.CLIENT)
public class FabricaGalacticaClient {
    public FabricaGalacticaClient(IEventBus modBus, ModContainer container) {
        GuideBookItem.opener = GuideScreen::open;
        LostPageItem.opener = page -> GuideScreen.open("lost_pages", 0, 0);
        QuestPackets.notice = QuestToast::show;
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, (ignored, parent) -> new ConfigurationScreen(container, parent));
        GuardianClient.register(modBus);
        modBus.addListener(FabricaGalacticaClient::registerScreens);
        modBus.addListener(FabricaGalacticaClient::registerRenderers);
        modBus.addListener(FabricaGalacticaClient::registerParts);
        modBus.addListener(FabricaGalacticaClient::registerLayers);
        modBus.addListener(FabricaGalacticaClient::registerColors);
        modBus.addListener(FabricaGalacticaClient::registerReload);
        modBus.addListener(FabricaGalacticaClient::configChanged);
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(ItemFx::register));
        // O modelo do item escolhe a versão pelo nível: 0, 0,5 ou 1.
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> ModRegistry.MACHINES.values().forEach(machine ->
                ItemProperties.register(machine.asItem(), ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "tier"),
                        (stack, level, holder, seed) -> MachineTier.of(stack).ordinal() / 2F))));
        modBus.addListener((RegisterClientExtensionsEvent event) -> {
            event.registerFluidType(new LiquidLook("plasma", 1, 0.55F, 0.15F, 2), ModFluids.PLASMA.type.get());
            event.registerFluidType(new LiquidLook("nebula", 0.42F, 0.16F, 0.62F, 14), ModFluids.NEBULA.type.get());
        });
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(FabricaGalacticaClient::translucentLiquids));
        modBus.addListener((RegisterParticleProvidersEvent event) -> event.registerSpriteSet(ModRegistry.PIXEL.get(), PixelParticle::provider));
        modBus.addListener((RegisterSpriteSourceTypesEvent event) -> event.register(ItemSprites.ID, ItemSprites.TYPE));
        NeoForge.EVENT_BUS.addListener(ItemFx::tick);
        NeoForge.EVENT_BUS.addListener(BlockSprites::tick);
        NeoForge.EVENT_BUS.addListener(MeteorSky::render);
        NeoForge.EVENT_BUS.addListener(MeteorSky::tick);
        NeoForge.EVENT_BUS.addListener(MachineSounds::tick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ShaderLight.tick());
        NeoForge.EVENT_BUS.addListener(ShaderLight::stage);
        modBus.addListener(ShaderLight::register);
        NeoForge.EVENT_BUS.addListener(MeteorAim::highlight);
        NeoForge.EVENT_BUS.addListener(ItemFx::clicked);
        modBus.addListener(ArmorKey::register);
        NeoForge.EVENT_BUS.addListener(ArmorKey::tick);
        ArmorClient.register(modBus);
        modBus.addListener(ControllerKey::register);
        NeoForge.EVENT_BUS.addListener(ControllerKey::tick);
        NeoForge.EVENT_BUS.addListener(ItemFx::screenDrawn);
    }

    @SuppressWarnings("deprecation")
    private static void translucentLiquids() {
        ItemBlockRenderTypes.setRenderLayer(ModFluids.NEBULA.still.get(), RenderType.translucent());
        ItemBlockRenderTypes.setRenderLayer(ModFluids.NEBULA.flowing.get(), RenderType.translucent());
    }

    private static void registerReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> ModLanguage.apply());
    }

    /** A opção também pode mudar pela tela de Mods ou editando o arquivo. O evento vem de outra thread. */
    private static void configChanged(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ClientConfig.SPEC) {
            Minecraft.getInstance().execute(ModLanguage::apply);
        }
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.MACHINE_BE.get(), MachineRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.GENERATOR_BE.get(), GeneratorRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.BATTERY_BE.get(), BatteryRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.ARCHIVE_BE.get(), DeviceRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.TERMINAL_BE.get(), DeviceRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.ENGRAVER_BE.get(), DeviceRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.LINK_BE.get(), DeviceRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.ANTENNA_BE.get(), DeviceRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.PORT_BE.get(), DeviceRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.WEAVER_BE.get(), DeviceRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.TELESCOPE_BE.get(), GadgetRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.ACCELERATOR_BE.get(), GadgetRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.GREENHOUSE_BE.get(), GadgetRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.ZERO_GRAVITY_BE.get(), GadgetRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.ELEVATOR_BE.get(), GadgetRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.CONDENSER_BE.get(), GadgetRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.PLASMA_GENERATOR_BE.get(), GadgetRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.TANK_BE.get(), GadgetRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.DWARF_REACTOR_BE.get(), DwarfReactorRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.STAR_CHAMBER_BE.get(), StarChamberRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.SINGULARITY_BE.get(), SingularityRenderer::new);
    }

    /** As peças móveis não estão em nenhum blockstate, então o jogo só as carrega se pedirmos. */
    private static void registerParts(ModelEvent.RegisterAdditional event) {
        MachineRenderer.FX.forEach((type, fx) -> fx.parts().forEach(part -> {
            for (MachineTier tier : MachineTier.values()) {
                event.register(MachineFx.id(type.getSerializedName(), part, tier.modelSuffix(false)));
                event.register(MachineFx.id(type.getSerializedName(), part, tier.modelSuffix(true)));
            }
        }));
        GeneratorRenderer.FX.forEach((tier, fx) -> fx.parts().forEach(part -> event.register(MachineFx.id(tier.getSerializedName(), part, ""))));
        DeviceRenderer.FX.forEach((kind, fx) -> fx.parts().forEach(part -> {
            event.register(MachineFx.id(kind.getSerializedName(), part, ""));
            event.register(MachineFx.id(kind.getSerializedName(), part, "_on"));
        }));
        GadgetRenderer.FX.forEach((kind, fx) -> fx.parts().forEach(part -> {
            event.register(MachineFx.id(kind.getSerializedName(), part, ""));
            event.register(MachineFx.id(kind.getSerializedName(), part, "_on"));
        }));
        BatteryRenderer.FX.parts().forEach(part -> event.register(MachineFx.id(BatteryRenderer.NAME, part, "")));
        event.register(StarChamberRenderer.RING);
    }

    private static void registerColors(RegisterColorHandlersEvent.Item event) {
        event.register(new DynamicFluidContainerModel.Colors(), ModRegistry.LIQUID);
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "star_hologram"), StarHologram::label);
        event.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "armor_energy"), ArmorKey::hud);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "meteor_aim"), MeteorAim::label);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistry.MACHINE_MENU.get(), MachineScreen::new);
        event.register(ModRegistry.STAR_MENU.get(), StarScreen::new);
        event.register(ModRegistry.DWARF_REACTOR_MENU.get(), DwarfReactorScreen::new);
        TerminalMenu.fit = TerminalScreen::fit;
        event.register(ModRegistry.TERMINAL_MENU.get(), TerminalScreen::new);
        event.register(ModRegistry.ARCHIVE_MENU.get(), ArchiveScreen::new);
        event.register(ModRegistry.WEAVER_MENU.get(), WeaverScreen::new);
        event.register(ModRegistry.ENGRAVER_MENU.get(), EngraverScreen::new);
        event.register(ModRegistry.LINK_MENU.get(), LinkScreen::new);
        event.register(ModRegistry.PORT_MENU.get(), PortScreen::new);
        event.register(ModRegistry.ARMOR_MENU.get(), ArmorScreen::new);
        event.register(ModRegistry.ANTENNA_MENU.get(), AntennaScreen::new);
        event.register(ModRegistry.TELESCOPE_MENU.get(), TelescopeScreen::new);
        event.register(ModRegistry.ACCELERATOR_MENU.get(), AcceleratorScreen::new);
        event.register(ModRegistry.GREENHOUSE_MENU.get(), GreenhouseScreen::new);
        event.register(ModRegistry.ZERO_GRAVITY_MENU.get(), ZeroGravityScreen::new);
        event.register(ModRegistry.ELEVATOR_MENU.get(), ElevatorScreen::new);
        event.register(ModRegistry.TANK_MENU.get(), TankScreen::new);
        event.register(ModRegistry.PLASMA_GENERATOR_MENU.get(), PlasmaGeneratorScreen::new);
        event.register(ModRegistry.CONDENSER_MENU.get(), CondenserScreen::new);
        event.register(ModRegistry.DUCT_MENU.get(), DuctScreen::new);
        event.register(ModRegistry.ENERGY_MENU.get(), EnergyScreen::new);
    }
}

package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.registry.ModEntities;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** O modelo próprio da armadura no lugar do modelo do jogo, e a camada de luz por cima. */
public final class ArmorClient {
    private static final Map<EquipmentSlot, HumanoidModel<LivingEntity>> MODELS = new EnumMap<>(EquipmentSlot.class);

    /** Longe não se vê o miúdo: só as caixas grandes. */
    private static final Map<EquipmentSlot, HumanoidModel<LivingEntity>> FAR = new EnumMap<>(EquipmentSlot.class);
    private static HumanoidModel<LivingEntity> nothing;

    private ArmorClient() {}

    public static void register(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            ModRegistry.ARMOR.keySet().forEach(piece -> {
                event.registerLayerDefinition(layer(piece, ""), () -> ArmorCubes.create(piece, true));
                event.registerLayerDefinition(layer(piece, "_far"), () -> ArmorCubes.create(piece, false));
            });
            event.registerLayerDefinition(NOTHING, () -> LayerDefinition.create(ArmorCubes.empty(), 16, 16));
        });
        bus.addListener(ArmorClient::addLayers);
        bus.addListener(ArmorShine::shaders);
        bus.addListener(ArmorShine::buffers);
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(ModEntities.LIGHT_ARROW.get(), LightArrowRenderer::new));
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Pre<?, ?> event) -> ToolRenderer.holder = event.getEntity());
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?> event) -> ToolRenderer.holder = null);
        NeoForge.EVENT_BUS.addListener(ToolOutline::render);
        bus.addListener((RegisterClientExtensionsEvent event) -> ModRegistry.TOOLS.values().forEach(item -> event.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return ToolRenderer.get();
            }
        }, item.get())));
        NeoForge.EVENT_BUS.addListener(ArmorTrail::tick);
        NeoForge.EVENT_BUS.addListener(ArmorTrail::render);
        Packets.flash = ArmorFlashes::add;
        NeoForge.EVENT_BUS.addListener(ArmorFlashes::tick);
        NeoForge.EVENT_BUS.addListener(ArmorFlashes::render);
        bus.addListener((RegisterClientExtensionsEvent event) -> ModRegistry.ARMOR.values().forEach(item -> event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                HumanoidModel<LivingEntity> model = MODELS.get(slot);
                if (model == null) {
                    return original;
                }
                // Em quem tem a camada de luz ela desenha a armadura inteira: aqui não sai nada.
                return (entity instanceof Player || entity instanceof ArmorStand) && !ArmorShine.plain() ? nothing : model;
            }
        }, item.get())));
    }

    private static final ModelLayerLocation NOTHING = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "constellation_armor"), "nothing");

    private static ModelLayerLocation layer(ArmorItem.Type piece, String size) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "constellation_armor"), piece.getName() + size);
    }

    static HumanoidModel<LivingEntity> model(EquipmentSlot slot, boolean far) {
        return (far ? FAR : MODELS).get(slot);
    }

    /** Volta a acontecer quando os recursos recarregam. */
    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        EntityModelSet models = event.getEntityModels();
        ModRegistry.ARMOR.keySet().forEach(piece -> {
            MODELS.put(piece.getSlot(), new HumanoidModel<>(models.bakeLayer(layer(piece, ""))));
            FAR.put(piece.getSlot(), new HumanoidModel<>(models.bakeLayer(layer(piece, "_far"))));
        });
        nothing = new HumanoidModel<>(models.bakeLayer(NOTHING));
        for (PlayerSkin.Model skin : event.getSkins()) {
            EntityRenderer<? extends Player> renderer = event.getSkin(skin);
            glow(renderer);
        }
        glow(event.getRenderer(EntityType.ARMOR_STAND));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void glow(EntityRenderer<?> renderer) {
        if (renderer instanceof LivingEntityRenderer living && living.getModel() instanceof HumanoidModel) {
            living.addLayer(new ArmorGlow(living));
        }
    }
}

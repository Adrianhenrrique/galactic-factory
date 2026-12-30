package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** O modelo próprio da armadura no lugar do modelo do jogo, e a camada de luz por cima. */
public final class ArmorClient {
    private static final Map<EquipmentSlot, HumanoidModel<LivingEntity>> MODELS = new EnumMap<>(EquipmentSlot.class);

    private ArmorClient() {}

    public static void register(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) ->
                ModRegistry.ARMOR.keySet().forEach(piece -> event.registerLayerDefinition(layer(piece), () -> ArmorCubes.create(piece))));
        bus.addListener(ArmorClient::addLayers);
        Packets.flash = ArmorFlashes::add;
        NeoForge.EVENT_BUS.addListener(ArmorFlashes::tick);
        NeoForge.EVENT_BUS.addListener(ArmorFlashes::render);
        bus.addListener((RegisterClientExtensionsEvent event) -> ModRegistry.ARMOR.values().forEach(item -> event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                HumanoidModel<LivingEntity> model = MODELS.get(slot);
                return model == null ? original : model;
            }
        }, item.get())));
    }

    private static ModelLayerLocation layer(ArmorItem.Type piece) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "constellation_armor"), piece.getName());
    }

    static HumanoidModel<LivingEntity> model(EquipmentSlot slot) {
        return MODELS.get(slot);
    }

    /** Volta a acontecer quando os recursos recarregam. */
    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        EntityModelSet models = event.getEntityModels();
        ModRegistry.ARMOR.keySet().forEach(piece -> MODELS.put(piece.getSlot(), new HumanoidModel<>(models.bakeLayer(layer(piece)))));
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

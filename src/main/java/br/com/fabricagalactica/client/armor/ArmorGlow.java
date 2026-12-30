package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.armor.Installed;
import br.com.fabricagalactica.client.ClientConfig;
import br.com.fabricagalactica.client.Glow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** O que brilha na armadura: os filetes, uma estrela nas costas para cada módulo ligado, as asas de voo e o escudo. */
class ArmorGlow<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final RenderType LIGHTS = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/entity/constellation_armor_glow.png"));
    private static final int DIM = 0xFF303030;
    /** Quem está no ar há menos que isto só pulou. */
    private static final int AIRBORNE = 6;

    // A asa direita, em blocos, com a raiz no ombro: x para fora, y para baixo, z para trás. A esquerda é o espelho.
    private static final float[][] WING = {
            {0.10F, 0.10F, 0}, {0.42F, -0.34F, 0.10F}, {0.86F, -0.66F, 0.16F}, {1.42F, -0.74F, 0.20F},
            {1.52F, -0.28F, 0.22F}, {1.28F, 0.12F, 0.22F}, {0.98F, 0.42F, 0.20F}, {0.62F, 0.62F, 0.16F}, {0.24F, 0.56F, 0.08F}};
    private static final int[][] FEATHERS = {{1, 8}, {1, 7}, {2, 6}, {2, 5}, {3, 4}};

    private static final class Wings {
        private float open;
        private float last;
        private int air;
        private int tick = -1;
    }

    private final Map<LivingEntity, Wings> wings = new WeakHashMap<>();

    ArmorGlow(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float walk, float walkSpeed, float partialTick, float age, float headYaw, float headPitch) {
        if (!ArmorSuit.wearing(entity)) {
            return;
        }
        boolean powered = ArmorSuit.powered(entity);
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            HumanoidModel<LivingEntity> model = ArmorClient.model(slot);
            if (model == null || ArmorSuit.worn(entity, slot).isEmpty()) {
                continue;
            }
            pose(model);
            model.renderToBuffer(pose, buffers.getBuffer(LIGHTS), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, powered ? -1 : DIM);
        }
        ItemStack chest = ArmorSuit.worn(entity, EquipmentSlot.CHEST);
        if (!powered || entity.isInvisible() || !ClientConfig.ARMOR_EFFECTS.get()) {
            return;
        }
        VertexConsumer out = Glow.light(buffers);
        float time = Glow.still() ? 0 : age;
        if (!chest.isEmpty()) {
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            halo(pose, out, entity, time);
            float open = open(entity, chest, age);
            if (open > 0.01F) {
                wing(pose, out, open, time, 1);
                wing(pose, out, open, time, -1);
            }
            pose.popPose();
            if (open > 0.01F) {
                jet(getParentModel().rightLeg, pose, out, open, time);
                jet(getParentModel().leftLeg, pose, out, open, time + 5);
            }
        }
        if (entity.hurtTime > 0 && ArmorSuit.count(entity, ArmorModule.DEFENSE) > 0) {
            shield(pose, out, (entity.hurtTime - partialTick) / Math.max(1, entity.hurtDuration), time);
        }
    }

    /** A mesma pose do corpo de quem veste. */
    @SuppressWarnings("unchecked")
    private void pose(HumanoidModel<LivingEntity> model) {
        ((HumanoidModel<T>) getParentModel()).copyPropertiesTo((HumanoidModel<T>) model);
        model.setAllVisible(true);
    }

    /** Aro nas costas, com uma estrela da cor de cada módulo ligado. */
    private static void halo(PoseStack pose, VertexConsumer out, LivingEntity entity, float time) {
        List<Integer> colors = new ArrayList<>();
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            for (Installed each : ArmorSuit.modules(ArmorSuit.worn(entity, slot))) {
                if (each.level() > 0) {
                    colors.add(each.module().color());
                }
            }
        }
        if (colors.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(0, 0.28F, 0.36F);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(90));
        Glow.ring(pose, out, 0.36F, 0.05F, Glow.CYAN, 0.45F, time * 0.05F, 0.5F);
        pose.popPose();
        Glow.look(pose);
        float turn = time * 0.012F;
        for (int i = 0; i < colors.size(); i++) {
            float a = turn + Mth.TWO_PI * i / colors.size();
            float b = turn + Mth.TWO_PI * (i + 1) / colors.size();
            float x = Mth.cos(a) * 0.36F;
            float y = Mth.sin(a) * 0.36F;
            float pulse = 0.75F + 0.25F * Mth.sin(time * 0.15F + i * 1.9F);
            if (colors.size() > 2) {
                Glow.line(pose, out, colors.get(i), x, y, 0, 0.012F, 0.5F, Mth.cos(b) * 0.36F, Mth.sin(b) * 0.36F, 0, 0.012F, 0.5F);
            }
            Glow.spark(pose, out, x, y, 0, 0.022F, Glow.WHITE, pulse);
            pose.pushPose();
            pose.translate(x, y, 0);
            Glow.ball(pose, out, 0.09F, colors.get(i), 0.8F * pulse);
            pose.popPose();
        }
        pose.popPose();
    }

    private float open(T entity, ItemStack chest, float age) {
        if (ArmorSuit.level(chest, ArmorModule.FLIGHT) == 0) {
            wings.remove(entity);
            return 0;
        }
        Wings state = wings.computeIfAbsent(entity, key -> new Wings());
        if (state.tick != entity.tickCount) {
            state.tick = entity.tickCount;
            state.air = entity.onGround() || entity.isInWater() || entity.isPassenger() || entity.isFallFlying() ? 0 : state.air + 1;
            // De outro jogador só se sabe que está no ar.
            boolean flying = entity instanceof Player player && player.isLocalPlayer() ? player.getAbilities().flying : state.air > AIRBORNE;
            state.last = state.open;
            state.open = Mth.clamp(state.open + (flying ? 0.12F : -0.16F), 0, 1);
        }
        return Mth.lerp(age - entity.tickCount, state.last, state.open);
    }

    /** Asa de constelação: estrelas ligadas por fios de luz, com um véu fino entre eles. */
    private static void wing(PoseStack pose, VertexConsumer out, float open, float time, int side) {
        float ease = open * open * (3 - 2 * open);
        float flap = Mth.sin(time * 0.18F) * 0.16F * ease;
        pose.pushPose();
        pose.translate(0.12F * side, 0.14F, 0.2F);
        // Fechada, dobra para trás. Aberta, bate devagar.
        pose.mulPose(Axis.YP.rotation(-side * (0.18F + (1 - ease) * 1.25F + flap)));
        pose.mulPose(Axis.ZP.rotation(-side * (flap * 0.6F - (1 - ease) * 0.5F)));
        float size = 0.35F + 0.65F * ease;
        pose.scale(size, size, size);
        Glow.look(pose);
        for (int i = 0; i < WING.length; i++) {
            float[] a = WING[i];
            float[] b = WING[(i + 1) % WING.length];
            int color = Glow.mix(Glow.CYAN, Glow.MAGENTA, a[0] / 1.5F);
            Glow.line(pose, out, color, a[0] * side, a[1], a[2], 0.022F, ease * 0.9F, b[0] * side, b[1], b[2], 0.022F, ease * 0.9F);
        }
        for (int[] feather : FEATHERS) {
            float[] a = WING[feather[0]];
            float[] b = WING[feather[1]];
            Glow.line(pose, out, Glow.VIOLET, a[0] * side, a[1], a[2], 0.03F, ease * 0.55F, b[0] * side, b[1], b[2], 0.012F, ease * 0.8F);
            // O véu: um triângulo fraco entre a pena e a raiz.
            Glow.veil(pose, out, Glow.mix(Glow.CYAN, Glow.VIOLET, a[0] / 1.2F), side, WING[0], a, b, ease * 0.13F);
        }
        for (int i = 1; i < WING.length; i++) {
            float[] star = WING[i];
            float pulse = 0.7F + 0.3F * Mth.sin(time * 0.2F + i * 2.1F + side);
            Glow.spark(pose, out, star[0] * side, star[1], star[2], 0.028F, Glow.WHITE, ease * pulse);
            pose.pushPose();
            pose.translate(star[0] * side, star[1], star[2]);
            Glow.ball(pose, out, 0.1F, Glow.mix(Glow.CYAN, Glow.MAGENTA, star[0] / 1.5F), ease * pulse * 0.8F);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Chama fria embaixo de cada pé. */
    private static void jet(ModelPart leg, PoseStack pose, VertexConsumer out, float open, float time) {
        pose.pushPose();
        leg.translateAndRotate(pose);
        Glow.look(pose);
        float length = 0.3F + 0.08F * Mth.sin(time * 1.3F);
        Glow.line(pose, out, Glow.CYAN, 0, 0.76F, 0, 0.11F, open * 0.7F, 0, 0.76F + length, 0, 0.01F, 0);
        Glow.line(pose, out, Glow.WHITE, 0, 0.76F, 0, 0.04F, open * 0.8F, 0, 0.76F + length * 0.6F, 0, 0.01F, 0);
        pose.popPose();
    }

    /** O golpe acende uma bolha de luz em volta. */
    private static void shield(PoseStack pose, VertexConsumer out, float left, float time) {
        float alpha = Mth.clamp(left, 0, 1);
        pose.pushPose();
        pose.translate(0, 0.55F, 0);
        Glow.rim(pose, out, 0.85F, 1.15F, Glow.CYAN, 0, alpha * 0.55F);
        Glow.rim(pose, out, 1.15F, 1.22F, Glow.WHITE, alpha * 0.8F, 0);
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(time * 0.05F + i * Mth.TWO_PI / 3));
            pose.mulPose(Axis.XP.rotation(1.1F));
            Glow.ring(pose, out, 1.12F, 0.05F, i == 0 ? Glow.CYAN : i == 1 ? Glow.MAGENTA : Glow.VIOLET, alpha * 0.6F, time * 0.3F, 0.6F);
            pose.popPose();
        }
        pose.popPose();
    }
}

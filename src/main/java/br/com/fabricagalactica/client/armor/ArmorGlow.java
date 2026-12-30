package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorPower;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.armor.Installed;
import br.com.fabricagalactica.client.ClientConfig;
import br.com.fabricagalactica.client.Glow;
import com.mojang.blaze3d.systems.RenderSystem;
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
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** O que brilha na armadura: os filetes, uma estrela nas costas para cada módulo ligado, as asas de voo e o escudo. */
class ArmorGlow<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    /** Quadrado das distâncias, em blocos, em que as luzes miúdas e depois as médias deixam de ser desenhadas. */
    private static final int NEAR = 14 * 14;
    private static final int MIDDLE = 30 * 30;
    private static final int FARAWAY = 24 * 24;
    /** Quantas armaduras por quadro podem ter todas as luzes. */
    private static final int CROWD = 12;
    static int crowd;

    /** Cristais, em pixels do modelo e na parte do corpo de cada um: x, base, ponta, z, e 1 se é violeta. O lado esquerdo é o espelho. */
    private static final float[][] HEAD = {{-4.4F, -8.7F, -13.1F, -1, 0}, {-5.4F, -6.9F, -10.9F, 0.6F, 1}};
    private static final float[][] ARM = {{-2.4F, -3.3F, -6.9F, 0, 0}, {-3.7F, -3.2F, -5.9F, -2, 1}, {-3.7F, -3.2F, -5.9F, 2, 1}};
    private static final float[][] LEG = {{-3.3F, 8.6F, 5.4F, 0.4F, 0}, {-3.3F, 9.6F, 7, 1.7F, 1}};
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
        boolean effects = ClientConfig.ARMOR_EFFECTS.get();
        float distance = distance(pose);
        int detail = effects ? detail(distance) : 0;
        float surge = powered ? Math.max(ArmorFlashes.surge(entity), entity.hurtTime / 14F) : 0;
        boolean plain = ArmorShine.plain();
        VertexConsumer shine = buffers.getBuffer(ArmorShine.type(plain));
        int foil = 0;
        int state = ArmorShine.state(plain, powered, surge, detail > 0);
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            HumanoidModel<LivingEntity> model = ArmorClient.model(slot, distance > FARAWAY);
            if (model == null || ArmorSuit.worn(entity, slot).isEmpty()) {
                continue;
            }
            pose(model);
            model.renderToBuffer(pose, shine, plain ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY, state);
            if (!plain && ArmorSuit.worn(entity, slot).hasFoil()) {
                foil |= 1 << slot.getIndex();
            }
        }
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            // O reflexo de item encantado, que o jogo só põe no que ele mesmo desenha.
            if ((foil & 1 << slot.getIndex()) != 0) {
                ArmorClient.model(slot, distance > FARAWAY).renderToBuffer(pose, buffers.getBuffer(ArmorShine.FOIL), light, OverlayTexture.NO_OVERLAY);
            }
        }
        ItemStack chest = ArmorSuit.worn(entity, EquipmentSlot.CHEST);
        if (!powered || entity.isInvisible() || !effects) {
            return;
        }
        VertexConsumer out = Glow.light(buffers, ArmorShine.LIGHTS);
        float time = Glow.still() ? 0 : age;
        boolean whole = ArmorPower.complete(entity);
        if (detail > 0) {
            crystals(entity, pose, out, time, detail, surge);
        }
        if (detail == 2) {
            aura(pose, out, time, surge, whole);
            if (whole) {
                circles(pose, out, time, surge, entity.onGround());
                arcs(pose, out, time, surge, entity.getId());
            }
        }
        if (!chest.isEmpty()) {
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            halo(pose, out, entity, time, detail);
            float open = open(entity, chest, age);
            if (open > 0.01F) {
                wing(pose, out, open, time, 1, detail);
                wing(pose, out, open, time, -1, detail);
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

    /** 2 de perto e nas telas, 1 a meia distância, 0 ao longe. O jogador pode baixar o máximo. */
    private static int detail(float distance) {
        int detail = distance < NEAR ? 2 : distance < MIDDLE ? 1 : 0;
        // Em uma multidão, só as primeiras têm tudo.
        if (detail == 2 && distance > 0 && ++crowd > CROWD) {
            detail = 1;
        }
        return Math.min(detail, ClientConfig.ARMOR_DETAIL.get());
    }

    /** Distância até a câmera, ao quadrado. Nas telas é zero. */
    private static float distance(PoseStack pose) {
        Matrix4f m = pose.last().pose();
        return RenderSystem.getProjectionMatrix().m33() == 0 ? m.m30() * m.m30() + m.m31() * m.m31() + m.m32() * m.m32() : 0;
    }

    /** O brilho em volta de cada cristal, e de vez em quando um lampejo na ponta. */
    private void crystals(T entity, PoseStack pose, VertexConsumer out, float time, int detail, float surge) {
        M body = getParentModel();
        if (!ArmorSuit.worn(entity, EquipmentSlot.HEAD).isEmpty()) {
            pose.pushPose();
            body.head.translateAndRotate(pose);
            Glow.dot(pose, out, 0, -0.2F, -0.36F, 0.42F, Glow.CYAN, 0.30F + 0.06F * Mth.sin(time * 0.11F) + surge * 0.3F);
            gems(pose, out, HEAD, 1, time, detail, surge, 0);
            gems(pose, out, HEAD, -1, time, detail, surge, 3);
            pose.popPose();
        }
        if (!ArmorSuit.worn(entity, EquipmentSlot.CHEST).isEmpty()) {
            limb(body.rightArm, ARM, 1, pose, out, time, detail, surge, 6);
            limb(body.leftArm, ARM, -1, pose, out, time, detail, surge, 9);
            pose.pushPose();
            body.body.translateAndRotate(pose);
            float beat = 0.5F + 0.5F * Mth.sin(time * 0.16F);
            Glow.dot(pose, out, 0, 0.09F, -0.26F, 0.3F, Glow.MAGENTA, 0.45F + 0.25F * beat + surge * 0.3F);
            if (detail == 2) {
                Glow.flare(pose, out, 0, 0.09F, -0.27F, 0.26F + 0.12F * beat + surge * 0.5F, time * 0.02F, Glow.MAGENTA, 0.55F + 0.35F * beat);
            }
            pose.popPose();
        }
        if (!ArmorSuit.worn(entity, EquipmentSlot.FEET).isEmpty()) {
            limb(body.rightLeg, LEG, 1, pose, out, time, detail, surge, 12);
            limb(body.leftLeg, LEG, -1, pose, out, time, detail, surge, 14);
        }
    }

    private static void limb(ModelPart part, float[][] gems, int side, PoseStack pose, VertexConsumer out, float time, int detail, float surge, int seed) {
        pose.pushPose();
        part.translateAndRotate(pose);
        gems(pose, out, gems, side, time, detail, surge, seed);
        pose.popPose();
    }

    private static void gems(PoseStack pose, VertexConsumer out, float[][] gems, int side, float time, int detail, float surge, int seed) {
        for (int i = 0; i < gems.length; i++) {
            float[] gem = gems[i];
            float x = gem[0] * side / 16;
            float size = (gem[1] - gem[2]) / 16;
            int color = gem[4] > 0 ? Glow.MAGENTA : Glow.CYAN;
            float breath = 0.5F + 0.5F * Mth.sin(time * 0.13F + (seed + i) * 1.7F);
            Glow.dot(pose, out, x, (gem[1] + gem[2]) / 32, gem[3] / 16, size * 1.35F, color, 0.42F + 0.22F * breath + surge * 0.3F);
            if (detail == 2) {
                float flash = Mth.sin(time * 0.045F + (seed + i) * 2.4F);
                flash = flash > 0 ? flash * flash * flash * flash * flash * flash : 0;
                Glow.flare(pose, out, x, gem[2] / 16 + 0.03F, gem[3] / 16, 0.10F + 0.30F * flash + surge * 0.3F, 0.3F, color, 0.35F + 0.65F * flash);
            }
        }
    }

    /** A luz por trás do corpo, e a poeira de estrelas que sobe girando. */
    private static void aura(PoseStack pose, VertexConsumer out, float time, float surge, boolean whole) {
        pose.pushPose();
        pose.translate(0, 0.62F, 0);
        Glow.ball(pose, out, 1.35F, Glow.VIOLET, 0.20F + 0.04F * Mth.sin(time * 0.08F) + surge * 0.3F);
        pose.popPose();
        Glow.look(pose);
        int motes = whole ? 18 : 9;
        for (int i = 0; i < motes; i++) {
            float life = Mth.frac(time * 0.009F + i * 0.618F);
            float fade = Mth.sin(life * Mth.PI);
            float angle = i * 2.4F + life * 5;
            float radius = 0.62F + 0.22F * Glow.noise(i * 7 + 3) - life * 0.12F;
            float y = 1.45F - life * 2.1F;
            float x = Mth.cos(angle) * radius;
            float z = Mth.sin(angle) * radius;
            int color = i % 3 == 0 ? Glow.MAGENTA : i % 3 == 1 ? Glow.CYAN : Glow.VIOLET;
            float before = angle - 0.32F;
            Glow.line(pose, out, color, x, y, z, 0.022F, fade * 0.8F, Mth.cos(before) * radius, y + 0.13F, Mth.sin(before) * radius, 0.004F, 0);
            Glow.spark(pose, out, x, y, z, 0.018F, Glow.WHITE, fade);
        }
    }

    /** Conjunto completo: o círculo mágico no chão e duas órbitas em volta do corpo, com uma estrela em cada. */
    private static void circles(PoseStack pose, VertexConsumer out, float time, float surge, boolean ground) {
        if (ground) {
            pose.pushPose();
            pose.translate(0, 1.485F, 0);
            Glow.seal(pose, out, 0.95F + surge * 0.5F, 0.42F + 0.06F * Mth.sin(time * 0.1F) + surge * 0.5F, time * 0.012F, Glow.CYAN, Glow.MAGENTA, Glow.VIOLET);
            pose.popPose();
        }
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.translate(0, 0.55F, 0);
            pose.mulPose(Axis.YP.rotation(time * (i == 0 ? 0.018F : -0.014F) + i));
            pose.mulPose(Axis.XP.rotation(i == 0 ? 0.42F : -0.5F));
            float radius = 0.92F + i * 0.12F;
            float spin = time * 0.07F;
            Glow.ring(pose, out, radius, 0.05F, i == 0 ? Glow.CYAN : Glow.MAGENTA, 0.5F + surge * 0.4F, spin, 0.85F);
            Glow.flare(pose, out, Mth.cos(spin) * radius, 0, Mth.sin(spin) * radius, 0.17F, 0, i == 0 ? Glow.CYAN : Glow.MAGENTA, 0.9F);
            pose.popPose();
        }
    }

    /** Raios que saltam entre os cristais dos ombros e os da cabeça. */
    private static void arcs(PoseStack pose, VertexConsumer out, float time, float surge, int seed) {
        int step = (int) (time * 0.5F);
        Glow.look(pose);
        for (int side = -1; side <= 1; side += 2) {
            // Só de vez em quando, em rajadas curtas.
            if (surge > 0 || Glow.noise(seed + side * 31 + step / 7 * 13) > 0.35F) {
                Glow.bolt(pose, out, Glow.CYAN, side * 0.47F, -0.32F, 0, side * 0.29F, -0.74F, -0.06F, 0.09F, 0.022F, 0.9F, seed + side, step, 5);
                Glow.bolt(pose, out, Glow.MAGENTA, side * 0.55F, -0.24F, 0.12F, side * 0.52F, 0.62F, 0.05F, 0.13F, 0.018F, 0.7F, seed + side * 5, step, 7);
            }
        }
    }

    /** A mesma pose do corpo de quem veste. */
    @SuppressWarnings("unchecked")
    private void pose(HumanoidModel<LivingEntity> model) {
        ((HumanoidModel<T>) getParentModel()).copyPropertiesTo((HumanoidModel<T>) model);
        model.setAllVisible(true);
    }

    /** Aro nas costas, com uma estrela da cor de cada módulo ligado. */
    private static void halo(PoseStack pose, VertexConsumer out, LivingEntity entity, float time, int detail) {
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
        if (detail == 2) {
            // Raios de sol atrás do aro, um comprido e um curto.
            for (int i = 0; i < 16; i++) {
                float angle = Mth.TWO_PI * i / 16 - time * 0.008F;
                float far = i % 2 == 0 ? 0.62F + 0.05F * Mth.sin(time * 0.1F + i) : 0.5F;
                int color = i % 4 == 0 ? Glow.MAGENTA : i % 2 == 0 ? Glow.CYAN : Glow.VIOLET;
                Glow.line(pose, out, color, Mth.cos(angle) * 0.39F, Mth.sin(angle) * 0.39F, 0, 0.026F, 0.75F, Mth.cos(angle) * far, Mth.sin(angle) * far, 0, 0.004F, 0.1F);
            }
            Glow.ball(pose, out, 0.42F, Glow.VIOLET, 0.35F);
        }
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
            Glow.dot(pose, out, 0, 0, 0, 0.11F, colors.get(i), 0.9F * pulse);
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

    /** Asa de constelação: estrelas ligadas por fios de luz, com um véu entre eles. De perto há uma segunda, menor, embaixo. */
    private static void wing(PoseStack pose, VertexConsumer out, float open, float time, int side, int detail) {
        float ease = open * open * (3 - 2 * open);
        float flap = Mth.sin(time * 0.18F) * 0.16F * ease;
        for (int pair = 0; pair < (detail > 0 ? 2 : 1); pair++) {
            float beat = pair == 0 ? flap : Mth.sin(time * 0.18F - 0.7F) * 0.2F * ease;
            pose.pushPose();
            pose.translate(0.12F * side, pair == 0 ? 0.14F : 0.34F, 0.2F);
            // Fechada, dobra para trás. Aberta, bate devagar.
            pose.mulPose(Axis.YP.rotation(-side * (0.18F + pair * 0.16F + (1 - ease) * 1.25F + beat)));
            pose.mulPose(Axis.ZP.rotation(-side * (beat * 0.6F - (1 - ease) * 0.5F - pair * 0.85F)));
            float size = (0.35F + 0.65F * ease) * (pair == 0 ? 1.28F : 0.72F);
            pose.scale(size, size, size);
            Glow.look(pose);
            feathers(pose, out, ease, time, side, pair, detail);
            pose.popPose();
        }
    }

    /** Perto do corpo a asa é mais fraca, para não cobrir os braços. */
    private static float outer(float[] point) {
        return Mth.clamp(0.35F + point[0] * 0.8F, 0.35F, 1);
    }

    private static void feathers(PoseStack pose, VertexConsumer out, float ease, float time, int side, int pair, int detail) {
        int near = pair == 0 ? Glow.CYAN : Glow.VIOLET;
        for (int i = 0; i < WING.length; i++) {
            float[] a = WING[i];
            float[] b = WING[(i + 1) % WING.length];
            int color = Glow.mix(near, Glow.MAGENTA, a[0] / 1.5F);
            // Uma onda de luz corre da raiz para a ponta.
            float run = Mth.sin(time * 0.22F - i * 0.8F);
            float bright = ease * (0.75F + 0.25F * run);
            if (detail > 0) {
                Glow.line(pose, out, color, a[0] * side, a[1], a[2], 0.08F, bright * 0.3F * outer(a), b[0] * side, b[1], b[2], 0.08F, bright * 0.3F * outer(b));
                Glow.line(pose, out, Glow.WHITE, a[0] * side, a[1], a[2], 0.012F, bright * outer(a), b[0] * side, b[1], b[2], 0.012F, bright * outer(b));
            }
            Glow.line(pose, out, color, a[0] * side, a[1], a[2], 0.028F, bright * outer(a), b[0] * side, b[1], b[2], 0.028F, bright * outer(b));
        }
        for (int[] feather : FEATHERS) {
            float[] a = WING[feather[0]];
            float[] b = WING[feather[1]];
            Glow.line(pose, out, Glow.VIOLET, a[0] * side, a[1], a[2], 0.034F, ease * 0.7F, b[0] * side, b[1], b[2], 0.014F, ease * 0.9F);
            // O véu: um triângulo fraco entre a pena e a raiz.
            Glow.veil(pose, out, Glow.mix(near, Glow.MAGENTA, a[0] / 1.6F), side, WING[0], a, b, ease * (0.13F + 0.04F * Mth.sin(time * 0.1F + feather[0])));
        }
        for (int i = 1; i < WING.length; i++) {
            float[] star = WING[i];
            float pulse = 0.7F + 0.3F * Mth.sin(time * 0.2F + i * 2.1F + side);
            int color = Glow.mix(near, Glow.MAGENTA, star[0] / 1.5F);
            Glow.spark(pose, out, star[0] * side, star[1], star[2], 0.03F, Glow.WHITE, ease * pulse);
            Glow.dot(pose, out, star[0] * side, star[1], star[2], 0.13F, color, ease * pulse * 0.8F * outer(star));
            if (detail == 2 && pair == 0 && i % 2 == 1) {
                Glow.flare(pose, out, star[0] * side, star[1], star[2], 0.2F * pulse, 0.2F, color, ease * pulse);
            }
        }
        if (detail == 2 && pair == 0) {
            // Poeira que se solta das penas.
            for (int i = 0; i < 9; i++) {
                float life = Mth.frac(time * 0.021F + i * 0.377F);
                float[] from = WING[1 + i % (WING.length - 1)];
                float x = from[0] * side * (0.75F + 0.25F * Glow.noise(i * 5 + (int) (time * 0.021F + i * 0.377F)));
                Glow.spark(pose, out, x, from[1] + life * 0.9F, from[2] + life * 0.35F, 0.016F * (1 - life * 0.5F), i % 2 == 0 ? Glow.WHITE : Glow.CYAN, ease * (1 - life));
            }
        }
    }

    /** Chama fria embaixo de cada pé. */
    private static void jet(ModelPart leg, PoseStack pose, VertexConsumer out, float open, float time) {
        pose.pushPose();
        leg.translateAndRotate(pose);
        Glow.look(pose);
        float length = 0.3F + 0.08F * Mth.sin(time * 1.3F);
        Glow.line(pose, out, Glow.CYAN, 0, 0.76F, 0, 0.16F, open * 0.85F, 0, 0.76F + length * 1.7F, 0, 0.01F, 0);
        Glow.line(pose, out, Glow.WHITE, 0, 0.76F, 0, 0.055F, open, 0, 0.76F + length, 0, 0.01F, 0);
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

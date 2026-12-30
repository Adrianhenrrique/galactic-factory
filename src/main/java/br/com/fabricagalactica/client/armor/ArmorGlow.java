package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorPower;
import br.com.fabricagalactica.armor.ArmorSky;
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
public class ArmorGlow<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    /** Quadrado das distâncias, em blocos, em que as luzes miúdas e depois as médias deixam de ser desenhadas. */
    private static final int NEAR = 14 * 14;
    private static final int MIDDLE = 30 * 30;
    private static final int FARAWAY = 24 * 24;
    /** Quantas armaduras por quadro podem ter todas as luzes. */
    private static final int CROWD = 12;
    static int crowd;
    /** Ligado enquanto a tela da aparência desenha o jogador: as asas aparecem abertas. */
    public static boolean preview;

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

    /** O desenho de cada asa, na ordem da tela: Pégaso, Dragão, Borboleta, Serafim e Lua. */
    private static final float[][][] SHAPES = {WING,
            {{0.10F, 0.10F, 0}, {0.30F, -0.56F, 0.08F}, {0.70F, -0.96F, 0.14F}, {1.66F, -0.80F, 0.24F}, {1.20F, -0.30F, 0.20F}, {1.48F, 0.24F, 0.24F},
                    {0.94F, 0.10F, 0.18F}, {0.92F, 0.74F, 0.18F}, {0.44F, 0.36F, 0.08F}},
            {{0.06F, 0.08F, 0}, {0.30F, -0.54F, 0.06F}, {0.76F, -0.94F, 0.12F}, {1.28F, -0.92F, 0.16F}, {1.48F, -0.50F, 0.18F}, {1.20F, -0.08F, 0.16F},
                    {0.66F, 0.10F, 0.08F}, {0.98F, 0.42F, 0.12F}, {0.94F, 0.84F, 0.14F}, {0.58F, 1.02F, 0.12F}, {0.22F, 0.66F, 0.05F}},
            {{0.05F, 0.05F, 0}, {0.42F, -0.28F, 0.06F}, {0.94F, -0.50F, 0.12F}, {1.66F, -0.58F, 0.20F}, {1.30F, -0.34F, 0.18F}, {1.02F, -0.14F, 0.14F},
                    {0.66F, 0.02F, 0.10F}, {0.32F, 0.14F, 0.04F}},
            {{0.06F, 0.02F, 0}, {0.36F, -0.50F, 0.08F}, {0.86F, -0.86F, 0.14F}, {1.50F, -0.92F, 0.20F}, {1.94F, -0.62F, 0.24F}, {1.46F, -0.66F, 0.20F},
                    {0.98F, -0.50F, 0.16F}, {0.64F, -0.18F, 0.10F}, {0.46F, 0.30F, 0.08F}, {0.52F, 0.86F, 0.10F}, {0.22F, 0.48F, 0.04F}}};
    private static final int[][][] RIBS = {FEATHERS, {{2, 5}, {2, 7}, {2, 8}, {3, 4}, {5, 6}}, {{2, 4}, {1, 5}, {1, 3}, {7, 9}, {8, 10}}, {{1, 7}, {1, 6}, {2, 5}, {2, 4}},
            {{1, 7}, {2, 6}, {3, 5}, {8, 10}}};
    private static final int SERAPH = 3;

    /** As cores de quem está sendo desenhado. O desenho é um de cada vez. */
    private static int one = Glow.CYAN;
    private static int two = Glow.MAGENTA;
    private static int mid = Glow.VIOLET;

    static void colors(ArmorLook look) {
        one = look.painted() ? look.first() : Glow.CYAN;
        two = look.painted() ? look.second() : Glow.MAGENTA;
        mid = look.painted() ? Glow.mix(one, two, 0.5F) : Glow.VIOLET;
    }

    static int color(int which) {
        return which == 0 ? one : which == 1 ? two : mid;
    }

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
        ArmorLook look = ArmorLook.of(entity);
        colors(look);
        VertexConsumer shine = buffers.getBuffer(ArmorShine.ARMOR.type(plain, look));
        int paint = plain ? OverlayTexture.NO_OVERLAY : ArmorShine.paint(look);
        int foil = 0;
        int state = ArmorShine.state(plain, powered, surge, detail > 0);
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            HumanoidModel<LivingEntity> model = ArmorClient.model(slot, distance > FARAWAY);
            if (model == null || ArmorSuit.worn(entity, slot).isEmpty()) {
                continue;
            }
            pose(model);
            model.renderToBuffer(pose, shine, plain ? LightTexture.FULL_BRIGHT : light, paint, plain ? ArmorShine.tint(state, look) : state);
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
            if (look.aura() != ArmorLook.NONE) {
                aura(pose, out, time, surge, whole);
            }
            switch (look.aura()) {
                case 0 -> {
                    if (whole || look != ArmorLook.DEFAULT) {
                        circles(pose, out, time, surge, entity.onGround());
                    }
                }
                case 1 -> flames(pose, out, time, surge);
                case 2 -> saturn(pose, out, time, surge);
                case 3 -> cluster(pose, out, time, surge);
                case 4 -> storm(pose, out, time, entity.getId());
                default -> { }
            }
            if (whole) {
                arcs(pose, out, time, surge, entity.getId());
            }
        }
        List<ArmorSky> skies = List.copyOf(ArmorSky.all(entity));
        if (!skies.isEmpty()) {
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            figure(pose, out, skies, time, detail);
            pose.popPose();
        }
        if (!chest.isEmpty()) {
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            halo(pose, out, entity, time, skies.isEmpty() ? detail : Math.min(1, detail));
            float open = look.wings() == ArmorLook.NONE ? 0 : preview ? 1 : open(entity, chest, age, look.always());
            if (open > 0.01F) {
                wing(pose, out, open, time, 1, detail, look.wings());
                wing(pose, out, open, time, -1, detail, look.wings());
            }
            pose.popPose();
            if (open > 0.5F) {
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
            Glow.dot(pose, out, 0, -0.2F, -0.36F, 0.42F, one, 0.30F + 0.06F * Mth.sin(time * 0.11F) + surge * 0.3F);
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
            Glow.dot(pose, out, 0, 0.09F, -0.26F, 0.3F, two, 0.45F + 0.25F * beat + surge * 0.3F);
            if (detail == 2) {
                Glow.flare(pose, out, 0, 0.09F, -0.27F, 0.26F + 0.12F * beat + surge * 0.5F, time * 0.02F, two, 0.55F + 0.35F * beat);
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
            int color = gem[4] > 0 ? two : one;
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
        Glow.ball(pose, out, 1.35F, mid, 0.20F + 0.04F * Mth.sin(time * 0.08F) + surge * 0.3F);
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
            int color = i % 3 == 0 ? two : i % 3 == 1 ? one : mid;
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
            Glow.seal(pose, out, 0.95F + surge * 0.5F, 0.42F + 0.06F * Mth.sin(time * 0.1F) + surge * 0.5F, time * 0.012F, one, two, mid);
            pose.popPose();
        }
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.translate(0, 0.55F, 0);
            pose.mulPose(Axis.YP.rotation(time * (i == 0 ? 0.018F : -0.014F) + i));
            pose.mulPose(Axis.XP.rotation(i == 0 ? 0.42F : -0.5F));
            float radius = 0.92F + i * 0.12F;
            float spin = time * 0.07F;
            Glow.ring(pose, out, radius, 0.05F, i == 0 ? one : two, 0.5F + surge * 0.4F, spin, 0.85F);
            Glow.flare(pose, out, Mth.cos(spin) * radius, 0, Mth.sin(spin) * radius, 0.17F, 0, i == 0 ? one : two, 0.9F);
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
                Glow.bolt(pose, out, one, side * 0.47F, -0.32F, 0, side * 0.29F, -0.74F, -0.06F, 0.09F, 0.022F, 0.9F, seed + side, step, 5);
                Glow.bolt(pose, out, two, side * 0.55F, -0.24F, 0.12F, side * 0.52F, 0.62F, 0.05F, 0.13F, 0.018F, 0.7F, seed + side * 5, step, 7);
            }
        }
    }

    /** Línguas de fogo frio que sobem do chão em volta do corpo. */
    private static void flames(PoseStack pose, VertexConsumer out, float time, float surge) {
        Glow.look(pose);
        for (int i = 0; i < 30; i++) {
            float life = Mth.frac(time * 0.026F + i * 0.7548F);
            float angle = i * 2.399F + Mth.sin(time * 0.05F + i) * 0.25F;
            float radius = 0.80F - life * 0.22F + 0.10F * Glow.noise(i * 9 + 1);
            float x = Mth.cos(angle) * radius;
            float z = Mth.sin(angle) * radius;
            float y = 1.48F - life * 1.5F;
            float bend = Mth.sin(time * 0.3F + i * 1.9F) * 0.09F;
            float alpha = Mth.sin(life * Mth.PI) * (0.75F + surge * 0.25F);
            float high = 0.5F + 0.3F * (1 - life);
            Glow.line(pose, out, i % 3 == 0 ? two : i % 3 == 1 ? one : mid, x, y, z, 0.20F * (1 - life * 0.5F), alpha, x + bend, y - high, z + bend, 0.004F, 0);
            Glow.line(pose, out, Glow.WHITE, x, y, z, 0.05F * (1 - life * 0.5F), alpha * 0.9F, x + bend, y - high * 0.6F, z + bend, 0.004F, 0);
        }
    }

    /** Anéis largos e inclinados na cintura, como os de Saturno, com luas pequenas correndo neles. */
    private static void saturn(PoseStack pose, VertexConsumer out, float time, float surge) {
        pose.pushPose();
        pose.translate(0, 0.62F, 0);
        pose.mulPose(Axis.ZP.rotation(0.34F));
        pose.mulPose(Axis.XP.rotation(0.14F * Mth.sin(time * 0.03F)));
        Glow.disk(pose, out, 0.80F, 0.98F, one, 0.10F, 0.42F + surge * 0.3F);
        Glow.disk(pose, out, 1.02F, 1.12F, mid, 0.40F, 0.16F);
        Glow.disk(pose, out, 1.16F, 1.40F, two, 0.38F + surge * 0.3F, 0.02F);
        Glow.ring(pose, out, 1.0F, 0.02F, Glow.WHITE, 0.8F, time * 0.04F, 0.3F);
        for (int i = 0; i < 3; i++) {
            float angle = time * (0.05F - i * 0.011F) + i * 2.1F;
            float radius = 0.9F + i * 0.2F;
            Glow.flare(pose, out, Mth.cos(angle) * radius, 0, Mth.sin(angle) * radius, 0.13F, 0, i == 1 ? two : one, 0.95F);
        }
        pose.popPose();
    }

    /** Um aglomerado: estrelas que passeiam em volta e se ligam às vizinhas. */
    private static void cluster(PoseStack pose, VertexConsumer out, float time, float surge) {
        Glow.look(pose);
        float[] before = null;
        float[] first = null;
        for (int i = 0; i <= 11; i++) {
            float[] star;
            if (i == 11) {
                star = first;
            } else {
                float angle = i * Mth.TWO_PI * 4 / 11 + time * 0.012F;
                float radius = 0.86F + 0.12F * Mth.sin(time * 0.04F + i * 2.2F);
                star = new float[] {Mth.cos(angle) * radius, 0.62F + 0.82F * Mth.sin(i * 1.7F + time * 0.017F), Mth.sin(angle) * radius};
            }
            int color = i % 2 == 0 ? one : two;
            if (before != null) {
                Glow.line(pose, out, mid, before[0], before[1], before[2], 0.012F, 0.5F + surge * 0.4F, star[0], star[1], star[2], 0.012F, 0.5F + surge * 0.4F);
            } else {
                first = star;
            }
            if (i < 11) {
                float pulse = 0.7F + 0.3F * Mth.sin(time * 0.17F + i * 1.3F);
                Glow.spark(pose, out, star[0], star[1], star[2], 0.03F, Glow.WHITE, pulse);
                Glow.dot(pose, out, star[0], star[1], star[2], 0.15F, color, pulse);
            }
            before = star;
        }
    }

    /** Relâmpagos que andam em volta, do chão até os ombros. */
    private static void storm(PoseStack pose, VertexConsumer out, float time, int seed) {
        int step = (int) (time * 0.4F);
        Glow.look(pose);
        for (int i = 0; i < 5; i++) {
            float a = Glow.noise(seed + i * 17 + step / 3 * 7) * Mth.PI + i * 1.26F;
            float b = a + 0.7F + 0.4F * Glow.noise(i * 5 + step / 3);
            if (Glow.noise(i * 29 + step / 3 * 3) > -0.4F) {
                Glow.bolt(pose, out, i % 2 == 0 ? one : two, Mth.cos(a) * 0.72F, 1.42F, Mth.sin(a) * 0.72F, Mth.cos(b) * 0.66F, -0.1F, Mth.sin(b) * 0.66F, 0.17F, 0.026F, 0.95F, seed + i, step, 8);
            }
        }
        pose.pushPose();
        pose.translate(0, 1.47F, 0);
        Glow.ring(pose, out, 0.74F, 0.05F, mid, 0.55F, time * 0.2F, 0.6F);
        pose.popPose();
    }

    /** A constelação acordada, desenhada atrás do corpo. Com mais de uma, elas se revezam. */
    private static void figure(PoseStack pose, VertexConsumer out, List<ArmorSky> skies, float time, int detail) {
        float turn = time / 140F;
        ArmorSky sky = skies.get((int) turn % skies.size());
        float part = Mth.frac(turn);
        float alpha = skies.size() == 1 ? 1 : Mth.clamp(Math.min(part, 1 - part) * 9, 0, 1);
        pose.pushPose();
        pose.translate(0, -0.34F + 0.04F * Mth.sin(time * 0.06F), 0.55F);
        Glow.look(pose);
        figure(pose, out, sky, time, 2.35F, alpha, detail);
        pose.popPose();
    }

    /** As estrelas e as linhas de uma constelação, em pé, com {@code size} blocos de lado. */
    static void figure(PoseStack pose, VertexConsumer out, ArmorSky sky, float time, float size, float alpha, int detail) {
        float unit = size / ArmorSky.SIZE;
        float middle = ArmorSky.SIZE / 2F;
        for (int line = 0; line < sky.lines(); line++) {
            float x0 = (sky.x(sky.from(line)) - middle) * unit;
            float y0 = (sky.y(sky.from(line)) - middle) * unit;
            float x1 = (sky.x(sky.to(line)) - middle) * unit;
            float y1 = (sky.y(sky.to(line)) - middle) * unit;
            if (detail > 0) {
                Glow.line(pose, out, sky.color(), x0, y0, 0, 0.034F * size, alpha * 0.22F, x1, y1, 0, 0.034F * size, alpha * 0.22F);
            }
            Glow.line(pose, out, sky.color(), x0, y0, 0, 0.010F * size, alpha * 0.85F, x1, y1, 0, 0.010F * size, alpha * 0.85F);
        }
        for (int star = 0; star < sky.stars(); star++) {
            float x = (sky.x(star) - middle) * unit;
            float y = (sky.y(star) - middle) * unit;
            float pulse = 0.7F + 0.3F * Mth.sin(time * 0.14F + star * 1.7F);
            Glow.spark(pose, out, x, y, 0, 0.018F * size, Glow.WHITE, alpha * pulse);
            if (detail > 0) {
                Glow.dot(pose, out, x, y, 0, 0.075F * size, sky.color(), alpha * pulse * 0.8F);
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
        Glow.ring(pose, out, 0.36F, 0.05F, one, 0.45F, time * 0.05F, 0.5F);
        pose.popPose();
        Glow.look(pose);
        if (detail == 2) {
            // Raios de sol atrás do aro, um comprido e um curto.
            for (int i = 0; i < 16; i++) {
                float angle = Mth.TWO_PI * i / 16 - time * 0.008F;
                float far = i % 2 == 0 ? 0.62F + 0.05F * Mth.sin(time * 0.1F + i) : 0.5F;
                int color = i % 4 == 0 ? two : i % 2 == 0 ? one : mid;
                Glow.line(pose, out, color, Mth.cos(angle) * 0.39F, Mth.sin(angle) * 0.39F, 0, 0.026F, 0.75F, Mth.cos(angle) * far, Mth.sin(angle) * far, 0, 0.004F, 0.1F);
            }
            Glow.ball(pose, out, 0.42F, mid, 0.35F);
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

    private float open(T entity, ItemStack chest, float age, boolean always) {
        boolean flight = ArmorSuit.level(chest, ArmorModule.FLIGHT) > 0;
        if (!flight && !always) {
            wings.remove(entity);
            return 0;
        }
        Wings state = wings.computeIfAbsent(entity, key -> new Wings());
        if (state.tick != entity.tickCount) {
            state.tick = entity.tickCount;
            state.air = entity.onGround() || entity.isInWater() || entity.isPassenger() || entity.isFallFlying() ? 0 : state.air + 1;
            // De outro jogador só se sabe que está no ar.
            boolean flying = flight && (entity instanceof Player player && player.isLocalPlayer() ? player.getAbilities().flying : state.air > AIRBORNE);
            state.last = state.open;
            // No chão, quem quis as asas sempre à mostra fica com elas a meio.
            float rest = always ? 0.45F : 0;
            state.open = flying ? Math.min(1, state.open + 0.12F) : state.open > rest ? Math.max(rest, state.open - 0.16F) : Math.min(rest, state.open + 0.08F);
        }
        return Mth.lerp(age - entity.tickCount, state.last, state.open);
    }

    /** Asa de constelação: estrelas ligadas por fios de luz, com um véu entre eles. De perto há uma segunda, menor, embaixo. */
    private static void wing(PoseStack pose, VertexConsumer out, float open, float time, int side, int detail, int style) {
        float ease = open * open * (3 - 2 * open);
        float flap = Mth.sin(time * 0.18F) * 0.16F * ease;
        for (int pair = 0; pair < (style == SERAPH ? 3 : detail > 0 ? 2 : 1); pair++) {
            float beat = pair == 0 ? flap : Mth.sin(time * 0.18F - 0.7F) * 0.2F * ease;
            pose.pushPose();
            pose.translate(0.12F * side, pair == 0 ? 0.14F : pair == 1 ? 0.34F : 0.02F, 0.2F);
            // Fechada, dobra para trás. Aberta, bate devagar.
            pose.mulPose(Axis.YP.rotation(-side * (0.18F + pair * 0.16F + (1 - ease) * 1.25F + beat)));
            pose.mulPose(Axis.ZP.rotation(-side * (beat * 0.6F - (1 - ease) * 0.5F - (pair == 2 ? -0.62F : pair * 0.85F))));
            float size = (0.35F + 0.65F * ease) * (pair == 0 ? 1.28F : style == SERAPH ? 1.05F : 0.72F);
            pose.scale(size, size, size);
            Glow.look(pose);
            feathers(pose, out, ease, time, side, pair, detail, SHAPES[style], RIBS[style]);
            pose.popPose();
        }
    }

    /** Perto do corpo a asa é mais fraca, para não cobrir os braços. */
    private static float outer(float[] point) {
        return Mth.clamp(0.35F + point[0] * 0.8F, 0.35F, 1);
    }

    private static void feathers(PoseStack pose, VertexConsumer out, float ease, float time, int side, int pair, int detail, float[][] shape, int[][] ribs) {
        int near = pair == 0 ? one : mid;
        for (int i = 0; i < shape.length; i++) {
            float[] a = shape[i];
            float[] b = shape[(i + 1) % shape.length];
            int color = Glow.mix(near, two, a[0] / 1.5F);
            // Uma onda de luz corre da raiz para a ponta.
            float run = Mth.sin(time * 0.22F - i * 0.8F);
            float bright = ease * (0.75F + 0.25F * run);
            if (detail > 0) {
                Glow.line(pose, out, color, a[0] * side, a[1], a[2], 0.08F, bright * 0.3F * outer(a), b[0] * side, b[1], b[2], 0.08F, bright * 0.3F * outer(b));
                Glow.line(pose, out, Glow.WHITE, a[0] * side, a[1], a[2], 0.012F, bright * outer(a), b[0] * side, b[1], b[2], 0.012F, bright * outer(b));
            }
            Glow.line(pose, out, color, a[0] * side, a[1], a[2], 0.028F, bright * outer(a), b[0] * side, b[1], b[2], 0.028F, bright * outer(b));
        }
        for (int[] feather : ribs) {
            float[] a = shape[feather[0]];
            float[] b = shape[feather[1]];
            Glow.line(pose, out, mid, a[0] * side, a[1], a[2], 0.034F, ease * 0.7F, b[0] * side, b[1], b[2], 0.014F, ease * 0.9F);
            // O véu: um triângulo fraco entre a pena e a raiz.
            Glow.veil(pose, out, Glow.mix(near, two, a[0] / 1.6F), side, shape[0], a, b, ease * (0.13F + 0.04F * Mth.sin(time * 0.1F + feather[0])));
        }
        for (int i = 1; i < shape.length; i++) {
            float[] star = shape[i];
            float pulse = 0.7F + 0.3F * Mth.sin(time * 0.2F + i * 2.1F + side);
            int color = Glow.mix(near, two, star[0] / 1.5F);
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
                float[] from = shape[1 + i % (shape.length - 1)];
                float x = from[0] * side * (0.75F + 0.25F * Glow.noise(i * 5 + (int) (time * 0.021F + i * 0.377F)));
                Glow.spark(pose, out, x, from[1] + life * 0.9F, from[2] + life * 0.35F, 0.016F * (1 - life * 0.5F), i % 2 == 0 ? Glow.WHITE : one, ease * (1 - life));
            }
        }
    }

    /** Chama fria embaixo de cada pé. */
    private static void jet(ModelPart leg, PoseStack pose, VertexConsumer out, float open, float time) {
        pose.pushPose();
        leg.translateAndRotate(pose);
        Glow.look(pose);
        float length = 0.3F + 0.08F * Mth.sin(time * 1.3F);
        Glow.line(pose, out, one, 0, 0.76F, 0, 0.16F, open * 0.85F, 0, 0.76F + length * 1.7F, 0, 0.01F, 0);
        Glow.line(pose, out, Glow.WHITE, 0, 0.76F, 0, 0.055F, open, 0, 0.76F + length, 0, 0.01F, 0);
        pose.popPose();
    }

    /** O golpe acende uma bolha de luz em volta. */
    private static void shield(PoseStack pose, VertexConsumer out, float left, float time) {
        float alpha = Mth.clamp(left, 0, 1);
        pose.pushPose();
        pose.translate(0, 0.55F, 0);
        Glow.rim(pose, out, 0.85F, 1.15F, one, 0, alpha * 0.55F);
        Glow.rim(pose, out, 1.15F, 1.22F, Glow.WHITE, alpha * 0.8F, 0);
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(time * 0.05F + i * Mth.TWO_PI / 3));
            pose.mulPose(Axis.XP.rotation(1.1F));
            Glow.ring(pose, out, 1.12F, 0.05F, i == 0 ? one : i == 1 ? two : mid, alpha * 0.6F, time * 0.3F, 0.6F);
            pose.popPose();
        }
        pose.popPose();
    }
}

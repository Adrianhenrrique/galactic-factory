package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** A placa se inclina para a estrela-guia; as estrelas das células cintilam e uma varredura de luz passa por elas. */
final class StellarPanelFx implements MachineFx {
    private static final float PX = Fx.PX;
    /** Uma volta inteira no relógio dos geradores: velocidades são múltiplos inteiros disto. */
    private static final double LAP = Math.PI * 2 / 7200;
    /** Mais que isto e a placa encosta na base. */
    private static final float TILT = 8;
    /** Altura do eixo da placa e da luz sobre as células, em pixels. */
    private static final float PIVOT = 4.3F;
    private static final float GLASS = 6.4F;
    private static final float CELL = 4.35F;
    /** Metade da área das células e da largura da varredura, em pixels. */
    private static final float EDGE = 6.5F;
    private static final float BAND = 2.5F;

    @Override
    public List<String> parts() {
        return List.of("", "far");
    }

    @Override
    public void render(Frame f) {
        Level level = f.be().getLevel();
        if (level == null) {
            return;
        }
        PoseStack pose = f.pose();
        float power = f.power();
        pose.pushPose();
        pose.translate(0, PIVOT * PX, 0);
        Fx.aim(pose, Fx.starDirection(level, f.partialTick(), TILT));
        pose.pushPose();
        pose.translate(0, -PIVOT * PX, 0);
        f.centered(f.detail() <= 0 ? "far" : "");
        pose.popPose();
        if (power <= 0 || f.detail() <= 0) {
            pose.popPose();
            return;
        }
        VertexConsumer out = f.glow();
        pose.translate(0, (GLASS - PIVOT) * PX, 0);
        float pulse = 0.5F + 0.5F * f.sin(LAP * 90, 0);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(90));
        Neon.halo(pose, out, -1.4F * PX, -1.4F * PX, 1.4F * PX, 1.4F * PX, 2 * PX, Neon.CYAN, (0.12F + 0.13F * pulse) * power);
        pose.popPose();
        if (f.detail() > 0) {
            flare(pose, out, 0, 0, (3 + pulse) * PX, Neon.WHITE, 0.35F * power);
            sweep(pose, out, (float) (f.clock() % 120), power);
        }
        if (f.detail() == 2) {
            for (int i = 0; i < 9; i++) {
                if (i == 4) {
                    continue;
                }
                float w = Math.max(0, f.sin(LAP * (60 + i * 7), i * 2.4));
                flare(pose, out, (i % 3 - 1) * CELL * PX, (i / 3 - 1) * CELL * PX, (1 + 1.2F * w) * PX,
                        i == 2 || i == 6 ? Neon.MAGENTA : Neon.CYAN, (0.15F + 0.6F * w) * power);
            }
        }
        pose.popPose();
        if (f.detail() > 0) {
            // Filetes de baixo, que não se inclinam.
            for (int i = 0; i < 4; i++) {
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(90 * i));
                if (!Neon.hidden(pose, 0.3F)) {
                    pose.translate(0, 2.65F * PX, 5.85F * PX);
                    Neon.halo(pose, out, -4.5F * PX, -0.3F * PX, 4.5F * PX, 0.3F * PX, 1.1F * PX, Neon.VIOLET, 0.35F * power);
                }
                pose.popPose();
            }
        }
    }

    /** Estrela de quatro pontas deitada na placa. */
    private static void flare(PoseStack pose, VertexConsumer out, float x, float z, float radius, int color, float alpha) {
        float waist = radius * 0.22F;
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI;
            float left = a - Mth.PI / 4;
            float right = a + Mth.PI / 4;
            Neon.quad(pose, out, color, x, 0, z, alpha,
                    x + Mth.cos(left) * waist, 0, z + Mth.sin(left) * waist, alpha * 0.6F,
                    x + Mth.cos(a) * radius, 0, z + Mth.sin(a) * radius, 0,
                    x + Mth.cos(right) * waist, 0, z + Mth.sin(right) * waist, alpha * 0.6F);
        }
    }

    /** Varredura inclinada: seis faixas em Z, cada uma cortada na borda da placa. Passa em 60 ticks e descansa outros 60. */
    private static void sweep(PoseStack pose, VertexConsumer out, float time, float power) {
        float center = (time / 60 * 2 - 1) * 14;
        if (center > 14) {
            return;
        }
        for (int k = 0; k < 6; k++) {
            float z0 = -EDGE + k * EDGE / 3;
            float z1 = z0 + EDGE / 3;
            float c0 = center + z0 * 0.5F;
            float c1 = center + z1 * 0.5F;
            float m0 = Mth.clamp(c0, -EDGE, EDGE);
            float m1 = Mth.clamp(c1, -EDGE, EDGE);
            for (int way = -1; way <= 1; way += 2) {
                float e0 = Mth.clamp(c0 + way * BAND, -EDGE, EDGE);
                float e1 = Mth.clamp(c1 + way * BAND, -EDGE, EDGE);
                Neon.quad(pose, out, Neon.CYAN, m0 * PX, 0, z0 * PX, shine(m0 - c0) * power, m1 * PX, 0, z1 * PX, shine(m1 - c1) * power,
                        e1 * PX, 0, z1 * PX, shine(e1 - c1) * power, e0 * PX, 0, z0 * PX, shine(e0 - c0) * power);
            }
        }
    }

    private static float shine(float distance) {
        return 0.5F * Math.max(0, 1 - Math.abs(distance) / BAND);
    }
}

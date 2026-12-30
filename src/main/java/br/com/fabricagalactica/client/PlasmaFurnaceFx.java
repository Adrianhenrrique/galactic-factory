package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.util.Mth;

/** Duas chaminés de plasma com línguas que tremem, brasas subindo e a luz da boca derramando no chão. */
final class PlasmaFurnaceFx implements MachineFx {
    private static final float PX = Fx.PX;
    private static final int BLUE = 0x3F7BFF;
    private static final int LILAC = 0x9A6BFF;
    private static final int PURPLE = 0xB03CFF;
    /** Meia diagonal: os dois planos de cada língua ficam cruzados a 45 graus da frente. */
    private static final float DIAGONAL = 0.7071F;
    /** Grelhas do tampo: canto oeste em pixels e cor. */
    private static final float[] BAR_X = {2.4F, 4.8F, 7.2F, 9.6F, 12};
    private static final int[] BAR_COLOR = {Neon.ORANGE, Neon.MAGENTA, Neon.CYAN, Neon.MAGENTA, Neon.ORANGE};

    @Override
    public List<String> parts() {
        return List.of();
    }

    @Override
    public void render(Frame f) {
        float power = f.power();
        if (power <= 0 || f.detail() == Neon.FAR) {
            return;
        }
        PoseStack pose = f.pose();
        VertexConsumer out = f.glow();
        flame(f, out, 4 * PX, 3 * PX, 0, BLUE, LILAC);
        flame(f, out, -4 * PX, 3 * PX, 2.1F, PURPLE, Neon.MAGENTA);
        if (f.detail() <= 0) {
            return;
        }
        Neon.chassis(pose, out, 12, Neon.VIOLET, Neon.MAGENTA, Neon.VIOLET, power);
        mouth(f, out);
        bars(f, out);
    }

    private static void flame(Frame f, VertexConsumer out, float cx, float cz, float phase, int outer, int inner) {
        PoseStack pose = f.pose();
        float power = f.power();
        float y = 13.7F * PX;
        float beat = 0.85F + 0.15F * f.sin(0.9, phase);
        pose.pushPose();
        pose.translate(cx, 0, cz);
        Neon.column(pose, out, 1.5F * PX, 1.9F * PX, y, 21 * PX, outer, 0.55F * power * beat, 0);
        if (f.detail() > 0) {
            Neon.column(pose, out, 1.1F * PX, 0.8F * PX, 17 * PX, 25 * PX, outer, 0.28F * power * beat, 0);
            pose.translate(0, 19.5F * PX, 0);
            Neon.orb(pose, out, 0.42F, outer, 0.36F * power * beat);
        }
        pose.popPose();

        tongue(f, out, cx, y, cz, 2.1F * PX, 11 * PX * power, 0.9F * PX, phase, inner, 0.6F * power, 0.4F);
        tongue(f, out, cx, y, cz, 1.6F * PX, 7.5F * PX * power, 0.6F * PX, phase + 1.3F, Neon.WHITE, power, 0.12F);
        if (f.detail() <= 0) {
            return;
        }
        // Línguas menores nos quatro cantos.
        for (int i = 0; i < 4; i++) {
            float x = cx + (i == 1 || i == 2 ? 1.1F : -1.1F) * PX;
            float z = cz + (i > 1 ? 1.1F : -1.1F) * PX;
            tongue(f, out, x, y, z, 0.8F * PX, (6 + 1.5F * (i % 3)) * PX * power, 0.8F * PX, phase + i * 1.9F,
                    i % 2 == 1 ? outer : inner, 0.6F * power, 0.5F);
        }
        for (int i = 0; i < 5; i++) {
            float t = (float) Mth.frac(f.clock() / (26 + i * 5) + i * 0.37 + phase * 0.1);
            float far = 1.8F * (0.5F + t);
            Neon.spark(pose, out, cx + (Mth.sin(i * 2.4F) * far + 0.5F * f.sin(0.2, i)) * PX, (15.5F + 9 * t) * PX,
                    cz + Mth.cos(i * 2.4F) * far * PX, (0.2F - 0.1F * t) * PX, i % 2 == 1 ? Neon.WHITE : inner, power * (1 - t));
        }
    }

    /** Língua de fogo: dois planos cruzados que afinam na ponta e balançam mais quanto mais alto. {@code edge}: quanto da luz chega à beirada. */
    private static void tongue(Frame f, VertexConsumer out, float cx, float y, float cz, float width, float height, float lean,
                               float phase, int color, float alpha, float edge) {
        PoseStack pose = f.pose();
        int steps = f.detail() == 2 ? 5 : f.detail() == 1 ? 3 : 2;
        float h = height * (0.8F + 0.16F * f.sin(0.63, phase) + 0.1F * f.sin(1.7, phase * 2.3));
        float x0 = cx;
        float z0 = cz;
        float y0 = y;
        float w0 = 0;
        float a0 = 0;
        for (int j = 0; j <= steps; j++) {
            float t = (float) j / steps;
            float x1 = cx + lean * t * f.sin(0.42, phase - t * 2.6);
            float z1 = cz + lean * t * f.sin(0.37, phase * 1.7 - t * 2.6);
            float y1 = y + h * t;
            float w1 = width * (1 - t) * (0.75F + 1.5F * t) * DIAGONAL;
            float a1 = alpha * (1 - 0.75F * t * t);
            if (j > 0) {
                for (int plane = -1; plane <= 1; plane += 2) {
                    for (int way = -1; way <= 1; way += 2) {
                        float dx = way;
                        float dz = plane * way;
                        Neon.quad(pose, out, color, x0, y0, z0, a0, x1, y1, z1, a1,
                                x1 + dx * w1, y1, z1 + dz * w1, a1 * edge, x0 + dx * w0, y0, z0 + dz * w0, a0 * edge);
                    }
                }
            }
            x0 = x1;
            y0 = y1;
            z0 = z1;
            w0 = w1;
            a0 = a1;
        }
    }

    /** Clarão na boca, poça de luz no chão da frente e brasas que escapam. */
    private static void mouth(Frame f, VertexConsumer out) {
        PoseStack pose = f.pose();
        float power = f.power();
        float glow = power * (0.8F + 0.12F * f.sin(0.8, 0) + 0.08F * f.sin(2.1, 1));
        pose.pushPose();
        pose.translate(0, 0, -8.03F * PX);
        Neon.halo(pose, out, -4 * PX, 3.4F * PX, 4 * PX, 9 * PX, 2.4F * PX, Neon.ORANGE, 0.1F * glow);
        pose.popPose();

        float y = 0.3F * PX;
        float z = -8 * PX;
        for (int way = -1; way <= 1; way += 2) {
            float w = way * PX;
            Neon.quad(pose, out, Neon.ORANGE, 0, y, z, 0.55F * glow, 3.5F * w, y, z, 0.4F * glow,
                    4 * w, y, z - 7 * PX, 0, 0, y, z - 7.5F * PX, 0);
            Neon.quad(pose, out, Neon.ORANGE, 3.5F * w, y, z, 0.4F * glow, 7.5F * w, y, z, 0,
                    6.5F * w, y, z - 4 * PX, 0, 4 * w, y, z - 7 * PX, 0);
        }
        for (int i = 0; i < 3; i++) {
            float t = (float) Mth.frac(f.clock() / (34 + i * 7) + i * 0.41);
            Neon.spark(pose, out, (3 * Mth.sin(i * 2.1F + 1) + 0.7F * f.sin(0.17, i * 2)) * PX, (4 + 9 * t) * PX, (-8.4F - 2.2F * t) * PX,
                    (0.3F - 0.15F * t) * PX, i % 2 == 1 ? Neon.GOLD : Neon.ORANGE, power * (1 - t));
        }
    }

    /** Um pulso de luz percorre as grelhas do tampo. */
    private static void bars(Frame f, VertexConsumer out) {
        PoseStack pose = f.pose();
        float y = 12.75F * PX;
        float z0 = -5.2F * PX;
        float z1 = -1.4F * PX;
        for (int i = 0; i < BAR_X.length; i++) {
            float a = f.power() * (0.3F + 0.25F * f.sin(0.25, -i * 0.9));
            float x = (BAR_X[i] + 0.8F - 8) * PX;
            for (int way = -1; way <= 1; way += 2) {
                float side = x + way * 1.4F * PX;
                Neon.quad(pose, out, BAR_COLOR[i], x, y, z0, a, x, y, z1, a, side, y, z1, 0, side, y, z0, 0);
            }
        }
    }
}

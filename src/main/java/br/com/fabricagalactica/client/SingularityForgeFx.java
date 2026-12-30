package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.util.Mth;

/** Buraco negro preso na gaiola: disco de acreção em espiral, matéria caindo e quatro raios que saem das vigas. */
final class SingularityForgeFx implements MachineFx {
    private static final float PX = Fx.PX;
    /** Altura do centro do buraco negro, em pixels. */
    private static final float CORE = 13;
    private static final float RADIUS = 1.8F * PX;
    /** Braços do disco: ângulo = -WIND * ln(r / 2,4). */
    private static final double WIND = 2.6;
    private static final int ARMS = 3;
    private static final int STEPS = 14;
    private static final float[] ARM_R = new float[STEPS + 1];
    private static final float[] ARM_COS = new float[ARMS * (STEPS + 1)];
    private static final float[] ARM_SIN = new float[ARMS * (STEPS + 1)];
    /** Contorno do anel de baixo: 9,5 px de frente e mais folga nas quinas, para passar por fora das colunas. */
    private static final int SIDES = 48;
    private static final float[] RING_R = new float[SIDES + 1];
    private static final float[] RING_X = new float[SIDES + 1];
    private static final float[] RING_Z = new float[SIDES + 1];
    private static final int RIM = 24;

    static {
        for (int j = 0; j <= STEPS; j++) {
            double r = 2.4 + 3.5 * j / STEPS;
            ARM_R[j] = (float) (r * PX);
            for (int arm = 0; arm < ARMS; arm++) {
                double a = Math.PI * 2 * arm / ARMS - WIND * Math.log(r / 2.4);
                ARM_COS[arm * (STEPS + 1) + j] = (float) Math.cos(a);
                ARM_SIN[arm * (STEPS + 1) + j] = (float) Math.sin(a);
            }
        }
        for (int i = 0; i <= SIDES; i++) {
            double a = Math.PI * 2 * i / SIDES;
            double c = Math.cos(a);
            double s = Math.sin(a);
            double r = 9.5 / Math.pow(Math.pow(Math.abs(c), 5) + Math.pow(Math.abs(s), 5), 0.2) * PX;
            RING_R[i] = (float) r;
            RING_X[i] = (float) (c * r);
            RING_Z[i] = (float) (s * r);
        }
    }

    @Override
    public List<String> parts() {
        return List.of("", "disk");
    }

    @Override
    public void render(Frame f) {
        PoseStack pose = f.pose();
        float power = f.power();
        int detail = f.detail();
        pose.pushPose();
        pose.translate(0, (CORE + 0.25F * f.sin(0.06, 0) * power) * PX, 0);

        // O núcleo é uma peça opaca: a luz fica por fora e ele continua preto.
        float size = 1 + 0.04F * power * f.sin(0.15, 0);
        pose.pushPose();
        pose.scale(size, size, size);
        pose.translate(0, -CORE * PX, 0);
        f.centered("");
        pose.popPose();

        pose.pushPose();
        tilt(f);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(-f.turn(0.07)));
        pose.pushPose();
        pose.translate(0, -CORE * PX, 0);
        f.centered("disk");
        pose.popPose();
        if (power <= 0) {
            pose.popPose();
            pose.popPose();
            pose.popPose();
            return;
        }
        if (detail == Neon.FAR) {
            pose.popPose();
            pose.popPose();
            pose.popPose();
            return;
        }
        VertexConsumer out = f.glow();
        arms(f, out, power);
        pose.popPose();
        if (detail > 0) {
            Neon.ring(pose, out, 2.45F * PX, 0.8F * PX, Neon.MAGENTA, 0.7F * power, f.turn(0.21), 0.6F, 1);
            falling(f, out, detail == 2 ? 1 : 3, power);
        }
        pose.popPose();

        horizon(pose, out, detail <= 0 ? 4 : detail == 1 ? 2 : 1, 0.9F * power);
        if (detail > 0) {
            Neon.orb(pose, out, 0.5F, Neon.VIOLET, 0.4F * power);
        }
        if (detail == 2) {
            // Laço solto de energia, inclinado e fora do centro.
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(-f.turn(0.02)));
            pose.translate(1.6F * PX, 0.5F * PX, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(24));
            Neon.ring(pose, out, 4.1F * PX, 0.5F * PX, Neon.MAGENTA, 0.7F * power, f.turn(0.13), 0.9F, 1);
            pose.popPose();
        }
        pose.popPose();

        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(2));
        girdle(pose, out, detail == 2 ? 1 : detail == 1 ? 3 : 6, power, f.turn(0.09));
        pose.popPose();
        if (detail <= 0) {
            return;
        }
        Neon.column(pose, out, 1.6F * PX, 0.5F * PX, 7.15F * PX, (CORE - 1.6F) * PX, Neon.VIOLET, 0.4F * power, 0.1F * power);
        int step = (int) (f.clock() / 3 % 1024);
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(90 * i));
            arc(pose, out, detail == 2, i, step, (0.45F + 0.4F * f.sin(0.5, i * Math.PI / 2)) * power);
            // A viga de cima está atrás (-Z) e as colunas na frente (+Z): quem fica escondido nem é enviado.
            cage(pose, out, i, power);
            pose.popPose();
        }
    }

    private static void tilt(Frame f) {
        f.pose().mulPose(Axis.XP.rotationDegrees(-9 + 2 * f.sin(0.031, 0) * f.power()));
        f.pose().mulPose(Axis.ZP.rotationDegrees(9 + 2 * f.sin(0.023, 0) * f.power()));
    }

    /** Três braços espirais: claros por dentro, violeta e sumindo por fora, com ondas que correm para o centro. */
    private static void arms(Frame f, VertexConsumer out, float alpha) {
        PoseStack pose = f.pose();
        float y = 0.1F * PX;
        int skip = f.detail() < 2 ? 2 : 1;
        for (int arm = 0; arm < ARMS; arm++) {
            int base = arm * (STEPS + 1);
            for (int j = 0; j < STEPS; j += skip) {
                int e = j + skip;
                float f0 = 1 - (float) j / STEPS;
                float f1 = 1 - (float) e / STEPS;
                float p0 = alpha * f0 * (0.72F + 0.28F * f.sin(0.35, j * 0.9 + arm * 2));
                float p1 = alpha * f1 * (0.72F + 0.28F * f.sin(0.35, e * 0.9 + arm * 2));
                float c0 = ARM_COS[base + j];
                float s0 = ARM_SIN[base + j];
                float c1 = ARM_COS[base + e];
                float s1 = ARM_SIN[base + e];
                float r0 = ARM_R[j];
                float r1 = ARM_R[e];
                float w0 = (0.4F + 0.55F * f0) * PX;
                float w1 = (0.4F + 0.55F * f1) * PX;
                int color = j < 8 ? Neon.MAGENTA : Neon.VIOLET;
                for (int way = -1; way <= 1; way += 2) {
                    float o0 = r0 + way * w0;
                    float o1 = r1 + way * w1;
                    Neon.quad(pose, out, color, c0 * r0, y, s0 * r0, p0, c1 * r1, y, s1 * r1, p1,
                            c1 * o1, y, s1 * o1, 0, c0 * o0, y, s0 * o0, 0);
                }
                if (f.detail() <= 0) {
                    continue;
                }
                float k0 = w0 * 0.16F;
                float k1 = w1 * 0.16F;
                Neon.quad(pose, out, Neon.WHITE, c0 * (r0 - k0), y, s0 * (r0 - k0), p0, c1 * (r1 - k1), y, s1 * (r1 - k1), p1,
                        c1 * (r1 + k1), y, s1 * (r1 + k1), p1, c0 * (r0 + k0), y, s0 * (r0 + k0), p0);
            }
        }
    }

    /** Matéria que cai em espiral, cada vez mais rápida, com rastro. */
    private static void falling(Frame f, VertexConsumer out, int skip, float alpha) {
        PoseStack pose = f.pose();
        for (int i = 0; i < 9; i += skip) {
            float t = (float) ((f.clock() * 0.011 + i / 9.0) % 1);
            float r = (6.4F - 4.1F * t * t) * PX;
            float a = i * 2.4F + 7.5F * t * t;
            float p = alpha * Math.min(1, Math.min(5 * t, 6 * (1 - t)));
            float h = (0.3F - 0.14F * t) * PX;
            float y = 0.35F * PX + (1 - t) * 1.3F * PX * Mth.sin(i * 1.9F);
            float x = Mth.cos(a) * r;
            float z = Mth.sin(a) * r;
            Neon.spark(pose, out, x, y, z, h, i % 3 == 0 ? Neon.WHITE : Neon.MAGENTA, p);
            float back = 0.35F + 0.35F * t;
            float b = a - back;
            float m = a - 0.5F * back;
            float q = r + 0.35F * PX;
            float g = r + 0.15F * PX;
            Neon.quad(pose, out, Neon.MAGENTA, x, y - h, z, p * 0.8F, x, y + h, z, p * 0.8F,
                    Mth.cos(b) * q, y, Mth.sin(b) * q, 0, Mth.cos(m) * g, y - h * 0.5F, Mth.sin(m) * g, p * 0.4F);
        }
    }

    /** Fio claro no contorno do núcleo, sempre de frente para a câmera. A metade de dentro fica escondida atrás do preto. */
    private static void horizon(PoseStack pose, VertexConsumer out, int skip, float alpha) {
        pose.pushPose();
        Neon.faceCamera(pose);
        for (int i = 0; i < RIM; i += skip) {
            float a = Mth.TWO_PI * i / RIM;
            float b = Mth.TWO_PI * (i + skip) / RIM;
            float ca = Mth.cos(a) * RADIUS;
            float sa = Mth.sin(a) * RADIUS;
            float cb = Mth.cos(b) * RADIUS;
            float sb = Mth.sin(b) * RADIUS;
            band(pose, out, Neon.WHITE, ca, sa, cb, sb, 0.86F, 1.1F, alpha, alpha * 0.8F);
            band(pose, out, Neon.WHITE, ca, sa, cb, sb, 1.1F, 1.24F, alpha * 0.8F, 0);
            band(pose, out, Neon.MAGENTA, ca, sa, cb, sb, 0.95F, 1.75F, alpha * 0.8F, 0);
        }
        pose.popPose();
    }

    private static void band(PoseStack pose, VertexConsumer out, int color, float ca, float sa, float cb, float sb,
                             float r0, float r1, float a0, float a1) {
        Neon.quad(pose, out, color, ca * r0, sa * r0, 0, a0, cb * r0, sb * r0, 0, a0, cb * r1, sb * r1, 0, a1, ca * r1, sa * r1, 0, a1);
    }

    /** Anel violeta que contorna a parte de baixo da gaiola. */
    private static void girdle(PoseStack pose, VertexConsumer out, int skip, float alpha, float spin) {
        float y = 5 * PX;
        float w = 1.5F * PX;
        float k = w * 0.15F;
        for (int i = 0; i < SIDES; i += skip) {
            int e = i + skip;
            float pa = alpha * crest(Mth.TWO_PI * i / SIDES - spin);
            float pb = alpha * crest(Mth.TWO_PI * e / SIDES - spin - 1.0E-5F);
            float ax = RING_X[i];
            float az = RING_Z[i];
            float bx = RING_X[e];
            float bz = RING_Z[e];
            Neon.quad(pose, out, Neon.WHITE, ax, y - k, az, pa, bx, y - k, bz, pb, bx, y + k, bz, pb, ax, y + k, az, pa);
            if (skip > 3) {
                continue;
            }
            Neon.quad(pose, out, Neon.VIOLET, ax, y, az, pa, bx, y, bz, pb, bx, y - w, bz, 0, ax, y - w, az, 0);
            Neon.quad(pose, out, Neon.VIOLET, ax, y, az, pa, bx, y, bz, pb, bx, y + w, bz, 0, ax, y + w, az, 0);
            float o0 = 1 + w / RING_R[i];
            float o1 = 1 + w / RING_R[e];
            Neon.quad(pose, out, Neon.VIOLET, ax, y, az, pa * 0.7F, bx, y, bz, pb * 0.7F, bx * o1, y, bz * o1, 0, ax * o0, y, az * o0, 0);
        }
    }

    private static float crest(float angle) {
        float turn = Mth.positiveModulo(angle, Mth.TWO_PI) / Mth.TWO_PI;
        return 1 - 0.55F * (1 - turn * turn);
    }

    /** Raio torto do emissor da viga (em -Z) até a borda do núcleo. Muda de forma a cada três ticks. */
    private static void arc(PoseStack pose, VertexConsumer out, boolean close, int i, int step, float alpha) {
        float x0 = 0;
        float y0 = 14.7F * PX;
        float z0 = -5.3F * PX;
        for (int j = 1; j <= 5; j++) {
            float t = j / 5F;
            float bend = Mth.sin(Mth.PI * t) * 0.9F * PX;
            float x1 = noise(step * 7 + i * 31 + j * 3) * bend;
            float y1 = (14.7F + (CORE + 0.4F - 14.7F) * t) * PX + noise(step * 5 + i * 17 + j * 11) * bend;
            float z1 = (-5.3F + 3.7F * t) * PX;
            bolt(pose, out, Neon.MAGENTA, 0.34F * PX, alpha * 0.6F, x0, y0, z0, x1, y1, z1);
            if (close) {
                bolt(pose, out, Neon.WHITE, 0.1F * PX, alpha, x0, y0, z0, x1, y1, z1);
            }
            x0 = x1;
            y0 = y1;
            z0 = z1;
        }
    }

    private static void bolt(PoseStack pose, VertexConsumer out, int color, float w, float a,
                             float x0, float y0, float z0, float x1, float y1, float z1) {
        Neon.quad(pose, out, color, x0 - w, y0, z0, a, x0 + w, y0, z0, a, x1 + w, y1, z1, a, x1 - w, y1, z1, a);
        Neon.quad(pose, out, color, x0, y0 - w, z0, a, x0, y0 + w, z0, a, x1, y1 + w, z1, a, x1, y1 - w, z1, a);
    }

    /** Sorteio fixo de -1 a 1: o mesmo número dá sempre o mesmo valor. */
    private static float noise(int n) {
        double v = Math.sin(n * 12.9898) * 43758.547;
        return (float) ((v - Math.floor(v)) * 2 - 1);
    }

    /** Brilho dos filetes de um lado da gaiola: o de cima da viga e os das duas colunas. */
    private static void cage(PoseStack pose, VertexConsumer out, int face, float alpha) {
        pose.pushPose();
        pose.translate(0, 15.95F * PX, -6.75F * PX);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        Neon.halo(pose, out, -4.8F * PX, -0.2F * PX, 4.8F * PX, 0.2F * PX, 1.1F * PX, Neon.VIOLET, 0.5F * alpha);
        pose.popPose();
        if (Neon.hidden(pose, 0.35F)) {
            return;
        }
        pose.pushPose();
        pose.translate(0, 0, 8.05F * PX);
        for (int way = -1; way <= 1; way += 2) {
            float x = way * 6.75F * PX;
            Neon.halo(pose, out, x - 0.2F * PX, 2.8F * PX, x + 0.2F * PX, 13.2F * PX, 1.3F * PX,
                    face % 2 == 0 == way > 0 ? Neon.VIOLET : Neon.CYAN, 0.35F * alpha);
        }
        pose.popPose();
    }
}

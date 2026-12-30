package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** A luz neon do mod, para quem desenha de outros pacotes. Medidas em blocos. */
public final class Glow {
    public static final int WHITE = Neon.WHITE;
    public static final int CYAN = Neon.CYAN;
    public static final int VIOLET = Neon.VIOLET;
    public static final int MAGENTA = Neon.MAGENTA;

    private Glow() {}

    public static VertexConsumer light(MultiBufferSource buffers) {
        return Neon.light(buffers);
    }

    /** O mesmo, em uma fila própria: {@code type} tem de somar como a luz do raio do jogo. */
    public static VertexConsumer light(MultiBufferSource buffers, RenderType type) {
        return ShaderLight.light(buffers, type);
    }

    /** Bola de luz macia no ponto atual. */
    public static void ball(PoseStack pose, VertexConsumer out, float radius, int color, float alpha) {
        if (alpha > 0.01F) {
            StarFx.glow(pose, out, radius, color, Math.min(1, alpha), 14);
        }
    }

    /** A mesma bola, com menos lados: para as pequenas, que são muitas. */
    public static void dot(PoseStack pose, VertexConsumer out, float x, float y, float z, float radius, int color, float alpha) {
        if (alpha > 0.01F) {
            pose.pushPose();
            pose.translate(x, y, z);
            StarFx.glow(pose, out, radius, color, Math.min(1, alpha), 7);
            pose.popPose();
        }
    }

    /** Brilho de lente: uma cruz de pontas finas, de frente para a câmera. */
    public static void flare(PoseStack pose, VertexConsumer out, float x, float y, float z, float size, float turn, int color, float alpha) {
        if (alpha < 0.02F) {
            return;
        }
        pose.pushPose();
        pose.translate(x, y, z);
        Neon.faceCamera(pose);
        for (int layer = 0; layer < 2; layer++) {
            float reach = layer == 0 ? size : size * 0.55F;
            float half = size * (layer == 0 ? 0.075F : 0.035F);
            int tint = layer == 0 ? color : WHITE;
            for (int i = 0; i < 4; i++) {
                float angle = turn + i * Mth.HALF_PI;
                float far = i % 2 == 0 ? reach : reach * 0.6F;
                float c = Mth.cos(angle);
                float s = Mth.sin(angle);
                Neon.quad(pose, out, tint, 0, 0, 0, alpha, -s * half, c * half, 0, alpha * 0.5F, c * far, s * far, 0, 0, s * half, -c * half, 0, alpha * 0.5F);
            }
        }
        pose.popPose();
    }

    /** Aro de luz virado para a câmera. */
    public static void rim(PoseStack pose, VertexConsumer out, float from, float to, int color, float inside, float outside) {
        pose.pushPose();
        Neon.faceCamera(pose);
        StarFx.rim(pose, out, from, to, color, inside, outside, false, 40);
        pose.popPose();
    }

    /** Anel em volta do Y. Ver {@link Neon#ring}. */
    public static void ring(PoseStack pose, VertexConsumer out, float radius, float width, int color, float alpha, float spin, float tail) {
        if (alpha > 0.01F) {
            Neon.ring(pose, out, radius, width, color, alpha, spin, tail, 2);
        }
    }

    /** Coroa cheia deitada no plano XZ. */
    public static void disk(PoseStack pose, VertexConsumer out, float from, float to, int color, float inside, float outside) {
        int sides = 48;
        for (int i = 0; i < sides; i++) {
            float a = Mth.TWO_PI * i / sides;
            float b = Mth.TWO_PI * (i + 1) / sides;
            Neon.quad(pose, out, color, Mth.cos(a) * from, 0, Mth.sin(a) * from, inside, Mth.cos(b) * from, 0, Mth.sin(b) * from, inside,
                    Mth.cos(b) * to, 0, Mth.sin(b) * to, outside, Mth.cos(a) * to, 0, Mth.sin(a) * to, outside);
        }
    }

    /** Parede redonda que sobe do chão e some. */
    public static void wall(PoseStack pose, VertexConsumer out, float radius, float height, int color, float alpha) {
        int sides = 48;
        for (int i = 0; i < sides; i++) {
            float a = Mth.TWO_PI * i / sides;
            float b = Mth.TWO_PI * (i + 1) / sides;
            Neon.quad(pose, out, color, Mth.cos(a) * radius, 0, Mth.sin(a) * radius, alpha, Mth.cos(b) * radius, 0, Mth.sin(b) * radius, alpha,
                    Mth.cos(b) * radius, height, Mth.sin(b) * radius, 0, Mth.cos(a) * radius, height, Mth.sin(a) * radius, 0);
        }
    }

    /** Círculo mágico: três anéis, duas estrelas de pontas cruzadas e runas na borda. */
    public static void seal(PoseStack pose, VertexConsumer out, float radius, float alpha, float spin, int main, int second, int heart) {
        if (alpha < 0.02F || radius < 0.1F) {
            return;
        }
        ring(pose, out, radius, 0.16F, main, alpha, spin * 4, 0.3F);
        ring(pose, out, radius * 0.86F, 0.08F, second, alpha * 0.8F, -spin * 4, 0.3F);
        ring(pose, out, radius * 0.42F, 0.1F, heart, alpha * 0.8F, spin * 5, 0.5F);
        disk(pose, out, 0, radius, main, alpha * 0.12F, alpha * 0.22F);
        look(pose);
        for (int star = 0; star < 2; star++) {
            for (int i = 0; i < 4; i++) {
                float a = (star == 0 ? spin : -spin) + star * Mth.PI / 4 + i * Mth.HALF_PI;
                float b = a + Mth.HALF_PI;
                float r = radius * 0.86F;
                line(pose, out, star == 0 ? main : second, Mth.cos(a) * r, 0, Mth.sin(a) * r, 0.06F, alpha * 0.8F, Mth.cos(b) * r, 0, Mth.sin(b) * r, 0.06F, alpha * 0.8F);
            }
        }
        for (int i = 0; i < 16; i++) {
            float a = spin + Mth.TWO_PI * i / 16;
            float r = radius * 0.93F;
            line(pose, out, WHITE, Mth.cos(a) * (r - 0.12F), 0, Mth.sin(a) * (r - 0.12F), 0.05F, alpha, Mth.cos(a) * (r + 0.12F), 0, Mth.sin(a) * (r + 0.12F), 0.05F, alpha);
        }
    }

    /** Diz onde está a câmera. Chame depois de mexer na pose e antes de {@link #line} e {@link #bolt}. */
    public static void look(PoseStack pose) {
        StarFx.look(pose);
    }

    public static void line(PoseStack pose, VertexConsumer out, int color, float x0, float y0, float z0, float w0, float a0,
                            float x1, float y1, float z1, float w1, float a1) {
        StarFx.line(pose, out, color, x0, y0, z0, w0, a0, x1, y1, z1, w1, a1);
    }

    public static void bolt(PoseStack pose, VertexConsumer out, int color, float x0, float y0, float z0, float x1, float y1, float z1,
                            float bend, float width, float alpha, int seed, int step, int joints) {
        StarFx.bolt(pose, out, color, x0, y0, z0, x1, y1, z1, bend, width, alpha, seed, step, joints);
    }

    /** Véu triangular que some em uma das pontas. {@code side} -1 espelha em x. */
    public static void veil(PoseStack pose, VertexConsumer out, int color, int side, float[] root, float[] a, float[] b, float alpha) {
        Neon.quad(pose, out, color, root[0] * side, root[1], root[2], alpha, a[0] * side, a[1], a[2], alpha, b[0] * side, b[1], b[2], alpha * 0.3F,
                b[0] * side, b[1], b[2], alpha * 0.3F);
    }

    public static void spark(PoseStack pose, VertexConsumer out, float x, float y, float z, float half, int color, float alpha) {
        Neon.spark(pose, out, x, y, z, half, color, alpha);
    }

    public static float noise(int seed) {
        return StarFx.noise(seed);
    }

    /** Mistura duas cores. */
    public static int mix(int from, int to, float t) {
        int r = (int) Mth.lerp(t, from >> 16 & 255, to >> 16 & 255);
        int g = (int) Mth.lerp(t, from >> 8 & 255, to >> 8 & 255);
        int b = (int) Mth.lerp(t, from & 255, to & 255);
        return r << 16 | g << 8 | b;
    }

    public static boolean still() {
        return ClientConfig.REDUCE_MOTION.get();
    }
}

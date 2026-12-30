package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.util.Mth;

/** A cabeça sobe devagar e despenca: o campo se comprime, e a batida solta um clarão e uma onda em anel. */
final class GravityPressFx implements MachineFx {
    private static final float PX = Fx.PX;
    /** Meia largura e meia profundidade do campo, em pixels. */
    private static final float WIDE = 4.3F;
    private static final float DEEP = 5.9F;
    /** Altura da mesa, em pixels. */
    private static final float TABLE = 9.5F;

    @Override
    public List<String> parts() {
        return List.of("");
    }

    @Override
    public void render(Frame f) {
        PoseStack pose = f.pose();
        float power = f.power();
        float phase = (float) (f.clock() / 30 % 1);
        // 0 a 0,7 sobe; 0,7 a 0,8 cai; o resto fica embaixo.
        float lift = phase < 0.7F ? phase / 0.7F : phase < 0.8F ? 1 - Mth.square((phase - 0.7F) / 0.1F) : 0;
        float move = (-1.4F + 2.5F * lift) * power;
        pose.pushPose();
        pose.translate(0, move * PX, 0);
        f.centered("");
        pose.popPose();
        if (power <= 0 || f.detail() == Neon.FAR) {
            return;
        }

        VertexConsumer out = f.glow();
        float top = 11.48F + move;
        float gap = top - TABLE;
        // Perto de 0 com a cabeça no alto, perto de 0,8 na batida.
        float tight = 1 - gap / 3.1F;
        float wave = phase >= 0.8F ? (phase - 0.8F) / 0.2F : 1;

        // Campo entre a mesa e a cabeça, com a moldura acesa.
        walls(pose, out, WIDE, DEEP, TABLE - 0.05F, top, Neon.VIOLET, (0.2F + 0.2F * tight) * power, (0.05F + 0.2F * tight) * power);
        loop(pose, out, WIDE + 0.1F, DEEP + 0.1F, TABLE, 0.8F, Neon.MAGENTA, (0.55F + 0.45F * (1 - wave)) * power);
        if (wave < 1) {
            pose.pushPose();
            pose.translate(0, 10 * PX, 0);
            Neon.ring(pose, out, (4.5F + 5 * Mth.sqrt(wave)) * PX, 1.6F * PX, Neon.VIOLET, (1 - wave * wave) * power, 0, 0, f.detail());
            if (f.detail() > 0) {
                Neon.orb(pose, out, 0.75F, Neon.MAGENTA, 0.7F * (1 - wave) * power);
            }
            pose.popPose();
        }
        if (f.detail() <= 0) {
            return;
        }

        // Linhas do campo: descem para a mesa e se apertam junto com a cabeça.
        float slide = (float) (f.clock() * 0.02 % 1);
        for (int i = 0; i < 3; i++) {
            float t = (i + 1 - slide) / 3;
            float arch = Mth.sin(t * Mth.PI);
            float pinch = 1 - 0.1F * arch;
            loop(pose, out, WIDE * pinch, DEEP * pinch, TABLE + gap * t, 0.45F - 0.2F * tight, Neon.VIOLET, arch * (0.4F + 0.4F * tight) * power);
        }
        Neon.chassis(pose, out, 9, Neon.CYAN, Neon.CYAN, Neon.VIOLET, power);
        rim(pose, out, 7.45F, -7.2F, 7.45F, -3.4F, power);
        rim(pose, out, 7.45F, 3.4F, 7.45F, 7.2F, power);
        rim(pose, out, -7.45F, 3.4F, -7.45F, 7.2F, power);
        rim(pose, out, -7.2F, 7.45F, -3.4F, 7.45F, power);
        rim(pose, out, 3.4F, 7.45F, 7.2F, 7.45F, power);
        pose.pushPose();
        pose.translate(0, 10.5F * PX, 0);
        Neon.orb(pose, out, 0.6F, Neon.VIOLET, 0.3F * power);
        pose.popPose();

        // Partículas de luz puxadas em espiral para o centro, cada vez mais depressa.
        int sparks = f.detail() == 2 ? 10 : 5;
        for (int i = 0; i < sparks; i++) {
            float t = (float) ((f.clock() * 0.018 + i * 0.381966) % 1);
            float a = i * 2.4F + t * 1.6F;
            float far = (9.5F - 7.5F * t * t) * PX;
            float y = (TABLE + gap * 0.5F + (1 - t) * (1.5F + i % 3 * 1.6F)) * PX;
            Neon.spark(pose, out, Mth.cos(a) * far, y, Mth.sin(a) * far, (0.16F + 0.16F * (1 - t)) * PX,
                    i % 2 == 1 ? Neon.MAGENTA : Neon.WHITE, Mth.sin(t * Mth.PI) * power);
        }
    }

    /** Brilho que sobe de um filete deitado no tampo. Medidas em pixels. */
    private static void rim(PoseStack pose, VertexConsumer out, float x0, float z0, float x1, float z1, float power) {
        float low = 9.2F * PX;
        float high = 10.8F * PX;
        Neon.quad(pose, out, Neon.CYAN, x0 * PX, low, z0 * PX, 0.6F * power, x1 * PX, low, z1 * PX, 0.6F * power,
                x1 * PX, high, z1 * PX, 0, x0 * PX, high, z0 * PX, 0);
    }

    /** Linha do campo: fio claro com brilho em cima e embaixo. Medidas em pixels. */
    private static void loop(PoseStack pose, VertexConsumer out, float wide, float deep, float y, float spread, int color, float alpha) {
        walls(pose, out, wide, deep, y - 0.05F, y + 0.05F, Neon.WHITE, alpha * 0.7F, alpha * 0.7F);
        walls(pose, out, wide, deep, y, y + spread, color, alpha, 0);
        walls(pose, out, wide, deep, y, y - spread, color, alpha, 0);
    }

    /** Quatro paredes de luz em volta do centro. Medidas em pixels. */
    private static void walls(PoseStack pose, VertexConsumer out, float wide, float deep, float y0, float y1, int color, float alpha0, float alpha1) {
        float w = wide * PX;
        float d = deep * PX;
        float low = y0 * PX;
        float high = y1 * PX;
        for (int i = 0; i < 4; i++) {
            float ax = i == 0 || i == 3 ? -w : w;
            float az = i < 2 ? -d : d;
            float bx = i < 2 ? w : -w;
            float bz = i == 0 || i == 3 ? -d : d;
            Neon.quad(pose, out, color, ax, low, az, alpha0, bx, low, bz, alpha0, bx, high, bz, alpha1, ax, high, az, alpha1);
        }
    }
}

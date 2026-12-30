package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.util.Mth;

/** Uma galáxia de luz gira dentro da gaiola, com dois anéis finos cruzados em volta. */
final class GalacticReactorFx implements MachineFx {
    private static final float PX = Fx.PX;
    /** Uma volta inteira no relógio dos geradores: velocidades são múltiplos inteiros disto. */
    private static final double LAP = Math.PI * 2 / 7200;
    private static final int BLUE = 0x3C8CFF;

    @Override
    public List<String> parts() {
        return List.of("galaxy", "core");
    }

    @Override
    public void render(Frame f) {
        PoseStack pose = f.pose();
        float power = f.power();
        int detail = f.detail();
        float pulse = f.sin(LAP * 90, 0);
        // Giros em graus por tick: 2, 3 e 0,5 fecham voltas inteiras em 7200.
        float spin = (float) (f.clock() * 2 % 360);
        pose.pushPose();
        pose.translate(0, 0.5F, 0);
        pose.pushPose();
        tilt(pose, spin);
        f.part("galaxy");
        pose.popPose();
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(25));
        pose.mulPose(Axis.YP.rotationDegrees((float) (-f.clock() * 3 % 360)));
        float size = 1 + 0.08F * pulse;
        pose.scale(size, size, size);
        f.part("core");
        pose.popPose();
        if (power <= 0) {
            pose.popPose();
            return;
        }
        VertexConsumer out = f.glow();
        Neon.orb(pose, out, (7 + 0.4F * pulse) * PX, Neon.MAGENTA, 0.5F * power);
        if (detail > 0) {
            Neon.orb(pose, out, 10.5F * PX, Neon.VIOLET, 0.5F * power);
            Neon.orb(pose, out, 3.2F * PX, Neon.WHITE, 0.5F * power);
            pose.pushPose();
            tilt(pose, spin);
            for (int i = 0; i < 4; i++) {
                arm(pose, out, -i * Mth.HALF_PI, i % 2 == 0 ? Neon.MAGENTA : Neon.CYAN, 0.8F * power, detail == 2 ? 12 : 6);
            }
            pose.popPose();
        }
        if (detail == 2) {
            cloud(f, out, power);
        }
        pose.mulPose(Axis.YP.rotationDegrees((float) (f.clock() * 0.5 % 360)));
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(9));
        Neon.ring(pose, out, 9.9F * PX, 0.9F * PX, Neon.VIOLET, power, f.turn(LAP * 90), 0.6F, detail);
        pose.popPose();
        pose.mulPose(Axis.XP.rotationDegrees(-11));
        Neon.ring(pose, out, 9.7F * PX, 0.9F * PX, BLUE, 0.9F * power, f.turn(-LAP * 70), 0.75F, detail);
        pose.popPose();
    }

    /** Plano da galáxia. */
    private static void tilt(PoseStack pose, float spin) {
        pose.mulPose(Axis.ZP.rotationDegrees(27));
        pose.mulPose(Axis.YP.rotationDegrees(spin));
    }

    /** Tufos coloridos e estrelas soltas em volta do núcleo. */
    private static void cloud(Frame f, VertexConsumer out, float power) {
        PoseStack pose = f.pose();
        for (int i = 0; i < 5; i++) {
            float a = f.turn(LAP * 25) + i * Mth.TWO_PI / 5;
            float far = (3.1F + 0.5F * Mth.sin(i * 2.1F)) * PX;
            pose.pushPose();
            pose.translate(Mth.cos(a) * far, 1.5F * Mth.sin(a * 2 + i) * PX, Mth.sin(a) * far);
            Neon.orb(pose, out, (3 + 0.5F * f.sin(LAP * 60, i * 2)) * PX,
                    i % 3 == 0 ? Neon.MAGENTA : i % 3 == 1 ? Neon.CYAN : Neon.VIOLET, 0.4F * power);
            pose.popPose();
        }
        for (int i = 0; i < 8; i++) {
            float a = f.turn(LAP * (40 + 10 * (i % 3))) + i * 2.4F;
            float far = (3.4F + 0.35F * i) * PX;
            Neon.spark(pose, out, Mth.cos(a) * far, 3.4F * f.sin(LAP * 30, i * 1.9) * PX, Mth.sin(a) * far, 0.16F * PX,
                    i % 2 == 0 ? Neon.WHITE : Neon.CYAN, (0.6F + 0.4F * f.sin(LAP * 150, i)) * power);
        }
    }

    /** Braço de luz: fita em espiral que se abre e some na ponta. */
    private static void arm(PoseStack pose, VertexConsumer out, float start, int color, float alpha, int segments) {
        for (int i = 0; i < segments; i++) {
            float t0 = (float) i / segments;
            float t1 = (float) (i + 1) / segments;
            float c0 = Mth.cos(start + 3.4F * t0);
            float s0 = Mth.sin(start + 3.4F * t0);
            float c1 = Mth.cos(start + 3.4F * t1);
            float s1 = Mth.sin(start + 3.4F * t1);
            float r0 = (1.6F + 4.2F * t0) * PX;
            float r1 = (1.6F + 4.2F * t1) * PX;
            float y0 = Mth.sin(t0 * 5 + start) * 0.5F * PX;
            float y1 = Mth.sin(t1 * 5 + start) * 0.5F * PX;
            for (int way = -1; way <= 1; way += 2) {
                float w0 = r0 + way * (0.5F + 1.1F * t0) * PX;
                float w1 = r1 + way * (0.5F + 1.1F * t1) * PX;
                Neon.quad(pose, out, color, c0 * r0, y0, s0 * r0, alpha * (1 - t0), c1 * r1, y1, s1 * r1, alpha * (1 - t1),
                        c1 * w1, y1, s1 * w1, 0, c0 * w0, y0, s0 * w0, 0);
            }
        }
    }
}

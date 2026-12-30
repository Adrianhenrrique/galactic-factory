package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.util.Mth;

/** O meteoro gira e treme no funil, com lascas em órbita, um anel de fogo partido e brasas caindo. */
final class MeteorCrusherFx implements MachineFx {
    private static final float PX = Fx.PX;
    /** Altura do anel no modelo: desligado, ele repousa sobre os cubos dourados. */
    private static final float RING_Y = 12.4F * PX;

    @Override
    public List<String> parts() {
        return List.of("", "far", "side", "ring", "chip", "ember");
    }

    @Override
    public void render(Frame f) {
        PoseStack pose = f.pose();
        float power = f.power();
        // A rocha são duas cúpulas de quatro lados, uma virada 45 graus em relação à outra.
        pose.pushPose();
        pose.translate(f.sin(2.1, 0) * 0.3F * PX * power, f.sin(1.7, 0) * 0.4F * PX * power, 0);
        pose.mulPose(Axis.YP.rotationDegrees((float) (f.clock() * 4 % 360)));
        if (f.detail() <= 0) {
            f.centered("far");
        } else {
            f.centered("");
            pose.mulPose(Axis.YP.rotationDegrees(45));
            f.centered("side");
        }
        pose.popPose();

        // O anel sobe e se inclina conforme liga; a luz corre junto com a ponta grossa.
        pose.pushPose();
        pose.translate(0, RING_Y + 1.5F * PX * power, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(6 * power));
        pose.mulPose(Axis.YP.rotation(-f.turn(0.06)));
        if (f.detail() > 0) {
            pose.pushPose();
            pose.translate(0, -RING_Y, 0);
            f.centered("ring");
            pose.popPose();
        }
        if (power > 0) {
            Neon.ring(pose, f.glow(), 9.2F * PX, 2 * PX, Neon.ORANGE, power, -Mth.PI / 16, 1, f.detail());
        }
        pose.popPose();
        if (power <= 0 || f.detail() <= 0) {
            return;
        }

        for (int i = 0; i < 8; i++) {
            boolean gold = i % 3 == 1;
            float a = f.turn(0.04) + i * Mth.TWO_PI / 8;
            float far = (8.6F + 1.7F * Mth.sin(i * 2.4F)) * PX;
            float size = ((gold ? 0.3F : 0.34F) + 0.13F * (i * 5 % 4)) * power;
            pose.pushPose();
            pose.translate(Mth.cos(a) * far, (17.6F + 2.4F * f.sin(0.05, i * 1.7)) * PX, Mth.sin(a) * far);
            pose.mulPose(Axis.YP.rotationDegrees((float) (f.clock() * 5 % 360) + i * 50));
            pose.mulPose(Axis.XP.rotationDegrees(i * 40));
            pose.scale(size, size, size);
            f.part(gold ? "ember" : "chip");
            pose.popPose();
        }

        VertexConsumer out = f.glow();
        Neon.chassis(pose, out, 9, Neon.VIOLET, Neon.CYAN, Neon.VIOLET, power);
        pose.pushPose();
        pose.translate(0, 14 * PX, 0);
        Neon.orb(pose, out, 0.62F, Neon.ORANGE, 0.3F * power);
        pose.popPose();
        // Brasas que caem em espiral no funil.
        int embers = f.detail() == 2 ? 12 : 6;
        for (int i = 0; i < embers; i++) {
            float t = (float) ((f.clock() * 0.02 + i * 0.381) % 1);
            float a = i * 2.4F + t * 2;
            float far = (8.2F - 3 * t) * PX;
            float alpha = Math.min(1, 4 * t) * (1 - t * t) * power;
            Neon.spark(pose, out, Mth.cos(a) * far, (18 - 8 * t * t) * PX, Mth.sin(a) * far,
                    (0.16F + 0.07F * (i % 3)) * PX, i % 3 == 0 ? Neon.ORANGE : Neon.GOLD, alpha);
        }
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.MachineTier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

/** O que cada nível acrescenta à máquina ligada: um anel de luz no chão e faíscas que sobem. Também o clarão de subir de nível. */
final class TierFx {
    private static final float PX = Fx.PX;

    private TierFx() {}

    /** flash: de 1 a 0 depois de usar um kit. */
    static void render(MachineFx.Frame f, MachineTier tier, float flash) {
        if (tier == MachineTier.BASIC || f.detail() <= 0 || f.power() <= 0 && flash <= 0) {
            return;
        }
        boolean galactic = tier == MachineTier.GALACTIC;
        int color = galactic ? Neon.MAGENTA : Neon.CYAN;
        PoseStack pose = f.pose();
        VertexConsumer out = f.glow();
        float power = f.power();
        if (power > 0) {
            pose.pushPose();
            pose.translate(0, 0.6F * PX, 0);
            Neon.ring(pose, out, 10.2F * PX, 1.3F * PX, color, 0.75F * power, f.turn(0.05), 0.75F, f.detail());
            if (galactic) {
                Neon.ring(pose, out, 11.4F * PX, PX, Neon.GOLD, 0.6F * power, -f.turn(0.07), 0.85F, f.detail());
            }
            pose.popPose();
            int sparks = f.detail() < 2 ? 0 : galactic ? 5 : 3;
            for (int i = 0; i < sparks; i++) {
                float up = (float) ((f.clock() * 0.012 + (double) i / sparks) % 1);
                float a = i * Mth.TWO_PI / sparks + f.turn(0.02);
                Neon.spark(pose, out, Mth.cos(a) * 10.4F * PX, (0.6F + 13 * up) * PX, Mth.sin(a) * 10.4F * PX, 0.26F * PX * (1 - up * 0.5F),
                        galactic && i % 2 == 1 ? Neon.GOLD : color, Mth.sin(up * Mth.PI) * power);
            }
        }
        if (flash > 0) {
            // Um anel sobe pela máquina inteira e uma bola de luz se apaga.
            pose.pushPose();
            pose.translate(0, (1 - flash) * 1.1F, 0);
            Neon.ring(pose, out, 11.5F * PX, 3 * PX, color, Math.min(1, flash * 2), 0, 0, 2);
            pose.popPose();
            pose.pushPose();
            pose.translate(0, 0.5F, 0);
            Neon.orb(pose, out, 1.1F + 0.5F * (1 - flash), color, 0.8F * flash * flash);
            pose.popPose();
        }
    }
}

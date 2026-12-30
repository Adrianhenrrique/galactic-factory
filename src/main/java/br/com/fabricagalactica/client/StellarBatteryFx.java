package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/** {@code power} é a carga de 0 a 1: a coluna enche, e dois anéis sobem por ela. */
final class StellarBatteryFx implements MachineFx {
    private static final float PX = Fx.PX;
    /** Pé e altura da coluna, em pixels. */
    private static final float FOOT = 3;
    private static final float TALL = 10;
    private static final double LAP = Math.PI * 2 / 7200;

    @Override
    public List<String> parts() {
        return List.of("");
    }

    @Override
    public void render(Frame f) {
        float level = Mth.clamp(f.power(), 0, 1);
        if (level < 0.004F) {
            return;
        }
        PoseStack pose = f.pose();
        pose.pushPose();
        pose.translate(0, FOOT * PX, 0);
        pose.scale(1, level, 1);
        pose.translate(0, -FOOT * PX, 0);
        f.centered("");
        pose.popPose();
        if (f.detail() <= 0) {
            return;
        }
        VertexConsumer out = f.glow();
        float top = FOOT + TALL * level;
        Neon.column(pose, out, 4.1F * PX, 4.1F * PX, FOOT * PX, top * PX, Neon.CYAN, 0.1F, 0.18F);
        pose.pushPose();
        pose.translate(0, (FOOT + TALL * level / 2) * PX, 0);
        Neon.orb(pose, out, 0.62F, Neon.CYAN, 0.25F + 0.2F * level);
        pose.popPose();
        for (int i = 0; i < 2; i++) {
            float rise = (float) Mth.frac(f.clock() / 60 + i * 0.5);
            pose.pushPose();
            pose.translate(0, (FOOT + 0.4F + (TALL - 0.8F) * rise) * PX, 0);
            Neon.ring(pose, out, 6.3F * PX, 0.8F * PX, i == 0 ? Neon.CYAN : Neon.VIOLET, Mth.sin(rise * Mth.PI) * (0.35F + 0.65F * level),
                    f.turn(LAP * 120) + i * 3, 0.6F, 1);
            pose.popPose();
        }
        // Filetes das quatro colunas.
        for (int face = 0; face < 4; face++) {
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationY(face * Mth.HALF_PI));
            pose.translate(0, 0, 7.35F * PX);
            for (int way = -1; way <= 1; way += 2) {
                float x = way * 5.75F * PX;
                Neon.halo(pose, out, x - 0.25F * PX, 3.3F * PX, x + 0.25F * PX, 12.7F * PX, 1.2F * PX, face % 2 == 0 == way > 0 ? Neon.VIOLET : Neon.CYAN, 0.35F);
            }
            pose.popPose();
        }
    }
}

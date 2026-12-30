package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.util.Mth;

/** O braço vai e volta soldando na mesa, onde a projeção do item cresce, dentro de um anel com três satélites. */
final class OrbitalAssemblerFx implements MachineFx {
    private static final float PX = Fx.PX;
    /** Do ombro, no canto de trás, até o centro da mesa. */
    private static final float REACH = 5.657F * PX;

    @Override
    public List<String> parts() {
        return List.of("arm", "sat");
    }

    @Override
    public void render(Frame f) {
        PoseStack pose = f.pose();
        float power = f.power();
        float swing = 45 + f.sin(0.12, 0) * 22 * power;
        pose.pushPose();
        shoulder(pose, swing);
        f.centered("arm");
        pose.popPose();
        if (power <= 0 || f.detail() == Neon.FAR) {
            return;
        }
        // As peças vêm todas antes da luz.
        if (f.detail() > 0) {
            pose.pushPose();
            orbit(pose);
            for (int i = 0; i < 3; i++) {
                float a = f.turn(0.06) + i * Mth.TWO_PI / 3;
                float size = 0.55F * power;
                pose.pushPose();
                pose.translate(Mth.cos(a) * 9.2F * PX, 0, Mth.sin(a) * 9.2F * PX);
                pose.mulPose(Axis.YP.rotationDegrees((float) (f.clock() * 6 % 360) + i * 40));
                pose.scale(size, size, size);
                f.part("sat");
                pose.popPose();
            }
            pose.popPose();
        }

        VertexConsumer out = f.glow();
        pose.pushPose();
        orbit(pose);
        Neon.ring(pose, out, 9.2F * PX, 1.5F * PX, Neon.CYAN, power, f.turn(0.1), 0.5F, f.detail());
        pose.popPose();
        if (f.detail() > 0) {
            Neon.chassis(pose, out, 9, Neon.CYAN, Neon.GOLD, Neon.VIOLET, power);
            pose.pushPose();
            pose.translate(0, 12.6F * PX, 0);
            pose.mulPose(Axis.YP.rotationDegrees((float) (f.clock() * 1.5 % 360)));
            pose.mulPose(Axis.XP.rotationDegrees(18));
            Neon.ring(pose, out, 7 * PX, 0.8F * PX, Neon.VIOLET, 0.9F * power, f.turn(-0.14), 0.85F, f.detail());
            pose.popPose();
            pose.pushPose();
            pose.translate(0, 10.1F * PX, 0);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            Neon.halo(pose, out, -3.25F * PX, -3.25F * PX, 3.25F * PX, 3.25F * PX, 1.6F * PX, Neon.CYAN, 0.3F * power);
            pose.popPose();
        }
        weld(f, pose, out, swing, power);
        if (f.detail() == 2) {
            // O item cresce, fica pronto e sai.
            float cycle = (float) (f.clock() / 90 % 1);
            float grow = Math.min(1, cycle * 1.6F);
            float fade = Math.min(1, (1 - cycle) * 6);
            pose.pushPose();
            pose.translate(0, (10.3F + 2.3F * grow) * PX, 0);
            pose.mulPose(Axis.YP.rotationDegrees((float) (f.clock() * 3 % 360)));
            wire(pose, out, (0.4F + 1.8F * grow) * PX, 0.15F * PX, Neon.CYAN, fade * power);
            pose.popPose();
        }
    }

    private static void shoulder(PoseStack pose, float swing) {
        pose.translate(4 * PX, 0, 4 * PX);
        pose.mulPose(Axis.YP.rotationDegrees(swing));
    }

    /** Plano do anel grande, um pouco inclinado. */
    private static void orbit(PoseStack pose) {
        pose.translate(0, 14.2F * PX, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(4));
    }

    /** Feixe que pulsa da cabeça até a mesa, com faíscas que saltam, caem e apagam. */
    private static void weld(Frame f, PoseStack pose, VertexConsumer out, float swing, float power) {
        float weld = 0.6F + 0.4F * f.sin(2.3, 0);
        pose.pushPose();
        shoulder(pose, swing);
        pose.translate(0, 0, -REACH);
        Neon.column(pose, out, 0.4F * PX, 0.3F * PX, 10 * PX, 13.5F * PX, Neon.WHITE, weld * power, 0.4F * weld * power);
        float glow = (0.35F + 0.3F * weld) * power;
        Neon.column(pose, out, 1.3F * PX, 0.9F * PX, 10 * PX, 13.5F * PX, Neon.CYAN, glow, glow);
        if (f.detail() > 0) {
            pose.pushPose();
            pose.translate(0, 10.4F * PX, 0);
            Neon.orb(pose, out, 4.5F * PX, Neon.CYAN, 0.7F * weld * power);
            pose.popPose();
            pose.pushPose();
            pose.translate(0, 17.25F * PX, 0);
            pose.mulPose(Axis.YP.rotationDegrees(45));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            Neon.halo(pose, out, -0.7F * PX, -0.7F * PX, 0.7F * PX, 0.7F * PX, 1.3F * PX, Neon.GOLD, 0.6F * power);
            pose.popPose();
        }
        if (f.detail() == 2) {
            for (int i = 0; i < 6; i++) {
                double c = f.clock() / 12 + i / 6.0;
                double jump = Math.floor(c);
                float t = (float) (c - jump);
                // Cada salto sai para um lado diferente.
                float a = (float) ((jump * 1.7 + i * 2.4) % (Math.PI * 2));
                float far = (0.5F + 4.5F * t) * PX;
                Neon.spark(pose, out, Mth.cos(a) * far, (10.2F + 7 * t - 7 * t * t) * PX, Mth.sin(a) * far, 0.22F * PX,
                        i % 2 == 1 ? Neon.GOLD : Neon.WHITE, (1 - t * t) * power);
            }
        }
        pose.popPose();
    }

    /** Cubo de arame de luz de meia aresta {@code h} em volta da origem, com as faces quase transparentes. */
    private static void wire(PoseStack pose, VertexConsumer out, float h, float t, int color, float alpha) {
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(90 * i));
            Neon.quad(pose, out, color, h - t, -h, h, alpha, h + t, -h, h, alpha, h + t, h, h, alpha, h - t, h, h, alpha);
            Neon.quad(pose, out, color, h, -h, h - t, alpha, h, -h, h + t, alpha, h, h, h + t, alpha, h, h, h - t, alpha);
            for (int way = -1; way <= 1; way += 2) {
                float y = way * h;
                Neon.quad(pose, out, color, -h, y - t, h, alpha, h, y - t, h, alpha, h, y + t, h, alpha, -h, y + t, h, alpha);
                Neon.quad(pose, out, color, -h, y, h - t, alpha, h, y, h - t, alpha, h, y, h + t, alpha, -h, y, h + t, alpha);
            }
            Neon.quad(pose, out, color, -h, -h, h, alpha * 0.22F, h, -h, h, alpha * 0.22F, h, h, h, alpha * 0.06F, -h, h, h, alpha * 0.06F);
            pose.popPose();
        }
    }
}

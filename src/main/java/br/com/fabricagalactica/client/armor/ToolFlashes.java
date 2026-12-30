package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.tool.ToolFight;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** As luzes da espada e do arco no mundo. O ponto zero é onde aconteceu. */
final class ToolFlashes {
    private static final int EMBER = 0xFF6A1E;
    private static final int GOLD = 0xFFC83C;

    private ToolFlashes() {}

    /** Meia-lua de luz que anda, com três ecos atrás. */
    static void slash(PoseStack pose, VertexConsumer out, float age, int life, Vec3 to, boolean fire, int seed) {
        Vec3 way = to.normalize();
        float yaw = (float) Mth.atan2(way.x, way.z);
        float pitch = (float) -Mth.atan2(way.y, way.horizontalDistance());
        int one = fire ? EMBER : ArmorGlow.color(0);
        int two = fire ? GOLD : ArmorGlow.color(1);
        float fade = Mth.clamp((life - age) / 4, 0, 1);
        float tilt = (seed + life) % 2 == 0 ? 0.5F : -0.5F;
        for (int echo = 3; echo >= 0; echo--) {
            double gone = Math.min(to.length(), (age - echo * 0.55) * ToolFight.WAVE_SPEED);
            if (gone < 0) {
                continue;
            }
            float alpha = fade * (echo == 0 ? 1 : 0.34F / echo);
            pose.pushPose();
            pose.translate(way.x * gone, way.y * gone, way.z * gone);
            pose.mulPose(Axis.YP.rotation(yaw));
            pose.mulPose(Axis.XP.rotation(pitch));
            pose.mulPose(Axis.ZP.rotation(tilt));
            float radius = 1.35F + (float) gone * 0.045F;
            crescent(pose, out, radius, 0.62F, echo == 0 ? one : two, alpha);
            if (echo == 0) {
                crescent(pose, out, radius * 1.02F, 0.13F, Glow.WHITE, alpha);
                Glow.look(pose);
                for (int i = 0; i < 7; i++) {
                    float a = -1.1F + 2.2F * i / 6 + 0.08F * Glow.noise(seed + i * 5);
                    float x = Mth.sin(a) * radius;
                    float z = (Mth.cos(a) - 0.55F) * radius;
                    float back = 0.7F + 0.6F * Math.abs(Glow.noise(seed * 3 + i));
                    Glow.line(pose, out, i % 2 == 0 ? one : two, x, 0, z, 0.05F, alpha * 0.8F, x * 1.02F, 0.12F * Glow.noise(i + seed), z - back, 0.005F, 0);
                }
                for (int side = -1; side <= 1; side += 2) {
                    Glow.flare(pose, out, side * Mth.sin(1.25F) * radius, 0, (Mth.cos(1.25F) - 0.55F) * radius, 0.35F, age * 0.3F, two, alpha);
                }
            }
            pose.popPose();
        }
    }

    /** Deitada no plano XZ, com a barriga para +z e as pontas finas. */
    private static void crescent(PoseStack pose, VertexConsumer out, float radius, float thick, int color, float alpha) {
        int parts = 18;
        Glow.look(pose);
        for (int i = 0; i < parts; i++) {
            float t0 = -1 + 2F * i / parts;
            float t1 = -1 + 2F * (i + 1) / parts;
            float a0 = t0 * 1.3F;
            float a1 = t1 * 1.3F;
            float w0 = thick * (1 - t0 * t0);
            float w1 = thick * (1 - t1 * t1);
            Glow.line(pose, out, color, Mth.sin(a0) * radius, 0, (Mth.cos(a0) - 0.55F) * radius, w0 * 0.5F, alpha, Mth.sin(a1) * radius, 0, (Mth.cos(a1) - 0.55F) * radius, w1 * 0.5F, alpha);
        }
    }

    /** O caminho do salto: duas estrelas e um fio entre elas. */
    static void blink(PoseStack pose, VertexConsumer out, float life, Vec3 to, float age) {
        float alpha = 1 - life;
        Glow.look(pose);
        for (int i = 0; i < 10; i++) {
            float t0 = i / 10F;
            float t1 = (i + 1) / 10F;
            float a = alpha * Mth.clamp(t1 * 1.6F - life, 0, 1);
            Glow.line(pose, out, ArmorGlow.color(2), (float) to.x * t0, (float) to.y * t0 + 0.9F, (float) to.z * t0, 0.16F * alpha, a, (float) to.x * t1, (float) to.y * t1 + 0.9F, (float) to.z * t1, 0.16F * alpha, a);
            Glow.line(pose, out, Glow.WHITE, (float) to.x * t0, (float) to.y * t0 + 0.9F, (float) to.z * t0, 0.03F, a, (float) to.x * t1, (float) to.y * t1 + 0.9F, (float) to.z * t1, 0.03F, a);
        }
        for (int end = 0; end < 2; end++) {
            pose.pushPose();
            pose.translate(to.x * end, to.y * end + 0.9, to.z * end);
            int color = ArmorGlow.color(end);
            Glow.rim(pose, out, life * 1.3F, life * 1.3F + 0.2F, color, alpha, 0);
            Glow.ball(pose, out, 0.9F * alpha, color, alpha * 0.8F);
            Glow.flare(pose, out, 0, 0, 0, 1.4F * alpha, age * 0.1F, color, alpha);
            pose.popPose();
        }
    }

    /** Fios de vida que voltam para quem bateu. */
    static void siphon(PoseStack pose, VertexConsumer out, float life, Vec3 to, int seed) {
        Glow.look(pose);
        for (int i = 0; i < 4; i++) {
            float head = Mth.clamp(life * 1.5F - i * 0.1F, 0, 1);
            float tail = Math.max(0, head - 0.3F);
            if (head <= 0 || tail >= 1) {
                continue;
            }
            float bend = Glow.noise(seed + i * 7) * 1.1F;
            float lift = Glow.noise(seed + i * 11) * 0.9F;
            float[] a = curve(to, tail, bend, lift);
            float[] b = curve(to, head, bend, lift);
            Glow.line(pose, out, 0xFF3D78, a[0], a[1], a[2], 0.01F, 0, b[0], b[1], b[2], 0.08F, 1 - life);
            Glow.spark(pose, out, b[0], b[1], b[2], 0.04F, Glow.WHITE, 1 - life);
        }
    }

    private static float[] curve(Vec3 to, float t, float bend, float lift) {
        float sag = Mth.sin(t * Mth.PI);
        return new float[] {(float) to.x * t + (float) to.z * 0.3F * bend * sag, (float) to.y * t + lift * sag, (float) to.z * t - (float) to.x * 0.3F * bend * sag};
    }

    /** O selo no chão e o portal no céu, de onde caem as flechas. */
    static void rain(PoseStack pose, VertexConsumer out, float life, float age) {
        float alpha = Mth.clamp(Math.min(life * 6, (1 - life) * 4), 0, 1);
        int one = ArmorGlow.color(0);
        int two = ArmorGlow.color(1);
        pose.pushPose();
        pose.translate(0, 0.08, 0);
        Glow.seal(pose, out, 3.1F, alpha * 0.55F, age * 0.04F, one, two, ArmorGlow.color(2));
        pose.popPose();
        pose.pushPose();
        pose.translate(0, 14.2, 0);
        Glow.seal(pose, out, 3.6F * Math.min(1, life * 5), alpha * 0.8F, -age * 0.05F, two, one, ArmorGlow.color(2));
        pose.popPose();
    }

    /** Um buraco de luz: o disco gira, e tudo em volta cai para dentro. */
    static void well(PoseStack pose, VertexConsumer out, float life, float age) {
        float open = Math.min(1, life * 8) * Mth.clamp((1 - life) * 6, 0, 1);
        int one = ArmorGlow.color(0);
        int two = ArmorGlow.color(1);
        int mid = ArmorGlow.color(2);
        pose.pushPose();
        pose.translate(0, 0.9, 0);
        Glow.ball(pose, out, 1.5F * open, mid, 0.7F * open);
        Glow.ball(pose, out, 0.42F * open, Glow.WHITE, open);
        Glow.rim(pose, out, 0.5F * open, 0.62F * open, one, open, open * 0.2F);
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(age * 0.03F + i * 2));
            pose.mulPose(Axis.XP.rotation(0.35F - i * 0.4F));
            Glow.ring(pose, out, (1.1F + i * 0.55F) * open, 0.22F, i == 1 ? two : one, 0.75F * open, -age * 0.35F, 0.8F);
            pose.popPose();
        }
        Glow.look(pose);
        for (int i = 0; i < 34; i++) {
            float fall = Mth.frac(age * 0.045F + i * 0.618F);
            float far = (float) ToolFight.WELL_REACH * (1 - fall) * (1 - fall) * open;
            float turn = i * 2.4F - fall * 4.5F;
            float y = Glow.noise(i * 13) * far * 0.5F;
            float after = (float) ToolFight.WELL_REACH * (1.12F - fall) * (1.12F - fall) * open;
            Glow.line(pose, out, i % 3 == 0 ? two : i % 3 == 1 ? one : mid, Mth.cos(turn) * far, y, Mth.sin(turn) * far, 0.05F, open * Math.min(1, fall * 3),
                    Mth.cos(turn + 0.35F) * after, Glow.noise(i * 13) * after * 0.5F, Mth.sin(turn + 0.35F) * after, 0.005F, 0);
        }
        pose.popPose();
        pose.pushPose();
        pose.translate(0, 0.06, 0);
        Glow.ring(pose, out, (float) ToolFight.WELL_REACH * open, 0.16F, mid, 0.5F * open, age * 0.1F, 0.3F);
        pose.popPose();
    }
}

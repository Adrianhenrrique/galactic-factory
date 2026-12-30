package br.com.fabricagalactica.client.guardian;

import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.entity.StarGuardian;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Toda a luz do Guardião: o brilho das peças, a auréola, os raios entre elas e cada golpe. */
final class GuardianAura {
    private static final float PX = 1 / 16F;
    private static final int HOT = 0xFF3D8C;
    private static final int GOLD = 0xFFB83C;

    private GuardianAura() {}

    /** Força de cada golpe neste instante, de 0 a 1, e as cores do humor dele. */
    private record Mood(float anger, float awake, float dying, float charge, float fire, int main, int crystal, int core) {}

    private static Mood mood(StarGuardian guardian, float dying, float partial) {
        float anger = guardian.anger(partial);
        float time = guardian.attackAge(partial);
        float charge = 0;
        float fire = 0;
        switch (guardian.attack()) {
            case StarGuardian.PUNCH_LEFT, StarGuardian.PUNCH_RIGHT -> {
                charge = GuardianModel.ramp(time, 0, 10) * (1 - GuardianModel.ramp(time, 14, 26));
                fire = GuardianModel.ramp(time, 10, 14) * (1 - GuardianModel.ramp(time, 15, 24));
            }
            case StarGuardian.VOLLEY -> charge = GuardianModel.ramp(time, 0, 14) * (1 - GuardianModel.ramp(time, 28, 36));
            case StarGuardian.PULSE -> {
                charge = GuardianModel.ramp(time, 0, 34) * (1 - GuardianModel.ramp(time, 40, 50));
                fire = time < StarGuardian.PULSE_HIT ? 0 : 1 - GuardianModel.ramp(time, 40, 54);
            }
            case StarGuardian.BEAM -> {
                charge = GuardianModel.ramp(time, 0, StarGuardian.BEAM_FIRE) * (1 - GuardianModel.ramp(time, StarGuardian.BEAM_END, 88));
                fire = GuardianModel.ramp(time, StarGuardian.BEAM_FIRE, StarGuardian.BEAM_FIRE + 4) * (1 - GuardianModel.ramp(time, StarGuardian.BEAM_END - 5, StarGuardian.BEAM_END + 3));
            }
            case StarGuardian.RAIN -> charge = GuardianModel.ramp(time, 0, 14) * (1 - GuardianModel.ramp(time, 48, 62));
            case StarGuardian.RAGE -> {
                charge = GuardianModel.ramp(time, 0, StarGuardian.RAGE_BURST);
                fire = time < StarGuardian.RAGE_BURST ? 0 : 1 - GuardianModel.ramp(time, 30, 46);
            }
            default -> {}
        }
        return new Mood(anger, 1 - guardian.asleep(partial), dying, charge, fire, Glow.mix(Glow.VIOLET, HOT, anger), Glow.mix(Glow.CYAN, Glow.MAGENTA, anger * 0.7F),
                Glow.mix(Glow.MAGENTA, GOLD, anger * 0.8F));
    }

    // ---------------------------------------------------------------- presa às peças: y para baixo, frente em -z

    static void body(StarGuardian guardian, GuardianModel model, float dying, float age, float partial, PoseStack pose, VertexConsumer out) {
        Mood mood = mood(guardian, dying, partial);
        float beat = 0.5F + 0.5F * Mth.sin(age * (0.15F + 0.12F * mood.anger));
        float alive = Mth.clamp(mood.awake * 1.4F - 0.3F, 0, 1) * (1 - 0.6F * dying);
        nimbus(model, mood, age, alive, pose, out);

        // Núcleo e olho.
        float power = 0.55F + 0.2F * beat + 0.45F * mood.charge + 0.3F * dying;
        at(pose, 0, 0, -3.2F, () -> {
            Glow.ball(pose, out, 1.15F + 0.5F * mood.charge + 1.1F * mood.fire, mood.core, power * 0.75F);
            Glow.ball(pose, out, 0.42F + 0.2F * mood.charge, Glow.WHITE, power);
        }, model.chest, model.core);
        at(pose, 0, -4.5F, -4, () -> {
            Glow.ball(pose, out, 0.5F + 0.15F * beat, mood.main, 0.7F * alive);
            Glow.ball(pose, out, 0.16F, Glow.WHITE, 0.8F * alive);
        }, model.head);

        // Cristais.
        float shine = (0.4F + 0.15F * beat + 0.4F * mood.charge) * alive;
        at(pose, 0, -1, 0, () -> Glow.ball(pose, out, 0.7F, mood.crystal, shine * 1.2F), model.head, model.gem);
        for (int i = 0; i < 4; i++) {
            at(pose, (i & 1) == 0 ? 8.5F : -8.5F, -2.5F, i < 2 ? 8.5F : -8.5F, () -> Glow.ball(pose, out, 0.36F, mood.crystal, shine), model.ring);
        }
        at(pose, 5, 0, 0, () -> Glow.ball(pose, out, 0.5F, mood.crystal, shine), model.leftShoulder);
        at(pose, -5, 0, 0, () -> Glow.ball(pose, out, 0.5F, mood.crystal, shine), model.rightShoulder);
        at(pose, 0, 5, 0, () -> Glow.ball(pose, out, 0.65F, mood.crystal, shine), model.spike);
        hand(guardian, model.leftArm, model.leftHand, 1, mood, age, partial, shine, pose, out);
        hand(guardian, model.rightArm, model.rightHand, -1, mood, age, partial, shine, pose, out);
        tethers(model, mood, age, alive, pose, out);
        if (dying > 0) {
            rays(model, dying, age, pose, out);
        }
    }

    /** Auréola de runas atrás das costas: gira sempre e se abre com a força do golpe. */
    private static void nimbus(GuardianModel model, Mood mood, float age, float alive, PoseStack pose, VertexConsumer out) {
        float open = alive * (0.85F + 0.25F * mood.charge + 0.35F * mood.fire + 0.15F * mood.anger);
        float alpha = alive * (0.34F + 0.45F * mood.charge + 0.2F * mood.anger);
        if (alpha < 0.02F) {
            return;
        }
        at(pose, 0, -2, 10, () -> {
            pose.mulPose(Axis.XP.rotationDegrees(90));
            float spin = age * (0.02F + 0.03F * mood.anger + 0.05F * mood.charge);
            Glow.ring(pose, out, 1.6F * open, 0.13F, mood.main, alpha, spin * 3, 0.45F);
            Glow.ring(pose, out, 2.02F * open, 0.09F, mood.crystal, alpha * 0.8F, -spin * 4, 0.7F);
            Glow.disk(pose, out, 0.4F * open, 1.6F * open, mood.main, alpha * 0.28F, 0);
            Glow.look(pose);
            for (int i = 0; i < 12; i++) {
                float a = spin + Mth.TWO_PI * i / 12;
                float ca = Mth.cos(a);
                float sa = Mth.sin(a);
                boolean big = i % 3 == 0;
                float from = 2.1F * open;
                float to = from + (big ? 0.75F : 0.32F) * (1 + 0.25F * Mth.sin(age * 0.2F + i * 2));
                Glow.line(pose, out, big ? mood.core : mood.main, ca * from, 0, sa * from, big ? 0.11F : 0.06F, alpha, ca * to, 0, sa * to, 0.01F, 0);
                // Uma runa entre os dois anéis.
                float m = 1.81F * open;
                float b = a + Mth.PI / 12;
                float w = 0.07F;
                float cb = Mth.cos(b);
                float sb = Mth.sin(b);
                Glow.line(pose, out, Glow.WHITE, cb * (m - w), 0, sb * (m - w), 0.03F, alpha, cb * (m + w), 0, sb * (m + w), 0.03F, alpha);
                if (i % 2 == 0) {
                    Glow.line(pose, out, Glow.WHITE, cb * m - sb * w, 0, sb * m + cb * w, 0.03F, alpha, cb * m + sb * w, 0, sb * m - cb * w, 0.03F, alpha);
                }
            }
        }, model.chest);
    }

    private static void hand(StarGuardian guardian, ModelPart arm, ModelPart hand, int side, Mood mood, float age, float partial, float shine, PoseStack pose, VertexConsumer out) {
        at(pose, side * 3, 8.5F, -6, () -> Glow.ball(pose, out, 0.6F, mood.crystal, shine * 1.1F), arm);
        float time = guardian.attackAge(partial);
        int attack = guardian.attack();
        boolean mine = attack == (side > 0 ? StarGuardian.PUNCH_LEFT : StarGuardian.PUNCH_RIGHT);
        boolean both = attack == StarGuardian.VOLLEY || attack == StarGuardian.PULSE || attack == StarGuardian.RAIN || attack == StarGuardian.BEAM;
        if (!mine && !both) {
            return;
        }
        at(pose, 0, 10, 0, () -> {
            float size = 0.35F + 0.75F * mood.charge + 0.6F * (mine ? mood.fire : 0);
            Glow.ball(pose, out, size * 1.5F, mood.main, 0.75F * mood.charge);
            Glow.ball(pose, out, size * 0.55F, Glow.WHITE, 0.9F * mood.charge);
            Glow.look(pose);
            int step = (int) (age * 0.7F) & 1023;
            for (int i = 0; i < 3; i++) {
                Glow.bolt(pose, out, mood.crystal, 0, 0, 0, Glow.noise(step + i * 7 + side) * size, Glow.noise(step + i * 11 + 3) * size, Glow.noise(step + i * 13 + 5) * size,
                        0.16F, 0.05F, 0.7F * mood.charge, i + side * 5, step, 4);
            }
        }, arm, hand);
        if (mine && mood.fire > 0.02F) {
            // Rastro do soco: riscos que ficam para trás e o estouro na frente.
            Vector3f fist = point(0, 10, 0, arm, hand);
            Glow.look(pose);
            for (int i = 0; i < 7; i++) {
                float dx = Glow.noise(i * 3 + 1) * 0.42F;
                float dy = Glow.noise(i * 5 + 2) * 0.42F;
                Glow.line(pose, out, i % 2 == 0 ? mood.main : mood.crystal, fist.x + dx, fist.y + dy, fist.z, 0.13F, 0.9F * mood.fire,
                        fist.x + dx * 1.3F + side * 0.5F, fist.y + dy - 0.3F, fist.z + 2.2F * mood.fire + 0.4F, 0.01F, 0);
            }
            float gone = Mth.clamp((time - StarGuardian.PUNCH_HIT + 1) / 9, 0, 1);
            if (gone > 0 && gone < 1) {
                pose.pushPose();
                pose.translate(fist.x, fist.y, fist.z - 0.3F);
                Glow.ball(pose, out, 1.2F + gone, mood.core, 1 - gone);
                pose.mulPose(Axis.XP.rotationDegrees(90));
                Glow.ring(pose, out, 0.3F + 1.9F * Mth.sqrt(gone), 0.35F, mood.main, 1 - gone, 0, 0);
                Glow.ring(pose, out, 0.2F + 1.2F * Mth.sqrt(gone), 0.2F, Glow.WHITE, (1 - gone) * 0.8F, 0, 0);
                pose.popPose();
            }
        }
    }

    /** Raios finos que seguram as peças soltas no lugar. */
    private static void tethers(GuardianModel model, Mood mood, float age, float alive, PoseStack pose, VertexConsumer out) {
        float alpha = alive * (0.3F + 0.35F * mood.charge + 0.25F * mood.anger);
        if (alpha < 0.03F) {
            return;
        }
        int step = (int) (age * 0.45F) & 1023;
        Glow.look(pose);
        Vector3f leftShoulder = point(0, 6, 0, model.leftShoulder);
        Vector3f rightShoulder = point(0, 6, 0, model.rightShoulder);
        bolt(pose, out, mood.main, leftShoulder, point(3, -1, 0, model.leftArm), alpha, 1, step);
        bolt(pose, out, mood.main, rightShoulder, point(-3, -1, 0, model.rightArm), alpha, 2, step);
        bolt(pose, out, mood.main, point(12, -4, 0, model.chest), point(-6, 0, 0, model.leftShoulder), alpha, 3, step);
        bolt(pose, out, mood.main, point(-12, -4, 0, model.chest), point(6, 0, 0, model.rightShoulder), alpha, 4, step);
        bolt(pose, out, mood.core, point(0, 12, 0, model.chest), point(0, 0, 0, model.waist), alpha, 5, step);
        bolt(pose, out, mood.crystal, point(0, 8, 0, model.lower), point(0, -2, 0, model.spike), alpha * 1.2F, 6, step);
    }

    private static void bolt(PoseStack pose, VertexConsumer out, int color, Vector3f from, Vector3f to, float alpha, int seed, int step) {
        Glow.bolt(pose, out, color, from.x, from.y, from.z, to.x, to.y, to.z, 0.16F, 0.07F, alpha, seed, step, 5);
    }

    /** A queda: raios de luz escapam do núcleo até ele estourar. */
    private static void rays(GuardianModel model, float dying, float age, PoseStack pose, VertexConsumer out) {
        at(pose, 0, 0, 0, () -> {
            Glow.look(pose);
            for (int i = 0; i < 16; i++) {
                float go = Mth.clamp(dying * 2.2F - i * 0.07F, 0, 1);
                Vector3f way = new Vector3f(Glow.noise(i * 3), Glow.noise(i * 5 + 1), Glow.noise(i * 7 + 2)).normalize().rotate(new Quaternionf().rotationY(age * 0.03F));
                float far = go * (2.5F + 2 * Math.abs(Glow.noise(i + 40)));
                Glow.line(pose, out, i % 3 == 0 ? Glow.WHITE : i % 3 == 1 ? Glow.MAGENTA : Glow.CYAN, 0, 0, 0, 0.05F, go, way.x * far, way.y * far, way.z * far, 0.34F * go, 0);
            }
            float end = Mth.clamp((dying - 0.6F) / 0.4F, 0, 1);
            Glow.ball(pose, out, 1 + 4 * end * end, Glow.MAGENTA, 0.5F + 0.5F * end);
            Glow.ball(pose, out, 0.5F + 2.6F * end * end, Glow.WHITE, end);
        }, model.chest);
    }

    /** Desenha no sistema de uma peça, em um ponto dado em pixels. */
    private static void at(PoseStack pose, float x, float y, float z, Runnable draw, ModelPart... chain) {
        pose.pushPose();
        for (ModelPart part : chain) {
            part.translateAndRotate(pose);
        }
        pose.translate(x * PX, y * PX, z * PX);
        draw.run();
        pose.popPose();
    }

    private static Vector3f point(float x, float y, float z, ModelPart... chain) {
        PoseStack own = new PoseStack();
        for (ModelPart part : chain) {
            part.translateAndRotate(own);
        }
        return own.last().pose().transformPosition(x * PX, y * PX, z * PX, new Vector3f());
    }

    // ---------------------------------------------------------------- no mundo: eixos do jogo, origem nos pés dele

    static void world(StarGuardian guardian, float dying, float age, float partial, PoseStack pose, VertexConsumer out) {
        Mood mood = mood(guardian, dying, partial);
        float time = guardian.attackAge(partial);
        Vec3 here = guardian.getPosition(partial);
        float floor = (float) (guardian.ground() - here.y) + 0.07F;
        float asleep = 1 - mood.awake;
        if (asleep > 0) {
            waking(asleep, age, floor, pose, out);
        }
        switch (guardian.attack()) {
            case StarGuardian.PULSE -> pulse(mood, time, age, floor, pose, out);
            case StarGuardian.BEAM -> beam(guardian, mood, here, age, partial, pose, out);
            case StarGuardian.RAIN -> {
                float up = mood.charge;
                pose.pushPose();
                pose.translate(0, 6.2F, 0);
                circle(mood, 2.4F * up, up, age * 0.06F, pose, out);
                pose.popPose();
                Glow.look(pose);
                Glow.line(pose, out, mood.core, 0, 4.6F, 0, 0.25F, up * 0.8F, 0, 11, 0, 0.7F, 0);
            }
            case StarGuardian.RAGE -> {
                float gone = Mth.clamp((time - StarGuardian.RAGE_BURST) / 14, 0, 1);
                pose.pushPose();
                pose.translate(0, 2.9F, 0);
                if (time < StarGuardian.RAGE_BURST) {
                    // Anéis que se fecham no núcleo.
                    for (int i = 0; i < 4; i++) {
                        float go = Mth.frac(time / 14 + i / 4F);
                        Glow.rim(pose, out, 3.4F * (1 - go), 3.4F * (1 - go) + 0.22F, Glow.mix(Glow.VIOLET, HOT, mood.charge), go * mood.charge, 0);
                    }
                } else if (gone < 1) {
                    Glow.ball(pose, out, 2 + 5 * gone, HOT, 1 - gone);
                    Glow.ball(pose, out, 1 + 2 * gone, Glow.WHITE, (1 - gone) * (1 - gone));
                    Glow.rim(pose, out, 1 + 7 * Mth.sqrt(gone), 1.6F + 8 * Mth.sqrt(gone), GOLD, (1 - gone) * 0.8F, 0);
                    Glow.ring(pose, out, 1 + 8 * Mth.sqrt(gone), 0.8F, HOT, 1 - gone, 0, 0);
                }
                pose.popPose();
            }
            default -> {}
        }
    }

    /** Chão aceso e coluna de luz enquanto as peças se juntam. */
    private static void waking(float asleep, float age, float floor, PoseStack pose, VertexConsumer out) {
        float shown = Mth.sin(Mth.PI * Mth.clamp(asleep, 0, 1));
        Mood calm = new Mood(0, 0, 0, 0, 0, Glow.VIOLET, Glow.CYAN, Glow.MAGENTA);
        pose.pushPose();
        pose.translate(0, floor, 0);
        circle(calm, 3, shown, age * 0.05F, pose, out);
        Glow.wall(pose, out, 1.6F * asleep + 0.3F, 7, Glow.VIOLET, 0.2F * shown);
        Glow.look(pose);
        for (int i = 0; i < 10; i++) {
            float go = Mth.frac(age * 0.03F + i * 0.1F);
            float a = i * 2.4F + go * 3;
            float r = 2.6F * (1 - go);
            Glow.line(pose, out, i % 2 == 0 ? Glow.CYAN : Glow.MAGENTA, Mth.cos(a) * r, go * 4, Mth.sin(a) * r, 0.09F, shown,
                    Mth.cos(a - 0.4F) * (r + 0.3F), go * 4 - 0.7F, Mth.sin(a - 0.4F) * (r + 0.3F), 0.01F, 0);
        }
        pose.popPose();
    }

    private static void circle(Mood mood, float radius, float alpha, float spin, PoseStack pose, VertexConsumer out) {
        Glow.seal(pose, out, radius, alpha, spin, mood.main, mood.crystal, mood.core);
    }

    /** O círculo enche até o golpe; depois a onda varre o chão. */
    private static void pulse(Mood mood, float time, float age, float floor, PoseStack pose, VertexConsumer out) {
        float reach = (float) StarGuardian.PULSE_REACH;
        float ready = Mth.clamp(time / StarGuardian.PULSE_HIT, 0, 1);
        pose.pushPose();
        pose.translate(0, floor, 0);
        if (time < StarGuardian.PULSE_HIT) {
            circle(mood, reach, GuardianModel.ramp(time, 0, 10), age * 0.02F + ready * 1.5F, pose, out);
            Glow.disk(pose, out, 0, reach * ready, mood.core, 0.1F, 0.3F + 0.25F * ready);
            Glow.ring(pose, out, reach * ready, 0.3F, mood.core, 0.9F, 0, 0);
            Glow.wall(pose, out, reach, 0.6F + 0.8F * ready, mood.main, 0.45F * ready);
        } else {
            float gone = Mth.clamp((time - StarGuardian.PULSE_HIT) / 14, 0, 1);
            float fade = 1 - gone;
            for (int i = 0; i < 3; i++) {
                float go = Mth.sqrt(Mth.clamp(gone * 1.3F - i * 0.14F, 0, 1));
                Glow.ring(pose, out, 0.4F + reach * go, 0.7F - i * 0.15F, i == 1 ? Glow.WHITE : mood.main, fade, 0, 0);
                Glow.wall(pose, out, 0.4F + reach * go, 2.4F * fade, i == 1 ? mood.crystal : mood.core, 0.55F * fade);
            }
            Glow.disk(pose, out, 0, reach, mood.main, 0.6F * fade * fade, 0.2F * fade);
            Glow.look(pose);
            for (int i = 0; i < 12; i++) {
                float a = i * Mth.TWO_PI / 12 + 0.2F;
                float r = reach * (0.35F + 0.55F * Math.abs(Glow.noise(i + 5)));
                Glow.line(pose, out, i % 2 == 0 ? mood.crystal : mood.core, Mth.cos(a) * r, 0, Mth.sin(a) * r, 0.28F, fade, Mth.cos(a) * r, 3.5F * fade, Mth.sin(a) * r, 0.05F, 0);
            }
        }
        pose.popPose();
    }

    /** Primeiro um fio que avisa, depois o raio inteiro, com espirais e o clarão onde bate. */
    private static void beam(StarGuardian guardian, Mood mood, Vec3 here, float age, float partial, PoseStack pose, VertexConsumer out) {
        Vec3 from = guardian.muzzle(partial).subtract(here);
        Vec3 way = guardian.beamWay(partial);
        float length = guardian.beamReach(partial);
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) way.x, (float) way.y, (float) way.z));
        Glow.look(pose);
        float fire = mood.fire;
        if (fire <= 0.02F) {
            float warn = mood.charge * (0.35F + 0.3F * Mth.sin(age * 1.2F));
            Glow.line(pose, out, mood.core, 0, 0, 0, 0.09F, warn, 0, length, 0, 0.05F, warn);
            pose.translate(0, 0.5F, 0);
            for (int i = 0; i < 3; i++) {
                float go = Mth.frac(age / 12 + i / 3F);
                Glow.ring(pose, out, 1.5F * (1 - go) + 0.15F, 0.12F, mood.main, go * mood.charge, 0, 0);
            }
        } else {
            float shake = 1 + 0.12F * Mth.sin(age * 2.1F) + 0.08F * Mth.sin(age * 3.7F);
            float wide = 0.62F * fire * shake;
            Glow.line(pose, out, mood.main, 0, 0, 0, wide * 1.7F, 0.5F, 0, length, 0, wide * 1.7F, 0.5F);
            Glow.line(pose, out, mood.core, 0, 0, 0, wide, 1, 0, length, 0, wide, 1);
            Glow.line(pose, out, Glow.WHITE, 0, 0, 0, wide * 0.42F, 1, 0, length, 0, wide * 0.42F, 1);
            // Duas fitas enroladas, que correm com o raio.
            int cuts = Mth.clamp((int) (length * 3), 6, 60);
            for (int strand = 0; strand < 2; strand++) {
                float lx = 0;
                float ly = 0;
                float lz = 0;
                for (int j = 0; j <= cuts; j++) {
                    float y = length * j / cuts;
                    double a = y * 1.7 - age * 0.9 + strand * Math.PI;
                    float r = 0.42F * fire * Math.min(1, y / 1.5F);
                    float x = (float) Math.cos(a) * r;
                    float z = (float) Math.sin(a) * r;
                    if (j > 0) {
                        Glow.line(pose, out, strand == 0 ? mood.crystal : Glow.WHITE, lx, ly, lz, 0.09F, 0.9F * fire, x, y, z, 0.09F, 0.9F * fire);
                    }
                    lx = x;
                    ly = y;
                    lz = z;
                }
            }
            int step = (int) (age * 0.8F) & 1023;
            for (int i = 0; i < 2; i++) {
                Glow.bolt(pose, out, mood.crystal, 0, 0, 0, 0, length, 0, 0.75F, 0.08F, 0.8F * fire, i + 3, step, 14);
            }
            for (int i = 0; i < 5; i++) {
                float go = Mth.frac(age / 9 + i / 5F);
                pose.pushPose();
                pose.translate(0, length * go, 0);
                Glow.ring(pose, out, 0.45F + 0.35F * go, 0.16F, mood.main, 0.8F * fire * (1 - go * 0.5F), 0, 0);
                pose.popPose();
            }
            Glow.ball(pose, out, 1.5F * shake, mood.core, fire);
            pose.translate(0, length - 0.05F, 0);
            Glow.ball(pose, out, 2.1F * shake, mood.main, fire);
            Glow.ball(pose, out, 0.95F * shake, Glow.WHITE, fire);
            Glow.look(pose);
            for (int i = 0; i < 9; i++) {
                float a = Glow.noise(step + i * 3) * Mth.PI;
                float r = 0.8F + 1.1F * Math.abs(Glow.noise(step + i * 7 + 1));
                Glow.line(pose, out, i % 2 == 0 ? Glow.WHITE : mood.core, 0, 0, 0, 0.06F, fire, Mth.cos(a) * r, -0.5F * r, Mth.sin(a) * r, 0.01F, 0);
            }
        }
        pose.popPose();
    }
}

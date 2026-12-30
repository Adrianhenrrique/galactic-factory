package br.com.fabricagalactica.client.guardian;

import br.com.fabricagalactica.entity.StarGuardian;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Peças soltas que respiram juntas. Os cubos estão em GuardianCubes. */
class GuardianModel extends HierarchicalModel<StarGuardian> {
    private static final float FAR = 38;

    private final ModelPart root;
    final ModelPart head;
    final ModelPart crown;
    final ModelPart gem;
    final ModelPart ring;
    final ModelPart chest;
    final ModelPart core;
    final ModelPart waist;
    final ModelPart lower;
    final ModelPart spike;
    final ModelPart debris;
    final ModelPart leftShoulder;
    final ModelPart rightShoulder;
    final ModelPart leftArm;
    final ModelPart rightArm;
    final ModelPart leftHand;
    final ModelPart rightHand;

    /** De 0 a 1 durante a queda. Quem desenha preenche antes. */
    float dying;

    GuardianModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        crown = head.getChild("crown");
        gem = head.getChild("gem");
        ring = root.getChild("ring");
        chest = root.getChild("chest");
        core = chest.getChild("core");
        waist = root.getChild("waist");
        lower = root.getChild("lower");
        spike = root.getChild("spike");
        debris = root.getChild("debris");
        leftShoulder = root.getChild("left_shoulder");
        rightShoulder = root.getChild("right_shoulder");
        leftArm = root.getChild("left_arm");
        rightArm = root.getChild("right_arm");
        leftHand = leftArm.getChild("left_hand");
        rightHand = rightArm.getChild("right_hand");
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(StarGuardian guardian, float walk, float walkSpeed, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - guardian.tickCount;
        idle(age);
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD * 0.5F;
        float anger = guardian.anger(partial);
        float attack = guardian.attackAge(partial);
        inertia(guardian.leanX(partial), guardian.leanZ(partial));
        if (anger > 0) {
            rage(anger, age);
        }
        switch (guardian.attack()) {
            case StarGuardian.PUNCH_LEFT -> punch(leftArm, leftHand, rightArm, 1, attack);
            case StarGuardian.PUNCH_RIGHT -> punch(rightArm, rightHand, leftArm, -1, attack);
            case StarGuardian.VOLLEY -> volley(age, attack);
            case StarGuardian.PULSE -> pulse(attack);
            case StarGuardian.BEAM -> beam(age, attack, guardian.beamWay(partial).y);
            case StarGuardian.RAIN -> rain(age, attack);
            case StarGuardian.RAGE -> burst(age, attack);
            default -> {}
        }
        float asleep = guardian.asleep(partial);
        if (asleep > 0) {
            scatter(asleep * asleep, asleep * 2);
            // Encaixa com um tranco: passa um pouco do lugar e volta.
            gather(Mth.sin(Mth.PI * Mth.clamp((0.25F - asleep) / 0.25F, 0, 1)) * 0.12F);
        } else if (dying > 0) {
            // Treme, se recolhe e só então se solta.
            float hold = ramp(dying, 0, 0.35F) * (1 - ramp(dying, 0.35F, 0.5F));
            gather(hold * 0.35F);
            shiver(age, 1.2F * dying);
            float loose = ramp(dying, 0.35F, 1);
            scatter(loose * 0.8F, dying);
            float shrink = 1 - Mth.clamp((dying - 0.75F) / 0.25F, 0, 1);
            for (ModelPart part : pieces()) {
                part.xScale = part.yScale = part.zScale = shrink;
            }
        }
    }

    /** O corpo inclina para onde vai, e o que é solto fica para trás. */
    private void inertia(float ahead, float aside) {
        float a = Mth.clamp(ahead * 4, -1, 1);
        float s = Mth.clamp(aside * 4, -1, 1);
        chest.xRot += a * 0.22F;
        chest.zRot += s * 0.16F;
        head.z -= a * 3;
        head.xRot -= a * 0.1F;
        head.zRot += s * 0.12F;
        ring.z -= a * 2;
        ring.xRot += a * 0.25F;
        ring.zRot -= s * 0.25F;
        waist.z += a * 3;
        waist.x += s * 2;
        lower.z += a * 6;
        lower.x += s * 4;
        lower.xRot += a * 0.3F;
        spike.z += a * 10;
        spike.x += s * 7;
        spike.xRot += a * 0.4F;
        debris.z += a * 9;
        debris.x += s * 6;
        for (ModelPart arm : new ModelPart[] {leftArm, rightArm}) {
            arm.z += a * 7;
            arm.x += s * 5;
            arm.xRot += a * 0.45F;
            arm.zRot -= s * 0.2F;
        }
    }

    /** Peças mais abertas e inquietas. */
    private void rage(float anger, float age) {
        ring.yRot += age * 0.12F * anger;
        ring.xScale = ring.zScale = 1 + 0.18F * anger;
        gem.yRot -= age * 0.1F * anger;
        gem.y -= 2 * anger;
        gather(-0.08F * anger);
        debris.yRot -= age * 0.09F * anger;
        debris.xScale = debris.yScale = debris.zScale = 1 + 0.4F * anger;
        shiver(age, 0.25F * anger);
    }

    /** Puxa tudo para o núcleo; com valor negativo, afasta. */
    private void gather(float amount) {
        for (ModelPart part : pieces()) {
            if (part != chest) {
                part.x += (chest.x - part.x) * amount;
                part.y += (chest.y + 6 - part.y) * amount;
                part.z += (chest.z - part.z) * amount;
            }
        }
    }

    private void shiver(float age, float amount) {
        ModelPart[] pieces = pieces();
        for (int i = 0; i < pieces.length; i++) {
            pieces[i].x += Mth.sin(age * 2.3F + i * 1.7F) * amount;
            pieces[i].y += Mth.sin(age * 2.9F + i * 2.3F) * amount;
        }
    }

    private ModelPart[] pieces() {
        return new ModelPart[] {head, ring, chest, waist, lower, spike, debris, leftShoulder, rightShoulder, leftArm, rightArm};
    }

    private void idle(float age) {
        // Cada peça segue a de cima com um pouco de atraso.
        head.y += wave(age, 0) * 1.2F;
        ring.y += wave(age, 0.5F) * 1.5F;
        ring.yRot = age * 0.05F;
        ring.xRot = Mth.sin(age * 0.03F) * 0.07F;
        ring.zRot = Mth.cos(age * 0.03F) * 0.07F;
        crown.y += wave(age, 0.4F) * 0.4F;
        gem.y += wave(age, 1) * 1.2F;
        gem.yRot = -age * 0.06F;
        chest.y += wave(age, 0.3F);
        float beat = 1 + 0.05F * Mth.sin(age * 0.15F);
        core.xScale = core.yScale = beat;
        waist.y += wave(age, 0.9F) * 1.2F;
        waist.yRot = Mth.sin(age * 0.04F) * 0.06F;
        lower.y += wave(age, 1.3F) * 1.4F;
        lower.yRot = Mth.sin(age * 0.04F - 0.6F) * 0.1F;
        spike.y += wave(age, 1.8F) * 2;
        spike.yRot = age * 0.04F;
        debris.y += wave(age, 2.3F) * 2;
        debris.yRot = -age * 0.03F;
        side(leftShoulder, leftArm, leftHand, 1, age);
        side(rightShoulder, rightArm, rightHand, -1, age + 9);
    }

    private static void side(ModelPart shoulder, ModelPart arm, ModelPart hand, int side, float age) {
        shoulder.y += wave(age, 0.7F);
        shoulder.x += side * (0.5F + 0.5F * wave(age, 0.2F));
        arm.y += wave(age, 1.2F) * 1.8F;
        arm.x += side * (1 + wave(age, 0.8F));
        arm.xRot = Mth.sin(age * 0.05F) * 0.06F;
        arm.zRot = side * Mth.sin(age * 0.04F) * 0.04F;
        hand.zRot = side * Mth.sin(age * 0.07F) * 0.08F;
    }

    private static float wave(float age, float delay) {
        return Mth.sin(age * 0.09F - delay);
    }

    /** Recolhe girando o corpo, dispara passando do ponto e volta com o peso. O outro braço faz o contrapeso. */
    private void punch(ModelPart arm, ModelPart hand, ModelPart other, int side, float time) {
        float hit = StarGuardian.PUNCH_HIT;
        float back = ramp(time, 0, hit - 4) * (1 - ramp(time, hit - 4, hit - 1));
        float out = ramp(time, hit - 4, hit - 1) * (1 - ramp(time, hit + 4, hit + 14));
        float over = Mth.sin(Mth.PI * Mth.clamp((time - hit + 1) / 5, 0, 1));
        arm.z += back * 20 - out * 38 - over * 8;
        arm.y -= back * 9 - out * 6;
        arm.x += side * (back * 6 - out * 20);
        arm.xRot += back * 1.0F - out * 1.6F;
        arm.yRot += side * back * 0.5F;
        arm.zRot += side * out * 0.25F;
        arm.xScale = arm.yScale = arm.zScale = 1 + 0.22F * out + 0.1F * back;
        hand.xRot += back * 0.5F - out * 0.5F;
        other.z += out * 12 - back * 6;
        other.xRot += out * 0.6F - back * 0.4F;
        chest.yRot += side * (back * 0.55F - out * 0.6F);
        chest.xRot += out * 0.3F - back * 0.12F;
        chest.z -= out * 5;
        waist.yRot += side * (back * 0.3F - out * 0.35F);
        lower.yRot += side * (back * 0.15F - out * 0.2F);
        lower.z += out * 5;
        spike.z += out * 8;
        head.yRot -= side * back * 0.2F;
        head.xRot += out * 0.2F;
        head.z -= out * 6;
        ring.z -= out * 4;
    }

    /** Braços para os lados, peito aberto e cabeça erguida: o raio sai do núcleo. */
    private void beam(float age, float time, double slope) {
        float up = ramp(time, 0, StarGuardian.BEAM_FIRE - 4) * (1 - ramp(time, StarGuardian.BEAM_END, 88));
        float fire = ramp(time, StarGuardian.BEAM_FIRE - 1, StarGuardian.BEAM_FIRE + 2) * (1 - ramp(time, StarGuardian.BEAM_END - 4, StarGuardian.BEAM_END + 2));
        float swell = up * (1 - fire);
        for (int side = -1; side <= 1; side += 2) {
            ModelPart arm = side > 0 ? leftArm : rightArm;
            arm.x += side * (up * 9 + fire * 5) + Mth.sin(age * 2.6F + side) * fire * 0.7F;
            arm.y -= up * 12;
            arm.z += up * 4 - swell * 3 + fire * 7;
            arm.xRot -= up * 0.9F;
            arm.zRot -= side * (up * 0.75F + fire * 0.2F);
            arm.yRot += side * up * 0.4F;
            ModelPart shoulder = side > 0 ? leftShoulder : rightShoulder;
            shoulder.x += side * up * 3;
            shoulder.zRot -= side * up * 0.25F;
        }
        chest.xRot -= (float) slope * 0.5F * up + fire * 0.12F;
        chest.z += fire * 3 + Mth.sin(age * 3.1F) * fire * 0.4F;
        core.z -= swell * 1.5F + fire * 2;
        core.xScale += up * 0.2F + fire * 0.25F * (1 + Mth.sin(age * 2));
        core.yScale = core.xScale;
        head.y -= up * 3;
        head.z += fire * 3;
        ring.xRot += up * 1.45F;
        ring.y += up * 14;
        ring.z -= up * 14;
        ring.yRot += up * time * 0.35F;
        ring.xScale = ring.zScale = 1 + 0.25F * up + 0.15F * fire;
        waist.z += fire * 4;
        lower.z += fire * 7;
        spike.z += fire * 10;
        spike.xRot += fire * 0.35F;
    }

    /** Mãos para o céu, e o aro sobe como um chapéu de estrelas. */
    private void rain(float age, float time) {
        float up = ramp(time, 0, 14) * (1 - ramp(time, 46, 60));
        float call = up * (0.5F + 0.5F * Mth.sin(age * 0.5F));
        for (int side = -1; side <= 1; side += 2) {
            ModelPart arm = side > 0 ? leftArm : rightArm;
            arm.y -= up * 34 + call * 3;
            arm.x += side * up * 2;
            arm.xRot -= up * 2.7F;
            arm.zRot += side * up * 0.35F;
        }
        head.xRot -= up * 0.55F;
        ring.y -= up * 18;
        ring.yRot += up * time * 0.6F;
        ring.xScale = ring.zScale = 1 + 0.9F * up;
        gem.y -= up * 4;
        chest.xRot -= up * 0.2F;
        spike.y += up * 5;
        lower.y += up * 2;
    }

    /** Se fecha em volta do núcleo, treme e abre de uma vez. */
    private void burst(float age, float time) {
        float closed = ramp(time, 0, StarGuardian.RAGE_BURST - 6) * (1 - ramp(time, StarGuardian.RAGE_BURST - 1, StarGuardian.RAGE_BURST + 2));
        float open = ramp(time, StarGuardian.RAGE_BURST - 1, StarGuardian.RAGE_BURST + 2) * (1 - ramp(time, StarGuardian.RAGE_BURST + 5, 46));
        gather(closed * 0.45F - open * 0.55F);
        shiver(age, closed * 1.1F);
        for (int side = -1; side <= 1; side += 2) {
            ModelPart arm = side > 0 ? leftArm : rightArm;
            arm.zRot += side * (closed * 0.6F - open * 0.8F);
            arm.xRot -= open * 0.7F;
        }
        head.xRot += closed * 0.6F - open * 0.6F;
        chest.xRot += closed * 0.35F - open * 0.25F;
        core.xScale += closed * 0.3F + open * 0.5F;
        core.yScale = core.xScale;
        ring.yRot += closed * time * 0.7F;
        ring.xScale = ring.zScale = 1 - 0.4F * closed + 0.8F * open;
    }

    private void volley(float age, float time) {
        float up = ramp(time, 0, 12) * (1 - ramp(time, 28, 36));
        ring.yRot += up * time * 0.5F;
        ring.y -= up * 4;
        ring.xScale = ring.zScale = 1 + up * 0.35F;
        core.xScale += up * 0.12F;
        core.yScale += up * 0.12F;
        for (int side = -1; side <= 1; side += 2) {
            ModelPart arm = side > 0 ? leftArm : rightArm;
            arm.y -= up * 12;
            arm.x += side * up * 4;
            arm.xRot -= up * 0.9F;
            arm.zRot -= side * up * 0.5F;
            (side > 0 ? leftHand : rightHand).zRot += side * up * Mth.sin(age * 0.8F) * 0.1F;
        }
    }

    /** Os punhos sobem durante o aviso e descem com tudo. */
    private void pulse(float time) {
        float up = ramp(time, 0, StarGuardian.PULSE_HIT - 6) * (1 - ramp(time, StarGuardian.PULSE_HIT - 4, StarGuardian.PULSE_HIT));
        float down = ramp(time, StarGuardian.PULSE_HIT - 4, StarGuardian.PULSE_HIT) * (1 - ramp(time, StarGuardian.PULSE_HIT + 4, StarGuardian.PULSE_HIT + 16));
        for (int side = -1; side <= 1; side += 2) {
            ModelPart arm = side > 0 ? leftArm : rightArm;
            arm.y += down * 16 - up * 30;
            arm.x -= side * (up * 6 + down * 8);
            arm.z -= down * 6;
            arm.xRot -= up * 2.6F;
        }
        chest.y += down * 4 - up * 2;
        head.y += down * 5 - up * 3;
        spike.y += down * 5 - up * 4;
        core.xScale += up * 0.2F;
        core.yScale += up * 0.2F;
    }

    /** Longe do lugar, cada uma para o seu lado: serve para acordar e para cair. */
    private void scatter(float amount, float spin) {
        ModelPart[] pieces = pieces();
        for (int i = 0; i < pieces.length; i++) {
            ModelPart part = pieces[i];
            float angle = i * 2.4F;
            part.x += (Mth.cos(angle) * 0.7F + Math.signum(part.x)) * amount * FAR;
            part.y += Mth.sin(i * 1.7F) * amount * FAR * 0.5F;
            part.z += Mth.sin(angle) * amount * FAR;
            part.xRot += amount * spin * Mth.sin(i);
            part.yRot += amount * spin * 2;
            part.zRot += amount * spin * Mth.cos(i);
        }
    }

    static float ramp(float time, float from, float to) {
        float t = Mth.clamp((time - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}

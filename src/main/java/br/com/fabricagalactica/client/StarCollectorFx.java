package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.MachineBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** O prato sobe, mira na estrela-guia e só então dispara o raio até ela. A estrela acende no céu. */
final class StarCollectorFx implements MachineFx {
    private static final float PX = Fx.PX;
    // O prato sobe junto com a inclinação para nunca tocar no corpo.
    private static final float REST = 11.1F * PX;
    private static final float LIFT = 3.65F * PX;
    private static final float TILT = 30;
    private static final int SPARKS = 9;
    /** Onde brilha a estrela da base, medido a partir do eixo do prato. */
    private static final float TIP = 1.2F * PX;

    @Override
    public List<String> parts() {
        return List.of("", "far", "neck");
    }

    @Override
    public boolean far() {
        return true;
    }

    @Override
    public void render(Frame f) {
        Level level = f.be().getLevel();
        if (level == null) {
            return;
        }
        PoseStack pose = f.pose();
        float power = f.power();
        float up = Math.min(1, power * 2);
        float shot = Mth.clamp(power * 2 - 1, 0, 1);
        float flicker = 0.85F + 0.15F * f.sin(0.6, 0);
        float pivot = REST + LIFT * up;
        Vec3 direction = Fx.starDirection(level, f.partialTick(), TILT * up);
        // O raio vai longe, então o jogo manda desenhar o Coletor mesmo atrás do jogador. Aqui cada pedaço é conferido.
        Frustum frustum = Minecraft.getInstance().levelRenderer.getFrustum();
        Vec3 base = Vec3.atLowerCornerWithOffset(f.be().getBlockPos(), 0.5, pivot, 0.5);
        boolean near = Fx.visible(frustum, base, direction, 0, 0, 1);

        if (near) {
            pose.pushPose();
            pose.translate(0, LIFT * up, 0);
            f.centered("neck");
            pose.popPose();
            if (power > 0 && f.detail() > 0) {
                body(f, power);
            }
        }

        pose.pushPose();
        // A estrela está no céu do mundo: desfaz o giro da frente do bloco antes de mirar.
        pose.mulPose(Axis.YP.rotationDegrees(f.be().getBlockState().getValue(MachineBlock.FACING).toYRot() - 180));
        pose.translate(0, pivot, 0);
        Fx.aim(pose, direction);
        if (near) {
            pose.pushPose();
            pose.translate(0, -REST, 0);
            f.centered(f.detail() <= 0 ? "far" : "");
            pose.popPose();
            if (power > 0) {
                dish(f, power, shot, flicker);
            }
        }
        if (shot > 0) {
            ray(f, shot, flicker, base, direction, frustum);
        }
        pose.popPose();
    }

    /** Brilho dos filetes do corpo e das molduras violeta. */
    private static void body(Frame f, float power) {
        PoseStack pose = f.pose();
        VertexConsumer out = f.glow();
        Neon.chassis(pose, out, 9, Neon.CYAN, Neon.CYAN, Neon.VIOLET, power);
        if (f.detail() < 2) {
            return;
        }
        // Entrada, frente e saída.
        for (int turn = 90; turn <= 270; turn += 90) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            pose.translate(0, 0, 7.5F * PX);
            Neon.halo(pose, out, -5 * PX, 7.05F * PX, 5 * PX, 7.45F * PX, 1.1F * PX, Neon.VIOLET, 0.4F * power);
            for (int way = -1; way <= 1; way += 2) {
                Neon.halo(pose, out, (way * 4.75F - 0.2F) * PX, 2.4F * PX, (way * 4.75F + 0.2F) * PX, 7 * PX, PX, Neon.VIOLET, 0.35F * power);
            }
            pose.popPose();
        }
    }

    /** Luz do prato, anéis que sobem pelo feixe e faíscas. O eixo Y já aponta para a estrela. */
    private static void dish(Frame f, float power, float shot, float flicker) {
        PoseStack pose = f.pose();
        VertexConsumer out = f.glow();
        if (f.detail() > 0) {
            pose.pushPose();
            pose.translate(0, -0.1F * PX, 0);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            Neon.halo(pose, out, -2 * PX, -2 * PX, 2 * PX, 2 * PX, 3.2F * PX, Neon.CYAN, 0.25F * power);
            pose.popPose();
        }
        if (shot <= 0) {
            return;
        }
        Neon.column(pose, out, 0.1F, 0.1F, 0.3F * PX, 5 * PX, Neon.CYAN, 0.5F * shot * flicker, 0.3F * shot * flicker);
        Neon.column(pose, out, 0.1F, 0.1F, 5 * PX, 1.3F, Neon.CYAN, 0.3F * shot * flicker, 0);
        if (f.detail() <= 0) {
            return;
        }
        pose.pushPose();
        pose.translate(0, TIP, 0);
        Neon.orb(pose, out, 0.5F, Neon.CYAN, 0.4F * shot * flicker);
        pose.popPose();
        for (int i = 0; i < 2; i++) {
            float rise = (float) Mth.frac(f.clock() * 0.02 + i * 0.5);
            pose.pushPose();
            pose.translate(0, (0.6F + 8 * rise) * PX, 0);
            Neon.ring(pose, out, (2.4F + 2.4F * rise) * PX, 0.8F * PX, Neon.CYAN, shot * (1 - rise) * Math.min(1, rise * 6),
                    f.turn(0.15) + i * 3, 0.5F, f.detail());
            pose.popPose();
        }
        if (f.detail() < 2) {
            return;
        }
        for (int i = 0; i < SPARKS; i++) {
            float rise = (float) Mth.frac(f.clock() * (0.012 + 0.003 * (i % 3)) + i * 0.37);
            float far = (2.6F + 2.6F * (i * 5 % 7) / 6F) * PX;
            float x = Mth.cos(i * 2.4F) * far;
            float z = Mth.sin(i * 2.4F) * far;
            float y = (0.4F + 11 * rise) * PX;
            float bright = shot * Math.min(1, rise * 5) * Math.min(1, (1 - rise) * 3);
            Neon.spark(pose, out, x, y, z, (0.16F + 0.1F * (i % 3)) * PX, i % 3 == 0 ? Neon.WHITE : Neon.CYAN, bright);
            pose.pushPose();
            pose.translate(x, 0, z);
            Neon.column(pose, out, 0.07F * PX, 0.07F * PX, y - 2.2F * PX * Math.min(1, rise * 5), y, Neon.CYAN, 0, bright * 0.8F);
            pose.popPose();
        }
    }

    /** O raio até o céu, com a estrela-guia no caminho. */
    private static void ray(Frame f, float shot, float flicker, Vec3 base, Vec3 direction, Frustum frustum) {
        PoseStack pose = f.pose();
        VertexConsumer out = f.glow();
        // Vai até onde o jogador enxerga e some na névoa, passando pela estrela: nunca acaba no meio do ar.
        float sight = Mth.clamp(Minecraft.getInstance().options.getEffectiveRenderDistance() * 16, 96, 512);
        float end = Mth.lerp(shot, TIP, sight * 1.3F);
        float star = Math.min(end, sight * 0.7F);
        Fx.farBeam(pose, out, 0.06F, end, Neon.CYAN, flicker, f.clock(), base, direction, frustum, f.detail());
        if (f.detail() > 0 && Fx.visible(frustum, base, direction, TIP, TIP, 0.6F)) {
            Fx.star(pose, out, TIP, 0.42F * flicker, f.turn(0.05), 0.8F * shot);
        }
        // Cresce com a distância, para parecer sempre do mesmo tamanho no céu.
        float size = star * 0.075F * shot * flicker;
        if (Fx.visible(frustum, base, direction, star, star * 1.01F, size)) {
            Fx.star(pose, out, star, size, f.turn(0.015), shot);
        }
    }
}

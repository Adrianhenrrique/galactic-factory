package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.entity.SingularityBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** O mesmo buraco negro da Câmara Estelar, solto no ar. */
public class SingularityRenderer implements BlockEntityRenderer<SingularityBlockEntity> {
    public SingularityRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(SingularityBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float time = be.age(partialTick);
        float scale = be.relic() ? 0.17F : 0.5F + 0.6F * be.grown(partialTick);
        int detail = be.relic() ? 1 : StarFx.detail(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(be.getBlockPos().getCenter()));
        pose.pushPose();
        pose.translate(0.5F, be.relic() ? 0.62F + 0.03F * Fx.sin(time * 0.06) : 0.5F, 0.5F);
        pose.scale(scale, scale, scale);
        StarFx.render(StarStage.BLACK_HOLE, StarStage.BLACK_HOLE, StarStage.COLLAPSE_MASS, be.burst(partialTick), time * (be.relic() ? 1 : 0.4F + 0.6F * be.grown(partialTick)),
                detail, false, pose, buffers);
        pose.popPose();
        if (!be.relic()) {
            around(be, time, partialTick, pose, buffers, light, overlay);
        }
    }

    /** No Observatório: os anéis que a prendem, a energia que vem dos pedestais e, acordada, o selo no chão e o farol no céu. */
    private static void around(SingularityBlockEntity be, float time, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float grown = be.grown(partialTick);
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        StarChamberRenderer.rings(time * (0.4F + grown), pose, buffers, Math.max(light, 0xF000A0), overlay);
        VertexConsumer out = Glow.light(buffers);
        for (BlockPos pedestal : be.lit()) {
            float x = pedestal.getX() - be.getBlockPos().getX();
            float y = pedestal.getY() - be.getBlockPos().getY() + 1.35F;
            float z = pedestal.getZ() - be.getBlockPos().getZ();
            Glow.look(pose);
            // Enquanto ela dorme, a energia é um fio; solta, é um rio.
            float beat = (0.55F + 0.15F * Fx.sin(time * 0.12 + x)) * (0.45F + 0.55F * grown);
            float wide = 0.09F + 0.08F * grown;
            // Arco de energia: sobe do cristal e entra no buraco.
            float lx = x;
            float ly = y;
            float lz = z;
            int cuts = 14;
            for (int i = 1; i <= cuts; i++) {
                float t = (float) i / cuts;
                float nx = x * (1 - t);
                float ny = y * (1 - t) + 1.1F * Fx.sin(Math.PI * t);
                float nz = z * (1 - t);
                Glow.line(pose, out, Neon.CYAN, lx, ly, lz, wide, beat, nx, ny, nz, wide, beat);
                Glow.line(pose, out, Neon.WHITE, lx, ly, lz, wide * 0.3F, beat, nx, ny, nz, wide * 0.3F, beat);
                lx = nx;
                ly = ny;
                lz = nz;
            }
            for (int i = 0; i < 3; i++) {
                float t = (float) Mth.frac(time * 0.018 + i / 3.0);
                pose.pushPose();
                pose.translate(x * (1 - t), y * (1 - t) + 1.1F * Fx.sin(Math.PI * t), z * (1 - t));
                Glow.ball(pose, out, 0.25F + 0.15F * grown, Neon.CYAN, 0.6F + 0.3F * grown);
                pose.popPose();
            }
            pose.pushPose();
            pose.translate(x, y, z);
            Glow.ball(pose, out, 1.1F, Neon.CYAN, 0.5F * beat);
            pose.popPose();
        }
        if (grown > 0.02F) {
            pose.pushPose();
            pose.translate(0, -3.42F, 0);
            Glow.seal(pose, out, 2.35F, 0.8F * grown, time * 0.012F, Neon.VIOLET, Neon.CYAN, Neon.MAGENTA);
            pose.popPose();
            Glow.look(pose);
            float beat = 0.85F + 0.15F * Fx.sin(time * 0.2);
            Glow.line(pose, out, Neon.VIOLET, 0, 5.4F, 0, 0.75F * beat, 0.55F * grown, 0, 70, 0, 1.4F, 0);
            Glow.line(pose, out, Neon.WHITE, 0, 5.4F, 0, 0.2F * beat, 0.8F * grown, 0, 60, 0, 0.35F, 0);
            for (int i = 0; i < 4; i++) {
                float t = (float) Mth.frac(time * 0.012 + i / 4.0);
                pose.pushPose();
                pose.translate(0, 5.6F + 16 * t, 0);
                Glow.ring(pose, out, 0.7F + 1.6F * t, 0.2F, Neon.MAGENTA, 0.8F * grown * (1 - t), 0, 0);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(SingularityBlockEntity be) {
        return !be.relic();
    }

    @Override
    public AABB getRenderBoundingBox(SingularityBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(be.relic() ? 0.5 : 14).expandTowards(0, be.relic() ? 0 : 60, 0);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}

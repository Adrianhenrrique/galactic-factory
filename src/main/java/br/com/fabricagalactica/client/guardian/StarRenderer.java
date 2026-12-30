package br.com.fabricagalactica.client.guardian;

import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.entity.FallingStar;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A estrela que cai: a marca no chão fecha enquanto ela espera no alto. */
class StarRenderer extends EntityRenderer<FallingStar> {
    private final ModelPart crystal;

    StarRenderer(EntityRendererProvider.Context context) {
        super(context);
        crystal = context.bakeLayer(ShardRenderer.LAYER);
    }

    @Override
    public void render(FallingStar star, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = star.tickCount + partialTick;
        float ready = star.ready(partialTick);
        float y = (float) star.getPosition(partialTick).y;
        float burst = star.burst(partialTick);
        if (burst >= 0) {
            burst(burst, star.ground() - y, pose, Glow.light(buffers));
            return;
        }
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.mulPose(Axis.ZP.rotationDegrees(age * 14));
        pose.scale(1.8F * ready, 1.8F * ready, 1.8F * ready);
        crystal.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ShardRenderer.TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();

        VertexConsumer out = Glow.light(buffers);
        float beat = 0.85F + 0.15F * Mth.sin(age * 0.9F);
        Glow.ball(pose, out, 1.5F * ready * beat, Glow.MAGENTA, 0.9F);
        Glow.ball(pose, out, 0.6F * ready, Glow.WHITE, 1);
        Glow.look(pose);
        for (int i = 0; i < 4; i++) {
            float a = age * 0.1F + i * Mth.HALF_PI;
            Glow.line(pose, out, Glow.WHITE, 0, 0, 0, 0.09F, ready, Mth.cos(a) * 1.5F * ready, 0, Mth.sin(a) * 1.5F * ready, 0.01F, 0);
        }
        if (age > FallingStar.WAIT) {
            float tail = Math.min(5, (age - FallingStar.WAIT) * 1.2F);
            Glow.line(pose, out, Glow.VIOLET, 0, 0, 0, 0.6F, 0.8F, 0, tail, 0, 0.05F, 0);
            Glow.line(pose, out, Glow.WHITE, 0, 0, 0, 0.22F, 1, 0, tail * 0.7F, 0, 0.02F, 0);
        }
        // A marca: anel do tamanho do estrago, e outro que se fecha até a hora da queda.
        pose.pushPose();
        pose.translate(0, star.ground() - y + 0.06F, 0);
        float reach = FallingStar.REACH;
        Glow.disk(pose, out, 0, reach, Glow.MAGENTA, 0.15F, 0.4F * ready);
        Glow.ring(pose, out, reach, 0.14F, Glow.MAGENTA, ready, age * 0.3F, 0.3F);
        Glow.ring(pose, out, reach * (1.9F - 1.2F * ready), 0.1F, Glow.WHITE, 0.8F * ready, 0, 0);
        Glow.look(pose);
        for (int i = 0; i < 4; i++) {
            float a = -age * 0.06F + i * Mth.HALF_PI;
            Glow.line(pose, out, Glow.VIOLET, Mth.cos(a) * reach, 0, Mth.sin(a) * reach, 0.08F, ready, Mth.cos(a + Mth.HALF_PI) * reach, 0, Mth.sin(a + Mth.HALF_PI) * reach, 0.08F, ready);
        }
        pose.popPose();
        super.render(star, yaw, partialTick, pose, buffers, light);
    }

    /** Onda no chão, parede de luz e riscos para cima. */
    private static void burst(float gone, float ground, PoseStack pose, VertexConsumer out) {
        float left = 1 - gone;
        float far = Mth.sqrt(gone);
        pose.pushPose();
        pose.translate(0, ground + 0.07F, 0);
        Glow.ring(pose, out, 0.3F + FallingStar.REACH * 1.25F * far, 0.45F, Glow.MAGENTA, left, 0, 0);
        Glow.ring(pose, out, 0.2F + FallingStar.REACH * 0.8F * far, 0.25F, Glow.WHITE, left, 0, 0);
        Glow.wall(pose, out, 0.3F + FallingStar.REACH * far, 1.8F * left, Glow.VIOLET, 0.6F * left);
        Glow.disk(pose, out, 0, FallingStar.REACH, Glow.MAGENTA, 0.8F * left * left, 0);
        Glow.look(pose);
        for (int i = 0; i < 9; i++) {
            float a = i * Mth.TWO_PI / 9;
            float r = 0.4F + 1.7F * far;
            Glow.line(pose, out, i % 2 == 0 ? Glow.WHITE : Glow.CYAN, Mth.cos(a) * r * 0.4F, 0.1F, Mth.sin(a) * r * 0.4F, 0.1F, left, Mth.cos(a) * r, 2.2F * far, Mth.sin(a) * r, 0.01F, 0);
        }
        pose.translate(0, 0.5F, 0);
        Glow.ball(pose, out, 2.2F * (0.5F + far), Glow.MAGENTA, left);
        Glow.ball(pose, out, 1.1F, Glow.WHITE, left * left);
        pose.popPose();
    }

    /** A marca fica longe da estrela: uma pode estar na tela sem a outra. */
    @Override
    public boolean shouldRender(FallingStar star, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(star.getBoundingBox().inflate(3).expandTowards(0, star.ground() - star.getY(), 0));
    }

    @Override
    public ResourceLocation getTextureLocation(FallingStar star) {
        return ShardRenderer.TEXTURE;
    }
}

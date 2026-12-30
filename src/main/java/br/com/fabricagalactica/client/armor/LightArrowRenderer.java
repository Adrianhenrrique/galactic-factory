package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.entity.LightArrow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

final class LightArrowRenderer extends EntityRenderer<LightArrow> {
    LightArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(LightArrow arrow, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer out = Glow.light(buffers);
        Vec3 way = arrow.getViewVector(partial);
        // Presa no chão ela apaga; voando, a cauda cresce com o que já andou.
        float fade = arrow.resting() ? 0.5F : 1;
        float tail = arrow.resting() ? 0.9F : Math.min(4.5F, 0.6F + (arrow.tickCount + partial) * 1.1F);
        // A flecha do jogo guarda os dois ângulos ao contrário dos de quem olha.
        float x = (float) -way.x;
        float y = (float) -way.y;
        float z = (float) way.z;
        Vec3 speed = arrow.getDeltaMovement();
        if (speed.lengthSqr() > 1.0E-4) {
            Vec3 to = speed.normalize();
            x = (float) to.x;
            y = (float) to.y;
            z = (float) to.z;
        }
        pose.pushPose();
        pose.translate(0, arrow.getBbHeight() / 2, 0);
        Glow.look(pose);
        Glow.line(pose, out, arrow.color(), 0, 0, 0, 0.15F, 0.85F * fade, -x * tail, -y * tail, -z * tail, 0.01F, 0);
        Glow.line(pose, out, arrow.second(), x * 0.4F, y * 0.4F, z * 0.4F, 0.03F, fade, -x * tail * 0.6F, -y * tail * 0.6F, -z * tail * 0.6F, 0.06F, 0);
        Glow.line(pose, out, Glow.WHITE, x * 0.45F, y * 0.45F, z * 0.45F, 0.012F, fade, -x * tail * 0.45F, -y * tail * 0.45F, -z * tail * 0.45F, 0.045F, 0.2F * fade);
        Glow.ball(pose, out, 0.42F, arrow.color(), 0.7F * fade);
        Glow.flare(pose, out, x * 0.4F, y * 0.4F, z * 0.4F, 0.5F * fade, (arrow.tickCount + partial) * 0.3F, arrow.second(), 0.9F * fade);
        pose.popPose();
        super.render(arrow, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(LightArrow arrow) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

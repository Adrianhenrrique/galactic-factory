package br.com.fabricagalactica.client.guardian;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.entity.CrystalShard;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

class ShardRenderer extends EntityRenderer<CrystalShard> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "crystal_shard"), "main");
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/entity/crystal_shard.png");

    private final ModelPart crystal;

    ShardRenderer(EntityRendererProvider.Context context) {
        super(context);
        crystal = context.bakeLayer(LAYER);
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("crystal", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -4, 3, 3, 8)
                .texOffs(0, 16).addBox(-0.5F, -0.5F, -7, 1, 1, 14), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void render(CrystalShard shard, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, shard.getBbHeight() / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTick, shard.yRotO, shard.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTick, shard.xRotO, shard.getXRot())));
        pose.mulPose(Axis.ZP.rotationDegrees((shard.tickCount + partialTick) * 20));
        crystal.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        VertexConsumer out = Glow.light(buffers);
        pose.pushPose();
        pose.translate(0, shard.getBbHeight() / 2, 0);
        Glow.ball(pose, out, 0.75F, Glow.CYAN, 0.8F);
        Glow.ball(pose, out, 0.28F, Glow.WHITE, 1);
        Vec3 way = shard.getDeltaMovement().scale(-Math.min(3, shard.tickCount + partialTick));
        Glow.look(pose);
        Glow.line(pose, out, Glow.CYAN, 0, 0, 0, 0.2F, 0.9F, (float) way.x, (float) way.y, (float) way.z, 0.02F, 0);
        Glow.line(pose, out, Glow.WHITE, 0, 0, 0, 0.07F, 1, (float) way.x * 0.6F, (float) way.y * 0.6F, (float) way.z * 0.6F, 0.01F, 0);
        pose.popPose();
        super.render(shard, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CrystalShard shard) {
        return TEXTURE;
    }
}

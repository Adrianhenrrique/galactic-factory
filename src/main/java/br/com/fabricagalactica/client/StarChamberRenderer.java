package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.StarStructure;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Desenha os anéis e a estrela dentro da câmara e, enquanto ela não está montada, um holograma do que falta. */
public class StarChamberRenderer implements BlockEntityRenderer<StarChamberBlockEntity> {
    static final ModelResourceLocation RING = Fx.part("chamber_ring");

    public StarChamberRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(StarChamberBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        if (!be.isFormed()) {
            StarHologram.render(be, partialTick, pose, buffers);
            return;
        }
        float mass = be.shownMass(partialTick);
        Direction back = be.facing().getOpposite();
        float time = be.age() + partialTick;
        pose.pushPose();
        pose.translate(0.5F + back.getStepX() * 2, 0.5F, 0.5F + back.getStepZ() * 2);
        rings(time, pose, buffers, light, overlay);
        int detail = StarFx.detail(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(Vec3.atCenterOf(StarStructure.center(be.getBlockPos(), be.facing()))));
        StarFx.render(be.stage(), be.stageBefore(), mass, be.burst(partialTick), time, detail, true, pose, buffers);
        pose.popPose();
    }

    /** O que há dentro da câmara, em volta da origem. Para o painel do Controlador. */
    static void drawStar(StarStage stage, float mass, float time, PoseStack pose, MultiBufferSource buffers) {
        rings(time, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        StarFx.render(stage, stage, mass, 0, time, 2, false, pose, buffers);
    }

    /** Estrela amarela com os anéis, em volta da origem. Para o desenho do livro. */
    static void preview(float time, PoseStack pose, MultiBufferSource buffers) {
        drawStar(StarStage.MAIN_SEQUENCE, 3_000, time, pose, buffers);
    }

    /** Dois anéis em volta do centro, um tombando e outro em pé, mesmo sem estrela. */
    static void rings(float time, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            if (i == 0) {
                pose.mulPose(Axis.XP.rotationDegrees(time * 0.9F % 360));
            } else {
                pose.mulPose(Axis.YP.rotationDegrees(-time * 1.3F % 360));
                pose.mulPose(Axis.ZP.rotationDegrees(90));
                pose.scale(0.93F, 0.93F, 0.93F);
            }
            pose.translate(-0.5F, -0.5F, -0.5F);
            Fx.renderPart(RING, pose, buffers, light, overlay);
            pose.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(StarChamberBlockEntity be) {
        // A luz passa das paredes, e o farol do teto sobe bem mais.
        return new AABB(StarStructure.center(be.getBlockPos(), be.facing())).inflate(5).expandTowards(0, 8, 0);
    }

    @Override
    public int getViewDistance() {
        return 160;
    }

    /** A estrela fica visível mesmo quando o controlador está fora da tela. */
    @Override
    public boolean shouldRenderOffScreen(StarChamberBlockEntity be) {
        return true;
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.BatteryBlock;
import br.com.fabricagalactica.block.entity.BatteryBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** A coluna de energia da bateria sobe e desce com a carga. */
public class BatteryRenderer implements BlockEntityRenderer<BatteryBlockEntity> {
    static final String NAME = "stellar_battery";
    static final StellarBatteryFx FX = new StellarBatteryFx();

    public BatteryRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(BatteryBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(BatteryBlock.FACING).toYRot()));
        FX.render(new MachineFx.Frame(be, NAME, "", be.level(partialTick), be.getLevel().getGameTime() % 7200 + partialTick, partialTick,
                Neon.detail(be.getBlockPos()), pose, buffers, light, overlay));
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(BatteryBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(0.5);
    }
}

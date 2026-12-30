package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.GeneratorTier;
import br.com.fabricagalactica.block.entity.GeneratorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Entrega o painel e o reator às suas classes de movimento e luz. */
public class GeneratorRenderer implements BlockEntityRenderer<GeneratorBlockEntity> {
    static final Map<GeneratorTier, MachineFx> FX = new EnumMap<>(Map.of(
            GeneratorTier.STELLAR_PANEL, new StellarPanelFx(),
            GeneratorTier.GALACTIC_REACTOR, new GalacticReactorFx()));

    public GeneratorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(GeneratorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        // O relógio volta a zero a cada 7200 ticks: use voltas que caibam inteiras nisso, para não dar tranco.
        FX.get(be.tier()).render(new MachineFx.Frame(be, be.tier().getSerializedName(), "", 1, level.getGameTime() % 7200 + partialTick, partialTick,
                Neon.detail(be.getBlockPos()), pose, buffers, light, overlay));
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(GeneratorBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1);
    }
}

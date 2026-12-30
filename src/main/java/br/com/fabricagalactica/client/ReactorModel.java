package br.com.fabricagalactica.client;

import br.com.fabricagalactica.reactor.DwarfReactorBlock;
import br.com.fabricagalactica.reactor.DwarfStructure;
import br.com.fabricagalactica.reactor.DwarfStructure.Cell;
import br.com.fabricagalactica.reactor.DwarfStructure.Part;
import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/** O Reator de Estrela Anã em 3D dentro de uma tela: no livro e no JEI. */
public final class ReactorModel {
    private ReactorModel() {}

    /** {@code layer} de 1 a 15 mostra os blocos até aquela camada; 0 mostra o reator aceso. */
    public static void draw(GuiGraphics graphics, float x, float y, float scale, float turn, int layer) {
        draw(graphics, x, y, scale, turn, layer, 1, 60);
    }

    /** {@code power} de 0 a 1 e {@code heat} de 0 a 100: a estrela como ela está agora. */
    public static void draw(GuiGraphics graphics, float x, float y, float scale, float turn, int layer, float power, float heat) {
        graphics.flush();
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 200);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(24));
        pose.mulPose(Axis.YP.rotationDegrees(180 + turn));
        MultiBufferSource.BufferSource buffers = graphics.bufferSource();
        ChamberModel.frontLight();
        for (Cell cell : DwarfStructure.CELLS) {
            if (cell.part() != Part.AIR && (layer == 0 || cell.offset().getY() + DwarfStructure.RADIUS < layer)) {
                block(cell.state(), cell.offset(), pose, buffers);
            }
        }
        if (layer != 1) {
            block(ModRegistry.DWARF_REACTOR.get().defaultBlockState().setValue(DwarfReactorBlock.LIT, layer == 0 && power > 0),
                    DwarfStructure.controller(BlockPos.ZERO, Direction.NORTH), pose, buffers);
        }
        buffers.endBatch();
        if (layer == 0) {
            DwarfReactorRenderer.draw(power, heat, 0, Util.getMillis() / 50F % 72_000, 2, pose, buffers);
            buffers.endBatch();
        }
        pose.popPose();
        Lighting.setupFor3DItems();
    }

    private static void block(BlockState state, BlockPos at, PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        pose.translate(at.getX() - 0.5F, at.getY() - 0.5F, at.getZ() - 0.5F);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
    }
}

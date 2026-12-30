package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.StarStructure;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** A Câmara Estelar em 3D dentro de uma tela: no livro e no JEI. */
public final class ChamberModel {
    private ChamberModel() {}

    /** {@code layer} de 1 a 5 mostra os blocos soltos até aquela camada; 0 mostra a câmara montada, com a estrela. */
    public static void draw(GuiGraphics graphics, float x, float y, float scale, float turn, int layer) {
        graphics.flush();
        Minecraft minecraft = Minecraft.getInstance();
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 150);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(24));
        pose.mulPose(Axis.YP.rotationDegrees(180 + turn));
        MultiBufferSource.BufferSource buffers = graphics.bufferSource();
        frontLight();
        boolean whole = layer == 0;
        if (whole) {
            StarChamberRenderer.preview(Util.getMillis() / 50F % 72_000, pose, buffers);
            buffers.endBatch();
        }
        for (int i = 0; i < 125; i++) {
            int bx = i / 25 - 2;
            int by = i / 5 % 5 - 2;
            int bz = i % 5 - 2;
            BlockState state = StarStructure.preview(bx, by, bz, whole);
            if (state.isAir() || !whole && by + 3 > layer) {
                continue;
            }
            pose.pushPose();
            pose.translate(bx - 0.5F, by - 0.5F, bz - 0.5F);
            minecraft.getBlockRenderer().renderSingleBlock(state, pose, buffers, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        buffers.endBatch();
        pose.popPose();
        Lighting.setupFor3DItems();
    }

    /** Luz vinda de cima e de quem olha. A dos itens deixaria a frente dos blocos escura. */
    public static void frontLight() {
        RenderSystem.setShaderLights(new Vector3f(-0.4F, -0.8F, 1).normalize(), new Vector3f(0.7F, -0.4F, 1).normalize());
    }
}

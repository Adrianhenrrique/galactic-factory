package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Desenha qualquer líquido, deste ou de outro mod, em um bloco ou em uma tela. */
final class FluidDraw {
    private FluidDraw() {}

    private static TextureAtlasSprite sprite(FluidStack fluid) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(IClientFluidTypeExtensions.of(fluid.getFluid()).getStillTexture(fluid));
    }

    /** Caixa de líquido, em pixels de modelo. A largura em volta de zero, sem o fundo, que nunca aparece. */
    static void box(PoseStack pose, MultiBufferSource buffers, FluidStack fluid, float half, float y0, float y1, int light) {
        TextureAtlasSprite sprite = sprite(fluid);
        int color = IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid);
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS));
        int shine = fluid.getFluidType().getLightLevel(fluid) > 0 ? LightTexture.FULL_BRIGHT : light;
        float px = Fx.PX;
        float u0 = sprite.getU((8 - half) / 16);
        float u1 = sprite.getU((8 + half) / 16);
        float v0 = sprite.getV((8 - half) / 16);
        float v1 = sprite.getV((8 + half) / 16);
        float low = sprite.getV(1 - y0 / 16);
        float high = sprite.getV(1 - y1 / 16);
        pose.pushPose();
        for (int side = 0; side < 4; side++) {
            PoseStack.Pose last = pose.last();
            vertex(last, out, half * px, y1 * px, -half * px, u0, high, 0, 0, -1, color, shine);
            vertex(last, out, half * px, y0 * px, -half * px, u0, low, 0, 0, -1, color, shine);
            vertex(last, out, -half * px, y0 * px, -half * px, u1, low, 0, 0, -1, color, shine);
            vertex(last, out, -half * px, y1 * px, -half * px, u1, high, 0, 0, -1, color, shine);
            pose.mulPose(new org.joml.Quaternionf().rotationY((float) Math.PI / 2));
        }
        PoseStack.Pose last = pose.last();
        vertex(last, out, -half * px, y1 * px, -half * px, u0, v0, 0, 1, 0, color, shine);
        vertex(last, out, -half * px, y1 * px, half * px, u0, v1, 0, 1, 0, color, shine);
        vertex(last, out, half * px, y1 * px, half * px, u1, v1, 0, 1, 0, color, shine);
        vertex(last, out, half * px, y1 * px, -half * px, u1, v0, 0, 1, 0, color, shine);
        pose.popPose();
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, float nx, float ny, float nz, int color, int light) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** Coluna de líquido em uma tela, com marcas de nível. */
    static void gauge(GuiGraphics graphics, int x, int y, int w, int h, FluidStack fluid, int capacity) {
        graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, DeviceScreen.GOLD);
        graphics.fill(x, y, x + w, y + h, DeviceScreen.DARK);
        if (!fluid.isEmpty()) {
            TextureAtlasSprite sprite = sprite(fluid);
            int color = IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid);
            int full = Math.max(1, (int) Math.round(h * Math.min(1, fluid.getAmount() / (double) capacity)));
            graphics.enableScissor(x, y + h - full, x + w, y + h);
            for (int ty = y + h - 16; ty > y + h - full - 16; ty -= 16) {
                for (int tx = x; tx < x + w; tx += 16) {
                    graphics.blit(tx, ty, 0, 16, 16, sprite, (color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1);
                }
            }
            graphics.disableScissor();
        }
        for (int i = 1; i < 8; i++) {
            graphics.fill(x, y + h * i / 8, x + (i % 2 == 0 ? w / 3 : w / 5), y + h * i / 8 + 1, 0xA0FFFFFF);
        }
    }
}

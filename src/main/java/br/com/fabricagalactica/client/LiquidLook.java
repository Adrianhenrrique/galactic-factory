package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.joml.Vector3f;

/** Desenho de um líquido e a névoa de quem está dentro dele. */
record LiquidLook(String name, float red, float green, float blue, float sight) implements IClientFluidTypeExtensions {
    @Override
    public ResourceLocation getStillTexture() {
        return ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "block/neon/cosmic_fluids_" + name + "_still");
    }

    @Override
    public ResourceLocation getFlowingTexture() {
        return ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "block/neon/cosmic_fluids_" + name + "_flow");
    }

    @Override
    public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darken, Vector3f color) {
        return new Vector3f(red, green, blue);
    }

    @Override
    public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick, float near, float far, FogShape shape) {
        RenderSystem.setShaderFogStart(0);
        RenderSystem.setShaderFogEnd(sight);
    }
}

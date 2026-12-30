package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.client.ShaderLight;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/**
 * O material da armadura: metal que reflete, relevo, cristal e a galáxia por dentro das chapas. A pele e a luz saem em um desenho só,
 * no lugar do desenho do jogo. Dentro de um pacote do Iris o jogo desenha a pele, e por cima vai uma luz simples, que todos sabem desenhar.
 */
final class ArmorShine extends RenderType {
    /** Como a dos olhos do jogo, mas com o mesmo passo à frente da armadura. Sem ele a luz fica escondida atrás da pele. */
    private static final RenderType PLAIN = plain("light", "_glow");
    private static final RenderType PLAIN_PAINTED = plain("light_painted", "_glow_gray");
    /** Só as linhas e os cristais, acesos por inteiro: para o pacote que apaga a luz de cima. */
    private static final RenderType LINES = lines("lines", "_lines");
    private static final RenderType LINES_PAINTED = lines("lines_painted", "_lines_gray");

    private static RenderType plain(String name, String part) {
        return create("fabrica_galactica_armor_" + name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 16, false, true, CompositeState.builder()
                .setShaderState(RENDERTYPE_EYES_SHADER)
                .setTextureState(new TextureStateShard(texture(part), false, false))
                .setTransparencyState(ADDITIVE_TRANSPARENCY)
                .setWriteMaskState(COLOR_WRITE)
                .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                .createCompositeState(false));
    }

    private static RenderType lines(String name, String part) {
        return create("fabrica_galactica_armor_" + name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 16, false, false, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                .setTextureState(new TextureStateShard(texture(part), false, false))
                .setTransparencyState(NO_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                .createCompositeState(false));
    }

    private static ShaderInstance shader;
    private static final RenderType SHINE = create("fabrica_galactica_armor", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 17, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTextureState(MultiTextureStateShard.builder().add(texture(""), false, false).add(texture("_fx"), false, false).build())
                    .setLightmapState(LIGHTMAP)
                    .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                    .createCompositeState(false));

    /** O reflexo de item encantado, que só cai onde a armadura já foi desenhada. */
    static final RenderType FOIL = create("fabrica_galactica_armor_foil", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 1 << 14, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_ARMOR_ENTITY_GLINT_SHADER)
                    .setTextureState(new TextureStateShard(ItemRenderer.ENCHANTED_GLINT_ENTITY, true, false))
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .setDepthTestState(EQUAL_DEPTH_TEST)
                    .setTransparencyState(GLINT_TRANSPARENCY)
                    .setTexturingState(ENTITY_GLINT_TEXTURING)
                    .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                    .createCompositeState(false));
    /** As luzes em volta: aro, asas, brilhos. */
    static final RenderType LIGHTS = create("fabrica_galactica_armor_lights", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 17, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setWriteMaskState(COLOR_WRITE)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    private ArmorShine(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    private static ResourceLocation texture(String part) {
        return ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/entity/constellation_armor" + part + ".png");
    }

    static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "constellation_armor"),
                    DefaultVertexFormat.NEW_ENTITY), loaded -> shader = loaded);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Um lugar só para todas as armaduras da tela: saem juntas, em uma chamada. A ordem é esta: a pele taparia a luz que viesse antes. */
    static void buffers(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(SHINE);
        event.registerRenderBuffer(FOIL);
        event.registerRenderBuffer(LIGHTS);
    }

    static boolean plain() {
        return shader == null || ShaderLight.pack();
    }

    static RenderType type(boolean plain, ArmorLook look) {
        return !plain ? SHINE : ShaderLight.dimEyes() ? look.painted() ? LINES_PAINTED : LINES : look.painted() ? PLAIN_PAINTED : PLAIN;
    }

    /** O shader lê as duas cores no lugar do tom de dano, que esta armadura não usa: 5 bits de vermelho, 6 de verde, 5 de azul. */
    static int paint(ArmorLook look) {
        return look.painted() ? pack(look.first()) | pack(look.second()) << 16 : 0;
    }

    private static int pack(int color) {
        // Zero quer dizer cor de fábrica, então o preto vira quase preto.
        return Math.max(1, (color >> 19 & 31) << 11 | (color >> 10 & 63) << 5 | color >> 3 & 31);
    }

    /** Dentro de um pacote de shader só dá para uma cor. */
    static int tint(int state, ArmorLook look) {
        return look.painted() ? FastColor.ARGB32.multiply(state, 0xFF000000 | look.first()) : state;
    }

    /** O shader lê no vermelho a energia, no verde o clarão dos poderes e no azul se é para desenhar a galáxia. */
    static int state(boolean plain, boolean powered, float surge, boolean galaxy) {
        if (plain) {
            return powered ? -1 : 0xFF303030;
        }
        return FastColor.ARGB32.color(255, powered ? 255 : 26, (int) (surge * 255), galaxy ? 255 : 0);
    }
}

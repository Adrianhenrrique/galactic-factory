package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * A luz do mod com shaders do Iris. O Iris é opcional, por isso a conversa com ele é por reflexão.
 * Sem shader a luz usa o programa do raio do jogo, mas cada pacote faz o que quer com raios: uns pintam de branco, outros de preto.
 * Por isso ela é guardada e somada à imagem depois que o pacote termina. Assim tem a mesma cara em todos.
 */
public final class ShaderLight {
    public enum Mode { OVERLAY, PACK }

    private static Object api;
    private static Method inUse;
    private static Method inShadow;
    private static boolean overlay;

    static {
        if (ModList.get().isLoaded("iris")) {
            try {
                Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                inUse = type.getMethod("isShaderPackInUse");
                inShadow = type.getMethod("isRenderingShadowPass");
                api = type.getMethod("getInstance").invoke(null);
            } catch (ReflectiveOperationException | LinkageError e) {
                LogUtils.getLogger().warn("Iris was found but could not be read; shader support is limited", e);
            }
        }
    }

    private ShaderLight() {}

    /** Uma vez por tick: o jogador pode trocar de pacote no meio do jogo. */
    static void tick() {
        boolean pack = api != null && ask(inUse);
        overlay = pack && ClientConfig.SHADER_LIGHT.get() == Mode.OVERLAY;
        dimEyes = pack && sildurs();
    }

    /** O mundo está sendo desenhado só para saber onde cai sombra. Luz e holograma não fazem sombra. */
    static boolean shadow() {
        return api != null && ask(inShadow);
    }

    private static boolean ask(Method question) {
        try {
            return (boolean) question.invoke(api);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    static VertexConsumer light(MultiBufferSource buffers, RenderType glow) {
        if (api != null) {
            if (ask(inShadow)) {
                return Nothing.INSTANCE;
            }
            // As telas ficam fora do shader.
            if (overlay && RenderSystem.getProjectionMatrix().m33() == 0) {
                return waiting();
            }
        }
        return buffers.getBuffer(glow);
    }

    // ---------------------------------------------------------------- luz por cima da imagem pronta

    private static ShaderInstance shader;
    private static ByteBufferBuilder memory;
    /** A luz deste quadro, à espera do fim do desenho do mundo. */
    private static BufferBuilder waiting;
    /** Profundidade do mundo sem água, vidro nem mão. */
    private static TextureTarget world;
    /** A mesma, com tudo. Serve para achar a mão. */
    private static TextureTarget all;

    static void register(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "overlay_light"),
                    DefaultVertexFormat.POSITION_COLOR), loaded -> shader = loaded);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Se um pacote do Iris está desenhando o mundo agora. Os programas próprios do mod não funcionam dentro dele. */
    public static boolean pack() {
        return api != null && ask(inUse);
    }

    private static Method packName;
    private static boolean dimEyes;

    /** O Sildur's apaga a luz que o jogo usa nos olhos dos bichos quando ela cai em cima de outra coisa. */
    public static boolean dimEyes() {
        return dimEyes;
    }

    private static boolean sildurs() {
        try {
            if (packName == null) {
                packName = Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName");
            }
            return String.valueOf(packName.invoke(null)).toLowerCase(Locale.ROOT).contains("sildur");
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    static boolean overlay() {
        return overlay;
    }

    private static BufferBuilder waiting() {
        if (waiting == null) {
            if (memory == null) {
                memory = new ByteBufferBuilder(1 << 18);
            }
            waiting = new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        }
        return waiting;
    }

    static void stage(RenderLevelStageEvent event) {
        if (waiting == null) {
            return;
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            // O Iris segura as peças para desenhar juntas mais tarde. Elas têm de estar na imagem para esconder a luz que fica atrás.
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
            world = copyDepth(world);
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            MeshData mesh = waiting.build();
            waiting = null;
            if (mesh == null) {
                return;
            }
            if (shader == null || world == null) {
                mesh.close();
                return;
            }
            all = copyDepth(all);
            draw(mesh, event);
        }
    }

    private static TextureTarget copyDepth(TextureTarget copy) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        // No meio do mundo quem está ligado é o quadro do pacote, e ele tem de continuar ligado.
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (copy == null) {
            copy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        } else if (copy.width != main.width || copy.height != main.height) {
            copy.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        if (main.isStencilEnabled() && !copy.isStencilEnabled()) {
            copy.enableStencil();
        }
        copy.copyDepthFrom(main);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        return copy;
    }

    private static void draw(MeshData mesh, RenderLevelStageEvent event) {
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        shader.setSampler("World", world.getDepthTextureId());
        shader.setSampler("Hand", all.getDepthTextureId());
        shader.setDefaultUniforms(VertexFormat.Mode.QUADS, event.getModelViewMatrix(), event.getProjectionMatrix(), Minecraft.getInstance().getWindow());
        shader.apply();
        VertexBuffer buffer = DefaultVertexFormat.POSITION_COLOR.getImmediateDrawVertexBuffer();
        buffer.bind();
        buffer.upload(mesh);
        buffer.draw();
        shader.clear();
        BufferUploader.reset();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private enum Nothing implements VertexConsumer {
        INSTANCE;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}

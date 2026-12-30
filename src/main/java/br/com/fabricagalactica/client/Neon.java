package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.MachineTier;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Luz neon das máquinas: brilho em volta dos filetes, anéis de energia e faíscas. Tudo soma, nada esconde nada. Medidas em blocos. */
final class Neon {
    static final int WHITE = 0xFFFFFF;
    static final int CYAN = 0x3FD8FF;
    static final int VIOLET = 0xA64DFF;
    static final int MAGENTA = 0xFF5DF0;
    static final int GOLD = 0xFFB83C;
    static final int ORANGE = 0xFF8A1C;

    /** Nível da máquina que está sendo desenhada: troca a cor dos filetes. Só a thread de desenho usa. */
    static MachineTier tier = MachineTier.BASIC;

    private Neon() {}

    private static int strip(int color) {
        return switch (tier) {
            case BASIC -> color;
            case STELLAR -> color == VIOLET || color == GOLD ? CYAN : color;
            case GALACTIC -> color == CYAN || color == GOLD ? MAGENTA : color;
        };
    }

    /** Como o raio do jogo, mas sem gravar profundidade: uma luz não corta a outra. */
    private static final class Type extends RenderType {
        static final RenderType GLOW = create("fabrica_galactica_neon", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                1536, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                        .setWriteMaskState(COLOR_WRITE)
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .createCompositeState(false));

        private Type(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }

    static VertexConsumer light(MultiBufferSource buffers) {
        return ShaderLight.light(buffers, Type.GLOW);
    }

    /** Além daqui um anel tem menos de um pixel de espessura na tela. */
    private static final int FAINT = 52 * 52;

    /** 2 de perto, 1 a meia distância, 0 ao longe, {@link #FAR} bem ao longe, onde só as peças aparecem. */
    static int detail(BlockPos pos) {
        double distance = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        return distance < 14 * 14 ? 2 : distance < 30 * 30 ? 1 : distance < FAINT ? 0 : FAR;
    }

    static final int FAR = -1;

    /** Onde a câmera está no sistema atual. No mundo ela é a origem da tela, e a matriz só gira, desloca e muda o tamanho por igual. */
    private static float cameraX(Matrix4f m) {
        return -(m.m00() * m.m30() + m.m01() * m.m31() + m.m02() * m.m32());
    }

    private static float cameraZ(Matrix4f m) {
        return -(m.m20() * m.m30() + m.m21() * m.m31() + m.m22() * m.m32());
    }

    /** Se o lado do bloco para onde o +Z atual aponta está de costas para a câmera. A origem é o centro do bloco. */
    static boolean hidden(PoseStack pose, float reach) {
        return world() && cameraZ(pose.last().pose()) < reach;
    }

    private static boolean world() {
        return RenderSystem.getProjectionMatrix().m33() == 0;
    }

    /** Face solta, visível dos dois lados. Cada canto com a sua opacidade. */
    static void quad(PoseStack pose, VertexConsumer out, int color,
                     float x0, float y0, float z0, float a0, float x1, float y1, float z1, float a1,
                     float x2, float y2, float z2, float a2, float x3, float y3, float z3, float a3) {
        Matrix4f m = pose.last().pose();
        vertex(m, out, color, x0, y0, z0, a0);
        vertex(m, out, color, x1, y1, z1, a1);
        vertex(m, out, color, x2, y2, z2, a2);
        vertex(m, out, color, x3, y3, z3, a3);
    }

    private static void vertex(Matrix4f m, VertexConsumer out, int color, float x, float y, float z, float alpha) {
        // Conta aberta: a versão pronta cria um vetor por canto.
        out.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                m.m02() * x + m.m12() * y + m.m22() * z + m.m32()).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (Mth.clamp(alpha, 0, 1) * 255));
    }

    /**
     * Anel de energia em volta do eixo Y: fio claro, brilho dos dois lados e uma crista que corre com {@code spin}.
     * {@code tail} de 0 a 1: quanto do anel some atrás da crista (0 = anel inteiro igual).
     */
    static void ring(PoseStack pose, VertexConsumer out, float radius, float width, int color, float alpha, float spin, float tail, int detail) {
        if (detail == FAR) {
            return;
        }
        // Anel pequeno não precisa de tantos lados para parecer redondo.
        int segments = detail == 2 ? radius > 1 ? 48 : 28 : detail == 1 ? 18 : 12;
        for (int i = 0; i < segments; i++) {
            float a = Mth.TWO_PI * i / segments;
            float b = Mth.TWO_PI * (i + 1) / segments;
            float pa = alpha * crest(a - spin, tail);
            float pb = alpha * crest(b - spin, tail);
            float ca = Mth.cos(a);
            float sa = Mth.sin(a);
            float cb = Mth.cos(b);
            float sb = Mth.sin(b);
            float core = width * 0.11F;
            if (detail == 0) {
                // Ao longe, um fio só, da cor do anel.
                core *= 3;
                quad(pose, out, color, ca * radius, -core, sa * radius, pa, cb * radius, -core, sb * radius, pb,
                        cb * radius, core, sb * radius, pb, ca * radius, core, sa * radius, pa);
                continue;
            }
            // Fita em pé e fita deitada: o fio aparece de qualquer ângulo.
            quad(pose, out, WHITE, ca * radius, -core, sa * radius, pa, cb * radius, -core, sb * radius, pb,
                    cb * radius, core, sb * radius, pb, ca * radius, core, sa * radius, pa);
            if (detail == 2) {
                quad(pose, out, WHITE, ca * (radius - core), 0, sa * (radius - core), pa, cb * (radius - core), 0, sb * (radius - core), pb,
                        cb * (radius + core), 0, sb * (radius + core), pb, ca * (radius + core), 0, sa * (radius + core), pa);
            }
            for (int way = -1; way <= 1; way += 2) {
                float w = way * width;
                quad(pose, out, color, ca * radius, 0, sa * radius, pa, cb * radius, 0, sb * radius, pb,
                        cb * radius, w, sb * radius, 0, ca * radius, w, sa * radius, 0);
                quad(pose, out, color, ca * radius, 0, sa * radius, pa, cb * radius, 0, sb * radius, pb,
                        cb * (radius + w), 0, sb * (radius + w), 0, ca * (radius + w), 0, sa * (radius + w), 0);
            }
        }
    }

    private static float crest(float angle, float tail) {
        float turn = Mth.positiveModulo(angle, Mth.TWO_PI) / Mth.TWO_PI;
        return 1 - tail * (1 - turn * turn);
    }

    /** Brilho macio em volta de um retângulo deitado no plano XY local (z = 0), saindo {@code spread} para fora. */
    static void halo(PoseStack pose, VertexConsumer out, float x0, float y0, float x1, float y1, float spread, int color, float alpha) {
        float ox0 = x0 - spread;
        float oy0 = y0 - spread;
        float ox1 = x1 + spread;
        float oy1 = y1 + spread;
        quad(pose, out, color, x0, y0, 0, alpha, x1, y0, 0, alpha, x1, y1, 0, alpha, x0, y1, 0, alpha);
        quad(pose, out, color, x0, y0, 0, alpha, x1, y0, 0, alpha, ox1, oy0, 0, 0, ox0, oy0, 0, 0);
        quad(pose, out, color, x1, y0, 0, alpha, x1, y1, 0, alpha, ox1, oy1, 0, 0, ox1, oy0, 0, 0);
        quad(pose, out, color, x1, y1, 0, alpha, x0, y1, 0, alpha, ox0, oy1, 0, 0, ox1, oy1, 0, 0);
        quad(pose, out, color, x0, y1, 0, alpha, x0, y0, 0, alpha, ox0, oy0, 0, 0, ox0, oy1, 0, 0);
    }

    /**
     * Troca o giro acumulado pelo da câmera, mantendo lugar e tamanho. Em uma tela, onde a projeção é reta, olha para quem está jogando.
     * Use entre pushPose e popPose.
     */
    static void faceCamera(PoseStack pose) {
        Matrix4f m = pose.last().pose();
        float size = (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
        Matrix3f turn = new Matrix3f();
        if (RenderSystem.getProjectionMatrix().m33() == 0) {
            turn.rotation(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        }
        m.set3x3(turn.scale(size));
    }

    /** Bola de luz virada para a câmera, no ponto atual. */
    static void orb(PoseStack pose, VertexConsumer out, float radius, int color, float alpha) {
        pose.pushPose();
        faceCamera(pose);
        for (int i = 0; i < 8; i += 2) {
            float a = Mth.TWO_PI * i / 8;
            float b = Mth.TWO_PI * (i + 1) / 8;
            float c = Mth.TWO_PI * (i + 2) / 8;
            quad(pose, out, color, 0, 0, 0, alpha, Mth.cos(a) * radius, Mth.sin(a) * radius, 0, 0,
                    Mth.cos(b) * radius, Mth.sin(b) * radius, 0, 0, Mth.cos(c) * radius, Mth.sin(c) * radius, 0, 0);
        }
        pose.popPose();
    }

    /** Faísca: cubinho de luz de meia aresta {@code half}. */
    static void spark(PoseStack pose, VertexConsumer out, float x, float y, float z, float half, int color, float alpha) {
        quad(pose, out, color, x - half, y - half, z, alpha, x + half, y - half, z, alpha, x + half, y + half, z, alpha, x - half, y + half, z, alpha);
        quad(pose, out, color, x, y - half, z - half, alpha, x, y - half, z + half, alpha, x, y + half, z + half, alpha, x, y + half, z - half, alpha);
        quad(pose, out, color, x - half, y, z - half, alpha, x + half, y, z - half, alpha, x + half, y, z + half, alpha, x - half, y, z + half, alpha);
    }

    /** Coluna de luz em Y que pode afinar e sumir. */
    static void column(PoseStack pose, VertexConsumer out, float r0, float r1, float y0, float y1, int color, float alpha0, float alpha1) {
        for (int i = 0; i < 4; i++) {
            float ax = i == 0 || i == 3 ? -1 : 1;
            float az = i < 2 ? -1 : 1;
            float bx = i < 2 ? 1 : -1;
            float bz = i == 0 || i == 3 ? -1 : 1;
            quad(pose, out, color, ax * r0, y0, az * r0, alpha0, bx * r0, y0, bz * r0, alpha0,
                    bx * r1, y1, bz * r1, alpha1, ax * r1, y1, az * r1, alpha1);
        }
    }

    /**
     * Brilho dos filetes do corpo comum, com o centro do bloco na origem e y = 0 no chão.
     * {@code height}: altura do tampo em pixels.
     */
    static void chassis(PoseStack pose, VertexConsumer out, float height, int light, int side, int edge, float alpha) {
        light = strip(light);
        side = strip(side);
        edge = strip(edge);
        float px = Fx.PX;
        float y0 = 2 * px;
        float y1 = (height - 1.5F) * px;
        Matrix4f m = pose.last().pose();
        boolean world = world();
        float cx = cameraX(m);
        float cz = cameraZ(m);
        for (int face = 0; face < 4; face++) {
            // O corpo da máquina esconde os lados que olham para longe da câmera.
            if (world && (face == 0 ? cz : face == 1 ? cx : face == 2 ? -cz : -cx) < 0.35F) {
                continue;
            }
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationY(face * Mth.HALF_PI));
            pose.translate(0, 0, 8.05F * px);
            for (int way = -1; way <= 1; way += 2) {
                float x = way * 6.375F * px;
                halo(pose, out, x - 0.375F * px, y0, x + 0.375F * px, y1, 1.4F * px, face % 2 == 0 == way > 0 ? light : side, alpha * 0.4F);
            }
            pose.translate(0, 0, -0.7F * px);
            halo(pose, out, -5 * px, (height - 1.75F) * px, 5 * px, (height - 1.25F) * px, 1.2F * px, edge, alpha * 0.35F);
            pose.popPose();
        }
    }
}

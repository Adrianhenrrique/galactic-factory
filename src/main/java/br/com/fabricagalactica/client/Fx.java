package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Peças móveis e luz aditiva usadas pelos dois renderizadores. Medidas em blocos. */
final class Fx {
    static final float PX = 1 / 16F;
    static final int WHITE = 0xFFFFFF;
    static final int CYAN = 0x6FF2E0;
    static final int VIOLET = 0xB06CFF;
    static final int MAGENTA = 0xEE6FCF;
    static final int ORANGE = 0xFFA63C;

    private Fx() {}

    /** {@link Mth#sin} trava com ângulos enormes, e estes crescem enquanto a máquina ficar ligada. */
    static float sin(double angle) {
        return (float) Math.sin(angle);
    }

    static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "block/part/" + name));
    }

    static void renderPart(ModelResourceLocation part, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        renderPart(part, pose, buffers, light, overlay, WHITE);
    }

    /** A cor vale para as faces com tintindex. */
    static void renderPart(ModelResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light, int overlay, int color) {
        VertexConsumer out = buffers.getBuffer(Sheets.cutoutBlockSheet());
        PoseStack.Pose last = pose.last();
        Matrix4f m = last.pose();
        Part part = part(id);
        for (Direction side : SIDES) {
            last.transformNormal(side.getStepX(), side.getStepY(), side.getStepZ(), NORMALS[side.ordinal()]);
        }
        // No mundo a câmera é a origem: a face virada para o outro lado nem é enviada. Em telas a projeção é reta e isso não vale.
        boolean world = RenderSystem.getProjectionMatrix().m33() == 0;
        if (world) {
            m.invertAffine(INVERSE);
        }
        float[] at = part.at;
        for (int quad = 0; quad < part.side.length; quad++) {
            int q = quad * 20;
            if (world) {
                int n = quad * 3;
                float behind = part.facing[n] * (at[q] - INVERSE.m30()) + part.facing[n + 1] * (at[q + 1] - INVERSE.m31())
                        + part.facing[n + 2] * (at[q + 2] - INVERSE.m32());
                // A folga cobre o balanço da visão ao andar.
                if (behind > 0.08F) {
                    continue;
                }
            }
            int tint = 0xFF000000 | (part.tinted[quad] ? color : WHITE);
            Vector3f normal = NORMALS[part.side[quad]];
            for (int v = q; v < q + 20; v += 5) {
                float x = at[v];
                float y = at[v + 1];
                float z = at[v + 2];
                int baked = part.light[v / 5];
                out.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                        m.m02() * x + m.m12() * y + m.m22() * z + m.m32(), tint, at[v + 3], at[v + 4], overlay,
                        Math.max(light & 0xFFFF, baked & 0xFFFF) | Math.max(light >>> 16, baked >>> 16) << 16, normal.x, normal.y, normal.z);
            }
        }
    }

    private static final Direction[] SIDES = Direction.values();
    private static final Vector3f[] NORMALS = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private static final Matrix4f INVERSE = new Matrix4f();

    /** Faces já abertas em números: por canto, x, y, z, u e v; por face, para onde ela olha de verdade. */
    private record Part(BakedModel model, float[] at, int[] light, float[] facing, int[] side, boolean[] tinted) {}

    private static final Map<ModelResourceLocation, Part> PARTS = new HashMap<>();

    /** Pedir as faces ao modelo a cada quadro cria listas e sorteios à toa, e uma peça nunca muda. */
    private static Part part(ModelResourceLocation id) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        Part part = PARTS.get(id);
        // Recarregar os recursos troca o modelo.
        if (part == null || part.model != model) {
            RandomSource random = RandomSource.create(42);
            List<BakedQuad> quads = new ArrayList<>();
            for (Direction side : SIDES) {
                quads.addAll(model.getQuads(null, side, random, ModelData.EMPTY, Sheets.cutoutBlockSheet()));
            }
            quads.addAll(model.getQuads(null, null, random, ModelData.EMPTY, Sheets.cutoutBlockSheet()));
            part = open(model, quads);
            PARTS.put(id, part);
        }
        return part;
    }

    private static Part open(BakedModel model, List<BakedQuad> quads) {
        int count = quads.size();
        Part part = new Part(model, new float[count * 20], new int[count * 4], new float[count * 3], new int[count], new boolean[count]);
        for (int i = 0; i < count; i++) {
            BakedQuad quad = quads.get(i);
            int[] data = quad.getVertices();
            Vector3f[] corner = new Vector3f[4];
            for (int v = 0; v < 4; v++) {
                // Formato BLOCK: posição, cor, uv, luz e normal, em oito inteiros.
                int from = v * 8;
                int to = i * 20 + v * 5;
                corner[v] = new Vector3f(Float.intBitsToFloat(data[from]), Float.intBitsToFloat(data[from + 1]), Float.intBitsToFloat(data[from + 2]));
                part.at[to] = corner[v].x;
                part.at[to + 1] = corner[v].y;
                part.at[to + 2] = corner[v].z;
                part.at[to + 3] = Float.intBitsToFloat(data[from + 4]);
                part.at[to + 4] = Float.intBitsToFloat(data[from + 5]);
                part.light[i * 4 + v] = data[from + 6];
            }
            Vector3f facing = corner[2].sub(corner[0], new Vector3f()).cross(corner[3].sub(corner[1], new Vector3f()));
            if (facing.lengthSquared() > 0) {
                facing.normalize();
            }
            part.facing[i * 3] = facing.x;
            part.facing[i * 3 + 1] = facing.y;
            part.facing[i * 3 + 2] = facing.z;
            part.side[i] = quad.getDirection().ordinal();
            part.tinted[i] = quad.isTinted();
        }
        return part;
    }

    static VertexConsumer light(MultiBufferSource buffers) {
        return ShaderLight.light(buffers, RenderType.lightning());
    }

    /** Direção da estrela-guia. Gira com a hora do mundo e é a mesma para todos os coletores. */
    static Vec3 starDirection(Level level, float partialTick, float tiltDegrees) {
        float around = level.getTimeOfDay(partialTick) * Mth.TWO_PI;
        float tilt = tiltDegrees * Mth.DEG_TO_RAD;
        return new Vec3(Mth.sin(tilt) * Mth.cos(around), Mth.cos(tilt), Mth.sin(tilt) * Mth.sin(around));
    }

    /** Gira o sistema para o eixo Y apontar em {@code direction}. */
    static void aim(PoseStack pose, Vec3 direction) {
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0,
                (float) direction.x, (float) direction.y, (float) direction.z));
    }

    /** Feixe ao longo do eixo Y: miolo branco e halo colorido, de y0 até y1. */
    static void beam(PoseStack pose, VertexConsumer out, float radius, float y0, float y1, int color, float alpha) {
        Matrix4f matrix = pose.last().pose();
        // O miolo vem antes: o halo grava profundidade e o esconderia.
        prism(matrix, out, radius * 0.4F, radius * 0.4F, y0, y1, WHITE, alpha, alpha);
        prism(matrix, out, radius, radius, y0, y1, color, alpha * 0.45F, alpha * 0.45F);
    }

    /**
     * Feixe que engrossa ao longe, para não virar uma linha falhada. Perto da base a energia desce em ondas: é o próprio
     * feixe que incha, porque luz desenhada por fora esconderia pedaços dele.
     */
    static void farBeam(PoseStack pose, VertexConsumer out, float radius, float length, int color, float alpha, double clock,
                        Vec3 base, Vec3 direction, Frustum frustum, int detail) {
        Matrix4f matrix = pose.last().pose();
        // De longe as ondas da base não se veem, e o feixe vai em pedaços inteiros.
        float step = detail == 2 ? 1.5F : 3;
        for (float y0 = 0; y0 < length; ) {
            // Pedaços de 12 blocos perto da base e de 32 dali em diante: o que está fora da tela nem é calculado.
            boolean near = y0 < 48;
            float end = Math.min(length, y0 + (near ? 12 : 32));
            if (visible(frustum, base, direction, y0, end, radius * 2.3F + end * 0.002F)) {
                float r0 = width(radius, y0, clock);
                for (float from = y0; from < end; ) {
                    float to = near && detail > 0 ? Math.min(end, from + step) : end;
                    float r1 = width(radius, to, clock);
                    side(matrix, out, r0 * 0.4F, r1 * 0.4F, from, to, WHITE, alpha);
                    side(matrix, out, r0, r1, from, to, color, alpha * 0.45F);
                    from = to;
                    r0 = r1;
                }
            }
            y0 = end;
        }
    }

    private static float width(float radius, float y, double clock) {
        return (y < 48 ? radius * wave(y, clock) : radius) + y * 0.002F;
    }

    /** Se a caixa em volta de um pedaço do feixe aparece na tela. Medidas no mundo. */
    static boolean visible(Frustum frustum, Vec3 base, Vec3 direction, float y0, float y1, float radius) {
        return frustum == null || frustum.isVisible(new AABB(
                base.x + direction.x * y0, base.y + direction.y * y0, base.z + direction.z * y0,
                base.x + direction.x * y1, base.y + direction.y * y1, base.z + direction.z * y1).inflate(radius * 1.5));
    }

    /**
     * Coluna fechada vista do mundo, com a câmera na origem. Cada parede só aparece por um dos lados, então manda só esse:
     * o jogo descartaria o outro, mas depois de calcular e ordenar.
     */
    private static void side(Matrix4f m, VertexConsumer out, float r0, float r1, float y0, float y1, int color, float alpha) {
        float ox = m.m30();
        float oy = m.m31();
        float oz = m.m32();
        // Câmera no sistema do feixe. A matriz só gira e desloca, então a inversa é a transposta.
        float cx = -(m.m00() * ox + m.m01() * oy + m.m02() * oz);
        float cy = -(m.m10() * ox + m.m11() * oy + m.m12() * oz);
        float cz = -(m.m20() * ox + m.m21() * oy + m.m22() * oz);
        float slope = (r1 - r0) / (y1 - y0);
        float reach = r0 + slope * (cy - y0);
        for (int side = 0; side < 4; side++) {
            float ax = side == 0 || side == 3 ? -1 : 1;
            float az = side < 2 ? -1 : 1;
            float bx = side < 2 ? 1 : -1;
            float bz = side == 0 || side == 3 ? -1 : 1;
            // Distância da câmera até o plano da parede: positiva do lado de fora.
            float outside = ((ax + bx) * cx + (az + bz) * cz) / 2 - reach;
            // Quase de perfil, o balanço da visão ao andar pode trocar o lado: manda os dois.
            if (outside > -0.5F) {
                vertex(m, out, color, ax * r1, y1, az * r1, alpha);
                vertex(m, out, color, bx * r1, y1, bz * r1, alpha);
                vertex(m, out, color, bx * r0, y0, bz * r0, alpha);
                vertex(m, out, color, ax * r0, y0, az * r0, alpha);
            }
            if (outside < 0.5F) {
                vertex(m, out, color, ax * r0, y0, az * r0, alpha);
                vertex(m, out, color, bx * r0, y0, bz * r0, alpha);
                vertex(m, out, color, bx * r1, y1, bz * r1, alpha);
                vertex(m, out, color, ax * r1, y1, az * r1, alpha);
            }
        }
    }

    private static float wave(float y, double clock) {
        float fade = Mth.clamp(1 - y / 48, 0, 1);
        float crest = Math.max(0, sin(y * 0.6 + clock * 0.18));
        return 1 + 1.3F * fade * crest * crest * crest;
    }

    /** Coluna de quatro lados que pode afinar e sumir ao longo da altura. */
    static void prism(Matrix4f matrix, VertexConsumer out, float r0, float r1, float y0, float y1,
                      int color, float alpha0, float alpha1) {
        for (int side = 0; side < 4; side++) {
            float ax = side == 0 || side == 3 ? -1 : 1;
            float az = side < 2 ? -1 : 1;
            float bx = side < 2 ? 1 : -1;
            float bz = side == 0 || side == 3 ? -1 : 1;
            quad(matrix, out, color,
                    ax * r0, y0, az * r0, alpha0,
                    bx * r0, y0, bz * r0, alpha0,
                    bx * r1, y1, bz * r1, alpha1,
                    ax * r1, y1, az * r1, alpha1);
        }
    }

    /** Cubo de luz de meia aresta {@code half} em volta da origem. */
    static void shell(PoseStack pose, VertexConsumer out, float half, int color, float alpha) {
        Matrix4f matrix = pose.last().pose();
        prism(matrix, out, half, half, -half, half, color, alpha, alpha);
        for (int way = -1; way <= 1; way += 2) {
            float y = way * half;
            quad(matrix, out, color, -half, y, -half, alpha, half, y, -half, alpha, half, y, half, alpha, -half, y, half, alpha);
        }
    }

    /** Anel quadrado deitado no chão, no mesmo jeito de pixel do resto do mod. */
    static void ring(PoseStack pose, VertexConsumer out, float radius, float width, int color, float alpha) {
        Matrix4f matrix = pose.last().pose();
        for (int side = 0; side < 4; side++) {
            float a = side * Mth.HALF_PI + Mth.PI / 4;
            float b = a + Mth.HALF_PI;
            float outer = radius * Mth.SQRT_OF_TWO;
            float inner = (radius - width) * Mth.SQRT_OF_TWO;
            quad(matrix, out, color,
                    Mth.cos(a) * outer, 0, Mth.sin(a) * outer, alpha, Mth.cos(b) * outer, 0, Mth.sin(b) * outer, alpha,
                    Mth.cos(b) * inner, 0, Mth.sin(b) * inner, alpha, Mth.cos(a) * inner, 0, Mth.sin(a) * inner, alpha);
        }
    }

    /** Estrela no plano perpendicular ao feixe, na altura y: halo, quatro pontas longas e quatro curtas. */
    static void star(PoseStack pose, VertexConsumer out, float y, float radius, float spin, float alpha) {
        Matrix4f matrix = pose.last().pose();
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI;
            float r = radius * 0.7F;
            quad(matrix, out, VIOLET,
                    0, y + radius * 0.06F, 0, alpha * 0.7F,
                    Mth.cos(a) * r, y + radius * 0.06F, Mth.sin(a) * r, 0,
                    Mth.cos(a + Mth.PI / 4) * r, y + radius * 0.06F, Mth.sin(a + Mth.PI / 4) * r, 0,
                    Mth.cos(a + Mth.HALF_PI) * r, y + radius * 0.06F, Mth.sin(a + Mth.HALF_PI) * r, 0);
        }
        spikes(matrix, out, y + radius * 0.03F, radius * 0.55F, radius * 0.12F, spin + Mth.PI / 4, CYAN, alpha);
        spikes(matrix, out, y, radius, radius * 0.13F, spin, WHITE, alpha);
    }

    private static void spikes(Matrix4f matrix, VertexConsumer out, float y, float length, float waist,
                               float spin, int color, float alpha) {
        for (int i = 0; i < 4; i++) {
            float a = spin + i * Mth.HALF_PI;
            float left = a - Mth.PI / 4;
            float right = a + Mth.PI / 4;
            quad(matrix, out, color,
                    0, y, 0, alpha,
                    Mth.cos(left) * waist, y, Mth.sin(left) * waist, alpha * 0.8F,
                    Mth.cos(a) * length, y, Mth.sin(a) * length, 0,
                    Mth.cos(right) * waist, y, Mth.sin(right) * waist, alpha * 0.8F);
        }
    }

    /** Emite a face nos dois sentidos, para ser vista dos dois lados. */
    private static void quad(Matrix4f m, VertexConsumer out, int color,
                             float x0, float y0, float z0, float a0, float x1, float y1, float z1, float a1,
                             float x2, float y2, float z2, float a2, float x3, float y3, float z3, float a3) {
        vertex(m, out, color, x0, y0, z0, a0);
        vertex(m, out, color, x1, y1, z1, a1);
        vertex(m, out, color, x2, y2, z2, a2);
        vertex(m, out, color, x3, y3, z3, a3);
        vertex(m, out, color, x3, y3, z3, a3);
        vertex(m, out, color, x2, y2, z2, a2);
        vertex(m, out, color, x1, y1, z1, a1);
        vertex(m, out, color, x0, y0, z0, a0);
    }

    private static void vertex(Matrix4f m, VertexConsumer out, int color, float x, float y, float z, float alpha) {
        out.addVertex(m, x, y, z).setColor(color >> 16 & 255, color >> 8 & 255, color & 255,
                (int) (Mth.clamp(alpha, 0, 1) * 255));
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.StarStage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A estrela viva dentro da câmara, em cada fase, e a câmara trabalhando para segurá-la.
 * Medidas em blocos, com o centro da câmara na origem.
 */
final class StarFx {
    // Antes das cores: elas guardam a textura, e a ordem do arquivo é a ordem em que tudo nasce.
    private static final ResourceLocation SURFACE = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "block/star_surface");
    /** Branca e azul: a outra puxa para o vermelho. */
    private static final ResourceLocation DWARF_SURFACE = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "block/dwarf_surface");

    /** Miolo e borda da estrela, o brilho em volta e a cor da contenção. */
    private record Look(int core, int edge, int glow, int accent, ResourceLocation skin) {
        Look(int core, int edge, int glow, int accent) {
            this(core, edge, glow, accent, SURFACE);
        }
    }

    private static final Look PROTOSTAR = new Look(0xFFB45A, 0xB42C08, 0xFF6A1C, Neon.MAGENTA);
    private static final Look YELLOW = new Look(0xFFF08C, 0xFF7A04, 0xFFB028, Neon.CYAN);
    private static final Look GIANT = new Look(0xFFB45A, 0xB4140A, 0xFF3414, Neon.ORANGE);
    private static final Look HOLE = new Look(0xFFFFFF, Neon.ORANGE, Neon.VIOLET, Neon.CYAN);

    private static final Look DWARF = new Look(0xFFFFFF, 0x7FD4FF, 0x2FB4FF, Neon.CYAN);
    private static final Look FEVER = new Look(0xFFF0C0, 0xFF3A08, 0xFF5A1C, Neon.ORANGE);

    private static final int[] DUST_COLOR = {0xFFC27A, 0xFF6A1C, 0xFF5DF0};
    private static final float[] DUST_ALPHA = {0.8F, 0.55F, 0.3F};
    private static final int[] DISK_COLOR = {0xFFE2B0, 0xFFA83C, 0xFF6A14, 0xC23AE0, 0x5A22B8};
    private static final float[] DISK_ALPHA = {0.8F, 0.75F, 0.6F, 0.42F, 0.25F};

    /** Onde os oito feixes nascem: os cantos de dentro. */
    private static final float CORNER = 1.42F;
    /** Raio do disco do buraco negro. */
    private static final float DISK = 1.42F;
    /** Contorno da janela, que tem os cantos cortados. */
    private static final float[] WINDOW_X = {1.81F, 1.15F, -1.15F, -1.81F, -1.81F, -1.15F, 1.15F, 1.81F};
    private static final float[] WINDOW_Y = {1.15F, 1.81F, 1.81F, 1.15F, -1.15F, -1.81F, -1.81F, -1.15F};

    /** Bola feita de um cubo inchado: pontos de cada face, com n divisões por lado. */
    private static final Ball FINE = new Ball(9);
    private static final Ball COARSE = new Ball(5);

    /** Lugar da câmera no sistema atual, ou só a direção dela em uma tela. Atualizado por {@link #look}. */
    private static final Vector3f EYE = new Vector3f();
    private static boolean flat;

    private StarFx() {}

    private static final class Ball {
        private static final int[][] FACES = {
                {1, 0, 0, 0, 0, -1, 0, 1, 0}, {-1, 0, 0, 0, 0, 1, 0, 1, 0}, {0, 1, 0, 1, 0, 0, 0, 0, -1},
                {0, -1, 0, 1, 0, 0, 0, 0, 1}, {0, 0, 1, 1, 0, 0, 0, 1, 0}, {0, 0, -1, -1, 0, 0, 0, 1, 0}};
        private final int n;
        private final float[] points;

        Ball(int n) {
            this.n = n;
            int row = n + 1;
            points = new float[6 * row * row * 3];
            for (int face = 0; face < 6; face++) {
                int[] f = FACES[face];
                for (int i = 0; i < row; i++) {
                    for (int j = 0; j < row; j++) {
                        double u = Math.tan((2.0 * i / n - 1) * Math.PI / 4);
                        double v = Math.tan((2.0 * j / n - 1) * Math.PI / 4);
                        double x = f[0] + f[3] * u + f[6] * v;
                        double y = f[1] + f[4] * u + f[7] * v;
                        double z = f[2] + f[5] * u + f[8] * v;
                        double length = Math.sqrt(x * x + y * y + z * z);
                        int at = ((face * row + i) * row + j) * 3;
                        points[at] = (float) (x / length);
                        points[at + 1] = (float) (y / length);
                        points[at + 2] = (float) (z / length);
                    }
                }
            }
        }
    }

    /** 2 de perto, 1 a meia distância, 0 ao longe. A câmara é grande, então os limites são maiores que os das máquinas. */
    static int detail(double distanceSqr) {
        return distanceSqr < 28 * 28 ? 2 : distanceSqr < 64 * 64 ? 1 : 0;
    }

    private static Look look(StarStage stage) {
        return switch (stage) {
            case PROTOSTAR -> PROTOSTAR;
            case RED_GIANT -> GIANT;
            case BLACK_HOLE -> HOLE;
            default -> YELLOW;
        };
    }

    /** Perto do colapso, de 0 a 1. */
    private static float unrest(StarStage stage, float mass) {
        return stage == StarStage.RED_GIANT && !ClientConfig.REDUCE_MOTION.get() ? Mth.clamp((mass - 6_500) / 1_500, 0, 1) : 0;
    }

    /**
     * @param burst de 1 a 0 logo depois de mudar de fase
     * @param world falso em telas, onde só cabe a estrela
     */
    static void render(StarStage stage, StarStage before, float mass, float burst, float time, int detail, boolean world, PoseStack pose, MultiBufferSource buffers) {
        boolean alive = stage != StarStage.EMPTY && mass >= 1;
        if (alive) {
            // O colapso: a gigante encolhe até um ponto e só então aparece o buraco.
            boolean falling = stage == StarStage.BLACK_HOLE && burst > 0.6F;
            float radius = falling ? 0 : stage == StarStage.BLACK_HOLE ? 0.36F + 0.2F * Math.min(1, mass / StarStage.COLLAPSE_MASS) : radius(stage, mass, time);
            if (falling) {
                float left = (burst - 0.6F) / 0.4F;
                star(StarStage.RED_GIANT, 5_000, Math.max(0.05F, 1.1F * left * left), time * 3, detail, pose, buffers);
            } else if (stage == StarStage.BLACK_HOLE) {
                blackHole(radius, time, detail, pose, buffers);
            } else {
                star(stage, mass, radius, time, detail, pose, buffers);
            }
            VertexConsumer out = Neon.light(buffers);
            containment(stage, mass, radius, time, detail, pose, out);
            if (world) {
                chamber(stage, mass, time, detail, pose, out);
            }
        }
        if (burst > 0) {
            float left = stage == StarStage.BLACK_HOLE ? Math.min(1, burst / 0.6F) : burst;
            if (stage != StarStage.BLACK_HOLE || burst <= 0.6F) {
                flash(look(stage == StarStage.EMPTY ? before : stage), left, pose, Neon.light(buffers));
            }
        }
    }

    private static float radius(StarStage stage, float mass, float time) {
        boolean giant = stage == StarStage.RED_GIANT;
        float radius = 0.42F + 0.74F * Mth.sqrt(Math.min(1, mass / StarStage.COLLAPSE_MASS));
        return radius * (1 + (giant ? 0.045F : 0.022F) * Fx.sin(time * (giant ? 0.07 : 0.12)) + 0.02F * unrest(stage, mass) * Fx.sin(time * 1.3));
    }

    /** Clarão e onda de choque. */
    private static void flash(Look look, float left, PoseStack pose, VertexConsumer out) {
        float gone = 1 - left;
        glow(pose, out, 1.2F + 2.4F * gone, look.core, left * left, 16);
        glow(pose, out, 2 + 3 * gone, look.glow, 0.7F * left, 16);
        Neon.ring(pose, out, 0.5F + 5 * Mth.sqrt(gone), 0.5F, look.glow, left, 0, 0, 2);
        pose.pushPose();
        Neon.faceCamera(pose);
        rim(pose, out, 0.4F + 3 * gone, 0.7F + 3.5F * gone, look.core, 0.8F * left, 0, false, 32);
        pose.popPose();
    }

    // ---------------------------------------------------------------- a estrela

    private static void star(StarStage stage, float mass, float r, float time, int detail, PoseStack pose, MultiBufferSource buffers) {
        star(look(stage), stage == StarStage.RED_GIANT, stage == StarStage.PROTOSTAR, unrest(stage, mass), r, time, detail, pose, buffers);
    }

    /**
     * A anã branca do reator e as três órbitas em volta. Quente demais, avermelha e treme.
     *
     * @param power de 0 a 1
     */
    static void dwarf(float power, float heat, float burst, float time, int detail, PoseStack pose, MultiBufferSource buffers) {
        if (power < 0.02F) {
            return;
        }
        float fever = Mth.clamp((heat - 78) / 18, 0, 1);
        // Os pacotes de shader amarelam o que brilha. Com eles a superfície já sai mais azul.
        boolean pack = ShaderLight.pack();
        Look look = new Look(blend(pack ? 0x86C6FF : DWARF.core, FEVER.core, fever), blend(pack ? 0x3A8EFF : DWARF.edge, FEVER.edge, fever), blend(DWARF.glow, FEVER.glow, fever), Neon.CYAN, DWARF_SURFACE);
        pose.pushPose();
        pose.scale(2, 2, 2);
        float r = (0.35F + 0.65F * power) * (1.02F + 0.02F * Fx.sin(time * 0.12)) * Math.min(1, power * 4);
        star(look, false, false, ClientConfig.REDUCE_MOTION.get() ? 0 : fever, r, time, detail, pose, buffers);
        VertexConsumer out = Neon.light(buffers);
        // O clarão: ciano bem aberto e branco colado na estrela.
        glow(pose, out, r * 3.1F, look.glow, 0.4F * power, detail == 2 ? 24 : 12);
        glow(pose, out, r * 1.75F, blend(look.core, look.glow, 0.25F), 0.55F * power, detail == 2 ? 24 : 12);
        for (int i = 0; i < ORBITS.length; i++) {
            float[] orbit = ORBITS[i];
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(orbit[1] + time * 0.15F * (i % 2 == 0 ? 1 : -1) % 360));
            pose.mulPose(Axis.ZP.rotationDegrees(orbit[2]));
            float spin = time * (0.05F + 0.012F * i) % Mth.TWO_PI;
            int color = blend(i % 2 == 0 ? Neon.CYAN : Neon.MAGENTA, FEVER.glow, fever);
            orbit(pose, out, orbit[0], color, power, spin, detail);
            if (detail > 0) {
                Neon.spark(pose, out, Mth.cos(spin) * orbit[0], 0, Mth.sin(spin) * orbit[0], 0.05F, Neon.WHITE, power);
            }
            pose.popPose();
        }
        if (burst > 0) {
            flash(look, burst, pose, out);
        }
        pose.popPose();
    }

    /** Raio, volta e inclinação de cada órbita, com metade do tamanho real. */
    private static final float[][] ORBITS = {{1.75F, 0, 9}, {2.05F, 70, -13}, {2.4F, 150, 17}, {2.65F, 230, -8}};

    /** Traço grosso e colorido, com um miolo claro, que some na ponta de trás. Em duas fitas, para aparecer de qualquer lado. */
    private static void orbit(PoseStack pose, VertexConsumer out, float r, int color, float power, float spin, int detail) {
        int sides = detail == 2 ? 56 : detail == 1 ? 32 : 20;
        for (int i = 0; i < sides; i++) {
            float a = Mth.TWO_PI * i / sides;
            float b = Mth.TWO_PI * (i + 1) / sides;
            float pa = power * tail(a - spin);
            float pb = power * tail(b - spin);
            float ax = Mth.cos(a);
            float az = Mth.sin(a);
            float bx = Mth.cos(b);
            float bz = Mth.sin(b);
            for (int k = 0; k < (detail == 2 ? 3 : 1); k++) {
                float w = k == 0 ? 0.028F : k == 1 ? 0.1F : 0.01F;
                float strong = k == 0 ? 0.95F : k == 1 ? 0.22F : 0.8F;
                int c = k == 2 ? Neon.WHITE : color;
                Neon.quad(pose, out, c, ax * r, -w, az * r, pa * strong, bx * r, -w, bz * r, pb * strong, bx * r, w, bz * r, pb * strong, ax * r, w, az * r, pa * strong);
                Neon.quad(pose, out, c, ax * (r - w), 0, az * (r - w), pa * strong, bx * (r - w), 0, bz * (r - w), pb * strong,
                        bx * (r + w), 0, bz * (r + w), pb * strong, ax * (r + w), 0, az * (r + w), pa * strong);
            }
        }
    }

    private static float tail(float angle) {
        return 0.3F + 0.7F * Mth.frac(angle / Mth.TWO_PI + 4);
    }

    static int blend(int from, int to, float t) {
        return shade(from, to, t, 1) & 0xFFFFFF;
    }

    /** Fio de luz entre dois pontos, sempre de frente para quem olha. */
    static void beam(PoseStack pose, VertexConsumer out, int color, float x0, float y0, float z0, float x1, float y1, float z1, float width, float alpha) {
        look(pose);
        line(pose, out, Neon.WHITE, x0, y0, z0, width * 0.25F, alpha, x1, y1, z1, width * 0.25F, alpha);
        line(pose, out, color, x0, y0, z0, width, alpha * 0.6F, x1, y1, z1, width, alpha * 0.6F);
    }

    private static void star(Look look, boolean giant, boolean dusty, float unrest, float r, float time, int detail, PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        if (unrest > 0) {
            int jolt = (int) (time * 2) & 1023;
            pose.translate(noise(jolt) * 0.02F * unrest, noise(jolt + 9) * 0.02F * unrest, noise(jolt + 5) * 0.02F * unrest);
        }
        Quaternionf spin = new Quaternionf().rotationY(time * 0.5F % 360 * Mth.DEG_TO_RAD).rotateZ(12 * Mth.DEG_TO_RAD);
        ball(pose, buffers, detail == 0 ? COARSE : FINE, r, spin, look, giant ? 0.5F : 0.3F, giant ? 1 : 1.6F, time);

        VertexConsumer out = Neon.light(buffers);
        float beat = 1 + 0.08F * Fx.sin(time * 0.09) + 0.25F * unrest * Fx.sin(time * 0.8);
        glow(pose, out, r * 2.1F, look.glow, 0.55F * beat, detail == 2 ? 20 : 12);
        glow(pose, out, r * 1.25F, look.core, 0.5F, detail == 2 ? 20 : 12);
        pose.pushPose();
        Neon.faceCamera(pose);
        int sides = detail == 2 ? 44 : detail == 1 ? 28 : 16;
        rim(pose, out, r * 0.96F, r * 1.16F, look.core, 0.75F * beat, 0, false, sides);
        rim(pose, out, r, r * 1.55F, look.glow, 0.5F * beat, 0, false, sides);
        if (detail > 0) {
            crown(pose, out, r, look.glow, 0.35F * beat, time);
        }
        pose.popPose();
        if (detail > 0) {
            prominences(pose, out, r, look, giant, spin, time, detail);
            embers(pose, out, r, look, time, detail == 2 ? 16 : 8);
        }
        if (dusty) {
            // A poeira que ainda está caindo na estrela.
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(14));
            pose.mulPose(Axis.YP.rotationDegrees(-time * 1.1F % 360));
            spiral(pose, out, r * 1.25F, 1.25F, DUST_COLOR, DUST_ALPHA, 1, 3, 1.7F, detail == 2 ? 5 : 3, detail == 2 ? 48 : 24, time, false);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Superfície opaca: clara no meio, escura na borda, com manchas quentes que se mexem. */
    private static void ball(PoseStack pose, MultiBufferSource buffers, Ball ball, float r, Quaternionf spin, Look look, float contrast, float scale, float time) {
        look(pose);
        Vector3f eye = new Vector3f(EYE).normalize();
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(look == null ? SURFACE : look.skin);
        VertexConsumer out = buffers.getBuffer(Sheets.cutoutBlockSheet());
        Matrix4f m = pose.last().pose();
        int row = ball.n + 1;
        int points = ball.points.length / 3;
        float[] at = new float[ball.points.length];
        float[] facing = new float[points];
        int[] color = new int[points];
        Vector3f p = new Vector3f();
        for (int i = 0; i < points; i++) {
            float x = ball.points[i * 3];
            float y = ball.points[i * 3 + 1];
            float z = ball.points[i * 3 + 2];
            p.set(x, y, z).rotate(spin);
            facing[i] = p.dot(eye);
            at[i * 3] = p.x * r;
            at[i * 3 + 1] = p.y * r;
            at[i * 3 + 2] = p.z * r;
            if (look == null) {
                color[i] = 0xFF000000;
            } else if (facing[i] > -0.4F) {
                float light = Math.max(0, facing[i]);
                float boil = 0.5F + (Fx.sin(x * scale * 5 + time * 0.05) + Fx.sin(y * scale * 6 - time * 0.04 + 1.7)
                        + Fx.sin(z * scale * 5.5 + time * 0.045 + x * scale * 3)) / 6;
                color[i] = shade(look.edge, look.core, (float) Math.pow(light, contrast > 0.4F ? 1.1 : 0.8), (1 - contrast / 2 + contrast * boil) * (1 + 0.12F * light));
            }
        }
        // Uma luz só, igual em toda a volta: quem dá o volume é a cor de cada ponto.
        float ny = flat ? 0 : 1;
        for (int face = 0; face < 6; face++) {
            for (int i = 0; i < ball.n; i++) {
                for (int j = 0; j < ball.n; j++) {
                    int a = (face * row + i) * row + j;
                    if (facing[a] < -0.3F && facing[a + 1] < -0.3F && facing[a + row] < -0.3F && facing[a + row + 1] < -0.3F) {
                        continue;
                    }
                    float u0 = sprite.getU((float) i / ball.n);
                    float u1 = sprite.getU((i + 1F) / ball.n);
                    float v0 = sprite.getV((float) j / ball.n);
                    float v1 = sprite.getV((j + 1F) / ball.n);
                    point(m, out, at, a, color[a], u0, v0, ny);
                    point(m, out, at, a + row, color[a + row], u1, v0, ny);
                    point(m, out, at, a + row + 1, color[a + row + 1], u1, v1, ny);
                    point(m, out, at, a + 1, color[a + 1], u0, v1, ny);
                }
            }
        }
        solid(buffers);
    }

    /** Em uma tela o jogo desenha a luz antes das peças, e a bola esconderia o que passa na frente dela: manda as peças já. */
    private static void solid(MultiBufferSource buffers) {
        if (flat && buffers instanceof MultiBufferSource.BufferSource source) {
            source.endBatch(Sheets.cutoutBlockSheet());
        }
    }

    private static void point(Matrix4f m, VertexConsumer out, float[] at, int i, int color, float u, float v, float ny) {
        float x = at[i * 3];
        float y = at[i * 3 + 1];
        float z = at[i * 3 + 2];
        out.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                m.m02() * x + m.m12() * y + m.m22() * z + m.m32(), color, u, v, OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, 0, ny, 1 - ny);
    }

    private static int shade(int from, int to, float t, float light) {
        int color = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            float part = Mth.lerp(t, from >> shift & 255, to >> shift & 255) * light;
            color |= Math.min(255, (int) part) << shift;
        }
        return color;
    }

    /** Pontas de luz em volta, que crescem e encolhem. No plano da câmera. */
    private static void crown(PoseStack pose, VertexConsumer out, float r, int color, float alpha, float time) {
        for (int i = 0; i < 18; i++) {
            float a = Mth.TWO_PI * i / 18 + (time * 0.004F % Mth.TWO_PI) * (i % 2 == 0 ? -1 : 1);
            float length = r * (1.35F + 0.55F * Math.abs(Fx.sin(i * 2.7 + time * 0.03)));
            float w = 0.09F;
            float x = Mth.cos(a) * length;
            float y = Mth.sin(a) * length;
            Neon.quad(pose, out, color, Mth.cos(a - w) * r * 0.98F, Mth.sin(a - w) * r * 0.98F, 0, alpha, x, y, 0, 0, x, y, 0, 0,
                    Mth.cos(a + w) * r * 0.98F, Mth.sin(a + w) * r * 0.98F, 0, alpha);
        }
    }

    /** Arcos de fogo que sobem da superfície e voltam para ela. */
    private static void prominences(PoseStack pose, VertexConsumer out, float r, Look look, boolean giant, Quaternionf spin, float time, int detail) {
        int count = giant ? 7 : 5;
        int steps = detail == 2 ? 10 : 6;
        float slow = giant ? 150 : 100;
        for (int i = 0; i < count; i++) {
            double age = time / slow + i * 0.381;
            int turn = (int) age;
            float life = Mth.sin((float) (age - turn) * Mth.PI);
            float half = 0.32F + 0.12F * noise(i + turn * 3);
            pose.pushPose();
            pose.mulPose(spin);
            pose.mulPose(Axis.YP.rotationDegrees((i * 137.5F + turn * 61) % 360));
            pose.mulPose(Axis.ZP.rotationDegrees(noise(i * 7 + turn) * 70));
            pose.mulPose(Axis.XP.rotationDegrees(i * 50));
            look(pose);
            float lx = 0;
            float ly = 0;
            for (int j = 0; j <= steps; j++) {
                float u = (float) j / steps;
                float angle = (u * 2 - 1) * half;
                float h = r * (0.97F + (giant ? 0.55F : 0.42F) * life * Mth.sin(Mth.PI * u));
                float x = Mth.sin(angle) * h;
                float y = Mth.cos(angle) * h;
                if (j > 0) {
                    line(pose, out, look.glow, lx, ly, 0, 0.1F * r, 0.75F * life, x, y, 0, 0.1F * r, 0.75F * life);
                    line(pose, out, look.core, lx, ly, 0, 0.03F * r, life, x, y, 0, 0.03F * r, life);
                }
                lx = x;
                ly = y;
            }
            pose.popPose();
        }
    }

    private static void embers(PoseStack pose, VertexConsumer out, float r, Look look, float time, int count) {
        for (int i = 0; i < count; i++) {
            float go = (float) Mth.frac(time * 0.008 * (1 + i % 3 * 0.3) + i * 0.618);
            float a = i * 2.4F + go * 1.2F;
            float y = 1 - 2 * (i + 0.5F) / count;
            float q = Mth.sqrt(1 - y * y);
            float far = r + (1.45F - r) * go;
            Neon.spark(pose, out, Mth.cos(a) * q * far, y * far, Mth.sin(a) * q * far, 0.022F * (1 - go * 0.6F),
                    i % 2 == 0 ? look.glow : look.core, Math.min(1, 8 * go) * (1 - go));
        }
    }

    /** Disco em espiral, que por dentro gira mais depressa. {@code lit}: o lado que vem na direção da câmera brilha mais. */
    private static void spiral(PoseStack pose, VertexConsumer out, float r0, float r1, int[] colors, float[] alphas, float alpha, int arms, float wind,
                               int rings, int sides, float time, boolean lit) {
        look(pose);
        float toward = (float) Mth.atan2(EYE.z, EYE.x);
        for (int k = 0; k < rings; k++) {
            float q0 = (float) k / rings;
            float q1 = (k + 1F) / rings;
            float a0 = Mth.lerp(q0, r0, r1);
            float a1 = Mth.lerp(q1, r0, r1);
            int c0 = band(colors, q0);
            float b0 = alpha * band(alphas, q0);
            float b1 = k + 1 == rings ? 0 : alpha * band(alphas, q1);
            float s0 = time * 0.1F * (1 - q0);
            float s1 = time * 0.1F * (1 - q1);
            for (int i = 0; i < sides; i++) {
                float p = Mth.TWO_PI * i / sides;
                float q = Mth.TWO_PI * (i + 1) / sides;
                float dp = lit ? 0.65F + 0.6F * Fx.sin(p - toward) : 1;
                float dq = lit ? 0.65F + 0.6F * Fx.sin(q - toward) : 1;
                float cp = Mth.cos(p);
                float sp = Mth.sin(p);
                float cq = Mth.cos(q);
                float sq = Mth.sin(q);
                Neon.quad(pose, out, c0, cp * a0, 0, sp * a0, b0 * dp * arm(arms, p + wind * q0 * 2.4F, s0), cq * a0, 0, sq * a0, b0 * dq * arm(arms, q + wind * q0 * 2.4F, s0),
                        cq * a1, 0, sq * a1, b1 * dq * arm(arms, q + wind * q1 * 2.4F, s1), cp * a1, 0, sp * a1, b1 * dp * arm(arms, p + wind * q1 * 2.4F, s1));
            }
        }
    }

    private static float arm(int arms, float angle, float spin) {
        return 0.55F + 0.45F * Fx.sin(arms * (angle + spin));
    }

    private static int band(int[] colors, float q) {
        float at = q * (colors.length - 1);
        int i = Math.min(colors.length - 2, (int) at);
        return shade(colors[i], colors[i + 1], at - i, 1) & 0xFFFFFF;
    }

    private static float band(float[] values, float q) {
        float at = q * (values.length - 1);
        int i = Math.min(values.length - 2, (int) at);
        return Mth.lerp(at - i, values[i], values[i + 1]);
    }

    // ---------------------------------------------------------------- o buraco negro

    private static void blackHole(float r, float time, int detail, PoseStack pose, MultiBufferSource buffers) {
        ball(pose, buffers, detail == 0 ? COARSE : FINE, r, new Quaternionf(), null, 0, 1, 0);
        VertexConsumer out = Neon.light(buffers);
        glow(pose, out, 1.5F, 0x7A2BE0, 0.5F, detail == 2 ? 20 : 12);
        // A gravidade dobra a luz: o disco de trás aparece por cima e por baixo do buraco.
        pose.pushPose();
        Neon.faceCamera(pose);
        int sides = detail == 2 ? 48 : detail == 1 ? 28 : 16;
        rim(pose, out, r, r * 1.06F, 0xFFF0D0, 1, 1, false, sides);
        rim(pose, out, r * 1.06F, r * 1.3F, 0xFFD08A, 0.8F, 0.5F, true, sides);
        rim(pose, out, r * 1.3F, r * 1.9F, 0xFF7A14, 0.6F, 0, true, sides);
        rim(pose, out, r * 1.3F, r * 2.5F, Neon.MAGENTA, 0.3F, 0, true, sides);
        pose.popPose();

        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(17));
        pose.mulPose(Axis.XP.rotationDegrees(12 + 4 * Fx.sin(time * 0.02)));
        int rings = detail == 2 ? 7 : 4;
        for (int layer = 0; layer < (detail == 2 ? 3 : 1); layer++) {
            pose.pushPose();
            pose.translate(0, layer == 0 ? 0 : layer == 1 ? 0.02F : -0.02F, 0);
            spiral(pose, out, r * 1.18F, DISK, DISK_COLOR, DISK_ALPHA, layer == 0 ? 1 : 0.35F, 3, 2.1F, rings, detail == 2 ? 56 : detail == 1 ? 32 : 18, time, true);
            pose.popPose();
        }
        look(pose);
        for (int way = -1; way <= 1; way += 2) {
            line(pose, out, Neon.WHITE, 0, way * r * 0.7F, 0, 0.05F, 0.8F, 0, way * 1.5F, 0, 0.03F, 0.4F);
            line(pose, out, Neon.CYAN, 0, way * r * 0.7F, 0, 0.16F, 0.8F, 0, way * 1.5F, 0, 0.26F, 0.1F);
            if (detail == 2) {
                helix(pose, out, r, way, time);
            }
        }
        if (detail > 0) {
            fall(pose, out, r, time, detail == 2 ? 22 : 10);
        }
        pose.popPose();
    }

    /** Duas fitas violeta que sobem enroladas no jato. */
    private static void helix(PoseStack pose, VertexConsumer out, float r, int way, float time) {
        for (int side = 0; side < 2; side++) {
            float lx = 0;
            float ly = 0;
            float lz = 0;
            for (int j = 0; j <= 12; j++) {
                float u = j / 12F;
                double a = u * 9 - time * 0.25 + side * Math.PI;
                float w = 0.06F + 0.12F * u;
                float x = (float) Math.cos(a) * w;
                float y = way * (r * 0.8F + (1.5F - r * 0.8F) * u);
                float z = Fx.sin(a) * w;
                if (j > 0) {
                    float alpha = 0.8F * (1 - u * 0.6F);
                    line(pose, out, Neon.VIOLET, lx, ly, lz, 0.04F, alpha, x, y, z, 0.04F, alpha);
                }
                lx = x;
                ly = y;
                lz = z;
            }
        }
    }

    /** Matéria que cai em espiral, com rastro. */
    private static void fall(PoseStack pose, VertexConsumer out, float r, float time, int count) {
        for (int i = 0; i < count; i++) {
            float go = (float) Mth.frac(time * 0.007 + (double) i / count);
            float far = DISK - (DISK - r * 1.2F) * go * go;
            float a = i * 2.4F + 8 * go * go;
            float b = a - 0.25F - 0.3F * go;
            float y = (1 - go) * 0.25F * Mth.sin(i * 1.9F);
            float alpha = Math.min(1, 5 * go) * Math.min(1, 6 * (1 - go));
            float x = Mth.cos(a) * far;
            float z = Mth.sin(a) * far;
            line(pose, out, i % 3 == 0 ? Neon.MAGENTA : Neon.ORANGE, x, y, z, 0.03F, alpha, Mth.cos(b) * (far + 0.05F), y, Mth.sin(b) * (far + 0.05F), 0.005F, 0);
            Neon.spark(pose, out, x, y, z, 0.014F, Neon.WHITE, alpha);
        }
    }

    // ---------------------------------------------------------------- a câmara trabalhando

    /** Anéis e feixes que seguram a estrela no lugar. */
    private static void containment(StarStage stage, float mass, float r, float time, int detail, PoseStack pose, VertexConsumer out) {
        Look look = look(stage);
        boolean hole = stage == StarStage.BLACK_HOLE;
        float hot = heat(mass);
        float unrest = unrest(stage, mass);
        for (int i = 0; i < 3 && detail > 0; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees((i * 60 + time * 0.4F) % 360));
            pose.mulPose(i == 0 ? Axis.XP.rotationDegrees((20 + time * 0.6F) % 360) : i == 1 ? Axis.ZP.rotationDegrees((70 - time * 0.45F) % 360)
                    : Axis.XP.rotationDegrees((95 + time * 0.3F) % 360));
            Neon.ring(pose, out, 1.36F, 0.07F, i == 1 ? look.accent : look.glow, 0.75F * hot, time * (i == 0 ? 0.12F : i == 1 ? -0.09F : 0.07F) % Mth.TWO_PI, 0.8F, detail);
            pose.popPose();
        }
        look(pose);
        int step = (int) (time / 3) & 1023;
        boolean storm = !ClientConfig.REDUCE_MOTION.get() && detail == 2;
        float reach = (hole ? 1.15F : r * 1.03F) / Mth.sqrt(3);
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? -1 : 1;
            float y = (i & 2) == 0 ? -1 : 1;
            float z = (i & 4) == 0 ? -1 : 1;
            float pulse = (0.55F + 0.45F * Fx.sin(time * 0.15 + i * 2.1)) * hot;
            line(pose, out, look.accent, x * CORNER, y * CORNER, z * CORNER, 0.05F, 0.75F * pulse, x * reach, y * reach, z * reach, 0.02F, 0.25F * pulse);
            line(pose, out, Neon.WHITE, x * CORNER, y * CORNER, z * CORNER, 0.015F, 0.8F * pulse, x * reach, y * reach, z * reach, 0.008F, 0.4F * pulse);
            if (detail == 2) {
                orb(pose, out, x * CORNER, y * CORNER, z * CORNER, 0.2F, look.accent, 0.55F * pulse);
            }
            boolean turn = i == step / 5 % 8;
            if (storm && (hole || unrest > 0 || turn) && noise(step * 3 + i * 5) > -0.1F) {
                bolt(pose, out, hole ? look.accent : look.glow, x * CORNER, y * CORNER, z * CORNER, x * reach, y * reach, z * reach, 0.16F, 0.035F,
                        0.9F * (hole || turn ? 1 : unrest), i, step, 6);
            }
        }
    }

    private static float heat(float mass) {
        return 0.45F + 0.55F * Math.min(1, mass / StarStage.COLLAPSE_MASS);
    }

    /** Por fora: janelas e runas acesas, luz que vaza para os lados e para o chão, e o farol no teto. */
    private static void chamber(StarStage stage, float mass, float time, int detail, PoseStack pose, VertexConsumer out) {
        Look look = look(stage);
        float unrest = unrest(stage, mass);
        float hot = heat(mass);
        float glare = hot * (1 + 0.35F * unrest * Fx.sin(time * 0.8));
        for (int face = 0; face < 4; face++) {
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationY(face * Mth.HALF_PI));
            shafts(pose, out, look, glare, hot);
            if (!Neon.hidden(pose, 2.4F)) {
                pose.translate(0, 0, 2.57F);
                window(pose, out, look, glare, time, detail == 2 ? 5 : detail == 1 ? 2 : 1);
                if (detail > 0) {
                    runes(pose, out, unrest > 0 ? look.glow : look.accent, hot, time, face);
                }
            }
            pose.popPose();
        }
        look(pose);
        if (detail > 0) {
            int step = (int) (time / 3) & 1023;
            for (int i = 0; i < 4; i++) {
                float x = (i & 1) == 0 ? -2.19F : 2.19F;
                float z = (i & 2) == 0 ? -2.19F : 2.19F;
                orb(pose, out, x, 3, z, 0.5F, look.accent, 0.6F * hot * (0.8F + 0.2F * Fx.sin(time * 0.2 + i)));
                if (detail == 2 && mass > 800 && (step + i * 3) % 7 < 3 && !ClientConfig.REDUCE_MOTION.get()) {
                    bolt(pose, out, look.accent, x, 3.3F, z, 0, 3.1F, 0, 0.35F, 0.05F, 0.85F * hot, i + 20, step, 8);
                }
            }
        }
        orb(pose, out, 0, 2.9F, 0, 0.75F, look.glow, 0.7F * hot);
        float top = stage == StarStage.BLACK_HOLE ? 12 : 9;
        line(pose, out, Neon.WHITE, 0, 3, 0, 0.1F, 0.9F * hot, 0, top, 0, 0.05F, 0);
        line(pose, out, look.glow, 0, 2.8F, 0, 0.3F, 0.8F * hot, 0, top, 0, 0.5F, 0);
        line(pose, out, look.glow, 0, 2.8F, 0, 0.9F, 0.22F * hot, 0, top * 0.8F, 0, 1.1F, 0);
        for (int i = 0; i < 4 && detail > 0; i++) {
            float up = (float) Mth.frac(time * 0.012 + i / 4.0);
            pose.pushPose();
            pose.translate(0, 3.1F + up * 5, 0);
            Neon.ring(pose, out, 0.35F + 0.3F * up, 0.12F, look.accent, 0.8F * hot * (1 - up) * Math.min(1, up * 6), time * 0.1F % Mth.TWO_PI, 0.5F, detail == 2 ? 2 : 1);
            pose.popPose();
        }
    }

    /** Luz saindo pela janela e a poça dela no chão. O lado olha para +Z, com o centro da câmara na origem. */
    private static void shafts(PoseStack pose, VertexConsumer out, Look look, float glare, float hot) {
        look(pose);
        for (int i = 0; i < 8; i++) {
            int e = (i + 1) % 8;
            float ax = WINDOW_X[i] * 0.97F;
            float ay = WINDOW_Y[i] * 0.97F;
            float bx = WINDOW_X[e] * 0.97F;
            float by = WINDOW_Y[e] * 0.97F;
            Neon.quad(pose, out, look.glow, ax, ay, 2.57F, veil(ax, ay) * glare, bx, by, 2.57F, veil(bx, by) * glare, bx * 1.45F, by * 1.45F, 4.07F, 0, ax * 1.45F, ay * 1.45F, 4.07F, 0);
        }
        Neon.quad(pose, out, look.glow, -2.5F, -2.47F, 2.5F, 0.42F * hot, 2.5F, -2.47F, 2.5F, 0.42F * hot, 4.6F, -2.47F, 4.6F, 0, -4.6F, -2.47F, 4.6F, 0);
    }

    /** A parede do cone de luz some quando fica de perfil: sem isso ela termina num corte reto. */
    private static float veil(float x, float y) {
        float r = Mth.sqrt(x * x + y * y);
        float slope = r * 0.3F;
        float ex = EYE.x - x;
        float ey = EYE.y - y;
        float ez = EYE.z - 2.57F;
        float cos = (ex * x / r + ey * y / r - ez * slope) / Mth.sqrt((ex * ex + ey * ey + ez * ez) * (1 + slope * slope));
        return 0.34F * Math.min(1, cos * cos * 1.6F);
    }

    /** Moldura acesa, com uma luz que dá a volta nela. */
    private static void window(PoseStack pose, VertexConsumer out, Look look, float glare, float time, int cuts) {
        for (int i = 0; i < 8; i++) {
            int e = (i + 1) % 8;
            for (int j = 0; j < cuts; j++) {
                float ax = Mth.lerp((float) j / cuts, WINDOW_X[i], WINDOW_X[e]);
                float ay = Mth.lerp((float) j / cuts, WINDOW_Y[i], WINDOW_Y[e]);
                float bx = Mth.lerp((j + 1F) / cuts, WINDOW_X[i], WINDOW_X[e]);
                float by = Mth.lerp((j + 1F) / cuts, WINDOW_Y[i], WINDOW_Y[e]);
                float a = chase(ax, ay, time) * glare;
                float b = chase(bx, by, time) * glare;
                Neon.quad(pose, out, look.glow, ax, ay, 0, 0.55F * a, bx, by, 0, 0.55F * b, bx * 0.86F, by * 0.86F, 0, 0, ax * 0.86F, ay * 0.86F, 0, 0);
                Neon.quad(pose, out, look.glow, ax, ay, 0, 0.55F * a, bx, by, 0, 0.55F * b, bx * 1.12F, by * 1.12F, 0, 0, ax * 1.12F, ay * 1.12F, 0, 0);
                Neon.quad(pose, out, look.core, ax * 0.992F, ay * 0.992F, 0.004F, 0.9F * a, bx * 0.992F, by * 0.992F, 0.004F, 0.9F * b,
                        bx * 1.008F, by * 1.008F, 0.004F, 0.9F * b, ax * 1.008F, ay * 1.008F, 0.004F, 0.9F * a);
            }
        }
    }

    private static float chase(float x, float y, float time) {
        float crest = Math.max(0, Fx.sin(2 * Mth.atan2(y, x) - time * 0.09));
        return 0.35F + 0.65F * crest * crest * crest;
    }

    /** Pulsos que sobem pelas runas dos dois pilares deste lado. */
    private static void runes(PoseStack pose, VertexConsumer out, int color, float hot, float time, int face) {
        for (int way = -1; way <= 1; way += 2) {
            float x = way * 2.16F;
            for (int j = 0; j < 8; j++) {
                float y0 = -1.5F + 3 * j / 8F;
                float y1 = y0 + 3 / 8F;
                float a = climb(y0, time, face) * hot;
                float b = climb(y1, time, face) * hot;
                Neon.quad(pose, out, color, x, y0, 0, a, x, y1, 0, b, x + 0.26F, y1, 0, 0, x + 0.26F, y0, 0, 0);
                Neon.quad(pose, out, color, x, y0, 0, a, x, y1, 0, b, x - 0.26F, y1, 0, 0, x - 0.26F, y0, 0, 0);
            }
        }
    }

    private static float climb(float y, float time, int face) {
        float crest = Math.max(0, Fx.sin(y * 2.2 - time * 0.12 + face));
        return 0.15F + 0.6F * crest * crest * crest * crest;
    }

    // ---------------------------------------------------------------- traços de luz

    /** Guarda onde a câmera está no sistema atual. Chame depois de girar e antes de {@link #line}. A matriz só gira, espelha, desloca e muda o tamanho por igual. */
    static void look(PoseStack pose) {
        Matrix4f m = pose.last().pose();
        flat = RenderSystem.getProjectionMatrix().m33() != 0;
        float x = flat ? 0 : -m.m30();
        float y = flat ? 0 : -m.m31();
        float z = flat ? 1 : -m.m32();
        float size = m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02();
        EYE.set((m.m00() * x + m.m01() * y + m.m02() * z) / size, (m.m10() * x + m.m11() * y + m.m12() * z) / size, (m.m20() * x + m.m21() * y + m.m22() * z) / size);
    }

    /** Fita de luz entre dois pontos, sempre de frente: forte no meio e sumindo dos lados. */
    static void line(PoseStack pose, VertexConsumer out, int color, float x0, float y0, float z0, float w0, float a0,
                             float x1, float y1, float z1, float w1, float a1) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float ex = flat ? EYE.x : EYE.x - (x0 + x1) / 2;
        float ey = flat ? EYE.y : EYE.y - (y0 + y1) / 2;
        float ez = flat ? EYE.z : EYE.z - (z0 + z1) / 2;
        float qx = dy * ez - dz * ey;
        float qy = dz * ex - dx * ez;
        float qz = dx * ey - dy * ex;
        float length = Mth.sqrt(qx * qx + qy * qy + qz * qz);
        if (length < 1.0E-6F) {
            return;
        }
        qx /= length;
        qy /= length;
        qz /= length;
        for (int way = -1; way <= 1; way += 2) {
            float s0 = way * w0;
            float s1 = way * w1;
            Neon.quad(pose, out, color, x0, y0, z0, a0, x1, y1, z1, a1, x1 + qx * s1, y1 + qy * s1, z1 + qz * s1, 0, x0 + qx * s0, y0 + qy * s0, z0 + qz * s0, 0);
        }
    }

    /** Raio torto, que muda de forma a cada passo. */
    static void bolt(PoseStack pose, VertexConsumer out, int color, float x0, float y0, float z0, float x1, float y1, float z1,
                             float bend, float width, float alpha, int seed, int step, int joints) {
        float lx = x0;
        float ly = y0;
        float lz = z0;
        for (int j = 1; j <= joints; j++) {
            float t = (float) j / joints;
            float k = Mth.sin(Mth.PI * t) * bend;
            float x = Mth.lerp(t, x0, x1) + noise(seed * 31 + j * 3 + step * 7) * k;
            float y = Mth.lerp(t, y0, y1) + noise(seed * 17 + j * 11 + step * 5) * k;
            float z = Mth.lerp(t, z0, z1) + noise(seed * 13 + j * 7 + step * 3) * k;
            line(pose, out, color, lx, ly, lz, width, alpha * 0.8F, x, y, z, width, alpha * 0.8F);
            line(pose, out, Neon.WHITE, lx, ly, lz, width * 0.3F, alpha, x, y, z, width * 0.3F, alpha);
            lx = x;
            ly = y;
            lz = z;
        }
    }

    private static void orb(PoseStack pose, VertexConsumer out, float x, float y, float z, float radius, int color, float alpha) {
        pose.pushPose();
        pose.translate(x, y, z);
        Neon.orb(pose, out, radius, color, alpha);
        pose.popPose();
    }

    /** Bola de luz com queda macia: forte no meio e longa na borda. */
    static void glow(PoseStack pose, VertexConsumer out, float r, int color, float alpha, int sides) {
        pose.pushPose();
        Neon.faceCamera(pose);
        float near = r * 0.42F;
        float mid = alpha * 0.34F;
        for (int i = 0; i < sides; i++) {
            float a = Mth.TWO_PI * i / sides;
            float b = Mth.TWO_PI * (i + 1) / sides;
            float ca = Mth.cos(a);
            float sa = Mth.sin(a);
            float cb = Mth.cos(b);
            float sb = Mth.sin(b);
            Neon.quad(pose, out, color, 0, 0, 0, alpha, ca * near, sa * near, 0, mid, cb * near, sb * near, 0, mid, 0, 0, 0, alpha);
            Neon.quad(pose, out, color, ca * near, sa * near, 0, mid, ca * r, sa * r, 0, 0, cb * r, sb * r, 0, 0, cb * near, sb * near, 0, mid);
        }
        pose.popPose();
    }

    /** Aro no plano da câmera. {@code top}: mais forte em cima. */
    static void rim(PoseStack pose, VertexConsumer out, float r0, float r1, int color, float a0, float a1, boolean top, int sides) {
        for (int i = 0; i < sides; i++) {
            float a = Mth.TWO_PI * i / sides;
            float b = Mth.TWO_PI * (i + 1) / sides;
            float ca = Mth.cos(a);
            float sa = Mth.sin(a);
            float cb = Mth.cos(b);
            float sb = Mth.sin(b);
            float fa = top ? 0.55F + 0.45F * sa : 1;
            float fb = top ? 0.55F + 0.45F * sb : 1;
            Neon.quad(pose, out, color, ca * r0, sa * r0, 0, a0 * fa, cb * r0, sb * r0, 0, a0 * fb, cb * r1, sb * r1, 0, a1 * fb, ca * r1, sa * r1, 0, a1 * fa);
        }
    }

    /** Sorteio fixo de -1 a 1: o mesmo número dá sempre o mesmo valor. */
    static float noise(int n) {
        double v = Math.sin(n * 12.9898) * 43758.547;
        return (float) ((v - Math.floor(v)) * 2 - 1);
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.reactor.DwarfReactorBlockEntity;
import br.com.fabricagalactica.reactor.DwarfStructure;
import br.com.fabricagalactica.reactor.DwarfStructure.Cell;
import br.com.fabricagalactica.reactor.DwarfStructure.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A anã branca, os traços de luz dos anéis, as chamas dos pilares e os feixes dos cristais. Sem estrutura, o guia de montagem. */
public class DwarfReactorRenderer implements BlockEntityRenderer<DwarfReactorBlockEntity> {
    /** Traço de luz sobre uma face: de um ponto a outro, com a largura na direção {@code w}. {@code turn} de 0 a 1 em volta do anel. */
    private record Dash(float x0, float y0, float z0, float x1, float y1, float z1, float wx, float wy, float wz, float turn, boolean warm) {}

    private static final Dash[] DASHES = dashes();
    private static final int HOT = 0xFF4A10;
    /** Logo acima da face, para não piscar com ela. */
    private static final float OVER = 0.507F;
    private static final float FLOOR = -DwarfStructure.RADIUS + OVER;

    public DwarfReactorRenderer(BlockEntityRendererProvider.Context context) {}

    /** Por anel, oito traços retos em ciano e quatro em diagonal, em rosa. Entre eles ficam as braçadeiras de ouro. */
    private static Dash[] dashes() {
        List<Dash> all = new ArrayList<>();
        for (int axis = 0; axis < 3; axis++) {
            for (int sa = -1; sa <= 1; sa += 2) {
                for (int sb = -1; sb <= 1; sb += 2) {
                    for (int way = -1; way <= 1; way += 2) {
                        float n = way * OVER;
                        add(all, axis, n, sa * 7, sb * 0.72F, sa * 7, sb * 2.38F, 0, 1, 0, false);
                        add(all, axis, n, sa * 0.72F, sb * 7, sa * 2.38F, sb * 7, 0, 0, 1, false);
                        float side = Mth.SQRT_OF_TWO / 2;
                        if (axis == 1) {
                            // No anel deitado a quina é uma junta, e o traço para antes dela.
                            add(all, axis, n, sa * 6.35F, sb * 3.65F, sa * 5.75F, sb * 4.25F, 0, side * sa, side * sb, true);
                            add(all, axis, n, sa * 4.25F, sb * 5.75F, sa * 3.65F, sb * 6.35F, 0, side * sa, side * sb, true);
                        } else {
                            add(all, axis, n, sa * 6.35F, sb * 3.65F, sa * 3.65F, sb * 6.35F, 0, side * sa, side * sb, true);
                        }
                        // Por dentro e por fora do anel.
                        float far = 7 + n;
                        add(all, axis, 0, sa * far, sb * 0.72F, sa * far, sb * 2.38F, 1, 0, 0, false);
                        add(all, axis, 0, sa * 0.72F, sb * far, sa * 2.38F, sb * far, 1, 0, 0, false);
                        for (int step = 0; step < 3; step++) {
                            if (axis == 1 && step == 1) {
                                continue;
                            }
                            int a = 6 - step;
                            int b = 4 + step;
                            if (way > 0 || step < 2) {
                                add(all, axis, 0, sa * (a + n), sb * (b - 0.36F), sa * (a + n), sb * (b + 0.36F), 1, 0, 0, true);
                            }
                            if (way > 0 || step > 0) {
                                add(all, axis, 0, sa * (a - 0.36F), sb * (b + n), sa * (a + 0.36F), sb * (b + n), 1, 0, 0, true);
                            }
                        }
                    }
                }
            }
        }
        return all.toArray(Dash[]::new);
    }

    /** {@code n} corre no eixo do anel; {@code a} e {@code b}, no plano dele. */
    private static void add(List<Dash> all, int axis, float n, float a0, float b0, float a1, float b1, float wn, float wa, float wb, boolean warm) {
        float turn = (float) (Mth.atan2(b0 + b1, a0 + a1) / Mth.TWO_PI + 0.5);
        all.add(switch (axis) {
            case 0 -> new Dash(n, a0, b0, n, a1, b1, wn, wa, wb, turn, warm);
            case 1 -> new Dash(a0, n, b0, a1, n, b1, wa, wn, wb, turn, warm);
            default -> new Dash(a0, b0, n, a1, b1, n, wa, wb, wn, turn, warm);
        });
    }

    @Override
    public void render(DwarfReactorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        if (!be.isFormed()) {
            StarHologram.render(be, be.age(), -1, true, () -> missing(be), partialTick, pose, buffers);
            return;
        }
        BlockPos away = be.center().subtract(be.getBlockPos());
        pose.pushPose();
        pose.translate(away.getX() + 0.5F, away.getY() + 0.5F, away.getZ() + 0.5F);
        double distance = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(Vec3.atCenterOf(be.center()));
        int detail = distance < 32 * 32 ? 2 : distance < 80 * 80 ? 1 : 0;
        draw(be.shownPower(partialTick), be.shownHeat(), be.burst(partialTick), be.age() + partialTick, detail, pose, buffers);
        pose.popPose();
    }

    private static List<StarHologram.Ghost> missing(DwarfReactorBlockEntity be) {
        List<StarHologram.Ghost> ghosts = new ArrayList<>();
        BlockPos center = be.center();
        for (Cell cell : DwarfStructure.CELLS) {
            BlockPos pos = center.offset(cell.offset());
            BlockState state = be.getLevel().getBlockState(pos);
            if (!cell.matches(state)) {
                Part part = cell.part();
                ghosts.add(new StarHologram.Ghost(pos, part == Part.AIR ? null : cell.state(), state,
                        part == Part.PLATING ? Fx.VIOLET : part == Part.JOINT || part == Part.PORT ? Neon.GOLD : Fx.CYAN, false));
            }
        }
        return ghosts;
    }

    /** Tudo que é luz, em volta do centro da estrela. */
    static void draw(float power, float heat, float burst, float time, int detail, PoseStack pose, MultiBufferSource buffers) {
        StarFx.dwarf(power, heat, burst, time, detail, pose, buffers);
        VertexConsumer out = Neon.light(buffers);
        float fever = Mth.clamp((heat - 78) / 14, 0, 1);
        int cyan = StarFx.blend(Neon.CYAN, HOT, fever);
        int magenta = StarFx.blend(Neon.MAGENTA, HOT, fever);
        int violet = StarFx.blend(Neon.VIOLET, HOT, fever);
        for (Dash dash : DASHES) {
            // Uma onda de luz dá a volta em cada anel.
            float run = Mth.frac(dash.turn * 2 - time * (0.004F + 0.01F * power));
            float alpha = 0.22F + 0.5F * power + 0.28F * power * run * run * run;
            int color = dash.warm ? magenta : cyan;
            strip(pose, out, dash, 0.12F, color, alpha);
            if (detail > 0) {
                strip(pose, out, dash, 0.05F, StarFx.blend(color, Neon.WHITE, 0.6F), alpha * 0.8F);
                glow(pose, out, dash, 0.5F, color, alpha * 0.3F);
            }
        }
        if (power < 0.02F) {
            return;
        }
        floor(pose, out, cyan, StarFx.blend(Neon.GOLD, HOT, fever), power, time, detail);
        pillars(pose, out, cyan, magenta, power);
        for (int i = 0; i < 4; i++) {
            float x = i == 0 ? 1 : i == 1 ? -1 : 0;
            float z = i == 2 ? 1 : i == 3 ? -1 : 0;
            StarFx.beam(pose, out, violet, x * 4.7F, 4.7F, z * 4.7F, x * 1.2F, 1.2F, z * 1.2F, 0.16F, (0.45F + 0.1F * Fx.sin(time * 0.3 + i)) * power);
            for (int j = 0; j < (detail == 2 ? 4 : 0); j++) {
                float go = Mth.frac(time * 0.02F + j / 4F + i * 0.07F);
                float at = Mth.lerp(go, 4.7F, 1.5F);
                Neon.spark(pose, out, x * at, at, z * at, 0.07F, Neon.WHITE, power * Math.min(1, 5 * (1 - go)));
            }
            // O cristal de verdade brilha; em cima dos pilares nasce uma chama.
            halo(pose, out, x * 6.7F, 6.8F, z * 6.7F, 1.7F, violet, 0.6F * power, detail);
            flame(pose, out, i < 2 ? 5 : -5, 0.72F, i % 2 == 0 ? 5 : -5, 0.85F, magenta, violet, power, time + i * 23, detail);
        }
        flame(pose, out, 0, 7.72F, 0, 1.15F, magenta, violet, power, time + 11, detail);
        if (detail > 0) {
            dust(pose, out, cyan, magenta, violet, power, time, detail);
        }
    }

    /** Cristal feito de luz: três blocos finos, um dentro do outro, e os braços da estrela de quatro pontas. */
    private static void flame(PoseStack pose, VertexConsumer out, float x, float y, float z, float size, int color, int deep, float power, float time, int detail) {
        halo(pose, out, x, y + 0.5F * size, z, 1.5F * size, deep, 0.5F * power, detail);
        float beat = 1 + 0.07F * Fx.sin(time * 0.11) + 0.03F * Fx.sin(time * 0.37);
        pose.pushPose();
        pose.translate(x, y + 0.05F * Fx.sin(time * 0.06), z);
        pose.scale(size * power, size * power * beat, size * power);
        box(pose, out, deep, 0.27F, 0, 0.42F, 0.27F, 0.3F);
        box(pose, out, StarFx.blend(deep, color, 0.5F), 0.17F, 0, 0.85F, 0.17F, 0.3F);
        box(pose, out, color, 0.08F, 0.05F, 1.25F, 0.08F, 0.4F);
        if (detail > 0) {
            box(pose, out, deep, 0.42F, 0.32F, 0.46F, 0.07F, 0.45F);
            box(pose, out, deep, 0.07F, 0.32F, 0.46F, 0.42F, 0.45F);
        }
        pose.popPose();
    }

    private static void box(PoseStack pose, VertexConsumer out, int color, float x, float y0, float y1, float z, float alpha) {
        float top = alpha * 0.55F;
        for (int way = -1; way <= 1; way += 2) {
            Neon.quad(pose, out, color, way * x, y0, -z, alpha, way * x, y0, z, alpha, way * x, y1, z, top, way * x, y1, -z, top);
            Neon.quad(pose, out, color, -x, y0, way * z, alpha, x, y0, way * z, alpha, x, y1, way * z, top, -x, y1, way * z, top);
        }
        Neon.quad(pose, out, color, -x, y1, -z, top, x, y1, -z, top, x, y1, z, top, -x, y1, z, top);
    }

    private static void halo(PoseStack pose, VertexConsumer out, float x, float y, float z, float radius, int color, float alpha, int detail) {
        pose.pushPose();
        pose.translate(x, y, z);
        StarFx.glow(pose, out, radius, color, alpha, detail == 2 ? 14 : 8);
        pose.popPose();
    }

    /** No piso, um quadrado de ouro liga as quatro portas, e um caminho azul vem de cada uma até embaixo da estrela. */
    private static void floor(PoseStack pose, VertexConsumer out, int cyan, int gold, float power, float time, int detail) {
        for (int i = 0; i < 4; i++) {
            float c = i == 0 ? 1 : i == 2 ? -1 : 0;
            float s = i == 1 ? 1 : i == 3 ? -1 : 0;
            lane(pose, out, gold, 5 * c + 4.3F * s, 5 * s - 4.3F * c, 5 * c + 0.45F * s, 5 * s - 0.45F * c, power, detail);
            lane(pose, out, gold, 5 * c - 0.45F * s, 5 * s + 0.45F * c, 5 * c - 4.3F * s, 5 * s + 4.3F * c, power, detail);
            gem(pose, out, gold, 5 * c, 5 * s, 0.3F, power);
            float x = c - s;
            float z = c + s;
            lane(pose, out, cyan, x * 4.35F, z * 4.35F, x * 3.55F, z * 3.55F, power, detail);
            lane(pose, out, cyan, x * 2.45F, z * 2.45F, x * 1.3F, z * 1.3F, power, detail);
            if (detail == 2) {
                float go = Mth.frac(time * 0.012F + i * 0.25F);
                float along = Mth.lerp(go, 4.3F, -4.3F);
                Neon.spark(pose, out, 5 * c + along * s, FLOOR + 0.05F, 5 * s - along * c, 0.09F, Neon.WHITE, power * Mth.sin(go * Mth.PI));
            }
        }
        gem(pose, out, cyan, 0, 0, 1.5F, 0.35F * power);
        gem(pose, out, StarFx.blend(cyan, Neon.WHITE, 0.4F), 0, 0, 0.75F, 0.7F * power);
    }

    private static void lane(PoseStack pose, VertexConsumer out, int color, float x0, float z0, float x1, float z1, float power, int detail) {
        float length = Mth.sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0));
        Dash dash = new Dash(x0, FLOOR, z0, x1, FLOOR, z1, (z0 - z1) / length, 0, (x1 - x0) / length, 0, false);
        strip(pose, out, dash, 0.07F, color, 0.85F * power);
        if (detail > 0) {
            glow(pose, out, dash, 0.5F, color, 0.35F * power);
        }
    }

    private static void gem(PoseStack pose, VertexConsumer out, int color, float x, float z, float half, float alpha) {
        Neon.quad(pose, out, color, x - half, FLOOR, z, alpha, x, FLOOR, z - half, alpha, x + half, FLOOR, z, alpha, x, FLOOR, z + half, alpha);
    }

    /** O brilho das janelas dos pilares. */
    private static void pillars(PoseStack pose, VertexConsumer out, int cyan, int magenta, float power) {
        for (int i = 0; i < 4; i++) {
            float x = i < 2 ? 5 : -5;
            float z = i % 2 == 0 ? 5 : -5;
            for (int way = -1; way <= 1; way += 2) {
                float at = way * 0.385F;
                glow(pose, out, new Dash(x, -5.45F, z + at, x, -0.6F, z + at, 1, 0, 0, 0, false), 0.5F, cyan, 0.5F * power);
                glow(pose, out, new Dash(x + at, -5.45F, z, x + at, -0.6F, z, 0, 0, 1, 0, true), 0.5F, magenta, 0.5F * power);
            }
        }
    }

    /** Nuvens de cor e quadradinhos de luz que boiam em volta da estrela. */
    private static void dust(PoseStack pose, VertexConsumer out, int cyan, int magenta, int violet, float power, float time, int detail) {
        for (int i = 0; i < (detail == 2 ? 8 : 4); i++) {
            float a = i * 2.4F + time * 0.003F;
            halo(pose, out, Mth.cos(a) * 3.9F, 2.6F * Fx.sin(i * 1.9 + time * 0.006), Mth.sin(a) * 3.9F, 2.5F, i % 3 == 0 ? cyan : i % 3 == 1 ? violet : magenta,
                    (i % 3 == 0 ? 0.2F : 0.34F) * power, 0);
        }
        int count = detail == 2 ? 130 : 40;
        for (int i = 0; i < count; i++) {
            float y = 1 - 2 * (i + 0.5F) / count;
            float q = Mth.sqrt(1 - y * y);
            float far = 3.1F + 2.7F * Math.abs(StarFx.noise(i * 7 + 3)) + 0.2F * Fx.sin(time * 0.03 + i);
            float a = i * 2.4F + time * (0.002F + 0.003F * Math.abs(StarFx.noise(i + 40)));
            float blink = 0.55F + 0.45F * Fx.sin(time * 0.07 + i * 1.7);
            Neon.spark(pose, out, Mth.cos(a) * q * far, y * far, Mth.sin(a) * q * far, 0.04F + 0.075F * Math.abs(StarFx.noise(i * 3 + 11)),
                    i % 5 == 0 ? Neon.WHITE : i % 5 < 3 ? cyan : i % 5 == 3 ? magenta : violet, power * blink);
        }
    }

    private static void strip(PoseStack pose, VertexConsumer out, Dash w, float half, int color, float alpha) {
        float x = w.wx * half;
        float y = w.wy * half;
        float z = w.wz * half;
        Neon.quad(pose, out, color, w.x0 - x, w.y0 - y, w.z0 - z, alpha, w.x1 - x, w.y1 - y, w.z1 - z, alpha,
                w.x1 + x, w.y1 + y, w.z1 + z, alpha, w.x0 + x, w.y0 + y, w.z0 + z, alpha);
    }

    /** O brilho some para os dois lados do traço. */
    private static void glow(PoseStack pose, VertexConsumer out, Dash w, float half, int color, float alpha) {
        for (int way = -1; way <= 1; way += 2) {
            float x = w.wx * half * way;
            float y = w.wy * half * way;
            float z = w.wz * half * way;
            Neon.quad(pose, out, color, w.x0, w.y0, w.z0, alpha, w.x1, w.y1, w.z1, alpha, w.x1 + x, w.y1 + y, w.z1 + z, 0, w.x0 + x, w.y0 + y, w.z0 + z, 0);
        }
    }

    @Override
    public AABB getRenderBoundingBox(DwarfReactorBlockEntity be) {
        return new AABB(be.center()).inflate(9);
    }

    @Override
    public int getViewDistance() {
        return 192;
    }

    @Override
    public boolean shouldRenderOffScreen(DwarfReactorBlockEntity be) {
        return true;
    }
}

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

/** A anã branca, os fios de luz que correm pelos anéis e os feixes dos cristais. Sem estrutura, o guia de montagem. */
public class DwarfReactorRenderer implements BlockEntityRenderer<DwarfReactorBlockEntity> {
    /** Pedaço de fio sobre uma face: de um ponto a outro, com a largura na direção {@code w}. {@code turn} de 0 a 1 em volta do anel. */
    private record Wire(float x0, float y0, float z0, float x1, float y1, float z1, float wx, float wy, float wz, float turn) {}

    private static final Wire[] WIRES = wires();

    public DwarfReactorRenderer(BlockEntityRendererProvider.Context context) {}

    /** O fio segue o contorno em degraus de cada anel, por dentro e por fora, e passa pelo meio dos dois lados. */
    private static Wire[] wires() {
        List<Wire> all = new ArrayList<>();
        for (int axis = 0; axis < 3; axis++) {
            for (int a = -DwarfStructure.RADIUS; a <= DwarfStructure.RADIUS; a++) {
                for (int b = -DwarfStructure.RADIUS; b <= DwarfStructure.RADIUS; b++) {
                    if (!DwarfStructure.ring(a, b)) {
                        continue;
                    }
                    for (int side = 0; side < 4; side++) {
                        int da = side == 0 ? 1 : side == 1 ? -1 : 0;
                        int db = side == 2 ? 1 : side == 3 ? -1 : 0;
                        if (DwarfStructure.ring(a + da, b + db)) {
                            // Vizinho no mesmo anel: o fio dos lados liga os dois centros.
                            if (da + db > 0) {
                                flat(all, axis, a, b, a + da, b + db);
                            }
                            continue;
                        }
                        float fa = a + da * 0.506F;
                        float fb = b + db * 0.506F;
                        add(all, axis, 0, fa - 0.5F * Math.abs(db), fb - 0.5F * Math.abs(da), fa + 0.5F * Math.abs(db), fb + 0.5F * Math.abs(da), 1, 0, 0);
                    }
                    for (int db = -1; db <= 1; db += 2) {
                        // Degrau em que os blocos só se tocam pela quina.
                        if (DwarfStructure.ring(a + 1, b + db) && !DwarfStructure.ring(a + 1, b) && !DwarfStructure.ring(a, b + db)) {
                            flat(all, axis, a, b, a + 1, b + db);
                        }
                    }
                }
            }
        }
        return all.toArray(Wire[]::new);
    }

    private static void flat(List<Wire> all, int axis, int a0, int b0, int a1, int b1) {
        float length = Mth.sqrt((a1 - a0) * (a1 - a0) + (b1 - b0) * (b1 - b0));
        for (int way = -1; way <= 1; way += 2) {
            add(all, axis, way * 0.506F, a0, b0, a1, b1, 0, (b0 - b1) / length, (a1 - a0) / length);
        }
    }

    /** {@code n} corre no eixo do anel; {@code a} e {@code b}, no plano dele. */
    private static void add(List<Wire> all, int axis, float n, float a0, float b0, float a1, float b1, float wn, float wa, float wb) {
        float turn = (float) (Mth.atan2(b0 + b1, a0 + a1) / Mth.TWO_PI + 0.5);
        all.add(switch (axis) {
            case 0 -> new Wire(n, a0, b0, n, a1, b1, wn, wa, wb, turn);
            case 1 -> new Wire(a0, n, b0, a1, n, b1, wa, wn, wb, turn);
            default -> new Wire(a0, b0, n, a1, b1, n, wa, wb, wn, turn);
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
        float base = 0.35F + 0.35F * power;
        for (Wire wire : WIRES) {
            float run = Mth.frac(wire.turn * 3 - time * (0.004F + 0.012F * power));
            // A cor vai do azul ao rosa e volta ao longo do anel.
            float mix = 0.5F + 0.5F * Fx.sin(wire.turn * Mth.TWO_PI * 4 + time * 0.02);
            int color = StarFx.blend(StarFx.blend(Neon.CYAN, Neon.MAGENTA, mix), 0xFF4A10, fever);
            float alpha = Math.min(1, base + (0.25F + 0.5F * power) * run * run * run);
            strip(pose, out, wire, 0.05F, detail == 0 ? color : StarFx.blend(color, Neon.WHITE, 0.55F), alpha);
            if (detail > 0) {
                glow(pose, out, wire, 0.2F, color, alpha * 0.5F);
            }
        }
        if (power < 0.02F) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            float x = i == 0 ? 1 : i == 1 ? -1 : 0;
            float z = i == 2 ? 1 : i == 3 ? -1 : 0;
            int color = StarFx.blend(i < 2 ? Neon.CYAN : Neon.VIOLET, 0xFF4A10, fever);
            StarFx.beam(pose, out, color, x * 4.7F, 4.7F, z * 4.7F, x * 1.2F, 1.2F, z * 1.2F, 0.13F, (0.45F + 0.1F * Fx.sin(time * 0.3 + i)) * power);
            for (int j = 0; j < (detail == 2 ? 4 : 0); j++) {
                float go = Mth.frac(time * 0.02F + j / 4F + i * 0.07F);
                float at = Mth.lerp(go, 4.7F, 1.5F);
                Neon.spark(pose, out, x * at, at, z * at, 0.07F, Neon.WHITE, power * Math.min(1, 5 * (1 - go)));
            }
        }
    }

    private static void strip(PoseStack pose, VertexConsumer out, Wire w, float half, int color, float alpha) {
        float x = w.wx * half;
        float y = w.wy * half;
        float z = w.wz * half;
        Neon.quad(pose, out, color, w.x0 - x, w.y0 - y, w.z0 - z, alpha, w.x1 - x, w.y1 - y, w.z1 - z, alpha,
                w.x1 + x, w.y1 + y, w.z1 + z, alpha, w.x0 + x, w.y0 + y, w.z0 + z, alpha);
    }

    /** O brilho some para os dois lados do fio. */
    private static void glow(PoseStack pose, VertexConsumer out, Wire w, float half, int color, float alpha) {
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

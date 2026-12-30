package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.StarStructure;
import br.com.fabricagalactica.block.StarStructure.Part;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Guia de montagem da câmara. A camada da vez, de baixo para cima, mostra os blocos de verdade meio transparentes;
 * as outras, só o contorno. O bloco para onde o jogador olha brilha e aparece com nome e ícone embaixo da mira.
 */
final class StarHologram {
    private static final int RED = 0xFF4040;
    private static final double REACH = 12;

    /** {@code expected} nulo: o lugar precisa ficar vazio. {@code veil}: película de luz na camada da vez. */
    record Ghost(BlockPos pos, BlockState expected, BlockState current, int tint, boolean veil) {
        boolean wrong() {
            return expected == null || !current.canBeReplaced();
        }

        int color() {
            return wrong() ? RED : tint;
        }
    }

    /** Os blocos que faltam em um tick, e a camada da vez. */
    private record Scan(int age, List<Ghost> ghosts, int layer) {}

    // Chave fraca: a câmara que sai do mundo leva a leitura dela junto.
    private static final Map<BlockEntity, Scan> SCANS = new WeakHashMap<>();

    // O que o jogador está olhando neste quadro. O mundo é desenhado antes da tela.
    private static Ghost looked;
    private static double lookedDistance;
    private static int lookedLayer;
    private static int lookedMissing;

    private StarHologram() {}

    static void render(StarChamberBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        render(be, be.age(), -2, false, () -> missing(be), partialTick, pose, buffers);
    }

    /**
     * @param base altura da primeira camada, contada do controlador
     * @param big estrutura grande: só a camada da vez aparece, e a leitura do mundo é mais espaçada
     */
    static void render(BlockEntity be, int age, int base, boolean big, Supplier<List<Ghost>> missing, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        if (ShaderLight.shadow()) {
            return;
        }
        BlockPos origin = be.getBlockPos();
        Scan scan = SCANS.get(be);
        if (scan == null || (big ? Math.abs(age - scan.age()) >= 5 : scan.age() != age)) {
            scan = scan(missing.get(), age, origin);
            SCANS.put(be, scan);
        }
        List<Ghost> ghosts = scan.ghosts();
        int layer = scan.layer();
        Ghost target = look(ghosts, layer, origin.getY() + base, big);
        float pulse = 0.7F + 0.3F * Fx.sin((age + partialTick) * 0.2);

        // Uma volta por tipo de desenho: trocar de tipo no meio fecharia o anterior.
        VertexConsumer solid = new Faded(buffers.getBuffer(Sheets.translucentCullBlockSheet()), 0.62F);
        for (Ghost ghost : ghosts) {
            if (!ghost.wrong() && (ghost.pos().getY() == layer || ghost == target)) {
                pose.pushPose();
                move(pose, ghost.pos(), origin);
                pose.scale(0.8F, 0.8F, 0.8F);
                pose.translate(-0.5F, -0.5F, -0.5F);
                block(ghost.expected(), pose, solid);
                pose.popPose();
            }
        }
        VertexConsumer glow = Fx.light(buffers);
        for (Ghost ghost : ghosts) {
            boolean now = ghost.pos().getY() == layer;
            float alpha = ghost == target ? (ghost.wrong() ? 0.35F : 0.16F) * pulse : ghost.wrong() ? 0.25F * pulse : now && ghost.veil() ? 0.07F : 0;
            if (alpha > 0) {
                pose.pushPose();
                move(pose, ghost.pos(), origin);
                Fx.shell(pose, glow, ghost.wrong() ? 0.505F : 0.41F, ghost.color(), alpha);
                pose.popPose();
            }
        }
        // Alguns pacotes de shader pintam as linhas do jogo de preto: neles o contorno é de luz.
        boolean light = ShaderLight.overlay();
        VertexConsumer lines = light ? glow : buffers.getBuffer(RenderType.lines());
        for (Ghost ghost : ghosts) {
            boolean now = ghost.pos().getY() == layer || ghost.wrong();
            if (big && !now) {
                continue;
            }
            int color = ghost == target ? Fx.WHITE : ghost.color();
            pose.pushPose();
            move(pose, ghost.pos(), origin);
            if (light) {
                edges(pose, lines, ghost.wrong() ? 0.51F : 0.41F, color, ghost == target || now ? 0.9F : 0.22F);
                pose.popPose();
                continue;
            }
            LevelRenderer.renderLineBox(pose, lines, new AABB(Vec3.ZERO, Vec3.ZERO).inflate(ghost.wrong() ? 0.51 : 0.41),
                    (color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, ghost == target || now ? 1 : 0.22F);
            pose.popPose();
        }
    }

    /** As doze arestas de um cubo de meia aresta {@code r}, cada uma como duas fitas cruzadas. */
    private static void edges(PoseStack pose, VertexConsumer out, float r, int color, float alpha) {
        float w = 0.008F;
        for (int a = -1; a <= 1; a += 2) {
            for (int b = -1; b <= 1; b += 2) {
                float u = a * r;
                float v = b * r;
                Neon.quad(pose, out, color, -r, u - w, v, alpha, r, u - w, v, alpha, r, u + w, v, alpha, -r, u + w, v, alpha);
                Neon.quad(pose, out, color, -r, u, v - w, alpha, r, u, v - w, alpha, r, u, v + w, alpha, -r, u, v + w, alpha);
                Neon.quad(pose, out, color, u - w, -r, v, alpha, u - w, r, v, alpha, u + w, r, v, alpha, u + w, -r, v, alpha);
                Neon.quad(pose, out, color, u, -r, v - w, alpha, u, r, v - w, alpha, u, r, v + w, alpha, u, -r, v + w, alpha);
                Neon.quad(pose, out, color, u - w, v, -r, alpha, u - w, v, r, alpha, u + w, v, r, alpha, u + w, v, -r, alpha);
                Neon.quad(pose, out, color, u, v - w, -r, alpha, u, v - w, r, alpha, u, v + w, r, alpha, u, v + w, -r, alpha);
            }
        }
    }

    /** O mundo só muda por tick, então é lido uma vez, e não a cada quadro. */
    private static Scan scan(List<Ghost> ghosts, int age, BlockPos origin) {
        int layer = Integer.MAX_VALUE;
        for (Ghost ghost : ghosts) {
            // Bloco sobrando no meio não segura a camada: ele já aparece em vermelho.
            if (ghost.expected() != null) {
                layer = Math.min(layer, ghost.pos().getY());
            }
        }
        return new Scan(age, ghosts, layer == Integer.MAX_VALUE ? origin.getY() : layer);
    }

    private static List<Ghost> missing(StarChamberBlockEntity be) {
        List<Ghost> ghosts = new ArrayList<>();
        StarStructure.forEach(be.getBlockPos(), be.facing(), (pos, part) -> {
            BlockState state = be.getLevel().getBlockState(pos);
            if (!StarStructure.matches(state, part)) {
                ghosts.add(new Ghost(pos, part == Part.AIR ? null : expected(part), state, part == Part.FRAME ? Fx.CYAN : Fx.VIOLET, part == Part.WALL));
            }
        });
        return ghosts;
    }

    /** Acha o bloco do guia na mira. A camada da vez ganha das outras, que são só contorno. */
    private static Ghost look(List<Ghost> ghosts, int layer, int bottom, boolean big) {
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        Vec3 end = eye.add(new Vec3(minecraft.gameRenderer.getMainCamera().getLookVector()).scale(REACH));
        double wall = minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS
                ? minecraft.hitResult.getLocation().distanceTo(eye) + 0.05 : REACH;
        Ghost best = null;
        double bestDistance = Double.MAX_VALUE;
        boolean bestNow = false;
        for (Ghost ghost : ghosts) {
            Optional<Vec3> hit = new AABB(ghost.pos()).inflate(ghost.wrong() ? 0.01 : -0.09).clip(eye, end);
            if (hit.isEmpty()) {
                continue;
            }
            double distance = hit.get().distanceTo(eye);
            boolean now = ghost.pos().getY() == layer || ghost.wrong();
            if (big && !now) {
                continue;
            }
            if (distance <= wall && (now && !bestNow || now == bestNow && distance < bestDistance)) {
                best = ghost;
                bestDistance = distance;
                bestNow = now;
            }
        }
        if (best != null && (looked == null || bestDistance < lookedDistance)) {
            looked = best;
            lookedDistance = bestDistance;
            lookedLayer = best.pos().getY() - bottom + 1;
            lookedMissing = (int) ghosts.stream().filter(ghost -> ghost.pos().getY() == looked.pos().getY()).count();
        }
        return best;
    }

    /** Nome e ícone do bloco na mira. */
    static void label(GuiGraphics graphics, DeltaTracker delta) {
        Ghost ghost = looked;
        looked = null;
        Minecraft minecraft = Minecraft.getInstance();
        if (ghost == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        Component title;
        if (ghost.expected() == null) {
            title = Component.translatable("hologram.fabrica_galactica.empty", ghost.current().getBlock().getName());
        } else {
            Component name = ghost.expected().getBlock().getName();
            title = Component.translatable("hologram.fabrica_galactica." + (ghost.wrong() ? "wrong" : "place"), name);
        }
        Component detail = Component.translatable("hologram.fabrica_galactica.layer", lookedLayer, lookedMissing).withStyle(ChatFormatting.GRAY);
        boolean icon = ghost.expected() != null;
        int text = Math.max(minecraft.font.width(title), minecraft.font.width(detail));
        int width = text + (icon ? 30 : 10);
        int left = (graphics.guiWidth() - width) / 2;
        int top = graphics.guiHeight() / 2 + 14;
        graphics.fill(left - 1, top - 1, left + width + 1, top + 25, 0xFF000000 | ghost.color());
        graphics.fill(left, top, left + width, top + 24, 0xF0140F2B);
        if (icon) {
            graphics.fill(left + 3, top + 3, left + 21, top + 21, 0xFF5B49A0);
            graphics.renderItem(new ItemStack(ghost.expected().getBlock()), left + 4, top + 4);
        }
        int x = left + (icon ? 25 : 5);
        graphics.drawString(minecraft.font, title, x, top + 3, ghost.wrong() ? 0xFFFF8080 : 0xFFFFFFFF);
        graphics.drawString(minecraft.font, detail, x, top + 14, 0xFFFFFFFF);
    }

    private static BlockState expected(Part part) {
        return part == Part.FRAME ? ModRegistry.STELLAR_FRAME.get().defaultBlockState() : ModRegistry.NEBULA_GLASS.get().defaultBlockState();
    }

    private static void move(PoseStack pose, BlockPos pos, BlockPos origin) {
        pose.translate(pos.getX() - origin.getX() + 0.5F, pos.getY() - origin.getY() + 0.5F, pos.getZ() - origin.getZ() + 0.5F);
    }

    private static void block(BlockState state, PoseStack pose, VertexConsumer out) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(), out, state, model, 1, 1, 1,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    /** Repassa os vértices com menos opacidade. */
    private record Faded(VertexConsumer out, float alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int opacity) {
            out.setColor(red, green, blue, (int) (opacity * alpha));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }
    }
}

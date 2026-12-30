package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.Side;
import br.com.fabricagalactica.block.SideConfig;
import br.com.fabricagalactica.block.SideMode;
import br.com.fabricagalactica.menu.SidesMenu;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** O bloco em 3D: arrastar gira, clicar em um lado troca o que ele deixa passar. Abre por cima da tela do bloco. */
public class SidesScreen extends Screen {
    private static final int GOLD = 0xFFD6A03E;
    private static final int MUTED = 0xFFA79FD6;
    private static final int LINE = 0xFF5B49A0;
    private static final int WIDTH = 236;
    private static final int HEIGHT = 178;
    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 19;
    private static final int VIEW_W = 130;
    private static final int VIEW_H = 118;
    private static final int LIST_X = 144;
    private static final int LIST_W = 84;
    private static final int ROW = 19;
    private static final int FOOT_Y = 158;
    /** Tamanho de um bloco na tela. */
    private static final float SCALE = 54;
    private static final Side[] SIDES = Side.values();
    private static final Side[] ROWS = {Side.UP, Side.DOWN, Side.FRONT, Side.BACK, Side.RIGHT, Side.LEFT};

    private final Screen parent;
    private final AbstractContainerMenu menu;
    private final SidesMenu sides;
    private final Direction facing;
    private int left;
    private int top;
    private float yaw;
    private float pitch = 28;
    private boolean pressed;
    private boolean dragged;
    private double travel;

    public <T extends AbstractContainerMenu & SidesMenu> SidesScreen(Screen parent, T menu, BlockState state) {
        super(Component.translatable("gui.fabrica_galactica.sides"));
        this.parent = parent;
        this.menu = menu;
        this.sides = menu;
        this.facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
        // Começa com a frente à esquerda e a saída à direita.
        this.yaw = facing.toYRot() - 45;
    }

    static int color(SideMode mode) {
        return switch (mode) {
            case INPUT -> Neon.CYAN;
            case OUTPUT -> Neon.MAGENTA;
            case FREE -> Neon.GOLD;
            case CLOSED -> 0xFF4A4A;
        };
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void tick() {
        // O servidor fechou o menu, por exemplo porque o bloco foi quebrado.
        if (minecraft.player == null || !minecraft.player.isAlive() || minecraft.player.containerMenu != menu) {
            minecraft.setScreen(null);
        }
    }

    private Quaternionf turn() {
        return new Quaternionf().rotationX(pitch * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD);
    }

    private float centerX() {
        return left + VIEW_X + VIEW_W / 2F;
    }

    private float centerY() {
        return top + VIEW_Y + VIEW_H / 2F;
    }

    private boolean over(int x, int y, int w, int h, double mouseX, double mouseY) {
        return mouseX >= left + x && mouseX < left + x + w && mouseY >= top + y && mouseY < top + y + h;
    }

    /** O lado debaixo do mouse, na lista ou no bloco em 3D. */
    private Side hovered(double mouseX, double mouseY) {
        for (int i = 0; i < ROWS.length; i++) {
            if (over(LIST_X, VIEW_Y + i * (ROW + 1), LIST_W, ROW, mouseX, mouseY)) {
                return ROWS[i];
            }
        }
        if (!over(VIEW_X, VIEW_Y, VIEW_W, VIEW_H, mouseX, mouseY)) {
            return null;
        }
        Quaternionf turn = turn();
        for (Side side : SIDES) {
            Vector3f normal = turn.transform(side.direction(facing).step());
            if (normal.z <= 0.02F) {
                continue;
            }
            // Acha o ponto do mouse no plano da face e desfaz o giro: dentro do quadrado, acertou.
            float x = (float) (mouseX - centerX()) / SCALE;
            float y = (float) (centerY() - mouseY) / SCALE;
            float z = (0.5F - normal.x * x - normal.y * y) / normal.z;
            Vector3f hit = turn.conjugate(new Quaternionf()).transform(new Vector3f(x, y, z));
            if (Math.abs(hit.x) <= 0.501F && Math.abs(hit.y) <= 0.501F && Math.abs(hit.z) <= 0.501F) {
                return side;
            }
        }
        return null;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Side hovered = dragged ? null : hovered(mouseX, mouseY);
        view(graphics, hovered, partialTick);
        graphics.drawString(font, title, left + 8, top + 4, GOLD, false);
        for (int i = 0; i < ROWS.length; i++) {
            row(graphics, ROWS[i], top + VIEW_Y + i * (ROW + 1), ROWS[i] == hovered);
        }
        foot(graphics, hovered);
        button(graphics, VIEW_X, 64, "reset", mouseX, mouseY);
        button(graphics, WIDTH - 72, 64, "done", mouseX, mouseY);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        StarScreen.frame(graphics, left, top, WIDTH, HEIGHT);
        graphics.fill(left + VIEW_X - 1, top + VIEW_Y - 1, left + VIEW_X + VIEW_W + 1, top + VIEW_Y + VIEW_H + 1, 0xFF7A4F1C);
        graphics.fillGradient(left + VIEW_X, top + VIEW_Y, left + VIEW_X + VIEW_W, top + VIEW_Y + VIEW_H, 0xFF07040F, 0xFF150D30);
    }

    private void row(GuiGraphics graphics, Side side, int y, boolean on) {
        SideMode mode = sides.mode(side);
        int color = 0xFF000000 | color(mode);
        int x = left + LIST_X;
        graphics.fill(x, y, x + LIST_W, y + ROW, on ? 0xFFFFFFFF : LINE);
        graphics.fill(x + 1, y + 1, x + LIST_W - 1, y + ROW - 1, on ? 0xFF3A2A70 : 0xFF1F1840);
        graphics.fill(x + 1, y + 1, x + 4, y + ROW - 1, color);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(side.key()).getString(), 74), x + 7, y + 2, 0xFFE8E4FF, false);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(mode.key()).getString(), 74), x + 7, y + 10, color, false);
    }

    /** Explica o lado escolhido e diz o que está encostado nele. */
    private void foot(GuiGraphics graphics, Side side) {
        int y = top + VIEW_Y + VIEW_H + 3;
        if (side == null) {
            graphics.drawWordWrap(font, Component.translatable("gui.fabrica_galactica.sides.help"), left + 8, y, WIDTH - 16, MUTED);
            return;
        }
        SideMode mode = sides.mode(side);
        String tip = Component.translatable(mode.key() + (sides.allowsFree() ? ".tip" : ".energy")).getString();
        graphics.drawString(font, font.plainSubstrByWidth(tip, WIDTH - 16), left + 8, y, 0xFF000000 | color(mode), false);
        BlockState neighbor = minecraft.level.getBlockState(sides.blockPos().relative(side.direction(facing)));
        Component text = neighbor.isAir() ? Component.translatable("gui.fabrica_galactica.sides.none")
                : Component.translatable("gui.fabrica_galactica.sides.neighbor", neighbor.getBlock().getName());
        graphics.drawString(font, font.plainSubstrByWidth(text.getString(), WIDTH - 16), left + 8, y + 9, MUTED, false);
    }

    private void button(GuiGraphics graphics, int bx, int w, String key, int mouseX, int mouseY) {
        int x = left + bx;
        int y = top + FOOT_Y;
        graphics.fill(x, y, x + w, y + 15, over(bx, FOOT_Y, w, 15, mouseX, mouseY) ? 0xFFFFFFFF : LINE);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 14, 0xFF1F1840);
        String text = Component.translatable("gui.fabrica_galactica.sides." + key).getString();
        graphics.drawString(font, text, x + (w - font.width(text) + 1) / 2, y + 4, GOLD, false);
    }

    private void view(GuiGraphics graphics, Side hovered, float partialTick) {
        BlockPos pos = sides.blockPos();
        BlockState state = minecraft.level.getBlockState(pos);
        graphics.flush();
        graphics.enableScissor(left + VIEW_X, top + VIEW_Y, left + VIEW_X + VIEW_W, top + VIEW_Y + VIEW_H);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX(), centerY(), 200);
        pose.scale(SCALE, -SCALE, SCALE);
        pose.mulPose(turn());
        pose.pushPose();
        pose.translate(-0.5F, -0.5F, -0.5F);
        Lighting.setupFor3DItems();
        minecraft.getBlockRenderer().renderSingleBlock(state, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                ModelData.EMPTY, null);
        BlockEntity be = minecraft.level.getBlockEntity(pos);
        if (be != null) {
            render(be, pose, graphics, partialTick);
        }
        pose.popPose();
        graphics.flush();
        VertexConsumer out = Neon.light(graphics.bufferSource());
        for (Side side : SIDES) {
            face(pose, out, side, side == hovered);
        }
        graphics.flush();
        pose.popPose();
        graphics.disableScissor();
    }

    private <T extends BlockEntity> void render(T be, PoseStack pose, GuiGraphics graphics, float partialTick) {
        BlockEntityRenderer<T> renderer = minecraft.getBlockEntityRenderDispatcher().getRenderer(be);
        if (renderer != null) {
            renderer.render(be, partialTick, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }

    /** Moldura de luz, setas que correm para dentro ou para fora, ou um X no lado fechado. O centro do bloco é a origem. */
    private void face(PoseStack pose, VertexConsumer out, Side side, boolean hovered) {
        SideMode mode = sides.mode(side);
        int color = color(mode);
        float time = Util.getMillis() % 1200 / 1200F;
        pose.pushPose();
        pose.mulPose(side.direction(facing).getRotation());
        // Agora Y aponta para fora da face.
        pose.translate(0, 0.53F, 0);
        float alpha = hovered ? 1 : 0.55F;
        float edge = 0.5F;
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationY(i * Mth.HALF_PI));
            Neon.quad(pose, out, color, -edge, 0, edge, alpha, edge, 0, edge, alpha, edge - 0.05F, 0, edge - 0.05F, alpha, 0.05F - edge, 0, edge - 0.05F, alpha);
            Neon.quad(pose, out, color, 0.05F - edge, 0, edge - 0.05F, alpha * 0.5F, edge - 0.05F, 0, edge - 0.05F, alpha * 0.5F,
                    edge - 0.18F, 0, edge - 0.18F, 0, 0.18F - edge, 0, edge - 0.18F, 0);
            pose.popPose();
        }
        if (hovered) {
            Neon.quad(pose, out, color, -edge, 0, -edge, 0.22F, edge, 0, -edge, 0.22F, edge, 0, edge, 0.22F, -edge, 0, edge, 0.22F);
        }
        if (mode == SideMode.CLOSED) {
            for (int way = -1; way <= 1; way += 2) {
                float w = 0.035F * way;
                Neon.quad(pose, out, color, -0.2F, 0, -0.2F * way - w, alpha, -0.2F, 0, -0.2F * way + w, alpha,
                        0.2F, 0, 0.2F * way + w, alpha, 0.2F, 0, 0.2F * way - w, alpha);
            }
        } else {
            for (int i = 0; i < 3; i++) {
                float step = (time + i / 3F) % 1;
                float bright = Mth.sin(step * Mth.PI) * alpha;
                if (mode.out() && (mode != SideMode.FREE || i == 1)) {
                    arrow(pose, out, color, 0.02F + 0.38F * step, 0.13F, bright);
                }
                if (mode.in() && (mode != SideMode.FREE || i != 1)) {
                    arrow(pose, out, color, 0.40F - 0.38F * step, -0.13F, bright);
                }
            }
        }
        pose.popPose();
    }

    /** Ponta de seta de dois planos cruzados. {@code height} negativo aponta para o bloco. */
    private static void arrow(PoseStack pose, VertexConsumer out, int color, float y, float height, float alpha) {
        float w = 0.13F;
        float tip = height > 0 ? y + height : y;
        float base = height > 0 ? y : y - height;
        Neon.quad(pose, out, color, -w, base, 0, alpha, w, base, 0, alpha, 0, tip, 0, alpha, 0, tip, 0, alpha);
        Neon.quad(pose, out, color, 0, base, -w, alpha, 0, base, w, alpha, 0, tip, 0, alpha, 0, tip, 0, alpha);
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
    }

    /** O próximo modo permitido; botão direito volta. */
    private void cycle(Side side, int button) {
        List<SideMode> modes = new ArrayList<>(List.of(SideMode.values()));
        if (!sides.allowsFree()) {
            modes.remove(SideMode.FREE);
        }
        int next = Math.floorMod(modes.indexOf(sides.mode(side)) + (button == 1 ? -1 : 1), modes.size());
        press(SideConfig.button(side, modes.get(next)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button > 1) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (over(VIEW_X, FOOT_Y, 64, 15, mouseX, mouseY)) {
            press(SideConfig.RESET);
        } else if (over(WIDTH - 72, FOOT_Y, 64, 15, mouseX, mouseY)) {
            onClose();
        } else if (over(VIEW_X, VIEW_Y, VIEW_W, VIEW_H, mouseX, mouseY)) {
            // Só ao soltar se sabe se foi clique ou arraste.
            pressed = true;
            dragged = false;
            travel = 0;
        } else {
            Side side = hovered(mouseX, mouseY);
            if (side != null) {
                cycle(side, button);
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (pressed) {
            travel += Math.abs(dragX) + Math.abs(dragY);
            dragged |= travel > 3;
            if (dragged) {
                yaw = Mth.wrapDegrees(yaw + (float) dragX * 1.2F);
                pitch = Mth.clamp(pitch + (float) dragY * 1.2F, -89, 89);
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (pressed && !dragged) {
            Side side = hovered(mouseX, mouseY);
            if (side != null) {
                cycle(side, button);
            }
        }
        pressed = false;
        dragged = false;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.GeneratorBlockEntity;
import br.com.fabricagalactica.menu.EnergyMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Energia guardada, o que entra, o que sai e o gráfico do último minuto. */
public class EnergyScreen extends AbstractContainerScreen<EnergyMenu> {
    private static final int GOLD = 0xFFD6A03E;
    private static final int GOLD_DARK = 0xFF7A4F1C;
    private static final int CYAN = 0xFF3FD8FF;
    private static final int MAGENTA = 0xFFFF5DF0;
    private static final int MUTED = 0xFFA79FD6;
    private static final int LINE = 0xFF5B49A0;
    private static final int DARK = 0xFF100B24;
    private static final String KEY = "gui.fabrica_galactica.energy.";

    private static final int GAUGE_X = 10;
    private static final int GAUGE_Y = 21;
    private static final int GAUGE_W = 28;
    private static final int GAUGE_H = 114;
    private static final int CELLS = 14;
    private static final int GRAPH_X = 48;
    private static final int GRAPH_Y = 94;
    private static final int GRAPH_W = 140;
    private static final int GRAPH_H = 41;
    private static final int SIDES_X = 142;
    private static final int SIDES_W = 46;

    /** Uma amostra por segundo. */
    private final int[] in = new int[60];
    private final int[] out = new int[60];
    private int samples;
    private int ticks;
    private float shown = -1;

    public EnergyScreen(EnergyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 198;
        imageHeight = 144;
        titleLabelY = 5;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        float level = (float) menu.stored() / menu.capacity();
        shown = shown < 0 ? level : shown + (level - shown) * 0.3F;
        // Os primeiros números chegam do servidor um tick depois de abrir.
        if (++ticks % 20 == 5) {
            in[samples % in.length] = menu.rateIn();
            out[samples % out.length] = menu.rateOut();
            samples++;
        }
    }

    private boolean making() {
        return minecraft.level.getBlockEntity(menu.blockPos()) instanceof GeneratorBlockEntity;
    }

    private static String number(long value) {
        return String.format("%,d", value);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (isHovering(GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.fabrica_galactica.energy", number(menu.stored()), number(menu.capacity())), mouseX, mouseY);
        } else if (menu.hasSides() && isHovering(SIDES_X, 3, SIDES_W, 12, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.fabrica_galactica.sides.open"), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        StarScreen.frame(graphics, x, y, imageWidth, imageHeight);
        gauge(graphics, x + GAUGE_X, y + GAUGE_Y);
        graph(graphics, x + GRAPH_X, y + GRAPH_Y);
        BlockState state = minecraft.level.getBlockState(menu.blockPos());
        graphics.pose().pushPose();
        graphics.pose().translate(x + 156, y + 20, 0);
        graphics.pose().scale(2, 2, 1);
        graphics.renderItem(new ItemStack(state.getBlock()), 0, 0);
        graphics.pose().popPose();
        if (menu.hasSides()) {
            boolean over = isHovering(SIDES_X, 3, SIDES_W, 11, mouseX, mouseY);
            graphics.fill(x + SIDES_X, y + 2, x + SIDES_X + SIDES_W, y + 14, over ? 0xFFFFFFFF : LINE);
            graphics.fill(x + SIDES_X + 1, y + 3, x + SIDES_X + SIDES_W - 1, y + 13, 0xFF1F1840);
            String text = font.plainSubstrByWidth(Component.translatable("gui.fabrica_galactica.sides.button").getString(), SIDES_W - 4);
            graphics.drawString(font, text, x + SIDES_X + (SIDES_W - font.width(text)) / 2, y + 4, over ? 0xFFFFFFFF : CYAN, false);
        }
    }

    /** Pilha de células que acendem de baixo para cima, com um brilho que sobe quando a energia entra e desce quando sai. */
    private void gauge(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 2, y - 2, x + GAUGE_W + 2, y + GAUGE_H + 2, GOLD_DARK);
        graphics.fill(x - 1, y - 1, x + GAUGE_W + 1, y + GAUGE_H + 1, DARK);
        float level = Math.max(0, shown) * CELLS;
        int net = menu.rateIn() - menu.rateOut();
        float run = Util.getMillis() % 1400 / 1400F * CELLS;
        float wave = net < 0 ? CELLS - run : run;
        for (int i = 0; i < CELLS; i++) {
            int y1 = y + GAUGE_H - 1 - i * 8;
            int y0 = y1 - 6;
            float lit = Mth.clamp(level - i, 0, 1);
            graphics.fill(x + 2, y0, x + GAUGE_W - 2, y1, 0xFF1A1236);
            if (lit > 0) {
                int color = mix(0xFFA64DFF, 0xFF3FD8FF, i / (CELLS - 1F));
                int cut = y1 - Math.max(1, Math.round(6 * lit));
                graphics.fill(x + 2, cut, x + GAUGE_W - 2, y1, color);
                graphics.fill(x + 2, cut, x + GAUGE_W - 2, cut + 1, 0x90FFFFFF);
                if (net != 0 && Math.abs(i + 0.5F - wave) < 1.2F) {
                    graphics.fill(x + 2, cut, x + GAUGE_W - 2, y1, 0x60FFFFFF);
                }
            }
        }
    }

    private static int mix(int a, int b, float t) {
        int color = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            color = color << 8 | Math.round(Mth.lerp(t, a >> shift & 255, b >> shift & 255));
        }
        return color;
    }

    private void graph(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + GRAPH_W + 1, y + GRAPH_H + 1, LINE);
        graphics.fill(x, y, x + GRAPH_W, y + GRAPH_H, DARK);
        for (int i = 1; i < 4; i++) {
            graphics.fill(x, y + i * GRAPH_H / 4, x + GRAPH_W, y + i * GRAPH_H / 4 + 1, 0x305B49A0);
        }
        int count = Math.min(samples, in.length);
        int top = 1;
        for (int i = 0; i < count; i++) {
            top = Math.max(top, Math.max(in[i], out[i]));
        }
        line(graphics, x, y, in, count, top, CYAN);
        line(graphics, x, y, out, count, top, MAGENTA);
    }

    private void line(GuiGraphics graphics, int x, int y, int[] values, int count, int top, int color) {
        int before = -1;
        for (int i = 0; i < count; i++) {
            int value = values[(samples - count + i) % values.length];
            int px = x + GRAPH_W - (count - i) * GRAPH_W / values.length;
            int next = x + GRAPH_W - (count - i - 1) * GRAPH_W / values.length;
            int py = y + GRAPH_H - 3 - Math.round((GRAPH_H - 7) * (float) ((double) value / top));
            graphics.fill(px, py + 1, next, y + GRAPH_H, color & 0xFFFFFF | 0x28000000);
            graphics.fill(px, py, next, py + 1, color);
            if (before >= 0 && before != py) {
                graphics.fill(px, Math.min(before, py), px + 1, Math.max(before, py) + 1, color);
            }
            before = py;
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), menu.hasSides() ? 130 : 180), titleLabelX, titleLabelY, GOLD, false);
        int x = GRAPH_X - 1;
        graphics.drawString(font, Component.translatable(KEY + "stored"), x, 20, MUTED, false);
        graphics.drawString(font, number(menu.stored()) + " FE", x, 30, 0xFFE8E4FF, false);
        flow(graphics, making() ? "making" : "in", menu.rateIn(), 43, CYAN);
        flow(graphics, "out", menu.rateOut(), 54, MAGENTA);
        graphics.drawString(font, font.plainSubstrByWidth(forecast().getString(), 140), x, 67, GOLD, false);
        graphics.drawString(font, Component.translatable(KEY + "history"), x, 83, MUTED, false);
    }

    private void flow(GuiGraphics graphics, String key, int rate, int y, int color) {
        Component name = Component.translatable(KEY + key);
        graphics.drawString(font, name, GRAPH_X - 1, y, MUTED, false);
        graphics.drawString(font, Component.translatable(KEY + "rate", number(rate)), GRAPH_X + 50, y, color, false);
    }

    private Component forecast() {
        long net = (long) menu.rateIn() - menu.rateOut();
        if (menu.stored() >= menu.capacity()) {
            return Component.translatable(KEY + "full");
        }
        if (menu.stored() == 0 && net <= 0) {
            return Component.translatable(KEY + "empty");
        }
        if (net == 0) {
            return Component.translatable(KEY + "stable");
        }
        long seconds = (net > 0 ? menu.capacity() - menu.stored() : menu.stored()) / Math.abs(net) / 20;
        String time = seconds >= 3600 ? seconds / 3600 + " h " + seconds / 60 % 60 + " min" : seconds >= 60 ? seconds / 60 + " min " + seconds % 60 + " s" : seconds + " s";
        return Component.translatable(KEY + (net > 0 ? "full_in" : "empty_in"), time);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && menu.hasSides() && isHovering(SIDES_X, 3, SIDES_W, 11, mouseX, mouseY)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            minecraft.setScreen(new SidesScreen(this, menu, minecraft.level.getBlockState(menu.blockPos())));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

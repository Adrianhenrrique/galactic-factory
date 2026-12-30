package br.com.fabricagalactica.client;

import br.com.fabricagalactica.menu.TelescopeMenu;
import br.com.fabricagalactica.sky.Constellation;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** O céu na lente: ligue as estrelas na ordem para ganhar o presente da constelação. */
public class TelescopeScreen extends DeviceScreen<TelescopeMenu> {
    private static final String KEY = "gui.fabrica_galactica.telescope.";
    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 19;
    private static final int VIEW_W = 216;
    private static final int VIEW_H = 112;
    /** Onde começa a tela de 200 por 100 das constelações. */
    private static final int SKY_X = VIEW_X + 8;
    private static final int SKY_Y = VIEW_Y + 6;
    private static final int TAB_Y = 135;
    private static final int TAB_W = 70;
    private static final int FORECAST_Y = 178;

    private Constellation chosen;
    private int linked;
    /** Ligada agora, enquanto o servidor não responde e depois. */
    private boolean done;

    public TelescopeScreen(TelescopeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 232;
        imageHeight = 204;
    }

    private static Component words(String key, Object... values) {
        return Component.translatable(KEY + key, values);
    }

    private List<Constellation> tonight() {
        List<Constellation> all = new ArrayList<>();
        for (Constellation constellation : Constellation.values()) {
            if (menu.visible(constellation)) {
                all.add(constellation);
            }
        }
        return all;
    }

    private boolean open() {
        return menu.state() == TelescopeMenu.READY || menu.state() == TelescopeMenu.BLESSED;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        List<Constellation> tonight = tonight();
        if (!tonight.contains(chosen)) {
            choose(tonight.isEmpty() ? null : tonight.getFirst());
        }
    }

    private void choose(Constellation constellation) {
        chosen = constellation;
        linked = 0;
        done = false;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        int x = leftPos + VIEW_X;
        int y = topPos + VIEW_Y;
        graphics.fill(x - 1, y - 1, x + VIEW_W + 1, y + VIEW_H + 1, GOLD);
        graphics.fillGradient(x, y, x + VIEW_W, y + VIEW_H, open() ? 0xFF05030F : 0xFF0D0A1C, open() ? 0xFF1B1040 : 0xFF17122C);
        if (open()) {
            sky(graphics, x, y, mouseX, mouseY);
        }
        List<Constellation> tonight = tonight();
        for (int i = 0; open() && i < tonight.size(); i++) {
            Constellation each = tonight.get(i);
            button(graphics, VIEW_X + i * (TAB_W + 3), TAB_Y, TAB_W, 14, each.title(), each == chosen, 0xFF000000 | each.color(), mouseX, mouseY);
        }
        forecast(graphics);
    }

    private void sky(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        long time = Util.getMillis();
        Random random = new Random(11);
        for (int i = 0; i < 130; i++) {
            int px = x + 1 + random.nextInt(VIEW_W - 2);
            int py = y + 1 + random.nextInt(VIEW_H - 2);
            int alpha = (int) (70 + 60 * Math.sin(time / 900.0 + i * 1.7));
            graphics.fill(px, py, px + 1, py + 1, alpha << 24 | (i % 5 == 0 ? 0xFFABEE : i % 3 == 0 ? 0x6FF2E0 : 0xFFFFFF));
        }
        if (chosen == null) {
            return;
        }
        boolean whole = done || menu.state() == TelescopeMenu.BLESSED;
        int color = chosen.color();
        for (int i = 1; i < chosen.stars(); i++) {
            boolean lit = whole || i < linked;
            line(graphics, sx(i - 1), sy(i - 1), sx(i), sy(i), lit ? 0xFF000000 | color : 0x30FFFFFF, lit);
        }
        if (!whole && linked > 0 && overView(mouseX, mouseY)) {
            line(graphics, sx(linked - 1), sy(linked - 1), mouseX, mouseY, 0x80000000 | color, false);
        }
        for (int i = 0; i < chosen.stars(); i++) {
            boolean lit = whole || i < linked;
            int size = lit ? 3 : !whole && i == linked ? 2 + (int) (time / 220 % 3) : 2;
            star(graphics, sx(i), sy(i), size, lit ? 0xFF000000 | color : i == linked ? 0xFFFFFFFF : 0xFFB8B0E8);
        }
    }

    private int sx(int star) {
        return leftPos + SKY_X + chosen.x(star);
    }

    private int sy(int star) {
        return topPos + SKY_Y + chosen.y(star);
    }

    private boolean overView(double mouseX, double mouseY) {
        return over(VIEW_X, VIEW_Y, VIEW_W, VIEW_H, mouseX, mouseY);
    }

    private static void star(GuiGraphics graphics, int x, int y, int size, int color) {
        graphics.fill(x - size, y, x + size + 1, y + 1, color);
        graphics.fill(x, y - size, x + 1, y + size + 1, color);
        graphics.fill(x - 1, y - 1, x + 2, y + 2, color);
        graphics.fill(x, y, x + 1, y + 1, 0xFFFFFFFF);
    }

    /** Linha de pixels, com um brilho de lado quando acesa. */
    private static void line(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color, boolean glow) {
        int steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + Math.round((x1 - x0) * i / (float) steps);
            int y = y0 + Math.round((y1 - y0) * i / (float) steps);
            if (glow) {
                graphics.fill(x - 1, y - 1, x + 2, y + 2, color & 0x18FFFFFF);
            }
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    /** Sete noites, começando por hoje. As de chuva têm um meteoro. */
    private void forecast(GuiGraphics graphics) {
        int w = 28;
        for (int i = 0; i < TelescopeMenu.FORECAST; i++) {
            int x = leftPos + VIEW_X + 4 + i * (w + 2);
            int y = topPos + FORECAST_Y;
            boolean shower = menu.shower(i);
            graphics.fill(x, y, x + w, y + 18, shower ? MAGENTA : LINE);
            graphics.fill(x + 1, y + 1, x + w - 1, y + 17, shower ? 0xFF3A1450 : DARK);
            if (shower) {
                for (int k = 11; k >= 0; k--) {
                    int fade = 200 - k * 16;
                    graphics.fill(x + 9 + k, y + 10 - k * 3 / 4, x + 12 + k, y + 12 - k * 3 / 4, fade << 24 | (k < 4 ? 0xFFB83C : 0xFF5DF0));
                }
                graphics.fill(x + 7, y + 10, x + 12, y + 13, 0xFFFFB83C);
                graphics.fill(x + 8, y + 9, x + 11, y + 14, 0xFFFFD566);
                graphics.fill(x + 9, y + 10, x + 10, y + 13, 0xFFFFFFFF);
            } else {
                graphics.fill(x + w / 2, y + 9, x + w / 2 + 1, y + 10, MUTED);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        if (!open()) {
            Component why = words(menu.state() == TelescopeMenu.CLOSED ? "closed" : "day");
            int y = VIEW_Y + VIEW_H / 2 - 9;
            for (var part : font.split(why, VIEW_W - 20)) {
                graphics.drawString(font, part, VIEW_X + (VIEW_W - font.width(part)) / 2, y, menu.state() == TelescopeMenu.CLOSED ? RED : MUTED, false);
                y += 10;
            }
        } else if (chosen != null) {
            boolean blessed = done || menu.state() == TelescopeMenu.BLESSED;
            graphics.drawString(font, font.plainSubstrByWidth(chosen.description().getString(), VIEW_W), VIEW_X, TAB_Y + 18, 0xFF000000 | chosen.color(), false);
            Component hint = blessed ? words("blessed") : words("link", linked, chosen.stars());
            graphics.drawString(font, hint, VIEW_X + 3, VIEW_Y + VIEW_H - 10, blessed ? CYAN : MUTED, false);
        }
        graphics.drawString(font, words("forecast"), VIEW_X, FORECAST_Y - 10, MUTED, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < TelescopeMenu.FORECAST; i++) {
            if (over(VIEW_X + 4 + i * 30, FORECAST_Y, 28, 18, mouseX, mouseY)) {
                Component when = i == 0 ? words("tonight") : i == 1 ? words("tomorrow") : words("in_nights", i);
                graphics.renderComponentTooltip(font, List.of(when, words(menu.shower(i) ? "shower" : "calm")), mouseX, mouseY);
            }
        }
        if (open() && chosen != null && over(VIEW_X, TAB_Y + 16, VIEW_W, 12, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            for (Constellation.Gift gift : chosen.gifts()) {
                Component name = Component.translatable(gift.effect().value().getDescriptionId());
                lines.add(gift.amplifier() == 0 ? name : Component.translatable("potion.withAmplifier", name, Component.translatable("potion.potency." + gift.amplifier())));
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && open()) {
            List<Constellation> tonight = tonight();
            for (int i = 0; i < tonight.size(); i++) {
                if (over(VIEW_X + i * (TAB_W + 3), TAB_Y, TAB_W, 14, mouseX, mouseY)) {
                    if (tonight.get(i) != chosen) {
                        choose(tonight.get(i));
                    }
                    click();
                    return true;
                }
            }
            if (chosen != null && !done && menu.state() == TelescopeMenu.READY && overView(mouseX, mouseY)) {
                link(mouseX, mouseY);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void link(double mouseX, double mouseY) {
        if (Math.hypot(mouseX - sx(linked), mouseY - sy(linked)) > 7) {
            return;
        }
        linked++;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F + 0.8F * linked / chosen.stars(), 1));
        if (linked == chosen.stars()) {
            done = true;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, chosen.ordinal());
        }
    }
}

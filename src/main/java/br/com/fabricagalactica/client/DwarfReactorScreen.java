package br.com.fabricagalactica.client;

import br.com.fabricagalactica.client.guide.GuideScreen;
import br.com.fabricagalactica.reactor.DwarfReactorBlockEntity;
import br.com.fabricagalactica.reactor.DwarfReactorMenu;
import br.com.fabricagalactica.reactor.DwarfStructure.Part;
import br.com.fabricagalactica.registry.ModFluids;
import java.util.List;
import java.util.Random;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/** Painel do reator: a estrela ao vivo, calor, estabilidade, potência e resfriamento. Sem estrutura, a lista do que falta. */
public class DwarfReactorScreen extends AbstractContainerScreen<DwarfReactorMenu> {
    private static final int GOLD = 0xFFD6A03E;
    private static final int GOLD_DARK = 0xFF7A4F1C;
    private static final int CYAN = 0xFF6FF2E0;
    private static final int VIOLET = 0xFFB06CFF;
    private static final int RED = 0xFFFF4A3C;
    private static final int GREEN = 0xFF7CFF9A;
    private static final int MUTED = 0xFFA79FD6;
    private static final int EDGE = 0xFF5B49A0;
    private static final int DARK = 0xFF100B24;
    private static final String KEY = "gui.fabrica_galactica.dwarf.";

    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 19;
    private static final int VIEW_W = 96;
    private static final int VIEW_H = 96;
    private static final int RIGHT = 112;
    private static final int RIGHT_W = 106;
    private static final int HEAT_Y = 42;
    private static final int STABILITY_Y = 56;
    private static final int POWER_Y = 66;
    private static final int COOL_Y = 81;
    private static final int TANK_X = 134;
    private static final int TANK_W = 84;
    private static final int BUTTON_Y = 120;
    private static final int BUTTON_W = 103;
    private static final int HELP_X = 208;

    public DwarfReactorScreen(DwarfReactorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = DwarfReactorMenu.WIDTH;
        imageHeight = 230;
        titleLabelY = 5;
        inventoryLabelX = DwarfReactorMenu.INVENTORY_X;
        inventoryLabelY = DwarfReactorMenu.INVENTORY_Y - 10;
    }

    private float heat() {
        return menu.get(DwarfReactorMenu.HEAT) / 100F;
    }

    private boolean formed() {
        return menu.on(DwarfReactorMenu.FORMED);
    }

    private static String number(int value) {
        return String.format("%,d", value);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(HELP_X, 3, 11, 11, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.fabrica_galactica.star.help"), mouseX, mouseY);
        } else if (isHovering(8, BUTTON_Y, BUTTON_W, 15, mouseX, mouseY)) {
            tip(graphics, formed() ? menu.on(DwarfReactorMenu.LIT) ? "off" : "on" : "build", mouseX, mouseY, number(menu.whole(DwarfReactorMenu.IGNITION_LOW)));
        } else if (isHovering(115, BUTTON_Y, BUTTON_W, 15, mouseX, mouseY)) {
            tip(graphics, "safe", mouseX, mouseY, DwarfReactorBlockEntity.SAFE_LEVEL);
        } else if (!formed()) {
            return;
        } else if (isHovering(RIGHT, HEAT_Y - 9, RIGHT_W, 16, mouseX, mouseY)) {
            tip(graphics, "heat", mouseX, mouseY);
        } else if (isHovering(RIGHT, STABILITY_Y - 5, RIGHT_W, 11, mouseX, mouseY)) {
            tip(graphics, "stability", mouseX, mouseY);
        } else if (isHovering(RIGHT, POWER_Y, RIGHT_W, 13, mouseX, mouseY)) {
            tip(graphics, "power", mouseX, mouseY);
        } else if (isHovering(RIGHT, COOL_Y, RIGHT_W, 13, mouseX, mouseY)) {
            tip(graphics, "cooling", mouseX, mouseY);
        } else if (isHovering(TANK_X, 97, TANK_W, 8, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable(KEY + "mass", number(menu.get(DwarfReactorMenu.MASS)), number(DwarfReactorBlockEntity.MAX_MASS)),
                    Component.translatable(KEY + "mass.tip").withColor(0xA79FD6)), mouseX, mouseY);
        } else if (isHovering(TANK_X, 107, TANK_W, 8, mouseX, mouseY)) {
            int amount = menu.get(DwarfReactorMenu.COOLANT) * 2;
            Component name = amount == 0 ? Component.translatable(KEY + "coolant") : coolant(1).getHoverName();
            graphics.renderComponentTooltip(font, List.of(Component.translatable(KEY + "tank", name, number(amount), number(DwarfReactorBlockEntity.TANK)),
                    Component.translatable(KEY + "tank.tip").withColor(0xA79FD6)), mouseX, mouseY);
        }
    }

    private void tip(GuiGraphics graphics, String key, int mouseX, int mouseY, Object... args) {
        graphics.renderTooltip(font, font.split(Component.translatable(KEY + key + ".tip", args), 200), mouseX, mouseY);
    }

    private FluidStack coolant(int amount) {
        return new FluidStack(menu.on(DwarfReactorMenu.WATER) ? Fluids.WATER : ModFluids.NEBULA.still.get(), amount);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        StarScreen.frame(graphics, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) {
            if (slot.index > 0 || formed()) {
                box(graphics, x + slot.x - 1, y + slot.y - 1, 18, 18, EDGE);
            }
        }
        view(graphics, x + VIEW_X, y + VIEW_Y);
        if (formed()) {
            panel(graphics, x, y, mouseX, mouseY);
        } else {
            list(graphics, x + RIGHT, y + VIEW_Y);
        }
        boolean lit = menu.on(DwarfReactorMenu.LIT);
        String action = formed() ? lit ? "off" : "on" : menu.on(DwarfReactorMenu.BUILDING) ? "building" : "build";
        button(graphics, 8, action, lit || menu.on(DwarfReactorMenu.BUILDING), lit ? RED : CYAN, mouseX, mouseY);
        button(graphics, 115, "safe", menu.on(DwarfReactorMenu.SAFE), GREEN, mouseX, mouseY);
        boolean help = isHovering(HELP_X, 3, 11, 11, mouseX, mouseY);
        box(graphics, x + HELP_X, y + 2, 11, 11, help ? CYAN : GOLD_DARK);
        graphics.drawString(font, "?", x + HELP_X + 3, y + 4, help ? 0xFFFFFFFF : GOLD, false);
    }

    private void panel(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        boolean lit = menu.on(DwarfReactorMenu.LIT);
        float heat = heat();
        float stability = menu.get(DwarfReactorMenu.STABILITY) / 100F;
        boolean danger = heat >= DwarfReactorBlockEntity.DANGER;
        String state = !lit ? "state.off" : danger ? "state.danger" : heat >= 60 ? "state.best" : "state.warming";
        graphics.drawString(font, Component.translatable(KEY + state), x + RIGHT, y + 19, !lit ? MUTED : danger ? RED : heat >= 60 ? GREEN : CYAN, false);
        // O calor, com a faixa boa e a faixa de perigo marcadas.
        graphics.drawString(font, Component.translatable(KEY + "heat"), x + RIGHT, y + HEAT_Y - 10, MUTED, false);
        String degrees = String.format("%.0f%%", heat);
        int color = danger ? RED : heat >= 60 ? 0xFFFFC94A : CYAN;
        graphics.drawString(font, degrees, x + RIGHT + RIGHT_W - font.width(degrees), y + HEAT_Y - 10, color, false);
        box(graphics, x + RIGHT, y + HEAT_Y, RIGHT_W, 7, EDGE);
        zone(graphics, x, y, 60, DwarfReactorBlockEntity.DANGER, 0xFF1F5A34);
        zone(graphics, x, y, DwarfReactorBlockEntity.DANGER, 100, 0xFF6A1A14);
        graphics.fill(x + RIGHT + 1, y + HEAT_Y + 1, x + RIGHT + 1 + Math.round((RIGHT_W - 2) * heat / 100), y + HEAT_Y + 6, color);
        int best = x + RIGHT + 1 + Math.round((RIGHT_W - 2) * DwarfReactorBlockEntity.BEST / 100);
        graphics.fill(best, y + HEAT_Y - 1, best + 1, y + HEAT_Y + 8, 0xFFFFFFFF);
        box(graphics, x + RIGHT, y + STABILITY_Y, RIGHT_W, 5, EDGE);
        boolean blink = stability < 60 && Util.getMillis() / 250 % 2 == 0;
        graphics.fill(x + RIGHT + 1, y + STABILITY_Y + 1, x + RIGHT + 1 + Math.round((RIGHT_W - 2) * stability / 100), y + STABILITY_Y + 4,
                blink ? 0xFFFFFFFF : stability < 60 ? RED : VIOLET);
        steps(graphics, POWER_Y, "power", menu.get(DwarfReactorMenu.POWER), menu.on(DwarfReactorMenu.SAFE) ? DwarfReactorBlockEntity.SAFE_LEVEL : 5, 0xFFFFC94A, mouseX, mouseY);
        steps(graphics, COOL_Y, "cooling", menu.get(DwarfReactorMenu.COOLING), 5, 0xFF5FC8FF, mouseX, mouseY);
        meter(graphics, x + TANK_X, y + 97, menu.get(DwarfReactorMenu.MASS) / (float) DwarfReactorBlockEntity.MAX_MASS, 0xFFFFA63C);
        meter(graphics, x + TANK_X, y + 107, menu.get(DwarfReactorMenu.COOLANT) * 2F / DwarfReactorBlockEntity.TANK, menu.on(DwarfReactorMenu.WATER) ? 0xFF3F76E4 : VIOLET);
    }

    private void zone(GuiGraphics graphics, int x, int y, float from, float to, int color) {
        graphics.fill(x + RIGHT + 1 + Math.round((RIGHT_W - 2) * from / 100), y + HEAT_Y + 1, x + RIGHT + 1 + Math.round((RIGHT_W - 2) * to / 100), y + HEAT_Y + 6, color);
    }

    private static void meter(GuiGraphics graphics, int x, int y, float filled, int color) {
        box(graphics, x, y, TANK_W, 8, EDGE);
        graphics.fill(x + 1, y + 1, x + 1 + Math.round((TANK_W - 2) * Mth.clamp(filled, 0, 1)), y + 7, color);
        graphics.fill(x + 1, y + 1, x + 1 + Math.round((TANK_W - 2) * Mth.clamp(filled, 0, 1)), y + 2, 0x60FFFFFF);
    }

    /** Nome, menos, cinco luzes e mais. */
    private void steps(GuiGraphics graphics, int by, String key, int value, int limit, int color, int mouseX, int mouseY) {
        int x = leftPos + RIGHT;
        int y = topPos + by;
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(KEY + key).getString(), 38), x, y + 3, MUTED, false);
        small(graphics, "-", x + 40, y, isHovering(RIGHT + 40, by, 12, 12, mouseX, mouseY));
        small(graphics, "+", x + 94, y, isHovering(RIGHT + 94, by, 12, 12, mouseX, mouseY));
        for (int i = 0; i < 5; i++) {
            box(graphics, x + 54 + i * 8, y + 1, 7, 10, i < limit ? EDGE : 0xFF2A2248);
            if (i < value) {
                graphics.fill(x + 55 + i * 8, y + 2, x + 60 + i * 8, y + 10, color);
            }
        }
    }

    private void small(GuiGraphics graphics, String label, int x, int y, boolean over) {
        box(graphics, x, y, 12, 12, over ? CYAN : GOLD_DARK);
        graphics.drawString(font, label, x + 6 - font.width(label) / 2, y + 2, over ? 0xFFFFFFFF : GOLD, false);
    }

    /** O que falta pôr no mundo, com o bloco e o número. */
    private void list(GuiGraphics graphics, int x, int y) {
        graphics.drawString(font, Component.translatable("gui.fabrica_galactica.star.missing"), x, y, GOLD, false);
        for (int i = 0; i < Part.values().length - 1; i++) {
            int cx = x + i % 3 * 36;
            int cy = y + 12 + i / 3 * 28;
            int count = menu.get(DwarfReactorMenu.MISSING + i);
            graphics.renderItem(new ItemStack(Part.values()[i].block()), cx + 8, cy);
            String text = count == 0 ? "OK" : "x" + count;
            graphics.drawString(font, text, cx + 16 - font.width(text) / 2, cy + 17, count == 0 ? CYAN : 0xFFFFFFFF, false);
        }
        int extra = menu.get(DwarfReactorMenu.MISSING + Part.AIR.ordinal());
        if (extra > 0) {
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable("gui.fabrica_galactica.star.misplaced", extra).getString(), 70), x + 40, y + 75, 0xFFFF7070, false);
        }
    }

    private void view(GuiGraphics graphics, int x, int y) {
        box(graphics, x - 1, y - 1, VIEW_W + 2, VIEW_H + 2, GOLD_DARK);
        graphics.fill(x, y, x + VIEW_W, y + VIEW_H, 0xFF07040F);
        Random random = new Random(9);
        for (int i = 0; i < 60; i++) {
            int px = x + random.nextInt(VIEW_W);
            int py = y + random.nextInt(VIEW_H);
            graphics.fill(px, py, px + 1, py + 1, (int) (90 + 80 * Math.sin(Util.getMillis() / 700.0 + i)) << 24 | (i % 3 == 0 ? 0x6FF2E0 : 0xFFFFFF));
        }
        graphics.flush();
        graphics.enableScissor(x, y, x + VIEW_W, y + VIEW_H);
        float power = !formed() ? 1 : menu.on(DwarfReactorMenu.LIT) ? 0.4F + 0.12F * menu.get(DwarfReactorMenu.POWER) : 0;
        ReactorModel.draw(graphics, x + VIEW_W / 2F, y + VIEW_H / 2F, 4.6F, Util.getMillis() / 50F % 360, 0, power, formed() ? heat() : 60);
        graphics.disableScissor();
    }

    private static void box(GuiGraphics graphics, int x, int y, int w, int h, int edge) {
        graphics.fill(x, y, x + w, y + h, edge);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, DARK);
    }

    private void button(GuiGraphics graphics, int bx, String key, boolean on, int color, int mouseX, int mouseY) {
        int x = leftPos + bx;
        int y = topPos + BUTTON_Y;
        boolean over = isHovering(bx, BUTTON_Y, BUTTON_W, 15, mouseX, mouseY);
        graphics.fill(x, y, x + BUTTON_W, y + 15, over ? 0xFFFFFFFF : on ? color : EDGE);
        graphics.fill(x + 1, y + 1, x + BUTTON_W - 1, y + 14, on ? 0xFF2A2350 : 0xFF1F1840);
        StarScreen.diamond(graphics, x + 9, y + 7, 3, on ? color : EDGE);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(KEY + key).getString(), BUTTON_W - 20), x + 16, y + 4, on ? 0xFFFFFFFF : MUTED, false);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 190), titleLabelX, titleLabelY, GOLD, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        if (!formed()) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        boolean lit = menu.on(DwarfReactorMenu.LIT);
        // Apagado, o que interessa é quanto falta para acender.
        String text = lit ? number(menu.whole(DwarfReactorMenu.OUTPUT_LOW)) + " FE/t"
                : Math.min(100, Math.round(100F * menu.whole(DwarfReactorMenu.ENERGY_LOW) / Math.max(1, menu.whole(DwarfReactorMenu.IGNITION_LOW)))) + "% FE";
        graphics.drawString(font, text, VIEW_X + VIEW_W / 2 - font.width(text) / 2, VIEW_Y + VIEW_H - 11, 0xFFFFFFFF);
        graphics.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int pressed = isHovering(8, BUTTON_Y, BUTTON_W, 15, mouseX, mouseY) ? formed() ? DwarfReactorMenu.BUTTON_LIGHT : DwarfReactorMenu.BUTTON_BUILD
                    : isHovering(115, BUTTON_Y, BUTTON_W, 15, mouseX, mouseY) ? DwarfReactorMenu.BUTTON_SAFE
                    : !formed() ? -1
                    : isHovering(RIGHT + 40, POWER_Y, 12, 12, mouseX, mouseY) ? DwarfReactorMenu.BUTTON_POWER_DOWN
                    : isHovering(RIGHT + 94, POWER_Y, 12, 12, mouseX, mouseY) ? DwarfReactorMenu.BUTTON_POWER_UP
                    : isHovering(RIGHT + 40, COOL_Y, 12, 12, mouseX, mouseY) ? DwarfReactorMenu.BUTTON_COOL_DOWN
                    : isHovering(RIGHT + 94, COOL_Y, 12, 12, mouseX, mouseY) ? DwarfReactorMenu.BUTTON_COOL_UP : -1;
            if (pressed >= 0) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, pressed);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            if (isHovering(HELP_X, 3, 11, 11, mouseX, mouseY)) {
                minecraft.player.closeContainer();
                GuideScreen.open("dwarf_view", 0, 0);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

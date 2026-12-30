package br.com.fabricagalactica.client;

import br.com.fabricagalactica.menu.ArchiveMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Cristais, ocupação e energia da rede. */
public class ArchiveScreen extends DeviceScreen<ArchiveMenu> {
    private static final int PRIORITY_Y = 91;

    public ArchiveScreen(ArchiveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 204;
        inventoryLabelY = 111;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        double used = menu.value(ArchiveMenu.USED);
        bar(graphics, 8, 58, 160, used / Math.max(1, menu.value(ArchiveMenu.CAPACITY)), used >= menu.value(ArchiveMenu.CAPACITY) ? RED : MAGENTA);
        bar(graphics, 8, 79, 160, menu.value(ArchiveMenu.ENERGY) / (double) Math.max(1, menu.value(ArchiveMenu.MAX_ENERGY)), CYAN);
        priority(graphics, PRIORITY_Y, (int) menu.value(ArchiveMenu.PRIORITY), mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        priorityTip(graphics, PRIORITY_Y, "priority.storage", mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return button == 0 && priorityClicked(PRIORITY_Y, mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        boolean online = menu.value(ArchiveMenu.ONLINE) != 0;
        line(graphics, text("stored"), menu.value(ArchiveMenu.CAPACITY) == 0 ? text("no_crystal").getString()
                : String.format("%,d / %,d", menu.value(ArchiveMenu.USED), menu.value(ArchiveMenu.CAPACITY)), 48, menu.value(ArchiveMenu.CAPACITY) == 0 ? RED : TEXT);
        line(graphics, text("energy"), online ? String.format("%,d FE", menu.value(ArchiveMenu.ENERGY)) : text("no_power").getString(), 69, online ? TEXT : RED);
        String devices = text("devices", menu.value(ArchiveMenu.DEVICES)).getString();
        graphics.drawString(font, devices, 168 - font.width(devices), 111, MUTED, false);
    }

    private void line(GuiGraphics graphics, Component name, String value, int y, int color) {
        graphics.drawString(font, name, 8, y, MUTED, false);
        graphics.drawString(font, value, 168 - font.width(value), y, color, false);
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.menu.PortMenu;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** O que o Importador puxa, ou o que o Exportador empurra. */
public class PortScreen extends DeviceScreen<PortMenu> {
    private static final int BUTTON_Y = 78;

    public PortScreen(PortMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 192;
        inventoryLabelY = 99;
    }

    private String side() {
        return menu.importing() ? "port.import" : "port.export";
    }

    private int signalWidth() {
        return menu.importing() ? 79 : 162;
    }

    @Override
    protected int edge(Slot slot) {
        return menu.isSample(slot.index) ? menu.importing() ? menu.except() ? RED : CYAN : MAGENTA : LINE;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        int color = menu.importing() ? CYAN : MAGENTA;
        // Luz: acesa quando levou algo agora há pouco.
        StarScreen.diamond(graphics, leftPos + imageWidth - 11, topPos + 8, 5, DARK);
        StarScreen.diamond(graphics, leftPos + imageWidth - 11, topPos + 8, 3, menu.moving() ? 0xFF7CE38B : LINE);
        button(graphics, 7, BUTTON_Y, signalWidth(), 14, text("port.signal." + menu.signal().name().toLowerCase(Locale.ROOT)), menu.signal().ordinal() > 0, RED, mouseX, mouseY);
        if (menu.importing()) {
            button(graphics, 90, BUTTON_Y, 79, 14, text(menu.except() ? "port.except" : "port.only"), true, menu.except() ? RED : color, mouseX, mouseY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        graphics.drawString(font, font.plainSubstrByWidth(text(side()).getString(), 162), 8, 22, TEXT, false);
        String hint = menu.importing() ? menu.blank() ? "port.import.all" : menu.except() ? "port.import.except" : "port.import.some" : menu.blank() ? "port.export.none" : "port.export.some";
        graphics.drawWordWrap(font, text(hint), 8, PortMenu.FILTER_Y + 21, 162, menu.blank() && !menu.importing() ? 0xFFFFD566 : MUTED);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (over(7, BUTTON_Y, signalWidth(), 14, mouseX, mouseY)) {
            graphics.renderTooltip(font, font.split(text("port.signal.tip"), 180), mouseX, mouseY);
        } else if (menu.importing() && over(90, BUTTON_Y, 79, 14, mouseX, mouseY)) {
            graphics.renderTooltip(font, font.split(text("port.only.tip"), 180), mouseX, mouseY);
        } else if (hoveredSlot != null && menu.isSample(hoveredSlot.index) && !hoveredSlot.hasItem()) {
            graphics.renderTooltip(font, font.split(text("port.slot"), 190), mouseX, mouseY);
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot != null && menu.isSample(hoveredSlot.index)) {
            lines.add(text("port.erase").copy().withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && over(7, BUTTON_Y, signalWidth(), 14, mouseX, mouseY)) {
            press(PortMenu.BUTTON_SIGNAL);
            return true;
        }
        if (button == 0 && menu.importing() && over(90, BUTTON_Y, 79, 14, mouseX, mouseY)) {
            press(PortMenu.BUTTON_EXCEPT);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

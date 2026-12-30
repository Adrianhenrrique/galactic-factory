package br.com.fabricagalactica.client;

import br.com.fabricagalactica.menu.WeaverMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Os padrões de um Tecelão e o que ele aprendeu sozinho com as máquinas encostadas. */
public class WeaverScreen extends DeviceScreen<WeaverMenu> {
    private static final int SWITCH_X = 8;
    private static final int SWITCH_Y = 46;
    private static final int PRIORITY_Y = 79;

    public WeaverScreen(WeaverMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 192;
        inventoryLabelY = 99;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        int x = leftPos + SWITCH_X;
        int y = topPos + SWITCH_Y;
        graphics.fill(x, y, x + 24, y + 12, over(SWITCH_X, SWITCH_Y, 24, 12, mouseX, mouseY) ? 0xFFFFFFFF : menu.auto() ? CYAN : LINE);
        graphics.fill(x + 1, y + 1, x + 23, y + 11, menu.auto() ? 0xFF14505A : DARK);
        int knob = menu.auto() ? x + 13 : x + 2;
        graphics.fill(knob, y + 2, knob + 9, y + 10, menu.auto() ? CYAN : MUTED);
        priority(graphics, PRIORITY_Y, menu.priority(), mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        priorityTip(graphics, PRIORITY_Y, "priority.weaver", mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, text("weaver.auto"), 37, SWITCH_Y + 2, menu.auto() ? TEXT : MUTED, false);
        Component state = !menu.auto() ? text("weaver.off") : menu.learned() == 0 ? text("weaver.none") : text("weaver.learned", menu.learned());
        graphics.drawString(font, font.plainSubstrByWidth(state.getString(), 160), 8, 64, menu.auto() && menu.learned() > 0 ? CYAN : MUTED, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && over(SWITCH_X, SWITCH_Y, 24, 12, mouseX, mouseY)) {
            press(WeaverMenu.BUTTON_AUTO);
            return true;
        }
        if (button == 0 && priorityClicked(PRIORITY_Y, mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

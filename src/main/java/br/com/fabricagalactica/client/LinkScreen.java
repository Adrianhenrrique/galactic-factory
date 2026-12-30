package br.com.fabricagalactica.client;

import br.com.fabricagalactica.menu.LinkMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Os baús e gavetas que o Elo achou, e como a rede usa eles. */
public class LinkScreen extends DeviceScreen<LinkMenu> {
    private static final int MODE_Y = 20;
    private static final int LIST_Y = 79;
    private static final int PRIORITY_Y = 60;
    private static final int LINE_H = 19;

    public LinkScreen(LinkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 214;
        imageHeight = LIST_Y + LINE_H * 6 + 6;
    }

    private Component mode(String part) {
        return text("link." + menu.mode().name().toLowerCase(Locale.ROOT) + part);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        button(graphics, 8, MODE_Y, 198, 15, mode(""), true, CYAN, mouseX, mouseY);
        priority(graphics, PRIORITY_Y, menu.priority(), mouseX, mouseY);
        List<Direction> found = new ArrayList<>();
        for (Direction side : Direction.values()) {
            if (menu.kinds(side) >= 0) {
                found.add(side);
            }
        }
        for (int i = 0; i < found.size(); i++) {
            Direction side = found.get(i);
            BlockState state = minecraft.level.getBlockState(menu.pos().relative(side));
            int x = leftPos + 8;
            int y = topPos + LIST_Y + i * LINE_H;
            graphics.fill(x, y, x + 198, y + LINE_H - 1, 0x90100B24);
            graphics.fill(x, y, x + 2, y + LINE_H - 1, CYAN);
            graphics.renderItem(new ItemStack(state.getBlock()), x + 4, y + 1);
            String count = text("link.kinds", menu.kinds(side)).getString();
            graphics.drawString(font, font.plainSubstrByWidth(state.getBlock().getName().getString(), 166 - font.width(count)), x + 24, y + 5, TEXT, false);
            graphics.drawString(font, count, x + 194 - font.width(count), y + 5, MUTED, false);
        }
        if (found.isEmpty()) {
            graphics.drawWordWrap(font, text("link.none"), leftPos + 14, topPos + LIST_Y + 34, 186, MUTED);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        priorityTip(graphics, PRIORITY_Y, "priority.storage", mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawWordWrap(font, mode(".help"), 8, MODE_Y + 18, 200, MUTED);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && over(8, MODE_Y, 198, 15, mouseX, mouseY)) {
            press(LinkMenu.BUTTON_MODE);
            return true;
        }
        if (button == 0 && priorityClicked(PRIORITY_Y, mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

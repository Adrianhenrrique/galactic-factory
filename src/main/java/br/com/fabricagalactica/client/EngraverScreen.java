package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.menu.EngraverMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;

/** Desenhar a receita à esquerda, conferir o produto no meio e gravar à direita. */
public class EngraverScreen extends DeviceScreen<EngraverMenu> {
    private static final int TAB_Y = 18;
    private static final int TAB_W = 78;
    private static final int TAB_H = 14;
    private static final int ENGRAVE_X = 126;
    private static final int ENGRAVE_Y = 98;
    private static final int ENGRAVE_W = 44;
    private static final int LOOSE_X = 68;
    private static final int LOOSE_Y = 82;

    public EngraverScreen(EngraverMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 202;
        inventoryLabelY = 109;
    }

    @Override
    protected int edge(Slot slot) {
        if (!menu.isSample(slot.index)) {
            return slot.index < 2 ? GOLD : LINE;
        }
        return slot.index < 11 ? CYAN : menu.known() ? GOLD : MAGENTA;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        button(graphics, 8, TAB_Y, TAB_W, TAB_H, text("engraver.bench"), !menu.machine(), GOLD, mouseX, mouseY);
        button(graphics, 90, TAB_Y, TAB_W, TAB_H, text("engraver.machine"), menu.machine(), MAGENTA, mouseX, mouseY);
        button(graphics, ENGRAVE_X, ENGRAVE_Y, ENGRAVE_W, TAB_H, text("engraver.engrave"), ready(), CYAN, mouseX, mouseY);
        button(graphics, 68, 40, 12, 12, Component.literal("x"), false, GOLD, mouseX, mouseY);
        button(graphics, LOOSE_X, LOOSE_Y, 12, 12, Component.empty(), menu.loose(), MAGENTA, mouseX, mouseY);
        // Um "mais ou menos igual".
        for (int i = 0; i < 2; i++) {
            int top = topPos + LOOSE_Y + 3 + i * 4;
            int color = menu.loose() ? MAGENTA : MUTED;
            graphics.fill(leftPos + LOOSE_X + 2, top + 1, leftPos + LOOSE_X + 4, top + 2, color);
            graphics.fill(leftPos + LOOSE_X + 4, top, leftPos + LOOSE_X + 6, top + 1, color);
            graphics.fill(leftPos + LOOSE_X + 6, top + 1, leftPos + LOOSE_X + 8, top + 2, color);
            graphics.fill(leftPos + LOOSE_X + 8, top, leftPos + LOOSE_X + 10, top + 1, color);
        }
        // Seta da grade para o produto e do padrão vazio para o gravado.
        int x = leftPos;
        int y = topPos;
        graphics.fill(x + 70, y + 65, x + 86, y + 67, ready() ? CYAN : LINE);
        for (int i = 0; i < 4; i++) {
            graphics.fill(x + 86 + i, y + 62 + i, x + 87 + i, y + 70 - i, ready() ? CYAN : LINE);
            graphics.fill(x + 152 + i, y + 66 + i, x + 160 - i, y + 67 + i, ready() ? CYAN : LINE);
        }
        graphics.fill(x + 155, y + 60, x + 157, y + 66, ready() ? CYAN : LINE);
        maker(graphics, x + 118, y + 57);
        // Na bancada só existe um produto.
        if (!menu.machine()) {
            for (int i = 1; i < 3; i++) {
                graphics.fill(x + 95, y + 39 + i * 18, x + 113, y + 57 + i * 18, 0xC0151030);
            }
        }
    }

    /** Quem faz a receita: a bancada ou a máquina reconhecida. */
    private void maker(GuiGraphics graphics, int x, int y) {
        MachineType machine = menu.knownMachine();
        ItemLike icon = !menu.machine() ? Blocks.CRAFTING_TABLE : machine == null ? null : ModRegistry.MACHINES.get(machine);
        if (icon != null && (menu.known() || !menu.machine())) {
            graphics.renderItem(new ItemStack(icon), x, y);
        } else {
            graphics.drawString(font, "?", x + 6, y + 5, MUTED, false);
        }
    }

    private boolean ready() {
        return menu.slots.get(11).hasItem() || menu.slots.get(12).hasItem() || menu.slots.get(13).hasItem();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        String state = text(menu.known() ? "engraver.known" : menu.machine() ? "engraver.manual" : "engraver.unknown").getString();
        graphics.drawString(font, font.plainSubstrByWidth(state, 116), 8, 98, menu.known() ? CYAN : MUTED, false);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (over(LOOSE_X, LOOSE_Y, 12, 12, mouseX, mouseY)) {
            graphics.renderTooltip(font, font.split(text(menu.loose() ? "engraver.loose.on" : "engraver.loose.off"), 180), mouseX, mouseY);
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot != null && menu.isSample(hoveredSlot.index) && menu.machine() && hoveredSlot.index < 11) {
            lines.add(text(LiquidItem.is(stack) ? "engraver.liquid" : "engraver.count", String.format("%,d", stack.getCount())).copy().withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int pressed = over(8, TAB_Y, TAB_W, TAB_H, mouseX, mouseY) ? EngraverMenu.BUTTON_BENCH
                    : over(90, TAB_Y, TAB_W, TAB_H, mouseX, mouseY) ? EngraverMenu.BUTTON_MACHINE
                    : over(ENGRAVE_X, ENGRAVE_Y, ENGRAVE_W, TAB_H, mouseX, mouseY) ? EngraverMenu.BUTTON_ENGRAVE
                    : over(LOOSE_X, LOOSE_Y, 12, 12, mouseX, mouseY) ? EngraverMenu.BUTTON_LOOSE
                    : over(68, 40, 12, 12, mouseX, mouseY) ? EngraverMenu.BUTTON_CLEAR : -1;
            if (pressed >= 0) {
                press(pressed);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

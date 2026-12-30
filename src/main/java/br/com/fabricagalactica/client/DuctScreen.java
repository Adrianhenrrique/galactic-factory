package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.DuctBlock.End;
import br.com.fabricagalactica.block.entity.DuctEnd;
import br.com.fabricagalactica.menu.DuctMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Painel de uma ponta do duto, no mesmo estilo do painel da Câmara Estelar. */
public class DuctScreen extends AbstractContainerScreen<DuctMenu> {
    private static final int GOLD = 0xFFD6A03E;
    private static final int GOLD_DARK = 0xFF7A4F1C;
    private static final int CYAN = 0xFF6FF2E0;
    private static final int MAGENTA = 0xFFF26FDC;
    private static final int MUTED = 0xFFA79FD6;
    private static final int LINE = 0xFF5B49A0;
    private static final String KEY = "gui.fabrica_galactica.duct.";

    /** Área clicável: posição, tamanho, botão do menu e nome da dica. */
    private record Area(int x, int y, int w, int h, int button, String tip) {}

    private static final Area[] MODES = {
            new Area(8, 19, 52, 16, 0, "neutral.tip"), new Area(62, 19, 52, 16, 1, "input.tip"), new Area(116, 19, 52, 16, 2, "output.tip")};
    private static final Area LIST = new Area(78, 50, 74, 12, DuctMenu.BUTTON_BLOCKS, "list.tip");
    private static final Area CLEAR = new Area(155, 50, 13, 12, DuctMenu.BUTTON_CLEAR, "clear.tip");
    private static final Area LESS = new Area(30, 87, 12, 14, DuctMenu.BUTTON_LESS, "slot.tip");
    private static final Area MORE = new Area(75, 87, 12, 14, DuctMenu.BUTTON_MORE, "slot.tip");
    private static final Area REDSTONE = new Area(108, 87, 60, 14, DuctMenu.BUTTON_REDSTONE, "redstone.tip");
    private static final Area[] ALL = {MODES[0], MODES[1], MODES[2], LIST, CLEAR, LESS, MORE, REDSTONE};

    public DuctScreen(DuctMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 200;
        titleLabelY = 5;
        inventoryLabelY = DuctMenu.INVENTORY_Y - 11;
    }

    private static int color(End end) {
        return switch (end) {
            case INPUT -> CYAN;
            case OUTPUT -> MAGENTA;
            default -> GOLD;
        };
    }

    private boolean over(Area area, double mouseX, double mouseY) {
        return isHovering(area.x, area.y, area.w - 1, area.h - 1, mouseX, mouseY);
    }

    /** Redstone só muda alguma coisa em quem puxa. */
    private boolean works(Area area) {
        return menu.mode() == End.OUTPUT || area != REDSTONE;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        for (Area area : ALL) {
            if (over(area, mouseX, mouseY)) {
                tip(graphics, works(area) ? area.tip : "only_output", mouseX, mouseY);
                return;
            }
        }
        if (hoveredSlot != null && hoveredSlot.index < DuctEnd.FILTER_SLOTS && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            tip(graphics, "filter.tip", mouseX, mouseY);
        }
    }

    private void tip(GuiGraphics graphics, String key, int mouseX, int mouseY) {
        graphics.renderTooltip(font, font.split(Component.translatable(KEY + key), 190), mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        StarScreen.frame(graphics, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) {
            boolean sample = slot.index < DuctEnd.FILTER_SLOTS;
            int edge = !sample ? LINE : menu.get(DuctMenu.BLOCKS) != 0 ? 0xFFFF7070 : CYAN;
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, edge);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xFF100B24);
        }
        for (int i = 0; i < MODES.length; i++) {
            End end = End.values()[i + 1];
            button(graphics, MODES[i], Component.translatable(KEY + end.getSerializedName()), menu.mode() == end, color(end), mouseX, mouseY);
        }
        boolean blocks = menu.get(DuctMenu.BLOCKS) != 0;
        button(graphics, LIST, Component.translatable(KEY + (blocks ? "block" : "allow")), true, blocks ? 0xFFFF7070 : CYAN, mouseX, mouseY);
        button(graphics, CLEAR, Component.literal("x"), false, GOLD, mouseX, mouseY);
        button(graphics, LESS, Component.literal("-"), false, GOLD, mouseX, mouseY);
        button(graphics, MORE, Component.literal("+"), false, GOLD, mouseX, mouseY);
        button(graphics, REDSTONE, Component.translatable(KEY + "redstone" + menu.get(DuctMenu.REDSTONE)), menu.get(DuctMenu.REDSTONE) != 0, 0xFFFF7070, mouseX, mouseY);
        graphics.renderItem(new ItemStack(Items.REDSTONE), x + 90, y + 86);
    }

    private void button(GuiGraphics graphics, Area area, Component label, boolean on, int color, int mouseX, int mouseY) {
        int x = leftPos + area.x;
        int y = topPos + area.y;
        boolean works = works(area);
        graphics.fill(x, y, x + area.w, y + area.h, works && over(area, mouseX, mouseY) ? 0xFFFFFFFF : on && works ? color : LINE);
        graphics.fill(x + 1, y + 1, x + area.w - 1, y + area.h - 1, on && works ? 0xFF3A2A70 : 0xFF1F1840);
        String text = font.plainSubstrByWidth(label.getString(), area.w - 4);
        graphics.drawString(font, text, x + (area.w - font.width(text) + 1) / 2, y + (area.h - 7) / 2, !works ? LINE : on ? color : MUTED, false);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 160), titleLabelX, titleLabelY, GOLD, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        String does = Component.translatable("duct.fabrica_galactica." + menu.mode().getSerializedName() + ".does").getString();
        graphics.drawString(font, font.plainSubstrByWidth(does, 160), 8, 38, color(menu.mode()), false);
        graphics.drawString(font, Component.translatable(KEY + "filter"), 8, 52, MUTED, false);
        graphics.drawString(font, Component.translatable(KEY + "slot"), 8, 90, MUTED, false);
        int chosen = menu.get(DuctMenu.SLOT);
        String slot = chosen == 0 ? Component.translatable(KEY + "slot.all").getString() : String.valueOf(chosen);
        graphics.drawString(font, slot, 59 - font.width(slot) / 2, 90, chosen == 0 ? 0xFFFFFFFF : CYAN, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (Area area : ALL) {
                if (over(area, mouseX, mouseY)) {
                    if (works(area)) {
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, area.button);
                        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

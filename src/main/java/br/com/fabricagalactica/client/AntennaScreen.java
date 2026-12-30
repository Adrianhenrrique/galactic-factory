package br.com.fabricagalactica.client;

import br.com.fabricagalactica.menu.AntennaMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** O encaixe da estrela e a situação da ligação. */
public class AntennaScreen extends DeviceScreen<AntennaMenu> {
    private static final int GREEN = 0xFF6BE38A;

    public AntennaScreen(AntennaMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 186;
        inventoryLabelY = 93;
    }

    private boolean linked() {
        return menu.value(AntennaMenu.LINKED) != 0;
    }

    @Override
    protected int edge(Slot slot) {
        return slot.index > 0 ? LINE : linked() ? GREEN : menu.filled() ? GOLD : MAGENTA;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        String state = linked() ? "linked" : menu.filled() ? "waiting" : "empty";
        graphics.drawString(font, text("antenna." + state), 38, 22, linked() ? GREEN : menu.filled() ? GOLD : TEXT, false);
        if (linked()) {
            graphics.drawWordWrap(font, text("antenna.where", menu.value(AntennaMenu.X), menu.value(AntennaMenu.Y), menu.value(AntennaMenu.Z), text("dim." + menu.value(AntennaMenu.DIMENSION))), 38, 34, 132, TEXT);
        } else {
            graphics.drawWordWrap(font, text("antenna." + state + ".help"), 38, 34, 132, MUTED);
        }
        graphics.drawString(font, text("antenna.cost", menu.value(AntennaMenu.COST)), 8, 81, MUTED, false);
        String chunks = "Chunks: " + menu.value(AntennaMenu.CHUNKS);
        graphics.drawString(font, chunks, 168 - font.width(chunks), 81, MUTED, false);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (over(100, 79, 70, 12, mouseX, mouseY)) {
            graphics.renderTooltip(font, text("antenna.chunks", menu.value(AntennaMenu.CHUNKS)), mouseX, mouseY);
        }
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.AcceleratorBlockEntity;
import br.com.fabricagalactica.menu.AcceleratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Cristais colhidos, energia e o próximo crescimento. */
public class AcceleratorScreen extends DeviceScreen<AcceleratorMenu> {
    private static final String KEY = "gui.fabrica_galactica.accelerator.";

    public AcceleratorScreen(AcceleratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 186;
        inventoryLabelY = 93;
    }

    @Override
    protected int edge(Slot slot) {
        return slot.index < AcceleratorBlockEntity.SLOTS ? CYAN : LINE;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        bar(graphics, 8, 58, 160, menu.percent() / 100.0, MAGENTA);
        bar(graphics, 8, 79, 160, menu.energy() / (double) AcceleratorBlockEntity.CAPACITY, CYAN);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        // Só aparece quando há: sem nebulosa, tudo funciona igual.
        if (menu.nebula() > 0) {
            String boost = Component.translatable("gui.fabrica_galactica.nebula_boost", String.format("%,d", menu.nebula())).getString();
            graphics.drawString(font, boost, 168 - font.width(boost), inventoryLabelY, MAGENTA, false);
        }
        boolean found = menu.geodes() > 0;
        line(graphics, Component.translatable(KEY + "growth"), found ? Component.translatable(KEY + "geodes", menu.geodes()) : Component.translatable(KEY + "no_geode"), 48, found ? TEXT : RED);
        boolean powered = menu.energy() >= AcceleratorBlockEntity.COST;
        line(graphics, text("energy"), powered ? Component.literal(String.format("%,d FE", menu.energy())) : text("no_power"), 69, powered ? TEXT : RED);
    }

    private void line(GuiGraphics graphics, Component name, Component value, int y, int color) {
        graphics.drawString(font, name, 8, y, MUTED, false);
        String shown = font.plainSubstrByWidth(value.getString(), 154 - font.width(name));
        graphics.drawString(font, shown, 168 - font.width(shown), y, color, false);
    }
}

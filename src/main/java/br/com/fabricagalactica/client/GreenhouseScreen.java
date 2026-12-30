package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.GreenhouseBlockEntity;
import br.com.fabricagalactica.menu.GreenhouseMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Sementes, de onde vem a luz e quanto falta para colher. */
public class GreenhouseScreen extends DeviceScreen<GreenhouseMenu> {
    private static final String KEY = "gui.fabrica_galactica.greenhouse.";
    private static final String[] STATES = {"no_seed", "no_light", "full", "stars", "lamps"};
    private static final int[] COLORS = {MUTED, RED, RED, CYAN, GOLD};

    public GreenhouseScreen(GreenhouseMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 186;
        inventoryLabelY = 93;
    }

    @Override
    protected int edge(Slot slot) {
        return slot.index == 0 ? MAGENTA : slot.index < GreenhouseBlockEntity.SLOTS ? GOLD : LINE;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        bar(graphics, 30, 33, 138, menu.percent() / 100.0, MAGENTA);
        bar(graphics, 8, 80, 160, menu.energy() / (double) GreenhouseBlockEntity.CAPACITY, CYAN);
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
        int state = Math.clamp(menu.state(), 0, STATES.length - 1);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(KEY + STATES[state]).getString(), 138), 30, 22, COLORS[state], false);
        graphics.drawString(font, text("energy"), 8, 70, MUTED, false);
        String energy = String.format("%,d FE", menu.energy());
        graphics.drawString(font, energy, 168 - font.width(energy), 70, TEXT, false);
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.PlasmaGeneratorBlockEntity;
import br.com.fabricagalactica.menu.PanelMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Plasma, energia e quanto está rendendo. */
public class PlasmaGeneratorScreen extends DeviceScreen<PanelMenu> {
    private static final String KEY = "gui.fabrica_galactica.plasma_generator.";

    public PlasmaGeneratorScreen(PanelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 104;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        FluidDraw.gauge(graphics, leftPos + 9, topPos + 21, 40, 74, menu.fluid(), PlasmaGeneratorBlockEntity.TANK);
        bar(graphics, 58, 88, 110, menu.energy() / (double) PlasmaGeneratorBlockEntity.CAPACITY, CYAN);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        int amount = menu.fluid().getAmount();
        boolean full = menu.energy() + menu.value(3) > PlasmaGeneratorBlockEntity.CAPACITY;
        graphics.drawString(font, Component.translatable(KEY + (amount == 0 ? "empty" : full ? "full" : "burning")), 58, 22, amount == 0 ? RED : full ? GOLD : CYAN, false);
        graphics.drawString(font, String.format("%,d mB", amount), 58, 36, TEXT, false);
        graphics.drawString(font, amount == 0 || full ? "0 FE/t" : String.format("%,d FE/t", menu.value(3)), 58, 50, MUTED, false);
        graphics.drawString(font, text("energy"), 58, 66, MUTED, false);
        graphics.drawString(font, String.format("%,d FE", menu.energy()), 58, 77, TEXT, false);
    }
}

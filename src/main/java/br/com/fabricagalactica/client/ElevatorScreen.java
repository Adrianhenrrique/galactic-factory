package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.ElevatorBlockEntity;
import br.com.fabricagalactica.menu.PanelMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Constrói ou recolhe a plataforma e sobe. */
public class ElevatorScreen extends DeviceScreen<PanelMenu> {
    private static final String KEY = "gui.fabrica_galactica.elevator.";

    public ElevatorScreen(PanelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 112;
    }

    private boolean built() {
        return menu.value(0) != 0;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        if (built()) {
            button(graphics, 8, 34, 160, 18, Component.translatable(KEY + "ride"), true, CYAN, mouseX, mouseY);
            button(graphics, 8, 56, 160, 16, Component.translatable(KEY + "retract"), false, GOLD, mouseX, mouseY);
        } else {
            button(graphics, 8, 34, 160, 18, Component.translatable(KEY + "build"), menu.energy() >= ElevatorBlockEntity.BUILD_COST, CYAN, mouseX, mouseY);
        }
        bar(graphics, 8, 98, 160, menu.energy() / (double) ElevatorBlockEntity.CAPACITY, CYAN);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, Component.translatable(KEY + (built() ? "at" : "will"), menu.value(1)), 8, 21, built() ? CYAN : TEXT, false);
        Component hint = built() ? Component.translatable(KEY + "hint") : Component.translatable(KEY + "needs", String.format("%,d", ElevatorBlockEntity.BUILD_COST));
        graphics.drawString(font, font.plainSubstrByWidth(hint.getString(), 160), 8, built() ? 76 : 57, MUTED, false);
        graphics.drawString(font, text("energy"), 8, 88, MUTED, false);
        String energy = String.format("%,d FE", menu.energy());
        graphics.drawString(font, energy, 168 - font.width(energy), 88, TEXT, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && over(8, 34, 160, 18, mouseX, mouseY)) {
            press(built() ? ElevatorBlockEntity.BUTTON_RIDE : ElevatorBlockEntity.BUTTON_BUILD);
            if (built()) {
                onClose();
            }
            return true;
        }
        if (button == 0 && built() && over(8, 56, 160, 16, mouseX, mouseY)) {
            press(ElevatorBlockEntity.BUTTON_RETRACT);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

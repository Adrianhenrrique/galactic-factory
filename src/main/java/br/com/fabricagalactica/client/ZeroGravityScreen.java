package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.ZeroGravityBlockEntity;
import br.com.fabricagalactica.menu.PanelMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Liga, tamanho do campo e o jeito de flutuar. */
public class ZeroGravityScreen extends DeviceScreen<PanelMenu> {
    private static final String KEY = "gui.fabrica_galactica.zero_gravity.";

    public ZeroGravityScreen(PanelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 118;
    }

    private boolean on() {
        return menu.value(0) != 0;
    }

    private boolean fly() {
        return menu.value(1) != 0;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        button(graphics, 8, 20, 160, 16, Component.translatable(KEY + (on() ? "on" : "off")), on(), CYAN, mouseX, mouseY);
        button(graphics, 8, 40, 78, 16, Component.translatable(KEY + "fly"), fly(), MAGENTA, mouseX, mouseY);
        button(graphics, 90, 40, 78, 16, Component.translatable(KEY + "float"), !fly(), MAGENTA, mouseX, mouseY);
        button(graphics, 8, 60, 18, 16, Component.literal("-"), menu.value(2) > ZeroGravityBlockEntity.MIN, GOLD, mouseX, mouseY);
        button(graphics, 150, 60, 18, 16, Component.literal("+"), menu.value(2) < ZeroGravityBlockEntity.MAX, GOLD, mouseX, mouseY);
        bar(graphics, 8, 104, 160, menu.energy() / (double) ZeroGravityBlockEntity.CAPACITY, CYAN);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        String size = Component.translatable(KEY + "radius", menu.value(2)).getString();
        graphics.drawString(font, size, 88 - font.width(size) / 2, 64, TEXT, false);
        int cost = ZeroGravityBlockEntity.cost(menu.value(2), fly());
        graphics.drawString(font, Component.translatable(KEY + "cost", cost), 8, 82, MUTED, false);
        boolean powered = menu.energy() >= cost;
        graphics.drawString(font, text("energy"), 8, 94, MUTED, false);
        String energy = powered ? String.format("%,d FE", menu.energy()) : text("no_power").getString();
        graphics.drawString(font, energy, 168 - font.width(energy), 94, powered ? TEXT : RED, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int pressed = button != 0 ? -1 : over(8, 20, 160, 16, mouseX, mouseY) ? ZeroGravityBlockEntity.BUTTON_ON
                : over(fly() ? 90 : 8, 40, 78, 16, mouseX, mouseY) ? ZeroGravityBlockEntity.BUTTON_FLY
                : over(8, 60, 18, 16, mouseX, mouseY) ? ZeroGravityBlockEntity.BUTTON_LESS
                : over(150, 60, 18, 16, mouseX, mouseY) ? ZeroGravityBlockEntity.BUTTON_MORE : -1;
        if (pressed >= 0) {
            press(pressed);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

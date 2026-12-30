package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.entity.TankBlockEntity;
import br.com.fabricagalactica.menu.PanelMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;

/** O líquido, quanto há e se o tanque entrega sozinho. */
public class TankScreen extends DeviceScreen<PanelMenu> {
    private static final String KEY = "gui.fabrica_galactica.tank.";

    private final int capacity;

    public TankScreen(PanelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 104;
        capacity = inventory.player.level().getBlockState(menu.blockPos()).getBlock() instanceof GadgetBlock gadget && gadget.kind().tank() ? gadget.kind().capacity() : GadgetBlock.Kind.TANK.capacity();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        FluidDraw.gauge(graphics, leftPos + 9, topPos + 21, 40, 74, menu.fluid(), capacity);
        boolean output = menu.value(3) != 0;
        button(graphics, 58, 60, 110, 16, Component.translatable(KEY + (output ? "output_on" : "output_off")), output, CYAN, mouseX, mouseY);
        button(graphics, 58, 80, 110, 16, Component.translatable(KEY + "discard"), false, RED, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        FluidStack fluid = menu.fluid();
        graphics.drawString(font, font.plainSubstrByWidth((fluid.isEmpty() ? Component.translatable(KEY + "empty") : fluid.getHoverName()).getString(), 110), 58, 22, fluid.isEmpty() ? MUTED : CYAN, false);
        graphics.drawString(font, String.format("%,d mB", fluid.getAmount()), 58, 34, TEXT, false);
        graphics.drawString(font, Component.translatable(KEY + "size", String.format("%,d", capacity / 1000)), 58, 45, MUTED, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && over(58, 60, 110, 16, mouseX, mouseY)) {
            press(TankBlockEntity.BUTTON_OUTPUT);
            return true;
        }
        // Jogar fora só com Shift, para um clique errado não perder o tanque.
        if (button == 0 && over(58, 80, 110, 16, mouseX, mouseY) && hasShiftDown()) {
            press(TankBlockEntity.BUTTON_EMPTY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (over(58, 80, 110, 16, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable(KEY + "discard.tip"), mouseX, mouseY);
        }
    }
}

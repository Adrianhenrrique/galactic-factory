package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.CondenserBlockEntity;
import br.com.fabricagalactica.fluid.Condensing;
import br.com.fabricagalactica.menu.CondenserMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;

/** Do item ao líquido. */
public class CondenserScreen extends DeviceScreen<CondenserMenu> {
    private static final String KEY = "gui.fabrica_galactica.tank.";

    public CondenserScreen(CondenserMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 198;
        inventoryLabelY = 105;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        FluidDraw.gauge(graphics, leftPos + 128, topPos + 21, 40, 56, menu.fluid(), CondenserBlockEntity.TANK);
        int x = leftPos + 46;
        int y = topPos + 40;
        int done = 60 * menu.value(3) / 100;
        graphics.fill(x, y + 2, x + 66, y + 6, LINE);
        graphics.fill(x + 1, y + 3, x + 65, y + 5, DARK);
        graphics.fill(x + 1, y + 3, x + 1 + done, y + 5, MAGENTA);
        for (int i = 0; i < 5; i++) {
            graphics.fill(x + 66 + i, y - 1 + i, x + 67 + i, y + 9 - i, done > 0 ? MAGENTA : LINE);
        }
        bar(graphics, 8, 94, 160, menu.energy() / (double) CondenserBlockEntity.CAPACITY, CYAN);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        FluidStack fluid = menu.fluid();
        String name = (fluid.isEmpty() ? Component.translatable(KEY + "empty") : fluid.getHoverName()).getString();
        graphics.drawString(font, font.plainSubstrByWidth(name, 112), 8, 22, fluid.isEmpty() ? MUTED : CYAN, false);
        graphics.drawString(font, String.format("%,d mB", fluid.getAmount()), 8, 60, TEXT, false);
        Condensing recipe = Condensing.of(menu.getSlot(0).getItem());
        if (recipe != null) {
            boolean mixed = !fluid.isEmpty() && !fluid.is(recipe.fluid());
            Component line = mixed ? Component.translatable("gui.fabrica_galactica.condenser.mixed") : Component.literal(String.format("+%,d mB", recipe.amount()));
            graphics.drawString(font, font.plainSubstrByWidth(line.getString(), 116), 8, 71, mixed ? RED : MUTED, false);
        }
        graphics.drawString(font, text("energy"), 8, 84, MUTED, false);
        String energy = String.format("%,d FE", menu.energy());
        graphics.drawString(font, energy, 168 - font.width(energy), 84, TEXT, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && hasShiftDown() && over(127, 20, 42, 58, mouseX, mouseY)) {
            press(0);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (over(127, 20, 42, 58, mouseX, mouseY) && !menu.fluid().isEmpty()) {
            graphics.renderTooltip(font, Component.translatable(KEY + "discard.tip"), mouseX, mouseY);
        }
    }
}

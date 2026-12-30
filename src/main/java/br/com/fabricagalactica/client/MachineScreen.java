package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.Side;
import br.com.fabricagalactica.block.entity.MachineBlockEntity;
import br.com.fabricagalactica.menu.MachineMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/gui/machine.png");
    // Barra de energia e seta: posição na tela. As versões "cheias" ficam à direita do painel, em x=176.
    private static final int BAR_X = 153;
    private static final int BAR_Y = 18;
    private static final int BAR_W = 12;
    private static final int BAR_H = 50;
    private static final int ARROW_X = 87;
    private static final int ARROW_Y = 35;
    private static final int ARROW_W = 24;
    private static final int ARROW_H = 16;

    /** Engrenagem de idioma, no canto do título. */
    private static final int GEAR_X = 153;
    private static final int GEAR_Y = 3;
    private static final int GEAR_SIZE = 12;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(BAR_X, BAR_Y, BAR_W, BAR_H, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.fabrica_galactica.energy",
                    menu.energy(), menu.tier().capacity()), mouseX, mouseY);
        } else if (overSides(mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.fabrica_galactica.sides.open"), mouseX, mouseY);
        } else if (overGear(mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.fabrica_galactica.language",
                    ClientConfig.LANGUAGE.get().getTranslatedName()), mouseX, mouseY);
        }
    }

    /** Espaço que a aba ocupa, para o JEI não desenhar por cima. */
    public Rect2i upgradeArea() {
        return new Rect2i(leftPos + imageWidth, topPos + 14, 28, 50);
    }

    /** Aba da esquerda, que abre a escolha dos lados. */
    public Rect2i sidesArea() {
        return new Rect2i(leftPos - 25, topPos + 14, 25, 26);
    }

    private boolean overSides(double mouseX, double mouseY) {
        return sidesArea().contains((int) mouseX, (int) mouseY);
    }

    private boolean overGear(double mouseX, double mouseY) {
        return isHovering(GEAR_X, GEAR_Y, GEAR_SIZE, GEAR_SIZE, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && overGear(mouseX, mouseY)) {
            ModLanguage.cycle();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        if (button == 0 && overSides(mouseX, mouseY)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            minecraft.setScreen(new SidesScreen(this, menu, minecraft.level.getBlockState(menu.blockPos())));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        for (int i = 0; i < menu.machine().inputs(); i++) {
            graphics.blit(TEXTURE, leftPos + MachineMenu.inputX(menu.machine(), i) - 1, topPos + MachineMenu.SLOT_Y - 1,
                    176, 70, 18, 18);
        }
        // Aba de melhorias: 28x48 na textura, em x=202.
        graphics.blit(TEXTURE, leftPos + imageWidth - 3, topPos + 14, 202, 0, 30, 50);
        sidesTab(graphics, overSides(mouseX, mouseY));
        int filled = (int) ((long) BAR_H * menu.energy() / menu.tier().capacity());
        graphics.blit(TEXTURE, leftPos + BAR_X, topPos + BAR_Y + BAR_H - filled, 176, 16 + BAR_H - filled, BAR_W, filled);
        graphics.blit(TEXTURE, leftPos + ARROW_X, topPos + ARROW_Y, 176, 0, Math.round(ARROW_W * menu.progress()), ARROW_H);
        graphics.blit(TEXTURE, leftPos + GEAR_X, topPos + GEAR_Y, 176, overGear(mouseX, mouseY) ? 102 : 90, GEAR_SIZE, GEAR_SIZE);
    }

    /** O bloco da máquina, com um traço da cor do modo na frente de cada lado que aparece. */
    private void sidesTab(GuiGraphics graphics, boolean over) {
        int x = leftPos - 25;
        int y = topPos + 14;
        graphics.fill(x, y, x + 26, y + 26, 0xFF0B0819);
        graphics.fill(x + 1, y + 1, x + 26, y + 25, over ? 0xFFFFFFFF : 0xFFD6A03E);
        graphics.fill(x + 2, y + 2, x + 26, y + 24, over ? 0xFF3A2A70 : 0xFF1F1840);
        graphics.renderItem(menu.tier().stack(ModRegistry.MACHINES.get(menu.machine())), x + 5, y + 5);
        mark(graphics, Side.UP, x + 9, y + 3, 8, 1);
        mark(graphics, Side.DOWN, x + 9, y + 22, 8, 1);
        mark(graphics, Side.LEFT, x + 3, y + 9, 1, 8);
        mark(graphics, Side.RIGHT, x + 22, y + 9, 1, 8);
    }

    private void mark(GuiGraphics graphics, Side side, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, 0xFF000000 | SidesScreen.color(menu.mode(side)));
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xE8E4FF, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xA79FD6, false);
        MachineBlockEntity.Status status = menu.status();
        int color = switch (status) {
            case RUNNING -> 0x6FF2E0;
            case IDLE -> 0xA79FD6;
            default -> 0xFFB45C;
        };
        graphics.drawString(font, Component.translatable("gui.fabrica_galactica.status."
                + status.name().toLowerCase(Locale.ROOT)), 8, 58, color, false);
    }
}

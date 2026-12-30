package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.client.guide.GuideScreen;
import br.com.fabricagalactica.menu.StarMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Random;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Painel da Câmara Estelar: a estrela ao vivo, massa, energia, combustível e os botões. */
public class StarScreen extends AbstractContainerScreen<StarMenu> {
    private static final int GOLD = 0xFFD6A03E;
    private static final int GOLD_DARK = 0xFF7A4F1C;
    private static final int CYAN = 0xFF6FF2E0;
    private static final int MUTED = 0xFFA79FD6;
    private static final int[] COLORS = {0xFFA79FD6, 0xFFFFA63C, 0xFFFFD978, 0xFFFF5A3C, 0xFFB06CFF};

    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 17;
    private static final int VIEW_W = 66;
    private static final int VIEW_H = 56;
    private static final int MASS_Y = 78;
    private static final int ENERGY_Y = 90;
    private static final int BUTTON_Y = 99;
    private static final int BUTTON_H = 14;
    private static final int HELP_X = 158;

    public StarScreen(StarMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 208;
        titleLabelY = 5;
        inventoryLabelY = StarMenu.INVENTORY_Y - 10;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(8, MASS_Y, 160, 8, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("jade.fabrica_galactica.mass", menu.get(StarMenu.MASS), (int) StarStage.COLLAPSE_MASS),
                    mark(StarStage.PROTOSTAR), mark(StarStage.MAIN_SEQUENCE), mark(StarStage.RED_GIANT), mark(StarStage.BLACK_HOLE)), mouseX, mouseY);
        } else if (isHovering(8, ENERGY_Y, 160, 5, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.fabrica_galactica.energy",
                    String.format("%,d", menu.energy()), String.format("%,d", StarChamberBlockEntity.CAPACITY)), mouseX, mouseY);
        } else if (isHovering(8, BUTTON_Y, 78, BUTTON_H, mouseX, mouseY)) {
            tip(graphics, "feeding", mouseX, mouseY);
        } else if (isHovering(90, BUTTON_Y, 78, BUTTON_H, mouseX, mouseY)) {
            tip(graphics, "safe", mouseX, mouseY);
        } else if (isHovering(HELP_X, 3, 11, 11, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.fabrica_galactica.star.help"), mouseX, mouseY);
        } else if (menu.getCarried().isEmpty()) {
            for (int i = 0; i < 2; i++) {
                Slot slot = menu.getSlot(i);
                if (!slot.hasItem() && isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
                    tip(graphics, i == 0 ? "fuel" : "product", mouseX, mouseY);
                }
            }
        }
    }

    private void tip(GuiGraphics graphics, String key, int mouseX, int mouseY) {
        graphics.renderTooltip(font, font.split(Component.translatable("gui.fabrica_galactica.star." + key + ".tip"), 190), mouseX, mouseY);
    }

    private static Component mark(StarStage stage) {
        return Component.literal(stage.minMass() + ": ").append(StarChamberBlockEntity.stageName(stage)).withColor(COLORS[stage.ordinal()] & 0xFFFFFF);
    }

    /** Fundo roxo com moldura dourada e um cristal em cada canto. */
    static void frame(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.drawManaged(() -> frameParts(graphics, x, y, width, height));
    }

    private static void frameParts(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x - 2, y - 2, x + width + 2, y + height + 2, GOLD_DARK);
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, GOLD);
        graphics.fill(x, y, x + width, y + height, 0xFF0B0819);
        graphics.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF241C4C, 0xFF151030);
        for (int[] corner : new int[][] {{x, y}, {x + width, y}, {x, y + height}, {x + width, y + height}}) {
            diamond(graphics, corner[0], corner[1], 7, GOLD_DARK);
            diamond(graphics, corner[0], corner[1], 5, GOLD);
            diamond(graphics, corner[0], corner[1], 3, 0xFF26C4C8);
        }
        graphics.fill(x + 6, y + 14, x + width - 6, y + 15, GOLD_DARK);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        frame(graphics, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) {
            boolean gold = slot.index == 1;
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, gold ? GOLD : 0xFF5B49A0);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xFF100B24);
        }
        arrow(graphics, x + 116, y + StarMenu.SLOT_Y + 4);
        viewport(graphics, x + VIEW_X, y + VIEW_Y, partialTick);

        // Barra de massa, com as marcas de cada fase.
        int color = COLORS[menu.stage().ordinal()];
        bar(graphics, x + 8, y + MASS_Y, 160, 8, menu.get(StarMenu.MASS) / StarStage.COLLAPSE_MASS, color);
        for (StarStage stage : StarStage.values()) {
            if (stage != StarStage.EMPTY && stage != StarStage.BLACK_HOLE) {
                int mark = x + 8 + Math.round(158 * stage.minMass() / StarStage.COLLAPSE_MASS);
                graphics.fill(mark, y + MASS_Y - 2, mark + 1, y + MASS_Y + 10, COLORS[stage.ordinal()]);
            }
        }
        bar(graphics, x + 8, y + ENERGY_Y, 160, 5, menu.energy() / (float) StarChamberBlockEntity.CAPACITY, CYAN);

        button(graphics, 8, BUTTON_Y, "feeding", menu.on(StarMenu.FEEDING), mouseX, mouseY);
        button(graphics, 90, BUTTON_Y, "safe", menu.on(StarMenu.SAFE), mouseX, mouseY);
        boolean help = isHovering(HELP_X, 3, 11, 11, mouseX, mouseY);
        graphics.fill(x + HELP_X, y + 2, x + HELP_X + 11, y + 13, help ? CYAN : GOLD_DARK);
        graphics.fill(x + HELP_X + 1, y + 3, x + HELP_X + 10, y + 12, 0xFF1F1840);
        graphics.drawString(font, "?", x + HELP_X + 3, y + 4, help ? 0xFFFFFFFF : GOLD, false);
    }

    /** A estrela de verdade, do tamanho e da cor que ela está. Sem estrutura, o que falta. */
    private void viewport(GuiGraphics graphics, int x, int y, float partialTick) {
        graphics.fill(x - 1, y - 1, x + VIEW_W + 1, y + VIEW_H + 1, GOLD_DARK);
        graphics.fill(x, y, x + VIEW_W, y + VIEW_H, 0xFF07040F);
        Random random = new Random(5);
        for (int i = 0; i < 40; i++) {
            int px = x + 1 + random.nextInt(VIEW_W - 2);
            int py = y + 1 + random.nextInt(VIEW_H - 2);
            int alpha = (int) (90 + 80 * Math.sin(Util.getMillis() / 700.0 + i));
            graphics.fill(px, py, px + 1, py + 1, alpha << 24 | (i % 3 == 0 ? 0x6FF2E0 : 0xFFFFFF));
        }
        if (!menu.on(StarMenu.FORMED)) {
            graphics.drawString(font, Component.translatable("gui.fabrica_galactica.star.missing"), x + 4, y + 3, GOLD, false);
            missing(graphics, new ItemStack(ModRegistry.STELLAR_FRAME.get()), menu.get(StarMenu.FRAMES), x + 4, y + 13);
            missing(graphics, new ItemStack(ModRegistry.NEBULA_GLASS.get()), menu.get(StarMenu.GLASS), x + 32, y + 13);
            if (menu.get(StarMenu.MISPLACED) > 0) {
                Component text = Component.translatable("gui.fabrica_galactica.star.misplaced", menu.get(StarMenu.MISPLACED));
                graphics.drawString(font, font.plainSubstrByWidth(text.getString(), VIEW_W - 6), x + 4, y + 44, 0xFFFF7070, false);
            }
            return;
        }
        graphics.flush();
        graphics.enableScissor(x, y, x + VIEW_W, y + VIEW_H);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x + VIEW_W / 2F, y + VIEW_H / 2F, 100);
        pose.scale(15, -15, 15);
        pose.mulPose(Axis.XP.rotationDegrees(18));
        ChamberModel.frontLight();
        StarChamberRenderer.drawStar(menu.stage(), menu.get(StarMenu.MASS), Util.getMillis() / 50F % 72_000, pose, graphics.bufferSource());
        graphics.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
        graphics.disableScissor();
    }

    private void missing(GuiGraphics graphics, ItemStack stack, int count, int x, int y) {
        graphics.renderItem(stack, x + 4, y);
        String text = count == 0 ? "OK" : "x" + count;
        graphics.drawString(font, text, x + 12 - font.width(text) / 2, y + 18, count == 0 ? CYAN : 0xFFFFFFFF, false);
    }

    private static void bar(GuiGraphics graphics, int x, int y, int w, int h, float filled, int color) {
        graphics.fill(x, y, x + w, y + h, 0xFF5B49A0);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF100B24);
        int end = x + 1 + Math.round((w - 2) * Mth.clamp(filled, 0, 1));
        graphics.fill(x + 1, y + 1, end, y + h - 1, color);
        graphics.fill(x + 1, y + 1, end, y + 2, 0x60FFFFFF);
        int shine = x + (int) (Util.getMillis() / 12 % (w + 20)) - 10;
        graphics.fill(Mth.clamp(shine, x + 1, end), y + 1, Mth.clamp(shine + 8, x + 1, end), y + h - 1, 0x40FFFFFF);
    }

    private void button(GuiGraphics graphics, int bx, int by, String key, boolean on, int mouseX, int mouseY) {
        int x = leftPos + bx;
        int y = topPos + by;
        boolean over = isHovering(bx, by, 78, BUTTON_H, mouseX, mouseY);
        graphics.fill(x, y, x + 78, y + BUTTON_H, over ? 0xFFFFFFFF : on ? CYAN : 0xFF5B49A0);
        graphics.fill(x + 1, y + 1, x + 77, y + BUTTON_H - 1, on ? 0xFF14505A : 0xFF1F1840);
        diamond(graphics, x + 8, y + 7, 3, on ? CYAN : 0xFF5B49A0);
        String text = Component.translatable("gui.fabrica_galactica.star." + key).getString();
        graphics.drawString(font, font.plainSubstrByWidth(text, 62), x + 15, y + 3, on ? 0xFFFFFFFF : MUTED, false);
    }

    private static void arrow(GuiGraphics graphics, int x, int y) {
        int run = (int) (Util.getMillis() / 60 % 26);
        graphics.fill(x, y + 3, x + 14, y + 5, GOLD_DARK);
        graphics.fill(x, y + 3, x + Math.min(14, run), y + 5, CYAN);
        for (int i = 0; i < 4; i++) {
            graphics.fill(x + 14 + i, y + i, x + 15 + i, y + 8 - i, run > 14 ? CYAN : GOLD_DARK);
        }
    }

    static void diamond(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int i = -radius; i <= radius; i++) {
            int half = radius - Math.abs(i);
            graphics.fill(cx - half, cy + i, cx + half + 1, cy + i + 1, color);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 146), titleLabelX, titleLabelY, GOLD, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        StarStage stage = menu.stage();
        boolean formed = menu.on(StarMenu.FORMED);
        Component name = formed ? StarChamberBlockEntity.stageName(stage) : Component.translatable("gui.fabrica_galactica.star.unformed");
        graphics.drawString(font, font.plainSubstrByWidth(name.getString(), 93), 80, 19, formed ? COLORS[stage.ordinal()] : 0xFFFF7070, false);
        String power = stage.power() > 0 && formed ? String.format("%,d FE/t", stage.power()) : "0 FE/t";
        graphics.drawString(font, power, 80, 31, 0xFFE8E4FF, false);
        String mass = String.format("%,d", menu.get(StarMenu.MASS));
        graphics.drawString(font, mass, 168 - font.width(mass), 67, COLORS[stage.ordinal()], false);
        graphics.drawString(font, Component.translatable("gui.fabrica_galactica.star.mass"), 80, 67, MUTED, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int pressed = isHovering(8, BUTTON_Y, 78, BUTTON_H, mouseX, mouseY) ? StarMenu.BUTTON_FEEDING
                    : isHovering(90, BUTTON_Y, 78, BUTTON_H, mouseX, mouseY) ? StarMenu.BUTTON_SAFE : -1;
            if (pressed >= 0) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, pressed);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            if (isHovering(HELP_X, 3, 11, 11, mouseX, mouseY)) {
                minecraft.player.closeContainer();
                GuideScreen.open("chamber", 0, 0);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

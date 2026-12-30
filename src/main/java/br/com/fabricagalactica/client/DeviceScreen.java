package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.NetworkNodeBlockEntity;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.menu.DeviceMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Aparência comum das telas da rede de armazenamento. */
abstract class DeviceScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    static final int GOLD = 0xFFD6A03E;
    static final int GOLD_DARK = 0xFF7A4F1C;
    static final int CYAN = 0xFF6FF2E0;
    static final int MAGENTA = 0xFFF26FDC;
    static final int RED = 0xFFFF7070;
    static final int MUTED = 0xFFA79FD6;
    static final int LINE = 0xFF5B49A0;
    static final int DARK = 0xFF100B24;
    static final int TEXT = 0xFFE8E4FF;
    /** O número dos líquidos. */
    static final int WATER = 0xFF9FE8FF;
    static final String KEY = "gui.fabrica_galactica.archive.";

    DeviceScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        titleLabelY = 4;
    }

    static Component text(String key, Object... values) {
        return Component.translatable(KEY + key, values);
    }

    /** 1234567 vira 1,2M: cabe no canto de um slot. */
    static String brief(long count) {
        if (count < 1000) {
            return String.valueOf(count);
        }
        String units = "KMBT";
        double value = count;
        int unit = -1;
        while (value >= 1000 && unit < units.length() - 1) {
            value /= 1000;
            unit++;
        }
        // Para baixo: nunca mostrar mais do que existe.
        return (value < 10 ? String.valueOf(Math.floor(value * 10) / 10).replace(".0", "") : String.valueOf((long) value)) + units.charAt(unit);
    }

    /** Baldes de um líquido: 1500 mB viram 1.5, e menos de um centésimo aparece em mB. */
    static String buckets(long amount) {
        if (amount >= 10_000 || amount % 1000 == 0) {
            return brief(amount / 1000);
        }
        return amount < 10 ? amount + "mB" : String.valueOf(Math.floor(amount / 10.0) / 100);
    }

    /** Uma quantidade do jeito que se conta esta coisa. */
    static String brief(ItemStack stack, long amount) {
        return LiquidItem.is(stack) ? amount == 0 ? "0" : buckets(amount) + (amount < 10 ? "" : " B") : brief(amount);
    }

    static String exact(ItemStack stack, long amount) {
        return String.format("%,d", amount) + (LiquidItem.is(stack) ? " mB" : "");
    }

    @Override
    protected void renderSlotContents(GuiGraphics graphics, ItemStack stack, Slot slot, @Nullable String count) {
        if (!LiquidItem.is(stack)) {
            super.renderSlotContents(graphics, stack, slot, count);
            return;
        }
        super.renderSlotContents(graphics, stack, slot, "");
        if (stack.getCount() > 1) {
            corner(graphics, buckets(stack.getCount()), slot.x, slot.y, WATER);
        }
    }

    /** Número pequeno no canto de um slot. */
    protected void corner(GuiGraphics graphics, String count, int x, int y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x + 16, y + 16, 200);
        float size = count.length() > 3 ? 0.62F : 0.75F;
        graphics.pose().scale(size, size, 1);
        graphics.drawString(font, count, -font.width(count), -8, color, true);
        graphics.pose().popPose();
    }

    protected int edge(Slot slot) {
        return LINE;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        StarScreen.frame(graphics, leftPos, topPos, imageWidth, imageHeight);
        // Tudo em um desenho só: um por quadradinho pesaria mais que os itens.
        graphics.drawManaged(() -> {
            for (Slot slot : menu.slots) {
                if (slot.isActive()) {
                    box(graphics, slot.x, slot.y, edge(slot));
                }
            }
        });
    }

    protected void box(GuiGraphics graphics, int x, int y, int edge) {
        graphics.fill(leftPos + x - 1, topPos + y - 1, leftPos + x + 17, topPos + y + 17, edge);
        graphics.fill(leftPos + x, topPos + y, leftPos + x + 16, topPos + y + 16, DARK);
    }

    protected void bar(GuiGraphics graphics, int x, int y, int w, double filled, int color) {
        int left = leftPos + x;
        int top = topPos + y;
        graphics.fill(left, top, left + w, top + 6, LINE);
        graphics.fill(left + 1, top + 1, left + w - 1, top + 5, DARK);
        graphics.fill(left + 1, top + 1, left + 1 + (int) Math.round((w - 2) * Math.clamp(filled, 0, 1)), top + 5, color);
    }

    protected void button(GuiGraphics graphics, int x, int y, int w, int h, Component label, boolean on, int color, int mouseX, int mouseY) {
        int left = leftPos + x;
        int top = topPos + y;
        graphics.fill(left, top, left + w, top + h, over(x, y, w, h, mouseX, mouseY) ? 0xFFFFFFFF : on ? color : LINE);
        graphics.fill(left + 1, top + 1, left + w - 1, top + h - 1, on ? 0xFF3A2A70 : 0xFF1F1840);
        String text = font.plainSubstrByWidth(label.getString(), w - 4);
        graphics.drawString(font, text, left + (w - font.width(text) + 1) / 2, top + (h - 7) / 2, on ? color : MUTED, false);
    }

    /** A linha da prioridade: o nome, menos, o número e mais. */
    protected void priority(GuiGraphics graphics, int y, int value, int mouseX, int mouseY) {
        graphics.drawString(font, text("priority"), leftPos + 8, topPos + y + 3, MUTED, false);
        int x = imageWidth - 66;
        button(graphics, x, y, 13, 13, Component.literal("-"), value > -NetworkNodeBlockEntity.MOST_PRIORITY, CYAN, mouseX, mouseY);
        button(graphics, x + 45, y, 13, 13, Component.literal("+"), value < NetworkNodeBlockEntity.MOST_PRIORITY, CYAN, mouseX, mouseY);
        String number = String.valueOf(value);
        graphics.drawString(font, number, leftPos + x + 29 - font.width(number) / 2, topPos + y + 3, value > 0 ? 0xFFFFD566 : value < 0 ? 0xFF7FA0FF : TEXT, false);
    }

    protected void priorityTip(GuiGraphics graphics, int y, String help, int mouseX, int mouseY) {
        if (over(8, y, imageWidth - 76, 13, mouseX, mouseY)) {
            List<FormattedCharSequence> lines = new ArrayList<>(font.split(text(help), 180));
            lines.addAll(font.split(text("priority.shift").copy().withStyle(ChatFormatting.GRAY), 180));
            graphics.renderTooltip(font, lines, mouseX, mouseY);
        }
    }

    protected boolean priorityClicked(int y, double mouseX, double mouseY) {
        int side = over(imageWidth - 66, y, 13, 13, mouseX, mouseY) ? 0 : over(imageWidth - 21, y, 13, 13, mouseX, mouseY) ? 1 : -1;
        if (side >= 0) {
            press(DeviceMenu.BUTTON_PRIORITY + side + (hasShiftDown() ? 2 : 0));
        }
        return side >= 0;
    }

    protected boolean over(int x, int y, int w, int h, double mouseX, double mouseY) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + w && mouseY >= topPos + y && mouseY < topPos + y + h;
    }

    protected void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    protected void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        click();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, GOLD, false);
    }
}

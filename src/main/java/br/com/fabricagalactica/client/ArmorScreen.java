package br.com.fabricagalactica.client;

import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorModuleItem;
import br.com.fabricagalactica.armor.ArmorSign;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.client.guide.GuideScreen;
import br.com.fabricagalactica.menu.ArmorMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A constelação de cada peça. Módulo encaixado acende a estrela, e a linha acende quando as duas pontas têm luz. */
public class ArmorScreen extends DeviceScreen<ArmorMenu> {
    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 18;
    private static final int VIEW_W = 216;
    private static final int VIEW_H = 106;
    private static final int BAR_X = 94;
    private static final int HELP_X = 212;
    private static final int OFF = 0xFF6A6390;

    public ArmorScreen(ArmorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = ArmorMenu.WIDTH;
        imageHeight = ArmorMenu.HEIGHT;
    }

    private static Component words(String key, Object... values) {
        return Component.translatable("gui.fabrica_galactica.armor." + key, values);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        // Sem a peça mostrada, vai para a primeira vestida.
        for (int piece = 0; menu.piece(menu.shown()).isEmpty() && piece < ArmorMenu.pieces(); piece++) {
            if (!menu.piece(piece).isEmpty()) {
                menu.show(piece);
            }
        }
    }

    private ArmorSign sign() {
        return ArmorMenu.item(menu.shown()).sign();
    }

    private int sx(int star) {
        return leftPos + ArmorMenu.SKY_X + sign().x(star);
    }

    private int sy(int star) {
        return topPos + ArmorMenu.SKY_Y + sign().y(star);
    }

    /** O slot do módulo desta estrela, ou nulo se ela é só de enfeite. */
    private Slot slotAt(int star) {
        for (Slot slot : menu.slots) {
            if (menu.socketOf(slot) >= 0 && slot.isActive() && leftPos + slot.x + 8 == sx(star) && topPos + slot.y + 8 == sy(star)) {
                return slot;
            }
        }
        return null;
    }

    private boolean lit(Slot slot) {
        return slot != null && slot.hasItem() && menu.level(menu.socketOf(slot)) > 0;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        int x = leftPos + VIEW_X;
        int y = topPos + VIEW_Y;
        graphics.fill(x - 1, y - 1, x + VIEW_W + 1, y + VIEW_H + 1, GOLD);
        graphics.fillGradient(x, y, x + VIEW_W, y + VIEW_H, 0xFF05030F, 0xFF1B1040);
        long time = Util.getMillis();
        Random random = new Random(29 + menu.shown());
        for (int i = 0; i < 110; i++) {
            int px = x + 1 + random.nextInt(VIEW_W - 2);
            int py = y + 1 + random.nextInt(VIEW_H - 2);
            int alpha = (int) (70 + 60 * Math.sin(time / 900.0 + i * 1.7));
            graphics.fill(px, py, px + 1, py + 1, alpha << 24 | (i % 5 == 0 ? 0xFFABEE : i % 3 == 0 ? 0x6FF2E0 : 0xFFFFFF));
        }
        for (int piece = 0; piece < ArmorMenu.pieces(); piece++) {
            boolean on = piece == menu.shown() && !menu.piece(piece).isEmpty();
            graphics.renderOutline(leftPos + 7 + piece * 20, topPos + ArmorMenu.TABS_Y - 1, 18, 18, on ? GOLD : LINE);
        }
        if (!menu.piece(menu.shown()).isEmpty()) {
            sky(graphics, time);
        }
        energy(graphics);
        button(graphics, HELP_X, ArmorMenu.TABS_Y - 3, 12, 12, Component.literal("?"), true, GOLD, mouseX, mouseY);
    }

    private void sky(GuiGraphics graphics, long time) {
        ArmorSign sign = sign();
        int color = 0xFF000000 | sign.color();
        boolean powered = ArmorSuit.powered(minecraft.player) || total(false) > 0;
        boolean[] lit = new boolean[sign.stars()];
        int sockets = 0;
        int full = 0;
        for (int star = 0; star < sign.stars(); star++) {
            Slot slot = slotAt(star);
            lit[star] = powered && lit(slot);
            sockets += slot == null ? 0 : 1;
            full += lit[star] ? 1 : 0;
        }
        for (int star = 0; star < sign.stars(); star++) {
            // As estrelas de enfeite acendem junto com o desenho inteiro.
            lit[star] |= slotAt(star) == null && full == sockets;
        }
        for (int line = 0; line < sign.lines(); line++) {
            int from = sign.from(line);
            int to = sign.to(line);
            boolean on = lit[from] && lit[to];
            boolean half = lit[from] || lit[to];
            TelescopeScreen.line(graphics, sx(from), sy(from), sx(to), sy(to), on ? color : half ? 0x90000000 | sign.color() : 0x48FFFFFF, on);
        }
        for (int star = 0; star < sign.stars(); star++) {
            Slot slot = slotAt(star);
            if (slot == null) {
                TelescopeScreen.star(graphics, sx(star), sy(star), lit[star] ? 3 : 2, lit[star] ? color : 0xFFB8B0E8);
            } else {
                socket(graphics, slot, sx(star), sy(star), time);
            }
        }
    }

    /** O lugar de um módulo: moldura de cantos cortados, e uma estrela vazia respirando se não tem nada. */
    private void socket(GuiGraphics graphics, Slot slot, int x, int y, long time) {
        ArmorModule module = ArmorModuleItem.of(slot.getItem());
        // Ao tirar um módulo, o slot fica vazio antes de o servidor avisar a força.
        int level = module == null ? 0 : menu.level(menu.socketOf(slot));
        int edge = module == null ? GOLD_DARK : level > 0 ? 0xFF000000 | module.color() : OFF;
        if (level > 0) {
            int glow = (int) (40 + 24 * Math.sin(time / 400.0 + x));
            graphics.fill(x - 13, y - 9, x + 13, y + 9, glow << 24 | module.color());
            graphics.fill(x - 9, y - 13, x + 9, y + 13, glow << 24 | module.color());
        }
        graphics.fill(x - 10, y - 9, x + 10, y + 9, edge);
        graphics.fill(x - 9, y - 10, x + 9, y + 10, edge);
        graphics.fill(x - 9, y - 9, x + 9, y + 9, DARK);
        if (module == null) {
            TelescopeScreen.star(graphics, x, y, 3 + (int) (time / 350 % 3), GOLD_DARK);
        } else if (module.levels() > 1) {
            for (int i = 0; i < module.levels(); i++) {
                int px = x - module.levels() * 3 + i * 6 + 1;
                graphics.fill(px, y + 12, px + 4, y + 14, i < level ? edge : 0xFF3A3160);
            }
        }
    }

    private long total(boolean capacity) {
        long all = 0;
        for (int piece = 0; piece < ArmorMenu.pieces(); piece++) {
            ItemStack stack = menu.piece(piece);
            all += stack.isEmpty() ? 0 : capacity ? ArmorSuit.capacity(stack) : ArmorSuit.energy(stack);
        }
        return all;
    }

    private void energy(GuiGraphics graphics) {
        long now = total(false);
        long most = Math.max(1, total(true));
        bar(graphics, BAR_X, ArmorMenu.TABS_Y + 11, 130, (double) now / most, now * 10 < most ? RED : CYAN);
        graphics.drawString(font, words("energy", brief(now), brief(most)), leftPos + BAR_X, topPos + ArmorMenu.TABS_Y, TEXT, false);
    }

    /** Um módulo desligado fica apagado. */
    @Override
    protected void renderSlotContents(GuiGraphics graphics, ItemStack stack, Slot slot, String count) {
        super.renderSlotContents(graphics, stack, slot, count);
        if (menu.socketOf(slot) >= 0 && !stack.isEmpty() && menu.level(menu.socketOf(slot)) == 0) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xB0100B24);
            graphics.pose().popPose();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        if (!menu.piece(menu.shown()).isEmpty()) {
            Component name = sign().title();
            graphics.drawString(font, name, imageWidth - 10 - font.width(name), titleLabelY, 0xFF000000 | sign().color(), false);
        }
        graphics.drawString(font, font.plainSubstrByWidth(words("hint").getString(), VIEW_W), VIEW_X, ArmorMenu.TABS_Y + 22, MUTED, false);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        int socket = hoveredSlot == null ? -1 : menu.socketOf(hoveredSlot);
        ArmorModule module = ArmorModuleItem.of(stack);
        if (socket >= 0 && module != null) {
            int level = menu.level(socket);
            lines.add((level == 0 ? words("off") : module.levels() > 1 ? words("level", level, module.levels()) : words("on"))
                    .copy().withStyle(level == 0 ? ChatFormatting.RED : ChatFormatting.GREEN));
            lines.add(words(module.levels() > 1 ? "change" : "switch").copy().withStyle(ChatFormatting.GRAY));
            lines.add(words("take").copy().withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (over(HELP_X, ArmorMenu.TABS_Y - 3, 12, 12, mouseX, mouseY)) {
            graphics.renderTooltip(font, words("help"), mouseX, mouseY);
        }
        int socket = hoveredSlot == null || hoveredSlot.hasItem() || !menu.getCarried().isEmpty() ? -1 : menu.socketOf(hoveredSlot);
        if (socket < 0) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(words("empty").copy().withStyle(ChatFormatting.GOLD));
        for (ArmorModule module : ArmorModule.values()) {
            if (module.fits(menu.typeOf(socket))) {
                lines.add(Component.literal("✦ ").append(module.title()).withStyle(style -> style.withColor(module.color())));
            }
        }
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (over(HELP_X, ArmorMenu.TABS_Y - 3, 12, 12, mouseX, mouseY)) {
            minecraft.player.closeContainer();
            GuideScreen.open("armor_custom", 0, 0);
            return true;
        }
        for (int piece = 0; piece < ArmorMenu.pieces(); piece++) {
            if (over(8 + piece * 20, ArmorMenu.TABS_Y, 16, 16, mouseX, mouseY)) {
                if (!menu.piece(piece).isEmpty() && piece != menu.shown()) {
                    menu.show(piece);
                    click();
                }
                return true;
            }
        }
        Slot slot = getSlotUnderMouse();
        if (button == 1 && menu.getCarried().isEmpty() && slot != null && slot.hasItem() && menu.socketOf(slot) >= 0) {
            press(menu.socketOf(slot));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

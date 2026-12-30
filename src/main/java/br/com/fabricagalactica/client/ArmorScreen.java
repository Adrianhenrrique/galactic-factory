package br.com.fabricagalactica.client;

import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorModuleItem;
import br.com.fabricagalactica.armor.ArmorSign;
import br.com.fabricagalactica.armor.ArmorSky;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.client.armor.ArmorGlow;
import br.com.fabricagalactica.client.guide.GuideScreen;
import br.com.fabricagalactica.menu.ArmorMenu;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A constelação de cada peça. Módulo encaixado acende a estrela, e a linha acende quando as duas pontas têm luz. */
public class ArmorScreen extends DeviceScreen<ArmorMenu> {
    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 18;
    private static final int VIEW_W = 216;
    private static final int VIEW_H = 106;
    private static final int BAR_X = 112;
    private static final int HELP_X = 212;
    private static final int OFF = 0xFF6A6390;
    private static final int LOOK_X = 198;
    private static final int SKIES_X = 184;
    /** Os controles da aparência, à direita do boneco. */
    private static final int PANEL_X = 84;
    private static final int HUE_X = 122;
    private static final int HUE_W = 98;
    private static final int[] ROWS = {23, 36, 50, 67, 82, 98};
    /** Esta parte da barra de cor, no fim, é o branco. */
    private static final float WHITE_FROM = 0.9F;
    private static final int[][] PRESETS = {{ArmorLook.DEFAULT.first(), ArmorLook.DEFAULT.second()}, {0xFF6A2A, 0xFFD23C}, {0x4DFF7C, 0x2AE0C8}, {0xFF2E4D, 0xFF8FB0},
            {0xFFC83C, 0xFFF6D8}, {0x3C6CFF, 0xBFE4FF}, {0xA040FF, 0x40FFB4}, {0xF2F2FF, 0x8CA0C8}};

    private enum Mode { STARS, LOOK, SKIES }

    private Mode mode = Mode.STARS;
    /** A aparência enquanto a pessoa mexe. O servidor recebe ao soltar o mouse. */
    private ArmorLook look = ArmorLook.DEFAULT;
    private int dragging = -1;
    /** A aba de antes de abrir a aparência ou as constelações. */
    private int last;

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
        if (mode != Mode.STARS) {
            if (dragging >= 0) {
                // A energia muda a peça a cada segundo, e com ela viria a cor antiga.
                look.wear(minecraft.player);
            }
            return;
        }
        // Sem a peça mostrada, vai para a primeira vestida.
        for (int piece = 0; menu.piece(menu.shown()).isEmpty() && piece < ArmorMenu.pieces(); piece++) {
            if (!menu.piece(piece).isEmpty()) {
                menu.show(piece);
            }
        }
    }

    private ArmorSign sign() {
        return menu.sign(Math.max(0, menu.shown()));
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
            boolean on = mode == Mode.STARS && piece == menu.shown() && !menu.piece(piece).isEmpty();
            graphics.renderOutline(leftPos + 7 + piece * 20, topPos + ArmorMenu.TABS_Y - 1, 18, 18, on ? GOLD : LINE);
        }
        switch (mode) {
            case LOOK -> look(graphics, time, mouseX, mouseY);
            case SKIES -> skies(graphics, time, mouseX, mouseY);
            default -> {
                if (!menu.piece(menu.shown()).isEmpty()) {
                    sky(graphics, time);
                }
            }
        }
        energy(graphics);
        button(graphics, HELP_X, ArmorMenu.TABS_Y - 3, 12, 12, Component.literal("?"), true, GOLD, mouseX, mouseY);
        button(graphics, LOOK_X, ArmorMenu.TABS_Y - 3, 12, 12, Component.empty(), true, mode == Mode.LOOK ? CYAN : GOLD, mouseX, mouseY);
        int px = leftPos + LOOK_X;
        int py = topPos + ArmorMenu.TABS_Y - 3;
        graphics.fill(px + 3, py + 3, px + 6, py + 6, 0xFF000000 | ArmorLook.of(minecraft.player).first());
        graphics.fill(px + 6, py + 6, px + 9, py + 9, 0xFF000000 | ArmorLook.of(minecraft.player).second());
        button(graphics, SKIES_X, ArmorMenu.TABS_Y - 3, 12, 12, Component.empty(), true, mode == Mode.SKIES ? CYAN : GOLD, mouseX, mouseY);
        TelescopeScreen.star(graphics, leftPos + SKIES_X + 6, topPos + ArmorMenu.TABS_Y + 3, 4, ArmorSky.all(minecraft.player).isEmpty() ? GOLD : CYAN);
    }

    // A aparência.

    private static int hue(float t) {
        return t >= WHITE_FROM ? 0xFFFFFF : Mth.hsvToRgb(t / WHITE_FROM % 1, 0.74F, 1) & 0xFFFFFF;
    }

    /** Onde esta cor fica na barra. */
    private static float at(int color) {
        float[] hsb = java.awt.Color.RGBtoHSB(color >> 16 & 255, color >> 8 & 255, color & 255, null);
        return hsb[1] < 0.15F ? (1 + WHITE_FROM) / 2 : hsb[0] * WHITE_FROM;
    }

    private void look(GuiGraphics graphics, long time, int mouseX, int mouseY) {
        // O boneco gira devagar, para mostrar a frente, as asas e as costas.
        LocalPlayer player = minecraft.player;
        float body = player.yBodyRot;
        float bodyOld = player.yBodyRotO;
        float head = player.yHeadRot;
        float headOld = player.yHeadRotO;
        float pitch = player.getXRot();
        float turn = 180 + time / 22F % 360;
        player.yBodyRot = player.yBodyRotO = player.yHeadRot = player.yHeadRotO = turn;
        player.setXRot(0);
        ArmorGlow.preview = true;
        graphics.enableScissor(leftPos + VIEW_X, topPos + VIEW_Y, leftPos + PANEL_X - 5, topPos + VIEW_Y + VIEW_H);
        InventoryScreen.renderEntityInInventory(graphics, leftPos + 43, topPos + 104, 33, new Vector3f(), new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.12F), null, player);
        graphics.disableScissor();
        ArmorGlow.preview = false;
        graphics.fill(leftPos + PANEL_X - 5, topPos + VIEW_Y, leftPos + PANEL_X - 4, topPos + VIEW_Y + VIEW_H, LINE);
        player.yBodyRot = body;
        player.yBodyRotO = bodyOld;
        player.yHeadRot = head;
        player.yHeadRotO = headOld;
        player.setXRot(pitch);

        for (int row = 0; row < 2; row++) {
            int color = row == 0 ? look.first() : look.second();
            int y = topPos + ROWS[row];
            graphics.drawString(font, words(row == 0 ? "color1" : "color2"), leftPos + PANEL_X, y, TEXT, false);
            graphics.fill(leftPos + HUE_X - 1, y - 1, leftPos + HUE_X + HUE_W + 1, y + 9, LINE);
            for (int i = 0; i < HUE_W; i++) {
                graphics.fill(leftPos + HUE_X + i, y, leftPos + HUE_X + i + 1, y + 8, 0xFF000000 | hue((i + 0.5F) / HUE_W));
            }
            int mark = leftPos + HUE_X + Math.round(at(color) * (HUE_W - 1));
            graphics.fill(mark - 2, y - 3, mark + 3, y + 11, DARK);
            graphics.fill(mark - 1, y - 2, mark + 2, y + 10, 0xFF000000 | color);
        }
        for (int i = 0; i < PRESETS.length; i++) {
            int x = leftPos + PANEL_X + i * 17;
            int y = topPos + ROWS[2];
            boolean on = PRESETS[i][0] == look.first() && PRESETS[i][1] == look.second();
            graphics.fill(x, y, x + 15, y + 11, on ? 0xFFFFFFFF : over(PANEL_X + i * 17, ROWS[2], 15, 11, mouseX, mouseY) ? GOLD : LINE);
            graphics.fill(x + 1, y + 1, x + 8, y + 10, 0xFF000000 | PRESETS[i][0]);
            graphics.fill(x + 7, y + 1, x + 14, y + 10, 0xFF000000 | PRESETS[i][1]);
        }
        choice(graphics, ROWS[3], words("wings"), words("wings." + look.wings()), mouseX, mouseY);
        choice(graphics, ROWS[4], words("aura"), words("aura." + look.aura()), mouseX, mouseY);
        int y = topPos + ROWS[5];
        graphics.renderOutline(leftPos + PANEL_X, y, 10, 10, over(PANEL_X, ROWS[5], 136, 10, mouseX, mouseY) ? GOLD : LINE);
        if (look.always()) {
            graphics.fill(leftPos + PANEL_X + 2, y + 2, leftPos + PANEL_X + 8, y + 8, CYAN);
        }
        graphics.drawString(font, words("always"), leftPos + PANEL_X + 14, y + 1, look.always() ? TEXT : MUTED, false);
    }

    private void choice(GuiGraphics graphics, int row, Component name, Component value, int mouseX, int mouseY) {
        graphics.drawString(font, name, leftPos + PANEL_X, topPos + row + 2, TEXT, false);
        button(graphics, HUE_X - 1, row, 12, 12, Component.literal("<"), true, GOLD, mouseX, mouseY);
        button(graphics, HUE_X + HUE_W - 11, row, 12, 12, Component.literal(">"), true, GOLD, mouseX, mouseY);
        graphics.drawCenteredString(font, value, leftPos + HUE_X + HUE_W / 2, topPos + row + 2, CYAN);
    }

    private void change(ArmorLook next, boolean send) {
        look = next;
        look.wear(minecraft.player);
        if (send) {
            PacketDistributor.sendToServer(new Packets.SetLook(look));
        }
    }

    private void pick(int row, double mouseX) {
        int color = hue(Mth.clamp((float) (mouseX - leftPos - HUE_X) / HUE_W, 0, 1));
        change(row == 0 ? look.colors(color, look.second()) : look.colors(look.first(), color), false);
    }

    private boolean lookClicked(double mouseX, double mouseY) {
        for (int row = 0; row < 2; row++) {
            if (over(HUE_X, ROWS[row] - 1, HUE_W, 10, mouseX, mouseY)) {
                dragging = row;
                pick(row, mouseX);
                return true;
            }
        }
        for (int i = 0; i < PRESETS.length; i++) {
            if (over(PANEL_X + i * 17, ROWS[2], 15, 11, mouseX, mouseY)) {
                change(look.colors(PRESETS[i][0], PRESETS[i][1]), true);
                click();
                return true;
            }
        }
        for (int row = 3; row < 5; row++) {
            int step = over(HUE_X - 1, ROWS[row], 12, 12, mouseX, mouseY) ? -1 : over(HUE_X + HUE_W - 11, ROWS[row], 12, 12, mouseX, mouseY) ? 1 : 0;
            if (step != 0) {
                int wings = row == 3 ? Math.floorMod(look.wings() + step, ArmorLook.WINGS) : look.wings();
                int aura = row == 4 ? Math.floorMod(look.aura() + step, ArmorLook.AURAS) : look.aura();
                change(new ArmorLook(look.first(), look.second(), wings, aura, look.always()), true);
                click();
                return true;
            }
        }
        if (over(PANEL_X, ROWS[5], 136, 10, mouseX, mouseY)) {
            change(new ArmorLook(look.first(), look.second(), look.wings(), look.aura(), !look.always()), true);
            click();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging >= 0) {
            pick(dragging, mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging >= 0) {
            dragging = -1;
            change(look, true);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    // As constelações que acordam.

    private static final int CARD_W = 107;
    private static final int CARD_H = 34;

    private int cardX(int i) {
        return VIEW_X + 1 + i % 2 * CARD_W;
    }

    private int cardY(int i) {
        return VIEW_Y + 2 + i / 2 * CARD_H;
    }

    private void skies(GuiGraphics graphics, long time, int mouseX, int mouseY) {
        Set<ArmorModule> on = ArmorSky.on(minecraft.player);
        for (ArmorSky sky : ArmorSky.values()) {
            int x = leftPos + cardX(sky.ordinal());
            int y = topPos + cardY(sky.ordinal());
            boolean awake = sky.awake(on);
            int color = awake ? 0xFF000000 | sky.color() : OFF;
            if (awake) {
                int glow = (int) (30 + 18 * Math.sin(time / 420.0 + sky.ordinal()));
                graphics.fill(x, y, x + CARD_W - 2, y + CARD_H - 2, glow << 24 | sky.color());
            }
            graphics.renderOutline(x, y, CARD_W - 2, CARD_H - 2, over(cardX(sky.ordinal()), cardY(sky.ordinal()), CARD_W - 2, CARD_H - 2, mouseX, mouseY) ? GOLD : awake ? color : LINE);
            for (int line = 0; line < sky.lines(); line++) {
                TelescopeScreen.line(graphics, x + 3 + sky.x(sky.from(line)) * 26 / 100, y + 3 + sky.y(sky.from(line)) * 26 / 100,
                        x + 3 + sky.x(sky.to(line)) * 26 / 100, y + 3 + sky.y(sky.to(line)) * 26 / 100, awake ? color : 0x58FFFFFF, false);
            }
            for (int star = 0; star < sky.stars(); star++) {
                int sx = x + 3 + sky.x(star) * 26 / 100;
                int sy = y + 3 + sky.y(star) * 26 / 100;
                graphics.fill(sx, sy, sx + 1, sy + 1, 0xFFFFFFFF);
            }
            graphics.drawString(font, sky.title(), x + 34, y + 4, awake ? color : TEXT, false);
            int i = 0;
            for (ArmorModule module : sky.modules()) {
                int mx = x + 33 + i++ * 18;
                graphics.renderItem(new ItemStack(ModRegistry.MODULE_ITEMS.get(module).get()), mx, y + 14);
                if (!on.contains(module)) {
                    graphics.pose().pushPose();
                    graphics.pose().translate(0, 0, 200);
                    graphics.fill(mx, y + 14, mx + 16, y + 30, 0xB0100B24);
                    graphics.pose().popPose();
                }
            }
        }
    }

    private void skyTip(GuiGraphics graphics, int mouseX, int mouseY) {
        for (ArmorSky sky : ArmorSky.values()) {
            if (over(cardX(sky.ordinal()), cardY(sky.ordinal()), CARD_W - 2, CARD_H - 2, mouseX, mouseY)) {
                Set<ArmorModule> on = ArmorSky.on(minecraft.player);
                List<Component> lines = new ArrayList<>();
                lines.add(sky.title().copy().withStyle(style -> style.withColor(sky.color())));
                for (FormattedText line : font.getSplitter().splitLines(sky.gift(), 190, Style.EMPTY)) {
                    lines.add(Component.literal(line.getString()).withStyle(ChatFormatting.GRAY));
                }
                for (ArmorModule module : sky.modules()) {
                    lines.add(Component.literal(on.contains(module) ? "✦ " : "✧ ").append(module.title()).withStyle(style -> style.withColor(on.contains(module) ? module.color() : 0x807A9C)));
                }
                lines.add((sky.awake(on) ? words("awake") : words("asleep")).copy().withStyle(sky.awake(on) ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
                graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            }
        }
    }

    private void enter(Mode next) {
        if (mode == Mode.STARS) {
            last = menu.shown();
        }
        mode = next;
        look = ArmorLook.of(minecraft.player);
        menu.show(next == Mode.STARS ? last : -1);
        click();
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
        bar(graphics, BAR_X, ArmorMenu.TABS_Y + 11, 112, (double) now / most, now * 10 < most ? RED : CYAN);
        graphics.drawString(font, font.plainSubstrByWidth(words("energy", brief(now), brief(most)).getString(), 70), leftPos + BAR_X, topPos + ArmorMenu.TABS_Y, TEXT, false);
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
        graphics.drawString(font, menu.shown() == ArmorMenu.TOOL && !menu.piece(ArmorMenu.TOOL).isEmpty() ? menu.piece(ArmorMenu.TOOL).getItem().getDescription() : title, titleLabelX, titleLabelY, GOLD, false);
        if (!menu.piece(menu.shown()).isEmpty()) {
            Component name = sign().title();
            graphics.drawString(font, name, imageWidth - 10 - font.width(name), titleLabelY, 0xFF000000 | sign().color(), false);
        }
        graphics.drawString(font, font.plainSubstrByWidth(words(mode == Mode.LOOK ? "hint.look" : mode == Mode.SKIES ? "hint.skies" : "hint").getString(), VIEW_W), VIEW_X, ArmorMenu.TABS_Y + 22, MUTED, false);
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
        if (over(LOOK_X, ArmorMenu.TABS_Y - 3, 12, 12, mouseX, mouseY)) {
            graphics.renderTooltip(font, words("look"), mouseX, mouseY);
        }
        if (over(SKIES_X, ArmorMenu.TABS_Y - 3, 12, 12, mouseX, mouseY)) {
            graphics.renderTooltip(font, words("skies"), mouseX, mouseY);
        }
        if (mode == Mode.SKIES && menu.getCarried().isEmpty()) {
            skyTip(graphics, mouseX, mouseY);
        }
        int socket = hoveredSlot == null || hoveredSlot.hasItem() || !menu.getCarried().isEmpty() ? -1 : menu.socketOf(hoveredSlot);
        if (socket < 0) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(words("empty").copy().withStyle(ChatFormatting.GOLD));
        for (ArmorModule module : ArmorModule.values()) {
            if (menu.fits(socket, module)) {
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
        if (over(LOOK_X, ArmorMenu.TABS_Y - 3, 12, 12, mouseX, mouseY)) {
            enter(mode == Mode.LOOK ? Mode.STARS : Mode.LOOK);
            return true;
        }
        if (over(SKIES_X, ArmorMenu.TABS_Y - 3, 12, 12, mouseX, mouseY)) {
            enter(mode == Mode.SKIES ? Mode.STARS : Mode.SKIES);
            return true;
        }
        if (mode == Mode.LOOK && lookClicked(mouseX, mouseY)) {
            return true;
        }
        for (int piece = 0; piece < ArmorMenu.pieces(); piece++) {
            if (over(8 + piece * 20, ArmorMenu.TABS_Y, 16, 16, mouseX, mouseY)) {
                if (!menu.piece(piece).isEmpty() && piece != menu.shown()) {
                    mode = Mode.STARS;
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

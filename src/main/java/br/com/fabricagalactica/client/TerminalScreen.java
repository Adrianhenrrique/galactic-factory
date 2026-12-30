package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.menu.TerminalMenu;
import br.com.fabricagalactica.menu.TerminalMenu.Entry;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.CraftJob;
import br.com.fabricagalactica.storage.CraftPlan;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tudo o que a rede guarda, com abas, busca, favoritos, pedidos de fabricação, estoque mínimo e, no Terminal de Criação, a bancada. */
public class TerminalScreen extends DeviceScreen<TerminalMenu> {
    private static final int COLUMNS = TerminalMenu.COLUMNS;
    private static final int CELL = 18;
    private static final int SCROLL_X = TerminalMenu.GRID_X + COLUMNS * CELL + 4;
    private static final int SEARCH_W = 104;
    private static final int SIDE = 20;
    private static final int SIDE_STEP = 22;
    private static final int MOST_ROWS = 10;
    /** A janela que abre por cima de tudo. */
    private static final int PX = 8;
    private static final int PY = 17;
    private static final int PW = 214;
    private static final int LEVEL_X = PX + PW - 42;
    private static final int LINE_H = 16;
    private static final int JOB_H = 22;
    private static final int TYPING = 4;
    private static final int NOTE_TICKS = 70;
    private static final int FLASH = 12;
    /** A partir de quantas versões do mesmo item vale a pena juntar. */
    private static final int LEAST_GROUP = 3;
    private static final int GREEN = 0xFF7CE38B;

    private enum Window { NONE, CRAFT, JOBS, STOCK }

    private enum Sort { COUNT, NAME, MOD }

    /** As abas da esquerda. */
    private enum Tab {
        ALL(() -> ModRegistry.DEVICES.get(DeviceBlock.Kind.ARCHIVE), stack -> true),
        FAVORITES(() -> Items.NETHER_STAR, TerminalScreen::favorite),
        BLOCKS(() -> Items.BRICKS, stack -> stack.getItem() instanceof BlockItem),
        TOOLS(() -> Items.DIAMOND_PICKAXE, stack -> stack.getMaxStackSize() == 1 && !LiquidItem.is(stack) && !(stack.getItem() instanceof BlockItem)),
        FOOD(() -> Items.APPLE, stack -> stack.has(DataComponents.FOOD)),
        LIQUIDS(() -> Items.WATER_BUCKET, LiquidItem::is),
        MATERIALS(() -> Items.IRON_INGOT, stack -> !LiquidItem.is(stack) && !(stack.getItem() instanceof BlockItem) && stack.getMaxStackSize() > 1 && !stack.has(DataComponents.FOOD));

        private final Supplier<ItemLike> icon;
        private final Predicate<ItemStack> takes;

        Tab(Supplier<ItemLike> icon, Predicate<ItemStack> takes) {
            this.icon = icon;
            this.takes = takes;
        }

        private String key() {
            return "tab." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** Os botões da direita. */
    private enum Tool {
        SORT("XXXXXXXXXXX", "XXXXXXXXXXX", "...........", "...........", "XXXXXXXX...", "XXXXXXXX...", "...........", "...........", "XXXXX......", "XXXXX......"),
        CRAFTABLE("..XXXXXXX..", ".XXXXXXXXX.", ".XXXXXXXXX.", ".XX..X.....", ".....X.....", ".....X.....", ".....X.....", ".....X.....", ".....X.....", ".....X....."),
        JOBS("....XXX....", ".XX.XXX.XX.", ".XXXXXXXXX.", "..XX...XX..", "XXX.....XXX", "XXX.....XXX", "XXX.....XXX", "..XX...XX..", ".XXXXXXXXX.", ".XX.XXX.XX.", "....XXX...."),
        STOCK("XXXXXXXXXXX", "X.........X", "XXXXXXXXXXX", "X.........X", "X....X....X", "X...XXX...X", "X..XXXXX..X", "X....X....X", "X....X....X", "XXXXXXXXXXX"),
        GROUP("XXXXXXX....", "X.....X....", "X.XXXXXXX..", "X.X.....X..", "X.X.XXXXXXX", "X.X.X.....X", "XXX.X.....X", "..X.X.....X", "..XXX.....X", "....X.....X", "....XXXXXXX"),
        STORE("....XXX....", "....XXX....", "....XXX....", ".XXXXXXXXX.", "..XXXXXXX..", "...XXXXX...", "....XXX....", "X....X....X", "X.........X", "XXXXXXXXXXX");

        private final String[] icon;

        Tool(String... icon) {
            this.icon = icon;
        }
    }

    /** {@code variants}: quantas versões do mesmo item estão juntas aqui, ou zero se é um item só. */
    private record Row(int id, Entry entry, Label label, boolean favorite, int variants) {}

    /** Os textos de um item, que a busca e a ordem usam o tempo todo. */
    private static final class Label {
        private final String name;
        private final String lower;
        private final String id;
        private final String mod;
        /** Encantamentos, efeitos, o que há dentro e o resto da descrição. Só é lido na primeira busca. */
        private String data;

        private Label(ItemStack stack) {
            name = stack.getHoverName().getString();
            lower = name.toLowerCase(Locale.ROOT);
            id = TerminalScreen.id(stack);
            mod = ResourceLocation.parse(id.substring(id.indexOf(' ') + 1)).getNamespace();
        }

        private String data(ItemStack stack) {
            if (data == null) {
                data = stack.isComponentsPatchEmpty() ? "" : read(stack);
            }
            return data;
        }

        private static String read(ItemStack stack) {
            StringBuilder all = new StringBuilder();
            try {
                Minecraft game = Minecraft.getInstance();
                stack.getTooltipLines(Item.TooltipContext.of(game.level), game.player, TooltipFlag.NORMAL).stream().skip(1).forEach(line -> all.append(line.getString()).append('\n'));
                stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems().forEach(inside -> all.append(inside.getHoverName().getString()).append('\n'));
                stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).items().forEach(inside -> all.append(inside.getHoverName().getString()).append('\n'));
            } catch (RuntimeException e) {
                // A descrição é de outro mod: se ela falhar, a busca só não acha por ela.
            }
            return all.toString().toLowerCase(Locale.ROOT);
        }
    }

    /** Um número que mudou agora há pouco. */
    private record Change(boolean up, int until) {}

    // Vale até fechar o jogo, para todos os terminais.
    private static Sort sort = Sort.COUNT;
    private static Tab tab = Tab.ALL;
    private static boolean onlyCraftable;
    private static boolean grouped = true;
    private static String lastSearch = "";

    private final int rows;
    private final List<Row> shown = new ArrayList<>();
    private final Map<Integer, Label> labels = new HashMap<>();
    private Set<Integer> kept = Set.of();
    private List<Packets.Quota> keptFrom = List.of();
    private final Map<Integer, Long> counts = new HashMap<>();
    private final Map<Integer, Change> changed = new HashMap<>();
    private int seen = -1;
    private int scroll;
    private int ticks;
    private boolean dragging;
    private EditBox search;
    private EditBox amount;
    private Window window = Window.NONE;
    private int windowScroll;
    private int stepScroll;
    private int picked;
    /** Os pedidos que já existiam quando este foi feito: o novo aparece selecionado, onde quer que a prioridade o ponha. */
    private Set<Integer> before;
    private ItemStack wanted = ItemStack.EMPTY;
    private int wantedId;
    /** O grupo aberto, ou nulo. */
    private Item opened;
    /** Ticks até perguntar a conta para o servidor, ou -1. */
    private int asking = -1;
    private boolean askedMost;
    private Packets.Note note;
    private int noteUntil;

    public TerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        rows = menu.rows();
        imageWidth = TerminalMenu.WIDTH;
        imageHeight = menu.inventoryY() + 82;
    }

    /** Quantas linhas cabem na janela do jogo com a escala atual. */
    static int fit(int crafting) {
        boolean bench = crafting == 1;
        int room = Minecraft.getInstance().getWindow().getGuiScaledHeight() - 16 - TerminalMenu.GRID_Y - TerminalMenu.below(bench);
        return Mth.clamp(room / CELL, bench ? TerminalMenu.LEAST_CRAFTING_ROWS : TerminalMenu.LEAST_ROWS, MOST_ROWS);
    }

    @Override
    protected void init() {
        super.init();
        search = new EditBox(font, leftPos + imageWidth - SEARCH_W - 6, topPos + 4, SEARCH_W - 10, 9, text("search"));
        search.setBordered(false);
        search.setMaxLength(60);
        search.setTextColor(0xE8E4FF);
        search.setValue(lastSearch);
        search.setHint(text("search").copy().withStyle(ChatFormatting.DARK_GRAY));
        search.setResponder(value -> {
            lastSearch = value;
            scroll = 0;
            refresh();
        });
        addRenderableWidget(search);
        String before = amount == null ? "1" : amount.getValue();
        amount = new EditBox(font, leftPos + PX + 8, topPos + PY + 40, 52, 14, text("amount"));
        amount.setMaxLength(10);
        amount.setFilter(value -> value.chars().allMatch(Character::isDigit));
        amount.setValue(before);
        amount.setResponder(value -> asking = TYPING);
        amount.setVisible(window == Window.CRAFT);
        addWidget(amount);
        refresh();
    }

    // ---------------------------------------------------------------- lista

    private static boolean favorite(ItemStack stack) {
        return ClientConfig.FAVORITES.get().contains(id(stack));
    }

    /** O nome nos favoritos. Líquidos levam uma marca na frente, para água não ser confundida com um item. */
    private static String id(ItemStack stack) {
        return LiquidItem.is(stack) ? "liquid " + BuiltInRegistries.FLUID.getKey(LiquidItem.fluid(stack).getFluid()) : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private void toggleFavorite(ItemStack stack) {
        String id = id(stack);
        List<String> all = new ArrayList<>(ClientConfig.FAVORITES.get());
        if (!all.remove(id)) {
            all.add(id);
        }
        ClientConfig.FAVORITES.set(all);
        ClientConfig.FAVORITES.save();
        refresh();
        click();
    }

    private void refresh() {
        boolean first = seen < 0;
        if (seen != menu.changes()) {
            watch(first);
        }
        seen = menu.changes();
        shown.clear();
        String search = lastSearch.toLowerCase(Locale.ROOT).trim();
        String[] words = search.isEmpty() ? new String[0] : search.split("\\s+");
        Set<String> favorites = new HashSet<>(ClientConfig.FAVORITES.get());
        menu.entries().forEach((id, entry) -> {
            if ((!onlyCraftable || entry.craftable()) && tab.takes.test(entry.stack()) && (opened == null || entry.stack().is(opened))) {
                Label label = labels.computeIfAbsent(id, any -> new Label(entry.stack()));
                if (matches(entry.stack(), label, words)) {
                    shown.add(new Row(id, entry, label, favorites.contains(label.id), 0));
                }
            }
        });
        if (opened != null && shown.isEmpty() && words.length == 0) {
            // Tiraram o último do grupo.
            opened = null;
            refresh();
            return;
        }
        if (grouped && opened == null && words.length == 0) {
            group();
        }
        Comparator<Row> byName = Comparator.comparing(row -> row.label.lower);
        shown.sort(Comparator.comparing((Row row) -> !row.favorite).thenComparing(switch (sort) {
            case COUNT -> Comparator.comparingDouble((Row row) -> LiquidItem.is(row.entry.stack()) ? row.entry.count() / 1000.0 : row.entry.count()).reversed().thenComparing(byName);
            case NAME -> byName;
            case MOD -> Comparator.comparing((Row row) -> row.label.mod).thenComparing(byName);
        }));
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    /** Junta em um lugar só as versões do mesmo item, como livros encantados e ferramentas gastas. */
    private void group() {
        Map<Item, List<Row>> kinds = new HashMap<>();
        shown.stream().filter(row -> !LiquidItem.is(row.entry.stack()) && (!row.entry.stack().isComponentsPatchEmpty() || row.entry.stack().isDamageableItem()))
                .forEach(row -> kinds.computeIfAbsent(row.entry.stack().getItem(), any -> new ArrayList<>()).add(row));
        kinds.values().removeIf(rows -> rows.size() < LEAST_GROUP);
        if (kinds.isEmpty()) {
            return;
        }
        shown.removeIf(row -> kinds.containsKey(row.entry.stack().getItem()) && !(row.entry.stack().isComponentsPatchEmpty() && !row.entry.stack().isDamageableItem()));
        kinds.forEach((item, rows) -> {
            ItemStack plain = new ItemStack(item);
            long count = rows.stream().mapToLong(row -> row.entry.count()).sum();
            shown.add(new Row(0, new Entry(0, plain, count, rows.stream().anyMatch(row -> row.entry.craftable()), false), new Label(plain), rows.getFirst().favorite, rows.size()));
        });
    }

    private void openGroup(Item item) {
        opened = item;
        scroll = 0;
        refresh();
        click();
    }

    /** Marca o que subiu e o que desceu. */
    private void watch(boolean first) {
        menu.entries().forEach((key, entry) -> {
            Long before = counts.put(key, entry.count());
            if (!first && (before == null ? 0 : before) != entry.count()) {
                changed.put(key, new Change(entry.count() > (before == null ? 0 : before), ticks + FLASH));
            }
        });
        counts.keySet().retainAll(menu.entries().keySet());
    }

    /** Cada palavra precisa aparecer no nome ou na descrição, que traz encantamentos e conteúdo; no mod se começar com @, ou em uma etiqueta se começar com #. */
    private static boolean matches(ItemStack stack, Label label, String[] words) {
        for (String word : words) {
            boolean found = word.startsWith("@") ? label.mod.contains(word.substring(1))
                    : word.startsWith("#") ? (LiquidItem.is(stack) ? LiquidItem.fluid(stack).getTags() : stack.getTags()).anyMatch(tag -> tag.location().toString().contains(word.substring(1)))
                    : label.lower.contains(word) || label.data(stack).contains(word);
            if (!found) {
                return false;
            }
        }
        return true;
    }

    private int maxScroll() {
        return Math.max(0, Mth.positiveCeilDiv(shown.size(), COLUMNS) - rows);
    }

    private boolean overGrid(double mouseX, double mouseY) {
        return over(TerminalMenu.GRID_X - 1, TerminalMenu.GRID_Y - 1, COLUMNS * CELL, rows * CELL, mouseX, mouseY);
    }

    private Row rowAt(double mouseX, double mouseY) {
        if (window != Window.NONE || !overGrid(mouseX, mouseY)) {
            return null;
        }
        int col = (int) (mouseX - leftPos - TerminalMenu.GRID_X + 1) / CELL;
        int row = (int) (mouseY - topPos - TerminalMenu.GRID_Y + 1) / CELL;
        int index = (scroll + row) * COLUMNS + col;
        return index < shown.size() ? shown.get(index) : null;
    }

    /** Para o JEI: o item embaixo do mouse e onde ele está. */
    public ItemStack stackAt(double mouseX, double mouseY) {
        Row row = rowAt(mouseX, mouseY);
        return row == null ? ItemStack.EMPTY : row.entry.stack();
    }

    public Rect2i areaAt(double mouseX, double mouseY) {
        int col = (int) (mouseX - leftPos - TerminalMenu.GRID_X + 1) / CELL;
        int row = (int) (mouseY - topPos - TerminalMenu.GRID_Y + 1) / CELL;
        return new Rect2i(leftPos + TerminalMenu.GRID_X + col * CELL, topPos + TerminalMenu.GRID_Y + row * CELL, 16, 16);
    }

    /** As colunas de botões dos dois lados, para o JEI não desenhar por cima. */
    public List<Rect2i> sideAreas() {
        return List.of(new Rect2i(leftPos - SIDE - 4, topPos + 14, SIDE + 4, SIDE_STEP * Tab.values().length),
                new Rect2i(leftPos + imageWidth, topPos + 14, SIDE + 5, SIDE_STEP * Tool.values().length));
    }

    /** O nome do grupo aberto, que também é o botão de voltar. */
    private boolean overBack(double mouseX, double mouseY) {
        return over(2, 1, imageWidth - SEARCH_W - 14, 14, mouseX, mouseY);
    }

    private static int sideY(int index) {
        return 16 + index * SIDE_STEP;
    }

    private boolean overTab(int index, double mouseX, double mouseY) {
        return over(-SIDE - 3, sideY(index), SIDE + 1, SIDE, mouseX, mouseY);
    }

    private boolean overTool(int index, double mouseX, double mouseY) {
        return over(imageWidth + 3, sideY(index), SIDE, SIDE, mouseX, mouseY);
    }

    // ---------------------------------------------------------------- desenho

    @Override
    protected void containerTick() {
        super.containerTick();
        ticks++;
        changed.values().removeIf(change -> change.until < ticks);
        // Com shift apertado a ordem fica parada, para dar para clicar várias vezes no mesmo lugar.
        if (seen != menu.changes() && !hasShiftDown()) {
            refresh();
        }
        Packets.Note news = menu.takeNote();
        if (news != null) {
            note = news;
            noteUntil = ticks + NOTE_TICKS;
        }
        if (window == Window.CRAFT) {
            if (askedMost && menu.plan() != null) {
                askedMost = false;
                amount.setValue(String.valueOf(menu.plan().amount()));
                asking = -1;
            }
            if (asking >= 0 && asking-- == 0 && typed() > 0) {
                send(TerminalMenu.PLAN, wantedId, typed());
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        for (int i = 0; i < Tab.values().length; i++) {
            tab(graphics, i, mouseX, mouseY);
        }
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        if (window == Window.NONE) {
            // A aba escolhida se junta com a moldura.
            graphics.fill(leftPos - 3, topPos + sideY(tab.ordinal()) + 1, leftPos + 2, topPos + sideY(tab.ordinal()) + SIDE - 1, 0xFF241C4C);
        }
        int left = leftPos + imageWidth - SEARCH_W - 9;
        graphics.fill(left, topPos + 1, left + SEARCH_W + 5, topPos + 13, search.isFocused() ? CYAN : LINE);
        graphics.fill(left + 1, topPos + 2, left + SEARCH_W + 4, topPos + 12, DARK);
        if (!lastSearch.isEmpty()) {
            graphics.drawString(font, "x", left + SEARCH_W - 3, topPos + 3, overClear(mouseX, mouseY) ? 0xFFFFFFFF : MUTED, false);
        }
        for (Tool tool : Tool.values()) {
            graphics.drawManaged(() -> tool(graphics, tool, mouseX, mouseY));
        }
        graphics.drawManaged(() -> {
            for (int i = 0; i < rows * COLUMNS; i++) {
                box(graphics, TerminalMenu.GRID_X + i % COLUMNS * CELL, TerminalMenu.GRID_Y + i / COLUMNS * CELL, 0xFF3D3270);
            }
        });
        int track = rows * CELL - 2;
        graphics.fill(leftPos + SCROLL_X, topPos + TerminalMenu.GRID_Y, leftPos + SCROLL_X + 10, topPos + TerminalMenu.GRID_Y + track, DARK);
        int size = thumb(track);
        int y = topPos + TerminalMenu.GRID_Y + (maxScroll() == 0 ? 0 : (track - size) * scroll / maxScroll());
        graphics.fill(leftPos + SCROLL_X + 1, y, leftPos + SCROLL_X + 9, y + size, maxScroll() == 0 ? LINE : dragging ? 0xFFFFFFFF : GOLD);
        if (menu.crafting()) {
            int ax = leftPos + 98;
            int ay = topPos + menu.craftY() + 26;
            boolean ready = menu.slots.get(45).hasItem();
            graphics.fill(ax, ay - 1, ax + 14, ay + 1, ready ? CYAN : LINE);
            for (int i = 0; i < 4; i++) {
                graphics.fill(ax + 14 + i, ay - 4 + i, ax + 15 + i, ay + 4 - i, ready ? CYAN : LINE);
            }
            button(graphics, BENCH_X, menu.craftY() + 8, BENCH_W, 14, text("teach"), ready, CYAN, mouseX, mouseY);
            button(graphics, BENCH_X, menu.craftY() + 28, BENCH_W, 14, text("clear"), false, GOLD, mouseX, mouseY);
        }
        entries(graphics, mouseX, mouseY);
        footer(graphics);
    }

    private static final int BENCH_X = 156;
    private static final int BENCH_W = 64;

    /** Do tamanho da parte da lista que está à vista. */
    private int thumb(int track) {
        int total = Math.max(rows, Mth.positiveCeilDiv(shown.size(), COLUMNS));
        return Math.max(12, track * rows / total);
    }

    private boolean overClear(double mouseX, double mouseY) {
        return !lastSearch.isEmpty() && over(imageWidth - 14, 1, 12, 12, mouseX, mouseY);
    }

    @Override
    protected int edge(Slot slot) {
        return slot.index < 36 ? LINE : slot.index == 45 ? GOLD : CYAN;
    }

    private void entries(GuiGraphics graphics, int mouseX, int mouseY) {
        Row hovered = rowAt(mouseX, mouseY);
        if (keptFrom != menu.status().quotas()) {
            keptFrom = menu.status().quotas();
            kept = keptFrom.stream().map(quota -> quota.item().id()).collect(Collectors.toSet());
        }
        int visible = Math.min(rows * COLUMNS, shown.size() - scroll * COLUMNS);
        // Em camadas, cada uma em um desenho só: fundos, itens, marcas e números.
        graphics.drawManaged(() -> {
            for (int i = 0; i < visible; i++) {
                Change change = changed.get(shown.get(scroll * COLUMNS + i).id);
                if (change != null) {
                    int alpha = 0x90 * Math.max(0, change.until - ticks) / FLASH;
                    graphics.fill(cellX(i), cellY(i), cellX(i) + 16, cellY(i) + 16, alpha << 24 | (change.up ? 0x3FD07A : 0xE0508A));
                }
            }
        });
        for (int i = 0; i < visible; i++) {
            ItemStack stack = shown.get(scroll * COLUMNS + i).entry.stack();
            graphics.renderItem(stack, cellX(i), cellY(i));
            if (stack.isBarVisible()) {
                graphics.renderItemDecorations(font, stack, cellX(i), cellY(i), "");
            }
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.drawManaged(() -> {
            for (int i = 0; i < visible; i++) {
                marks(graphics, shown.get(scroll * COLUMNS + i), cellX(i), cellY(i));
            }
        });
        graphics.pose().translate(0, 0, 10);
        graphics.drawManaged(() -> {
            for (int i = 0; i < visible; i++) {
                long amount = shown.get(scroll * COLUMNS + i).entry.count();
                if (amount > 0) {
                    boolean liquid = LiquidItem.is(shown.get(scroll * COLUMNS + i).entry.stack());
                    String count = liquid ? buckets(amount) : brief(amount);
                    graphics.pose().pushPose();
                    graphics.pose().translate(cellX(i) + 16, cellY(i) + 16, 0);
                    float size = count.length() > 3 ? 0.62F : 0.75F;
                    graphics.pose().scale(size, size, 1);
                    graphics.drawString(font, count, -font.width(count), -8, liquid ? WATER : 0xFFFFFFFF, true);
                    graphics.pose().popPose();
                }
            }
        });
        graphics.pose().popPose();
        int over = hovered == null ? -1 : shown.indexOf(hovered) - scroll * COLUMNS;
        if (over >= 0) {
            graphics.fill(cellX(over), cellY(over), cellX(over) + 16, cellY(over) + 16, 250, 0x60FFFFFF);
        }
        if (shown.isEmpty()) {
            Packets.Status status = menu.status();
            Component why = text(status.state() == TerminalMenu.NO_ARCHIVE ? "no_archive" : status.state() == TerminalMenu.NO_POWER ? "no_power"
                    : menu.entries().isEmpty() ? status.capacity() == 0 ? "no_crystal" : "empty" : tab == Tab.FAVORITES && lastSearch.isEmpty() ? "no_favorites" : "nothing");
            int cx = leftPos + TerminalMenu.GRID_X + COLUMNS * CELL / 2;
            int cy = topPos + TerminalMenu.GRID_Y + rows * CELL / 2;
            int half = font.width(why) / 2 + 6;
            graphics.fill(cx - half, cy - 8, cx + half, cy + 8, 0xF0151030);
            graphics.drawCenteredString(font, why, cx, cy - 4, status.state() == TerminalMenu.READY ? MUTED : RED);
        }
    }

    private int cellX(int index) {
        return leftPos + TerminalMenu.GRID_X + index % COLUMNS * CELL;
    }

    private int cellY(int index) {
        return topPos + TerminalMenu.GRID_Y + index / COLUMNS * CELL;
    }

    private void marks(GuiGraphics graphics, Row row, int x, int y) {
        if (row.entry.count() == 0) {
            // Não tem, mas a rede sabe fazer.
            graphics.fill(x, y, x + 16, y + 16, 0x70100B24);
        }
        if (row.entry.craftable()) {
            plus(graphics, x + 1, y + 1, CYAN);
        }
        if (row.variants > 0) {
            // Cantos de uma pilha de cartas: há mais de um aqui dentro.
            graphics.fill(x, y, x + 6, y + 1, MAGENTA);
            graphics.fill(x, y, x + 1, y + 6, MAGENTA);
            graphics.fill(x + 2, y + 2, x + 6, y + 3, CYAN);
            graphics.fill(x + 2, y + 2, x + 3, y + 6, CYAN);
        }
        if (row.favorite) {
            StarScreen.diamond(graphics, x + 14, y + 2, 3, 0xFF3A1D12);
            StarScreen.diamond(graphics, x + 14, y + 2, 2, 0xFFFFD566);
        }
        if (kept.contains(row.id)) {
            graphics.fill(x, y + 15, x + 16, y + 16, 0xFFFFD566);
        }
    }

    private static void plus(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x, y, x + 5, y + 5, 0xFF0B0819);
        graphics.fill(x, y + 2, x + 5, y + 3, color);
        graphics.fill(x + 2, y, x + 3, y + 5, color);
    }

    /** Ocupação da rede, na sobra ao lado do inventário. */
    private void footer(GuiGraphics graphics) {
        Packets.Status status = menu.status();
        int h = 74;
        int x = leftPos + 207;
        int y = topPos + menu.inventoryY();
        double full = status.capacity() == 0 ? 0 : status.used() / (double) status.capacity();
        graphics.fill(x, y, x + 12, y + h, LINE);
        graphics.fill(x + 1, y + 1, x + 11, y + h - 1, DARK);
        int top = y + h - 1 - (int) Math.round((h - 2) * full);
        graphics.fillGradient(x + 1, top, x + 11, y + h - 1, full >= 0.9 ? RED : MAGENTA, 0xFF7D3BD0);
        for (int i = 1; i < 4; i++) {
            graphics.fill(x + 1, y + h * i / 4, x + 4, y + h * i / 4 + 1, LINE);
        }
        // Luz da rede: verde ligada, vermelha parada.
        StarScreen.diamond(graphics, leftPos + 18, topPos + menu.inventoryY() + 66, 5, DARK);
        StarScreen.diamond(graphics, leftPos + 18, topPos + menu.inventoryY() + 66, 3, status.state() == TerminalMenu.READY ? GREEN : RED);
    }

    private void tab(GuiGraphics graphics, int index, int mouseX, int mouseY) {
        boolean on = Tab.values()[index] == tab;
        int x = leftPos - SIDE - (on ? 3 : 1);
        int y = topPos + sideY(index);
        graphics.fill(x, y, leftPos, y + SIDE, on ? CYAN : overTab(index, mouseX, mouseY) ? 0xFFFFFFFF : GOLD_DARK);
        graphics.fill(x + 1, y + 1, leftPos, y + SIDE - 1, on ? 0xFF241C4C : 0xFF15102E);
        graphics.renderItem(new ItemStack(Tab.values()[index].icon.get()), x + 2, y + 2);
    }

    private void tool(GuiGraphics graphics, Tool tool, int mouseX, int mouseY) {
        int x = leftPos + imageWidth + 3;
        int y = topPos + sideY(tool.ordinal());
        int busy = tool == Tool.JOBS ? menu.status().jobs().size() : tool == Tool.STOCK ? menu.status().quotas().size() : 0;
        boolean on = tool == Tool.CRAFTABLE && onlyCraftable || tool == Tool.GROUP && grouped || busy > 0;
        graphics.fill(x, y, x + SIDE, y + SIDE, overTool(tool.ordinal(), mouseX, mouseY) ? 0xFFFFFFFF : on ? CYAN : GOLD_DARK);
        graphics.fill(x + 1, y + 1, x + SIDE - 1, y + SIDE - 1, on ? 0xFF14505A : 0xFF1F1840);
        int color = on ? CYAN : 0xFFF0BD4E;
        for (int j = 0; j < tool.icon.length; j++) {
            for (int i = 0; i < tool.icon[j].length(); i++) {
                if (tool.icon[j].charAt(i) == 'X') {
                    graphics.fill(x + 5 + i, y + 5 + j, x + 6 + i, y + 6 + j, color);
                }
            }
        }
        String badge = tool == Tool.SORT ? switch (sort) { case COUNT -> ""; case NAME -> "A"; case MOD -> "@"; } : busy == 0 ? "" : String.valueOf(busy);
        if (!badge.isEmpty()) {
            int w = font.width(badge) + 2;
            graphics.fill(x + SIDE - w, y + SIDE - 9, x + SIDE + 1, y + SIDE + 1, tool == Tool.SORT ? 0xFF1F1840 : 0xFFB0206A);
            graphics.drawString(font, badge, x + SIDE - w + 2, y + SIDE - 8, 0xFFFFFFFF, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, window == Window.NONE ? mouseX : -1, window == Window.NONE ? mouseY : -1, partialTick);
        if (window != Window.NONE) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            window(graphics, mouseX, mouseY, partialTick);
            graphics.pose().popPose();
        } else {
            tips(graphics, mouseX, mouseY);
        }
        if (note != null && ticks < noteUntil) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 600);
            int w = Math.min(imageWidth - 16, font.width(note.text()) + 14);
            int x = leftPos + (imageWidth - w) / 2;
            int y = topPos + TerminalMenu.GRID_Y + rows * CELL - 20;
            graphics.fill(x, y, x + w, y + 16, note.good() ? CYAN : RED);
            graphics.fill(x + 1, y + 1, x + w - 1, y + 15, 0xF0151030);
            graphics.drawString(font, font.plainSubstrByWidth(note.text().getString(), w - 8), x + 7, y + 4, note.good() ? CYAN : RED, false);
            graphics.pose().popPose();
        }
    }

    private void tips(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int i = 0; i < Tab.values().length; i++) {
            if (overTab(i, mouseX, mouseY)) {
                graphics.renderTooltip(font, text(Tab.values()[i].key()), mouseX, mouseY);
            }
        }
        for (Tool tool : Tool.values()) {
            if (overTool(tool.ordinal(), mouseX, mouseY)) {
                List<Component> lines = new ArrayList<>();
                switch (tool) {
                    case SORT -> lines.add(text("sort", text("sort." + sort.name().toLowerCase(Locale.ROOT))));
                    case CRAFTABLE -> lines.add(text("only_craftable"));
                    case GROUP -> lines.add(text(grouped ? "group.on" : "group.off"));
                    case JOBS -> lines.add(text("jobs"));
                    case STOCK -> lines.add(text("stock"));
                    default -> {
                        lines.add(text("store"));
                        lines.add(text("store.shift").copy().withStyle(ChatFormatting.GRAY));
                    }
                }
                graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            }
        }
        if (menu.crafting() && over(BENCH_X, menu.craftY() + 8, BENCH_W, 14, mouseX, mouseY)) {
            graphics.renderTooltip(font, font.split(text("teach.tip"), 170), mouseX, mouseY);
        }
        if (opened != null && overBack(mouseX, mouseY)) {
            graphics.renderTooltip(font, text("group.back"), mouseX, mouseY);
        }
        Row row = rowAt(mouseX, mouseY);
        if (row != null && row.variants > 0) {
            graphics.renderComponentTooltip(font, List.of(row.entry.stack().getHoverName(), text("count", String.format("%,d", row.entry.count())).copy().withStyle(ChatFormatting.AQUA),
                    text("group.variants", row.variants).copy().withStyle(ChatFormatting.LIGHT_PURPLE), text("group.open").copy().withStyle(ChatFormatting.DARK_AQUA)), mouseX, mouseY);
        } else if (row != null && menu.getCarried().isEmpty()) {
            Entry entry = row.entry;
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, entry.stack()));
            lines.add(text("count", exact(entry.stack(), entry.count())).copy().withStyle(ChatFormatting.AQUA));
            menu.status().quotas().stream().filter(quota -> quota.item().id() == row.id).findFirst()
                    .ifPresent(quota -> lines.add(text("kept", exact(entry.stack(), quota.amount())).copy().withStyle(ChatFormatting.GOLD)));
            if (LiquidItem.is(entry.stack()) && entry.count() > 0) {
                lines.add(text("liquid.take").copy().withStyle(ChatFormatting.DARK_AQUA));
            }
            if (entry.trimmed()) {
                lines.add(text("trimmed").copy().withStyle(ChatFormatting.YELLOW));
            }
            if (entry.craftable()) {
                lines.add(text(entry.count() == 0 ? "click_craft" : "middle_craft").copy().withStyle(ChatFormatting.DARK_AQUA));
            }
            lines.add(text(row.favorite ? "unfavorite" : "favorite").copy().withStyle(ChatFormatting.DARK_GRAY));
            graphics.renderTooltip(font, lines, entry.stack().getTooltipImage(), entry.stack(), mouseX, mouseY);
        } else if (!menu.getCarried().isEmpty() && overGrid(mouseX, mouseY)) {
            boolean fill = fills(row);
            boolean pour = pours();
            if (fill || pour) {
                List<Component> lines = new ArrayList<>();
                if (fill) {
                    lines.add(text("liquid.fill", row.entry.stack().getHoverName()));
                }
                if (pour) {
                    lines.add(text("liquid.pour"));
                }
                graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            }
        } else if (over(207, menu.inventoryY(), 12, 74, mouseX, mouseY)) {
            graphics.renderTooltip(font, text("usage", String.format("%,d", menu.status().used()), String.format("%,d", menu.status().capacity())), mouseX, mouseY);
        }
    }

    /** O que está na mão cabe mais deste líquido? */
    private boolean fills(Row row) {
        if (row == null || !LiquidItem.is(row.entry.stack()) || row.entry.count() == 0) {
            return false;
        }
        FluidStack fluid = LiquidItem.fluid(row.entry.stack()).copyWithAmount((int) Math.min(row.entry.count(), Integer.MAX_VALUE));
        return FluidUtil.getFluidHandler(menu.getCarried().copyWithCount(1)).map(tank -> tank.fill(fluid, IFluidHandler.FluidAction.SIMULATE) > 0).orElse(false);
    }

    private boolean pours() {
        return !LiquidItem.is(menu.getCarried()) && FluidUtil.getFluidContained(menu.getCarried()).isPresent();
    }

    // ---------------------------------------------------------------- janelas

    private int panelH() {
        return imageHeight - PY - 6;
    }

    private void open(Window window) {
        this.window = window;
        windowScroll = 0;
        stepScroll = 0;
        picked = 0;
        before = null;
        amount.setVisible(window == Window.CRAFT);
        search.setFocused(false);
        amount.setFocused(window == Window.CRAFT);
        setFocused(window == Window.CRAFT ? amount : null);
    }

    private void craft(int id, ItemStack stack, long count) {
        wanted = stack;
        wantedId = id;
        open(Window.CRAFT);
        menu.forgetPlan();
        askedMost = false;
        amount.setValue(String.valueOf(count));
        amount.moveCursorToEnd(false);
        amount.setHighlightPos(0);
        asking = 0;
        click();
    }

    private void window(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xD0080512);
        StarScreen.frame(graphics, leftPos + PX, topPos + PY, PW, panelH());
        String title = text(window == Window.CRAFT ? "crafting" : window == Window.JOBS ? "jobs" : "stock").getString();
        graphics.drawString(font, title, leftPos + PX + 8, topPos + PY + 4, GOLD, false);
        button(graphics, PX + PW - 15, PY + 2, 11, 11, Component.literal("x"), false, GOLD, mouseX, mouseY);
        switch (window) {
            case CRAFT -> order(graphics, mouseX, mouseY, partialTick);
            case JOBS -> jobs(graphics, mouseX, mouseY);
            case STOCK -> stock(graphics, mouseX, mouseY);
            default -> {}
        }
        boolean orders = window == Window.JOBS;
        List<Integer> levels = orders ? menu.status().jobs().stream().map(job -> job.pace().level()).toList()
                : window == Window.STOCK ? menu.status().quotas().stream().map(Packets.Quota::level).toList() : List.of();
        for (int i = 0; i < (orders ? jobRows() : stockRows()) && windowScroll + i < levels.size(); i++) {
            if (over(LEVEL_X, PY + 24 + i * JOB_H, 12, 12, mouseX, mouseY)) {
                levelTip(graphics, levels.get(windowScroll + i), mouseX, mouseY);
            }
        }
    }

    // O pedido -------------------------------------------------------

    private static final int[] STEPS = {-1, 1, 16, 64, 1000};
    /** Em mB: os botões contam baldes. */
    private static final int[] LIQUID_STEPS = {-1000, 1000, 4000, 16_000, 64_000};
    private static final int[] STEP_X = {63, 78, 93, 118, 143};
    private static final int[] STEP_W = {13, 13, 23, 23, 23};
    private static final int MOST_X = 170;
    private static final int MOST_W = 36;
    private static final int LIST_Y = PY + 60;

    private int[] steps() {
        return LiquidItem.is(wanted) ? LIQUID_STEPS : STEPS;
    }

    private long most() {
        return LiquidItem.is(wanted) ? CraftPlan.MAX_AMOUNT * 1000 : CraftPlan.MAX_AMOUNT;
    }

    private int planLines() {
        return (panelH() - 60 - 26) / LINE_H;
    }

    private int footY() {
        return PY + panelH() - 21;
    }

    private long kept(int id) {
        return menu.status().quotas().stream().filter(quota -> quota.item().id() == id).mapToLong(Packets.Quota::amount).findFirst().orElse(0);
    }

    /** A conta na tela é a do número que está escrito? */
    private boolean fresh() {
        return menu.plan() != null && asking < 0 && !askedMost && menu.plan().amount() == typed();
    }

    private void order(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = leftPos + PX + 8;
        int y = topPos + PY;
        graphics.renderItem(wanted, x, y + 19);
        graphics.drawString(font, font.plainSubstrByWidth(wanted.getHoverName().getString(), PW - 40), x + 22, y + 19, TEXT, false);
        Entry entry = menu.entries().get(wantedId);
        graphics.drawString(font, text("count", exact(wanted, entry == null ? 0 : entry.count())), x + 22, y + 29, MUTED, false);
        amount.render(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < STEPS.length; i++) {
            button(graphics, PX + STEP_X[i], PY + 40, STEP_W[i], 14, Component.literal(i == 0 ? "-" : i == 1 ? "+" : "+" + (LiquidItem.is(wanted) ? buckets(steps()[i]) : brief(STEPS[i]))), false, GOLD, mouseX, mouseY);
        }
        button(graphics, PX + MOST_X, PY + 40, MOST_W, 14, text("most"), true, MAGENTA, mouseX, mouseY);
        Packets.Plan plan = menu.plan();
        int lines = planLines();
        if (plan != null) {
            for (int i = 0; i < lines && windowScroll + i < plan.lines().size(); i++) {
                planLine(graphics, plan.lines().get(windowScroll + i), x, topPos + LIST_Y + i * LINE_H);
            }
            more(graphics, plan.lines().size(), lines, windowScroll, LIST_Y, lines * LINE_H - 2);
        }
        boolean fresh = fresh();
        if (!fresh) {
            graphics.fill(x - 4, topPos + LIST_Y - 1, x + PW - 10, topPos + LIST_Y + lines * LINE_H, 0x80151030);
        }
        long kept = kept(wantedId);
        boolean stop = kept > 0 && kept == typed();
        button(graphics, PX + 8, footY(), 98, 15, stop ? text("keep.stop") : text("keep", brief(wanted, typed())), stop, GOLD, mouseX, mouseY);
        button(graphics, PX + 110, footY(), 96, 15, !fresh ? text("counting") : text(plan.possible() ? "start" : "cannot"), fresh && plan.possible(), CYAN, mouseX, mouseY);
    }

    private void planLine(GuiGraphics graphics, Packets.PlanLine line, int x, int y) {
        boolean missing = line.missing() > 0;
        int w = PW - 20;
        graphics.fill(x - 2, y, x + w, y + LINE_H - 1, missing ? 0x60701830 : 0x90100B24);
        graphics.fill(x - 2, y, x, y + LINE_H - 1, missing ? RED : line.made() > 0 ? CYAN : GREEN);
        small(graphics, line.stack(), x + 3, y + 1);
        String what = missing ? text("plan.missing", brief(line.stack(), line.missing())).getString()
                : (line.used() > 0 ? text("plan.used", brief(line.stack(), line.used())).getString() : "") + (line.used() > 0 && line.made() > 0 ? ", " : "")
                + (line.made() > 0 ? text("plan.made", brief(line.stack(), line.made())).getString() : "");
        what = font.plainSubstrByWidth(what, 100);
        graphics.drawString(font, font.plainSubstrByWidth(line.stack().getHoverName().getString(), w - 28 - font.width(what)), x + 19, y + 4, TEXT, false);
        graphics.drawString(font, what, x + w - 4 - font.width(what), y + 4, missing ? RED : line.made() > 0 ? CYAN : GREEN, false);
    }

    // O que está sendo feito ------------------------------------------

    private int jobRows() {
        return Mth.clamp(menu.status().jobs().size(), 1, Math.max(2, (panelH() - 24) / 2 / JOB_H));
    }

    private int stepsY() {
        return PY + 20 + jobRows() * JOB_H + 14;
    }

    private int stepRows() {
        return (PY + panelH() - 6 - stepsY()) / 14;
    }

    private void jobs(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Packets.Job> jobs = menu.status().jobs();
        int x = leftPos + PX + 8;
        if (jobs.isEmpty()) {
            graphics.drawCenteredString(font, text("no_jobs"), leftPos + PX + PW / 2, topPos + PY + panelH() / 2, MUTED);
            return;
        }
        int rows = jobRows();
        for (int i = 0; before != null && i < jobs.size(); i++) {
            if (!before.contains(jobs.get(i).id())) {
                before = null;
                picked = i;
                windowScroll = Math.max(0, i - rows + 1);
            }
        }
        picked = Mth.clamp(picked, 0, jobs.size() - 1);
        windowScroll = Mth.clamp(windowScroll, 0, Math.max(0, jobs.size() - rows));
        for (int i = 0; i < rows && windowScroll + i < jobs.size(); i++) {
            Packets.Job job = jobs.get(windowScroll + i);
            int y = PY + 20 + i * JOB_H;
            boolean on = windowScroll + i == picked;
            graphics.fill(x - 2, topPos + y, x + PW - 22, topPos + y + JOB_H - 2, on ? 0xFF2D3A78 : over(PX + 6, y, PW - 24, JOB_H - 2, mouseX, mouseY) ? 0xFF241C4C : 0x90100B24);
            graphics.renderItem(job.stack(), x, topPos + y + 2);
            String left = job.pace().eta() < 0 ? "..." : time(job.pace().eta());
            String name = brief(job.stack(), job.amount()) + (LiquidItem.is(job.stack()) ? " " : "x ") + job.stack().getHoverName().getString();
            if (job.pace().auto()) {
                graphics.fill(x + 16, topPos + y + 3, x + 18, topPos + y + 17, 0xFFFFD566);
            }
            graphics.drawString(font, font.plainSubstrByWidth(name, PW - 90 - font.width(left)), x + 22, topPos + y + 2, TEXT, false);
            graphics.drawString(font, left, x + PW - 56 - font.width(left), topPos + y + 2, MUTED, false);
            bar(graphics, PX + 30, y + 12, PW - 86, job.pace().progress() / 1000.0, CYAN);
            level(graphics, y + 4, job.pace().level(), mouseX, mouseY);
            button(graphics, PX + PW - 28, y + 4, 12, 12, Component.literal("x"), false, RED, mouseX, mouseY);
        }
        more(graphics, jobs.size(), rows, windowScroll, PY + 20, rows * JOB_H - 2);
        Packets.Job job = jobs.get(picked);
        int sy = stepsY();
        graphics.drawString(font, text("steps", String.format(Locale.ROOT, "%d", job.pace().progress() / 10)), x, topPos + sy - 11, GOLD, false);
        int lines = stepRows();
        stepScroll = Mth.clamp(stepScroll, 0, Math.max(0, job.steps().size() - lines));
        for (int i = 0; i < lines && stepScroll + i < job.steps().size(); i++) {
            Packets.Step step = job.steps().get(stepScroll + i);
            CraftJob.State state = CraftJob.State.values()[step.state()];
            int color = switch (state) { case DONE -> GREEN; case WORKING -> CYAN; case WAITING -> MUTED; case BUSY -> 0xFFFFD566; case NO_MAKER -> RED; };
            int y = topPos + sy + i * 14;
            graphics.fill(x - 2, y, x + PW - 18, y + 13, 0x90100B24);
            graphics.fill(x - 2, y + 12, x - 2 + (int) ((PW - 16) * step.done() / Math.max(1, step.total())), y + 13, color);
            small(graphics, step.stack(), x, y);
            String what = state == CraftJob.State.DONE || state == CraftJob.State.WORKING ? brief(step.stack(), step.done()) + " / " + brief(step.stack(), step.total()) : text("state." + state.name().toLowerCase(Locale.ROOT)).getString();
            graphics.drawString(font, font.plainSubstrByWidth(step.stack().getHoverName().getString(), PW - 44 - font.width(what)), x + 15, y + 3, TEXT, false);
            graphics.drawString(font, what, x + PW - 22 - font.width(what), y + 3, color, false);
        }
        more(graphics, job.steps().size(), lines, stepScroll, sy, lines * 14 - 1);
    }

    /** O botão da urgência: seta para cima, traço ou seta para baixo. */
    private void level(GuiGraphics graphics, int y, int level, int mouseX, int mouseY) {
        int color = level > 0 ? 0xFFFFD566 : level < 0 ? 0xFF7FA0FF : MUTED;
        button(graphics, LEVEL_X, y, 12, 12, Component.empty(), level != 0, color, mouseX, mouseY);
        int x = leftPos + LEVEL_X;
        int top = topPos + y;
        if (level == 0) {
            graphics.fill(x + 3, top + 5, x + 9, top + 7, color);
            return;
        }
        for (int i = 0; i < 3; i++) {
            int row = level > 0 ? top + 3 + i : top + 8 - i;
            graphics.fill(x + 5 - i, row, x + 7 + i, row + 1, color);
        }
        graphics.fill(x + 5, level > 0 ? top + 6 : top + 3, x + 7, level > 0 ? top + 9 : top + 6, color);
    }

    private void levelTip(GuiGraphics graphics, int level, int mouseX, int mouseY) {
        graphics.renderComponentTooltip(font, List.of(text("level", text("level." + (level > 0 ? "high" : level < 0 ? "low" : "normal"))),
                text("level.tip").copy().withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
    }

    private static String time(int seconds) {
        return seconds >= 3600 ? seconds / 3600 + "h " + seconds % 3600 / 60 + "min" : seconds >= 60 ? seconds / 60 + "min " + seconds % 60 + "s" : seconds + "s";
    }

    // O estoque mínimo -------------------------------------------------

    private int stockRows() {
        return (panelH() - 26) / JOB_H;
    }

    private void stock(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Packets.Quota> quotas = menu.status().quotas();
        int x = leftPos + PX + 8;
        if (quotas.isEmpty()) {
            var lines = font.split(text("no_stock"), PW - 40);
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawCenteredString(font, lines.get(i), leftPos + PX + PW / 2, topPos + PY + panelH() / 2 - lines.size() * 5 + i * 11, MUTED);
            }
            return;
        }
        int rows = stockRows();
        windowScroll = Mth.clamp(windowScroll, 0, Math.max(0, quotas.size() - rows));
        for (int i = 0; i < rows && windowScroll + i < quotas.size(); i++) {
            Packets.Quota quota = quotas.get(windowScroll + i);
            int y = PY + 20 + i * JOB_H;
            long have = quota.have();
            boolean full = have >= quota.amount();
            graphics.fill(x - 2, topPos + y, x + PW - 22, topPos + y + JOB_H - 2, over(PX + 6, y, PW - 24, JOB_H - 2, mouseX, mouseY) ? 0xFF241C4C : 0x90100B24);
            graphics.renderItem(quota.stack(), x, topPos + y + 2);
            String count = brief(quota.stack(), have) + " / " + brief(quota.stack(), quota.amount());
            graphics.drawString(font, font.plainSubstrByWidth(quota.stack().getHoverName().getString(), PW - 90 - font.width(count)), x + 22, topPos + y + 2, TEXT, false);
            graphics.drawString(font, count, x + PW - 56 - font.width(count), topPos + y + 2, full ? GREEN : 0xFFFFD566, false);
            bar(graphics, PX + 30, y + 12, PW - 86, have / (double) quota.amount(), full ? GREEN : 0xFFFFD566);
            level(graphics, y + 4, quota.level(), mouseX, mouseY);
            button(graphics, PX + PW - 28, y + 4, 12, 12, Component.literal("x"), false, RED, mouseX, mouseY);
        }
        more(graphics, quotas.size(), rows, windowScroll, PY + 20, rows * JOB_H - 2);
    }

    private void small(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(0.75F, 0.75F, 1);
        graphics.renderItem(stack, 0, 0);
        graphics.pose().popPose();
    }

    /** Marca que há mais linhas para rolar. */
    private void more(GuiGraphics graphics, int total, int lines, int from, int y, int h) {
        if (total > lines) {
            int x = leftPos + PX + PW - 6;
            graphics.fill(x, topPos + y, x + 3, topPos + y + h, DARK);
            graphics.fill(x, topPos + y + h * from / total, x + 3, topPos + y + h * Math.min(total, from + lines) / total, GOLD);
        }
    }

    // ---------------------------------------------------------------- entrada

    private void send(int action, int item, long value) {
        PacketDistributor.sendToServer(new Packets.Act(menu.containerId, action, item, value));
    }

    private long typed() {
        return amount.getValue().isEmpty() ? 0 : Math.min(most(), Long.parseLong(amount.getValue()));
    }

    private void start() {
        if (fresh() && menu.plan().possible()) {
            send(TerminalMenu.START, wantedId, typed());
            menu.forgetPlan();
            // Já mostra o pedido andando.
            open(Window.JOBS);
            before = menu.status().jobs().stream().map(Packets.Job::id).collect(Collectors.toSet());
            click();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (window != Window.NONE) {
            return button != 0 || windowClicked(mouseX, mouseY);
        }
        if (opened != null && overBack(mouseX, mouseY)) {
            openGroup(null);
            return true;
        }
        for (int i = 0; i < Tab.values().length; i++) {
            if (overTab(i, mouseX, mouseY)) {
                opened = null;
                tab = Tab.values()[i];
                scroll = 0;
                refresh();
                click();
                return true;
            }
        }
        for (Tool tool : Tool.values()) {
            if (overTool(tool.ordinal(), mouseX, mouseY)) {
                switch (tool) {
                    case SORT -> sort = Sort.values()[(sort.ordinal() + 1) % Sort.values().length];
                    case CRAFTABLE -> onlyCraftable = !onlyCraftable;
                    case GROUP -> {
                        grouped = !grouped;
                        opened = null;
                    }
                    case JOBS -> open(Window.JOBS);
                    case STOCK -> open(Window.STOCK);
                    default -> send(TerminalMenu.STORE, 0, hasShiftDown() ? 1 : 0);
                }
                refresh();
                click();
                return true;
            }
        }
        if (menu.crafting() && button == 0) {
            boolean teach = over(BENCH_X, menu.craftY() + 8, BENCH_W, 14, mouseX, mouseY);
            if (teach || over(BENCH_X, menu.craftY() + 28, BENCH_W, 14, mouseX, mouseY)) {
                send(teach ? TerminalMenu.TEACH : TerminalMenu.CLEAR_GRID, 0, 0);
                click();
                return true;
            }
        }
        if (over(SCROLL_X, TerminalMenu.GRID_Y, 10, rows * CELL, mouseX, mouseY)) {
            dragging = true;
            drag(mouseY);
            return true;
        }
        if (overClear(mouseX, mouseY) || search.isMouseOver(mouseX, mouseY) && button == 1) {
            search.setValue("");
        }
        if (overGrid(mouseX, mouseY)) {
            search.setFocused(false);
            setFocused(null);
            Row row = rowAt(mouseX, mouseY);
            if (!menu.getCarried().isEmpty()) {
                if (button == 0 && fills(row)) {
                    send(TerminalMenu.FILL, row.id, 0);
                } else if (button == 1 && pours()) {
                    send(TerminalMenu.POUR, 0, 0);
                } else {
                    send(TerminalMenu.PUT, 0, button == 1 ? 1 : 0);
                }
            } else if (row != null && row.variants > 0) {
                openGroup(row.entry.stack().getItem());
            } else if (row != null) {
                Entry entry = row.entry;
                if (entry.craftable() && (button == 2 || entry.count() == 0)) {
                    craft(entry.id(), entry.stack(), LiquidItem.is(entry.stack()) ? 1000 : 1);
                } else if (hasShiftDown()) {
                    send(TerminalMenu.TAKE_TO_INVENTORY, entry.id(), 0);
                } else {
                    send(TerminalMenu.TAKE, entry.id(), button == 1 ? 1 : 0);
                }
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean windowClicked(double mouseX, double mouseY) {
        if (over(PX + PW - 15, PY + 2, 11, 11, mouseX, mouseY) || !over(PX, PY, PW, panelH(), mouseX, mouseY)) {
            open(Window.NONE);
            click();
            return true;
        }
        switch (window) {
            case CRAFT -> orderClicked(mouseX, mouseY);
            case JOBS -> {
                List<Packets.Job> jobs = menu.status().jobs();
                for (int i = 0; i < jobRows() && windowScroll + i < jobs.size(); i++) {
                    int y = PY + 20 + i * JOB_H;
                    if (over(PX + PW - 28, y + 4, 12, 12, mouseX, mouseY)) {
                        send(TerminalMenu.CANCEL, jobs.get(windowScroll + i).goal().id(), jobs.get(windowScroll + i).id());
                        click();
                    } else if (over(LEVEL_X, y + 4, 12, 12, mouseX, mouseY)) {
                        send(TerminalMenu.LEVEL, jobs.get(windowScroll + i).goal().id(), jobs.get(windowScroll + i).id());
                        click();
                    } else if (over(PX + 6, y, PW - 24, JOB_H - 2, mouseX, mouseY)) {
                        picked = windowScroll + i;
                        stepScroll = 0;
                        click();
                    }
                }
            }
            case STOCK -> {
                List<Packets.Quota> quotas = menu.status().quotas();
                for (int i = 0; i < stockRows() && windowScroll + i < quotas.size(); i++) {
                    Packets.Quota quota = quotas.get(windowScroll + i);
                    int y = PY + 20 + i * JOB_H;
                    if (over(PX + PW - 28, y + 4, 12, 12, mouseX, mouseY)) {
                        send(TerminalMenu.QUOTA, quota.item().id(), 0);
                        click();
                    } else if (over(LEVEL_X, y + 4, 12, 12, mouseX, mouseY)) {
                        send(TerminalMenu.LEVEL, quota.item().id(), 0);
                        click();
                    } else if (over(PX + 6, y, PW - 24, JOB_H - 2, mouseX, mouseY)) {
                        craft(quota.item().id(), quota.stack(), quota.amount());
                        return true;
                    }
                }
            }
            default -> {}
        }
        return true;
    }

    private void orderClicked(double mouseX, double mouseY) {
        for (int i = 0; i < STEPS.length; i++) {
            if (over(PX + STEP_X[i], PY + 40, STEP_W[i], 14, mouseX, mouseY)) {
                // O 1 inicial é só um palpite: +64 sobre ele dá 64, e não 65.
                long before = typed() == steps()[1] && steps()[i] > steps()[1] ? 0 : typed();
                amount.setValue(String.valueOf(Math.clamp(before + steps()[i], 1, most())));
                click();
                return;
            }
        }
        if (over(PX + MOST_X, PY + 40, MOST_W, 14, mouseX, mouseY)) {
            menu.forgetPlan();
            askedMost = true;
            asking = -1;
            send(TerminalMenu.MOST, wantedId, 0);
            click();
        } else if (over(PX + 8, footY(), 98, 15, mouseX, mouseY)) {
            if (typed() > 0) {
                send(TerminalMenu.QUOTA, wantedId, kept(wantedId) == typed() ? 0 : typed());
                click();
            }
        } else if (over(PX + 110, footY(), 96, 15, mouseX, mouseY)) {
            start();
        } else {
            amount.mouseClicked(mouseX, mouseY, 0);
        }
    }

    private void drag(double mouseY) {
        int track = rows * CELL - 2;
        int size = thumb(track);
        scroll = (int) Math.round(Mth.clamp((mouseY - topPos - TerminalMenu.GRID_Y - size / 2.0) / Math.max(1, track - size), 0, 1) * maxScroll());
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging) {
            drag(mouseY);
            return true;
        }
        return window != Window.NONE || super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        // Soltar em cima da lista ou de uma aba não pode virar "jogar o item no chão".
        boolean side = sideAreas().stream().anyMatch(area -> area.contains((int) mouseX, (int) mouseY));
        return window != Window.NONE || side || overGrid(mouseX, mouseY) || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        int by = (int) Math.signum(dy);
        if (window == Window.CRAFT) {
            if (amount.isMouseOver(mouseX, mouseY)) {
                amount.setValue(String.valueOf(Math.clamp(typed() + by * (hasShiftDown() ? 64L : 1) * steps()[1], 1, most())));
            } else {
                int total = menu.plan() == null ? 0 : menu.plan().lines().size();
                windowScroll = Mth.clamp(windowScroll - by, 0, Math.max(0, total - planLines()));
            }
            return true;
        }
        if (window != Window.NONE) {
            // Os limites são conferidos ao desenhar.
            if (window == Window.JOBS && mouseY >= topPos + stepsY() - 12) {
                stepScroll -= by;
            } else {
                windowScroll -= by;
            }
            return true;
        }
        Row row = rowAt(mouseX, mouseY);
        if (hasShiftDown() && overGrid(mouseX, mouseY)) {
            // Shift e a roda: um por vez, para a mão ou de volta.
            if (by > 0 && !menu.getCarried().isEmpty()) {
                send(TerminalMenu.PUT, 0, 1);
            } else if (by < 0 && row != null && row.variants == 0 && row.entry.count() > 0 && !LiquidItem.is(row.entry.stack())) {
                send(TerminalMenu.TAKE, row.id, 2);
            }
            return true;
        }
        if (over(0, 0, imageWidth, TerminalMenu.GRID_Y + rows * CELL, mouseX, mouseY)) {
            scroll = Mth.clamp(scroll - by, 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (window != Window.NONE) {
            if (key == InputConstants.KEY_ESCAPE) {
                open(Window.NONE);
            } else if (window == Window.CRAFT && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)) {
                start();
            } else if (window == Window.CRAFT) {
                amount.keyPressed(key, scan, modifiers);
            } else if (minecraft.options.keyInventory.matches(key, scan)) {
                open(Window.NONE);
            }
            return true;
        }
        if (search.isFocused() && key != InputConstants.KEY_ESCAPE) {
            // Escrevendo, a tecla de fechar o inventário é só uma letra.
            search.keyPressed(key, scan, modifiers);
            return true;
        }
        if (opened != null && (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_BACKSPACE)) {
            openGroup(null);
            return true;
        }
        if (key == InputConstants.KEY_F && hasControlDown()) {
            setFocused(search);
            search.setFocused(true);
            return true;
        }
        if (key == InputConstants.KEY_F) {
            double scale = minecraft.getWindow().getGuiScale();
            ItemStack stack = stackAt(minecraft.mouseHandler.xpos() / scale, minecraft.mouseHandler.ypos() / scale);
            if (!stack.isEmpty()) {
                toggleFavorite(stack);
                return true;
            }
        }
        if (ControllerKey.KEY.matches(key, scan)) {
            // A mesma tecla que abre fecha.
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char letter, int modifiers) {
        if (window != Window.NONE) {
            return window != Window.CRAFT || amount.charTyped(letter, modifiers);
        }
        return super.charTyped(letter, modifiers);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        String name = opened == null ? title.getString() : "< " + opened.getDescription().getString();
        graphics.drawString(font, font.plainSubstrByWidth(name, imageWidth - SEARCH_W - 24), titleLabelX, titleLabelY, opened == null ? GOLD : overBack(mouseX, mouseY) ? 0xFFFFFFFF : CYAN, false);
    }
}

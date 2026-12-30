package br.com.fabricagalactica.client.guide;

import static br.com.fabricagalactica.client.guide.GuideScreen.CYAN;
import static br.com.fabricagalactica.client.guide.GuideScreen.GOLD;
import static br.com.fabricagalactica.client.guide.GuideScreen.GOLD_DARK;
import static br.com.fabricagalactica.client.guide.GuideScreen.LINE;
import static br.com.fabricagalactica.client.guide.GuideScreen.MUTED;
import static br.com.fabricagalactica.client.guide.GuideScreen.SLOT;
import static br.com.fabricagalactica.client.guide.GuideScreen.TEXT;
import static br.com.fabricagalactica.client.guide.GuideScreen.VIOLET;
import static br.com.fabricagalactica.client.guide.GuideScreen.diamond;
import static br.com.fabricagalactica.client.guide.GuideScreen.inside;

import br.com.fabricagalactica.client.ClientConfig;
import br.com.fabricagalactica.client.ItemFx;
import br.com.fabricagalactica.quest.Quest;
import br.com.fabricagalactica.quest.QuestChapter;
import br.com.fabricagalactica.quest.QuestPackets;
import br.com.fabricagalactica.quest.QuestProgress;
import br.com.fabricagalactica.quest.QuestRewards;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** O mapa das missões, no mesmo livro: cada capítulo é uma constelação, e cada missão pronta acende uma estrela. */
public class QuestScreen extends Screen {
    static final String KEY = "gui.fabrica_galactica.quest.";
    /** Metade do lado de uma estrela do mapa. */
    private static final int STAR = 11;
    private static final int TAB = 21;
    private static final int DIM = 0xFF41337A;

    private record Chapter(ResourceLocation id, QuestChapter chapter, Map<ResourceLocation, Quest> quests) {}

    // Reabre onde parou.
    private static ResourceLocation lastChapter;
    private static ResourceLocation lastQuest;

    private final List<Chapter> chapters = chapters();
    private Chapter chapter;
    /** Primeira aba à mostra. */
    private int scroll;
    private ResourceLocation selected;

    private int left;
    private int top;
    private int bookWidth;
    private int bookHeight;
    private int pageWidth;
    private ItemStack hovered = ItemStack.EMPTY;
    private Component hint;
    private long changed;

    public QuestScreen() {
        super(Component.translatable(KEY + "title"));
    }

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new QuestScreen());
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }

    /** Abre em uma missão certa. Usado para conferir o mapa. */
    public static void open(ResourceLocation quest) {
        quests().getOptional(quest).ifPresent(found -> {
            lastChapter = found.chapter();
            lastQuest = quest;
        });
        open();
    }

    private static net.minecraft.core.Registry<Quest> quests() {
        return Minecraft.getInstance().level.registryAccess().registryOrThrow(Quest.KEY);
    }

    /** Em ordem, e só as que têm alguma missão: um datapack pode ter tirado todas. */
    private static List<Chapter> chapters() {
        List<Chapter> chapters = new ArrayList<>();
        Minecraft.getInstance().level.registryAccess().registryOrThrow(QuestChapter.KEY).entrySet()
                .forEach(entry -> chapters.add(new Chapter(entry.getKey().location(), entry.getValue(), new LinkedHashMap<>())));
        chapters.sort(Comparator.comparingInt((Chapter chapter) -> chapter.chapter().order()).thenComparing(Chapter::id));
        quests().entrySet().forEach(entry -> chapters.stream().filter(chapter -> chapter.id().equals(entry.getValue().chapter()))
                .forEach(chapter -> chapter.quests().put(entry.getKey().location(), entry.getValue())));
        chapters.removeIf(chapter -> chapter.quests().isEmpty());
        return chapters;
    }

    /** Recompensas esperando em todos os capítulos. */
    static int waiting() {
        return (int) quests().keySet().stream().filter(Quests.mine::waiting).count();
    }

    static String summary() {
        return quests().keySet().stream().filter(Quests.mine::done).count() + "/" + quests().size();
    }

    /** Marcador na lateral esquerda do livro, com o número de recompensas esperando. */
    static void ribbon(GuiGraphics graphics, Font font, int left, int y, boolean over, ItemStack icon, int count) {
        int x = left - (over ? 24 : 21);
        graphics.fill(x, y, x + 22, y + 19, over ? GOLD : count > 0 ? CYAN : GOLD_DARK);
        graphics.fill(x + 1, y + 1, x + 22, y + 18, over || count > 0 ? 0xFF3A2A70 : 0xFF1F1840);
        graphics.renderItem(icon, x + 4, y + 1);
        badge(graphics, font, x + 1, y, count);
    }

    private static void badge(GuiGraphics graphics, Font font, int cx, int cy, int count) {
        if (count <= 0) {
            return;
        }
        String text = count > 99 ? "99" : String.valueOf(count);
        int half = Math.max(5, font.width(text) / 2 + 3);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 260);
        graphics.fill(cx - half, cy - 5, cx + half, cy + 6, GOLD);
        graphics.fill(cx - half + 1, cy - 4, cx + half - 1, cy + 5, 0xFFB0268C);
        graphics.drawString(font, text, cx - font.width(text) / 2, cy - 3, 0xFFFFFFFF, false);
        graphics.pose().popPose();
    }

    @Override
    protected void init() {
        bookWidth = Mth.clamp(width - 60, 260, 396);
        bookHeight = Mth.clamp(height - 28, 190, 244);
        left = (width - bookWidth) / 2;
        top = (height - bookHeight) / 2;
        pageWidth = bookWidth / 2 - 24;
        changed = Util.getMillis();
        if (chapter == null && !chapters.isEmpty()) {
            chapter = chapters.stream().filter(found -> found.id().equals(lastChapter)).findFirst().orElseGet(this::current);
            select(lastQuest != null && chapter.quests().containsKey(lastQuest) ? lastQuest : next(chapter));
        }
        if (chapter != null) {
            scroll = Mth.clamp(chapters.indexOf(chapter) - shownTabs() / 2, 0, chapters.size() - shownTabs());
        }
    }

    /** O capítulo em que há algo para pegar ou para fazer. */
    private Chapter current() {
        QuestProgress mine = Quests.mine;
        return chapters.stream().filter(found -> found.quests().keySet().stream().anyMatch(mine::waiting)).findFirst()
                .or(() -> chapters.stream().filter(found -> found.quests().entrySet().stream().anyMatch(entry -> !mine.done(entry.getKey()) && mine.open(entry.getValue()))).findFirst())
                .orElse(chapters.getFirst());
    }

    private static ResourceLocation next(Chapter chapter) {
        QuestProgress mine = Quests.mine;
        return chapter.quests().keySet().stream().filter(mine::waiting).findFirst()
                .or(() -> chapter.quests().entrySet().stream().filter(entry -> !mine.done(entry.getKey()) && mine.open(entry.getValue())).map(Map.Entry::getKey).findFirst())
                .orElse(chapter.quests().keySet().iterator().next());
    }

    private void select(ResourceLocation quest) {
        selected = quest;
        lastQuest = quest;
        lastChapter = chapter.id();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fillGradient(0, 0, width, height, 0xA0080518, 0xC0140A30);
        GuideScreen.stars(graphics, 0, 0, width, height, 90, 7);
        GuideScreen.book(graphics, left, top, bookWidth, bookHeight);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        hovered = ItemStack.EMPTY;
        hint = null;
        if (chapter != null) {
            tabs(graphics, mouseX, mouseY);
            ClientConfig.ModLanguageChoice language = LanguageTabs.draw(graphics, font, left, top + 38, mouseX, mouseY);
            if (language != null) {
                hint = language.getTranslatedName();
            }
            map(graphics, mouseX, mouseY);
            details(graphics, mouseX, mouseY);
        }
        boolean over = inside(mouseX, mouseY, left - 24, top + 11, 23, 19);
        ribbon(graphics, font, left, top + 11, over, new ItemStack(ModRegistry.GUIDE_BOOK.get()), 0);
        if (over) {
            hint = Component.translatable("item.fabrica_galactica.guide_book");
        }
        ItemFx.hover(hovered);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        if (!hovered.isEmpty()) {
            graphics.renderTooltip(font, hovered, mouseX, mouseY);
        } else if (hint != null) {
            graphics.renderTooltip(font, hint, mouseX, mouseY);
        }
        graphics.pose().popPose();
    }

    private void tabs(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int i = scroll; i < Math.min(chapters.size(), scroll + shownTabs()); i++) {
            Chapter tab = chapters.get(i);
            int y = tabY(i);
            boolean active = tab == chapter;
            boolean over = inside(mouseX, mouseY, left + bookWidth + 1, y, 23, TAB);
            int x = left + bookWidth + (active || over ? 2 : -1);
            graphics.fill(x, y, x + 24, y + TAB, active ? CYAN : over ? GOLD : GOLD_DARK);
            graphics.fill(x, y + 1, x + 23, y + TAB - 1, active ? 0xFF3A2A70 : 0xFF1F1840);
            graphics.renderItem(new ItemStack(tab.chapter().icon()), x + 3, y + 2);
            badge(graphics, font, x + 22, y + 1, (int) tab.quests().keySet().stream().filter(Quests.mine::waiting).count());
            if (over) {
                hint = Component.translatable(QuestChapter.title(tab.id()));
            }
        }
        if (shownTabs() < chapters.size()) {
            arrow(graphics, false, mouseX, mouseY);
            arrow(graphics, true, mouseX, mouseY);
        }
    }

    /** Setas acima e abaixo das abas, quando nem todas cabem. */
    private void arrow(GuiGraphics graphics, boolean down, int mouseX, int mouseY) {
        boolean can = down ? scroll + shownTabs() < chapters.size() : scroll > 0;
        int x = left + bookWidth + 11;
        int y = arrowY(down);
        // Recompensa esperando em uma aba escondida acende a seta.
        boolean waiting = can && chapters.subList(down ? scroll + shownTabs() : 0, down ? chapters.size() : scroll).stream()
                .anyMatch(tab -> tab.quests().keySet().stream().anyMatch(Quests.mine::waiting));
        int color = !can ? 0xFF3A3060 : waiting && Util.getMillis() / 400 % 2 == 0 ? 0xFFFF5DF0 : overArrow(down, mouseX, mouseY) ? CYAN : GOLD;
        for (int i = 0; i < 5; i++) {
            int row = down ? y + 5 - i : y + i;
            graphics.fill(x - i, row, x + i + 1, row + 1, color);
        }
    }

    private int arrowY(boolean down) {
        return down ? tabY(scroll + shownTabs() - 1) + TAB + 3 : top + 10;
    }

    private boolean overArrow(boolean down, double mouseX, double mouseY) {
        return shownTabs() < chapters.size() && inside(mouseX, mouseY, left + bookWidth + 1, arrowY(down) - 2, 23, 10);
    }

    /** Quantas abas cabem com folga entre elas. */
    private int shownTabs() {
        return Math.min(chapters.size(), (bookHeight - 40) / (TAB + 2));
    }

    private void scroll(int way) {
        scroll = Mth.clamp(scroll + way, 0, chapters.size() - shownTabs());
    }

    private int tabY(int index) {
        return top + 19 + (index - scroll) * Math.min(28, (bookHeight - 40) / shownTabs());
    }

    private int starX(Quest quest) {
        return left + 14 + STAR + Math.round(quest.x() / 10 * (bookWidth / 2 - 30 - STAR * 2));
    }

    private int starY(Quest quest) {
        return top + 28 + STAR + Math.round(quest.y() / 10 * (bookHeight - 62 - STAR * 2));
    }

    private void map(GuiGraphics graphics, int mouseX, int mouseY) {
        QuestProgress mine = Quests.mine;
        Component name = Component.translatable(QuestChapter.title(chapter.id()));
        long done = chapter.quests().keySet().stream().filter(mine::done).count();
        String count = done + "/" + chapter.quests().size();
        int right = left + bookWidth / 2 - 13;
        graphics.drawString(font, font.plainSubstrByWidth(name.getString(), right - left - 20 - font.width(count)), left + 15, top + 13, GOLD, false);
        graphics.drawString(font, count, right - font.width(count), top + 13, done == chapter.quests().size() ? CYAN : MUTED, false);
        graphics.fill(left + 13, top + 24, right + 1, top + 25, GOLD_DARK);
        graphics.fill(left + 13, top + 24, left + 13 + (int) ((right - left - 12) * done / chapter.quests().size()), top + 25, CYAN);

        // As estrelas nascem uma a uma quando o capítulo abre.
        float open = Mth.clamp((Util.getMillis() - changed) / 450F, 0, 1);
        chapter.quests().forEach((id, quest) -> {
            for (ResourceLocation need : quest.requires()) {
                Quest from = chapter.quests().get(need);
                if (from != null) {
                    link(graphics, starX(from), starY(from), starX(quest), starY(quest), mine.done(need), mine.done(id), open);
                }
            }
        });
        int index = 0;
        for (Map.Entry<ResourceLocation, Quest> entry : chapter.quests().entrySet()) {
            if (open * chapter.quests().size() >= index++) {
                star(graphics, entry.getKey(), entry.getValue(), mouseX, mouseY);
            }
        }
        int waiting = waiting();
        if (waiting > 0) {
            boolean over = overAll(mouseX, mouseY);
            button(graphics, left + 14, top + bookHeight - 28, bookWidth / 2 - 28, Component.translatable(KEY + "claim_all", waiting), over);
        }
    }

    /** Linha da constelação: pontilhada até a missão de trás ficar pronta, e com um brilho correndo enquanto a próxima espera. */
    private static void link(GuiGraphics graphics, int x0, int y0, int x1, int y1, boolean lit, boolean done, float open) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        int run = (int) (Util.getMillis() / 14 % (steps + 30));
        for (int i = 0; i <= steps * open; i++) {
            if (!lit && i % 4 > 1) {
                continue;
            }
            int x = x0 + Math.round((x1 - x0) * i / (float) steps);
            int y = y0 + Math.round((y1 - y0) * i / (float) steps);
            boolean bright = lit && !done && Math.abs(i - run) < 5;
            graphics.fill(x, y, x + 1, y + 1, done ? CYAN : bright ? 0xFFFFFFFF : lit ? VIOLET : DIM);
        }
    }

    private void star(GuiGraphics graphics, ResourceLocation id, Quest quest, int mouseX, int mouseY) {
        QuestProgress mine = Quests.mine;
        int x = starX(quest);
        int y = starY(quest);
        boolean open = mine.open(quest);
        boolean waiting = mine.waiting(id);
        boolean claimed = mine.claimed(id);
        boolean over = overStar(quest, mouseX, mouseY);
        double beat = Math.sin(Util.getMillis() / 260.0 + x);
        int color = waiting ? CYAN : claimed ? 0xFF26A6A8 : open ? GOLD : DIM;
        if (waiting) {
            // Raios de quem tem recompensa esperando.
            int reach = 17 + (int) Math.round(beat * 2);
            diamond(graphics, x, y, reach, 0x386FF2E0);
            graphics.fill(x - reach, y, x + reach + 1, y + 1, 0x90DCFFF8);
            graphics.fill(x, y - reach, x + 1, y + reach + 1, 0x90DCFFF8);
        } else if (open && !claimed) {
            diamond(graphics, x, y, 15 + (int) Math.round(beat), 0x30D6A03E);
        }
        if (id.equals(selected)) {
            diamond(graphics, x, y, 16, 0xFFFFFFFF);
        }
        diamond(graphics, x, y, 14, over ? 0xFFFFFFFF : color);
        diamond(graphics, x, y, 13, waiting || claimed ? 0xFF1C4A5E : open ? 0xFF33255F : 0xFF14102B);
        graphics.renderItem(new ItemStack(quest.icon()), x - 8, y - 8);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        if (!open) {
            diamond(graphics, x, y, 13, 0xB00B0819);
        }
        if (claimed) {
            tick(graphics, x + 5, y + 6, CYAN);
        }
        graphics.pose().popPose();
        if (over) {
            hint = Component.translatable(Quest.title(id));
        }
    }

    private static void tick(GuiGraphics graphics, int x, int y, int color) {
        for (int[] p : new int[][] {{0, 2}, {1, 3}, {2, 4}, {3, 3}, {4, 2}, {5, 1}, {6, 0}}) {
            graphics.fill(x + p[0], y + p[1] - 1, x + p[0] + 1, y + p[1] + 3, 0xFF0B0819);
        }
        for (int[] p : new int[][] {{0, 2}, {1, 3}, {2, 4}, {3, 3}, {4, 2}, {5, 1}, {6, 0}}) {
            graphics.fill(x + p[0], y + p[1], x + p[0] + 1, y + p[1] + 2, color);
        }
    }

    private void details(GuiGraphics graphics, int mouseX, int mouseY) {
        Quest quest = chapter.quests().get(selected);
        if (quest == null) {
            return;
        }
        QuestProgress mine = Quests.mine;
        int x = pageX();
        int y = top + 14;
        slot(graphics, new ItemStack(quest.icon()), x, y, mouseX, mouseY, true);
        List<FormattedCharSequence> title = font.split(Component.translatable(Quest.title(selected)), pageWidth - 26);
        for (int i = 0; i < Math.min(2, title.size()); i++) {
            graphics.drawString(font, title.get(i), x + 25, y + (title.size() == 1 ? 5 : i * LINE), GOLD, false);
        }
        y += 23;
        GuideScreen.rule(graphics, x, y, pageWidth);
        y += 6;
        // Com pouca altura o texto cede lugar: tarefas e recompensas aparecem sempre.
        int room = top + bookHeight - 34 - 22 - quest.tasks().size() * 20 - 4;
        for (FormattedCharSequence line : font.split(Component.translatable(Quest.title(selected) + ".text"), pageWidth)) {
            if (y + LINE > room) {
                break;
            }
            graphics.drawString(font, line, x, y, TEXT, false);
            y += LINE;
        }
        y += 4;
        for (int i = 0; i < quest.tasks().size(); i++) {
            task(graphics, quest.tasks().get(i), mine.done(selected) ? quest.tasks().get(i).count() : mine.count(selected, i), x, y, mouseX, mouseY);
            y += 20;
        }
        int foot = top + bookHeight - 28;
        int rx = x;
        QuestRewards.Prize prize = QuestRewards.shown(selected, quest);
        String xp = prize.xp() > 0 ? "+" + prize.xp() + " XP" : "";
        int step = Math.min(23, (pageWidth - font.width(xp) - 4) / Math.max(1, prize.items().size()));
        for (ItemStack reward : prize.items()) {
            slot(graphics, reward, rx + 1, foot - 23, mouseX, mouseY, true);
            rx += step;
        }
        if (prize.xp() > 0) {
            graphics.drawString(font, xp, rx + 2, foot - 18, 0xFF9BE36B, false);
        }
        if (mine.waiting(selected)) {
            button(graphics, x, foot, pageWidth, Component.translatable(KEY + "claim"), overClaim(mouseX, mouseY));
        } else {
            Component state = mine.claimed(selected) ? Component.translatable(KEY + "claimed") : mine.open(quest) ? Component.translatable(KEY + "open")
                    : Component.translatable(KEY + "locked", quest.requires().stream().filter(need -> !mine.done(need)).findFirst().map(need -> Component.translatable(Quest.title(need))).orElse(Component.empty()));
            String text = font.plainSubstrByWidth(state.getString(), pageWidth);
            graphics.drawString(font, text, x + (pageWidth - font.width(text)) / 2, foot + 4, mine.claimed(selected) ? CYAN : MUTED, false);
        }
    }

    private void task(GuiGraphics graphics, Quest.Task task, int count, int x, int y, int mouseX, int mouseY) {
        boolean done = count >= task.count();
        graphics.fill(x, y, x + pageWidth, y + 18, 0x90100B24);
        graphics.fill(x, y + 17, x + pageWidth * Math.min(count, task.count()) / task.count(), y + 18, done ? CYAN : GOLD);
        String amount = task.count() == 1 ? "" : count + "/" + task.count();
        int end = x + pageWidth - 4;
        if (done) {
            tick(graphics, end - 7, y + 5, CYAN);
        } else {
            graphics.drawString(font, amount, end - font.width(amount), y + 5, GOLD, false);
        }
        int space = end - (done ? 10 : font.width(amount) + 3);
        Component label;
        if (task.item().isPresent()) {
            ItemStack stack = GuideScreen.cycle(task.item().get().getItems(), 1);
            graphics.renderItem(stack, x + 1, y);
            label = stack.getHoverName();
            if (inside(mouseX, mouseY, x, y, pageWidth, 18)) {
                hovered = stack;
            }
        } else {
            diamond(graphics, x + 9, y + 8, 5, VIOLET);
            diamond(graphics, x + 9, y + 8, 2, 0xFFFFFFFF);
            label = Component.translatable(Quest.Task.title(task.action().orElseThrow()));
            if (inside(mouseX, mouseY, x, y, pageWidth, 18)) {
                hint = label;
            }
        }
        graphics.drawString(font, font.plainSubstrByWidth(label.getString(), space - x - 20), x + 20, y + 5, done ? MUTED : TEXT, false);
    }

    private void slot(GuiGraphics graphics, ItemStack stack, int x, int y, int mouseX, int mouseY, boolean gold) {
        graphics.fill(x - 1, y - 1, x + SLOT + 1, y + SLOT + 1, gold ? GOLD : 0xFF5B49A0);
        graphics.fill(x, y, x + SLOT, y + SLOT, 0xFF100B24);
        graphics.renderItem(stack, x + 1, y + 1);
        graphics.renderItemDecorations(font, stack, x + 1, y + 1);
        if (inside(mouseX, mouseY, x, y, SLOT, SLOT)) {
            graphics.fill(x, y, x + SLOT, y + SLOT, 0x50FFFFFF);
            hovered = stack;
        }
    }

    private void button(GuiGraphics graphics, int x, int y, int w, Component label, boolean over) {
        int glow = 0x40 + (int) (0x20 * Math.sin(Util.getMillis() / 260.0));
        graphics.fill(x - 1, y - 1, x + w + 1, y + 17, glow << 24 | 0x6FF2E0);
        graphics.fill(x, y, x + w, y + 16, over ? 0xFFFFFFFF : CYAN);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 15, over ? 0xFF3B6E86 : 0xFF1C4A5E);
        String text = font.plainSubstrByWidth(label.getString(), w - 6);
        graphics.drawString(font, text, x + (w - font.width(text)) / 2, y + 4, 0xFFFFFFFF, false);
    }

    private int pageX() {
        return left + bookWidth / 2 + 12;
    }

    // ---------------------------------------------------------------- mouse

    private boolean overStar(Quest quest, double mouseX, double mouseY) {
        return Math.abs(mouseX - starX(quest)) + Math.abs(mouseY - starY(quest)) <= 14;
    }

    private boolean overAll(double mouseX, double mouseY) {
        return waiting() > 0 && inside(mouseX, mouseY, left + 14, top + bookHeight - 28, bookWidth / 2 - 28, 16);
    }

    private boolean overClaim(double mouseX, double mouseY) {
        return Quests.mine.waiting(selected) && inside(mouseX, mouseY, pageX(), top + bookHeight - 28, pageWidth, 16);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (chapter == null) {
            return false;
        }
        scroll(scrollY < 0 ? 1 : -1);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || chapter == null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (inside(mouseX, mouseY, left - 24, top + 11, 23, 19)) {
            GuideScreen.open();
            return true;
        }
        if (LanguageTabs.click(left, top + 38, mouseX, mouseY)) {
            return true;
        }
        if (overArrow(false, mouseX, mouseY) || overArrow(true, mouseX, mouseY)) {
            scroll(overArrow(true, mouseX, mouseY) ? 1 : -1);
            return true;
        }
        for (int i = scroll; i < scroll + shownTabs(); i++) {
            if (inside(mouseX, mouseY, left + bookWidth + 1, tabY(i), 23, TAB)) {
                chapter = chapters.get(i);
                select(next(chapter));
                changed = Util.getMillis();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
                return true;
            }
        }
        if (overAll(mouseX, mouseY)) {
            PacketDistributor.sendToServer(new QuestPackets.Claim(Optional.empty()));
            return true;
        }
        if (overClaim(mouseX, mouseY)) {
            PacketDistributor.sendToServer(new QuestPackets.Claim(Optional.of(selected)));
            return true;
        }
        for (Map.Entry<ResourceLocation, Quest> entry : chapter.quests().entrySet()) {
            if (overStar(entry.getValue(), mouseX, mouseY)) {
                select(entry.getKey());
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
                return true;
            }
        }
        // Clicar em um item leva à página dele no livro.
        Guide.Entry about = hovered.isEmpty() ? null : Guide.about(hovered);
        if (about != null) {
            GuideScreen.open(about.id(), 0, 0);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

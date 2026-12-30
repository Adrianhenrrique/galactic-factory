package br.com.fabricagalactica.client.guide;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.block.entity.StarFuel;
import br.com.fabricagalactica.client.ChamberModel;
import br.com.fabricagalactica.client.ReactorModel;
import br.com.fabricagalactica.reactor.DwarfStructure;
import br.com.fabricagalactica.client.ClientConfig;
import br.com.fabricagalactica.client.ItemFx;
import br.com.fabricagalactica.client.guide.Guide.Chapter;
import br.com.fabricagalactica.client.guide.Guide.Entry;
import br.com.fabricagalactica.client.guide.Guide.Group;
import br.com.fabricagalactica.client.guide.Guide.Kind;
import br.com.fabricagalactica.client.guide.Guide.Part;
import br.com.fabricagalactica.fluid.Condensing;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.recipe.ProcessingRecipe;
import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** O livro aberto: capa com o menu, lista de cada capítulo e as páginas, com itens clicáveis. */
public class GuideScreen extends Screen {
    static final int GOLD = 0xFFD6A03E;
    static final int GOLD_DARK = 0xFF7A4F1C;
    static final int CYAN = 0xFF6FF2E0;
    static final int VIOLET = 0xFF8F45F0;
    static final int TEXT = 0xFFDCD6F7;
    static final int MUTED = 0xFFA79FD6;
    static final int LINE = 10;
    static final int SLOT = 18;
    private static final int TAB = 24;

    /** Onde o leitor está. Sem categoria é a capa; sem capítulo, a categoria; sem verbete, a lista do capítulo. */
    private record View(Group group, Chapter chapter, Entry entry, int spread) {
        View(Chapter chapter, Entry entry, int spread) {
            this(chapter == null ? null : Guide.groupOf(chapter), chapter, entry, spread);
        }

        View at(int page) {
            return new View(group, chapter, entry, page);
        }
    }

    /** Algo já posicionado em uma página. */
    private interface Drawing {
        void draw(GuiGraphics graphics, int x, int y, int mouseX, int mouseY);
    }

    private record Placed(int page, int y, int height, Drawing drawing, Runnable click) {}

    // O livro reabre onde parou.
    private static View view = new View(null, null, 0);
    private static final Deque<View> HISTORY = new ArrayDeque<>();
    private static float turn = -28;
    private static int layer;
    /** O modelo aberto é o do reator, e não o da câmara. */
    private static boolean big;

    private int left;
    private int top;
    private int bookWidth;
    private int bookHeight;
    private int pageWidth;
    private int pageHeight;
    private final List<Placed> placed = new ArrayList<>();
    private int pages;
    private int cursorPage;
    private int cursorY;
    private long changed;
    private int direction = 1;
    private ItemStack hovered = ItemStack.EMPTY;
    /** Ícone da linha embaixo do mouse. */
    private ItemStack pointed = ItemStack.EMPTY;
    private Component hint;
    private Placed viewer;
    private boolean dragging;
    private long touched;

    public GuideScreen() {
        super(Component.translatable("item.fabrica_galactica.guide_book"));
    }

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new GuideScreen());
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }

    /** Abre direto em uma página, pelo id. Usado para conferir o livro. */
    public static void open(String id, int spread, int chamberLayer) {
        HISTORY.clear();
        view = new View(null, null, spread);
        layer = chamberLayer;
        for (Group group : Guide.GROUPS) {
            if (group.id().equals(id)) {
                view = new View(group, null, null, spread);
            }
        }
        for (Chapter chapter : Guide.CHAPTERS) {
            if (chapter.id().equals(id)) {
                view = new View(chapter, null, spread);
            }
            for (Entry entry : chapter.entries()) {
                if (entry.id().equals(id)) {
                    view = new View(chapter, entry, spread);
                }
            }
        }
        open();
    }

    @Override
    protected void init() {
        // Cresce com a tela, até um tamanho confortável de ler.
        bookWidth = Mth.clamp(width - 60, 260, 372);
        bookHeight = Mth.clamp(height - 28, 190, 236);
        left = (width - bookWidth) / 2;
        top = (height - bookHeight) / 2;
        pageWidth = bookWidth / 2 - 24;
        pageHeight = bookHeight - 46;
        layout();
        changed = Util.getMillis();
        touched = 0;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- páginas

    private void go(View next, boolean remember) {
        if (remember && !next.equals(view)) {
            HISTORY.push(view);
            // O livro lembra o caminho entre uma abertura e outra, então a volta tem fim.
            if (HISTORY.size() > 64) {
                HISTORY.removeLast();
            }
        }
        direction = next.group() == view.group() && next.chapter() == view.chapter() && next.entry() == view.entry() && next.spread() < view.spread() ? -1 : 1;
        view = next;
        layout();
        changed = Util.getMillis();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.95F + new Random().nextFloat() * 0.1F));
    }

    private void open(Entry entry) {
        go(new View(Guide.chapterOf(entry), entry, 0), true);
    }

    private void back() {
        if (!HISTORY.isEmpty()) {
            View previous = HISTORY.pop();
            go(previous, false);
            direction = -1;
        } else if (view.entry() != null) {
            go(new View(view.chapter(), null, 0), false);
        } else if (view.chapter() != null) {
            go(new View(view.group(), null, null, 0), false);
        } else if (view.group() != null) {
            go(new View(null, null, 0), false);
        }
    }

    private void flip(int way) {
        int spread = view.spread() + way;
        if (spread >= 0 && spread * 2 < pages) {
            go(view.at(spread), false);
        }
    }

    private static Component title(Entry entry) {
        return entry.named() ? entry.icon().getHoverName() : Component.translatable(Guide.KEY + entry.id());
    }

    private static Component title(Chapter chapter) {
        return Component.translatable(Guide.KEY + "chapter." + chapter.id());
    }

    private static Component title(Group group) {
        return Component.translatable(Guide.KEY + "group." + group.id());
    }

    private void layout() {
        placed.clear();
        viewer = null;
        cursorPage = 0;
        cursorY = 0;
        if (view.group() == null) {
            cover();
        } else if (view.chapter() == null) {
            group(view.group());
        } else if (view.entry() == null) {
            chapter(view.chapter());
        } else {
            entry(view.entry());
        }
        pages = placed.stream().mapToInt(Placed::page).max().orElse(0) + 1;
        if (view.spread() * 2 >= pages) {
            view = view.at(0);
        }
    }

    /** Põe no fim da página, ou na próxima se não couber. */
    private void add(int height, Drawing drawing, Runnable click) {
        if (cursorY > 0 && cursorY + height > pageHeight) {
            cursorPage++;
            cursorY = 0;
        }
        placed.add(new Placed(cursorPage, cursorY, height, drawing, click));
        cursorY += height;
    }

    private void space(int height) {
        cursorY += cursorY == 0 ? 0 : height;
    }

    private void nextPage() {
        cursorPage++;
        cursorY = 0;
    }

    private void text(String key, Object... values) {
        for (String paragraph : Component.translatable(key, values).getString().split("\n")) {
            for (FormattedCharSequence line : font.split(styled(paragraph), pageWidth)) {
                add(LINE, (graphics, x, y, mouseX, mouseY) -> graphics.drawString(font, line, x, y, TEXT, false), null);
            }
            space(4);
        }
    }

    /** Transforma os códigos de cor em estilos. Se ficassem no texto, a cor vazaria ao quebrar a linha no meio dela. */
    private static Component styled(String text) {
        MutableComponent result = Component.empty();
        ChatFormatting format = null;
        for (String part : text.split("(?=§)")) {
            if (part.startsWith("§") && part.length() > 1) {
                format = ChatFormatting.getByCode(part.charAt(1));
                part = part.substring(2);
            }
            MutableComponent piece = Component.literal(part);
            result.append(format == null || format == ChatFormatting.RESET ? piece : piece.withStyle(format));
        }
        return result;
    }

    private void cover() {
        add(pageHeight, this::drawCover, null);
        nextPage();
        add(16, (graphics, x, y, mouseX, mouseY) -> {
            graphics.drawString(font, Component.translatable(Guide.KEY + "contents"), x, y + 1, GOLD, false);
            rule(graphics, x, y + 12, pageWidth);
        }, null);
        int row = Math.min(30, (pageHeight - 16) / (Guide.GROUPS.size() + 1));
        card(row, new ItemStack(ModRegistry.STAR_CRYSTAL.get()), Component.translatable(QuestScreen.KEY + "title"),
                Component.translatable(Guide.KEY + "group.quests.text", QuestScreen.summary()), QuestScreen::open);
        for (Group group : Guide.GROUPS) {
            card(row, group.icon(), title(group), Component.translatable(Guide.KEY + "group." + group.id() + ".text"), () -> go(new View(group, null, null, 0), true));
        }
    }

    /** Uma categoria: o que ela reúne de um lado, os capítulos do outro. */
    private void group(Group group) {
        add(80, (graphics, x, y, mouseX, mouseY) -> showcase(graphics, group.icon(), x + pageWidth / 2, y + 40, 46), null);
        heading(title(group));
        text(Guide.KEY + "group." + group.id() + ".about");
        nextPage();
        int row = Math.min(44, pageHeight / group.chapters().size());
        for (Chapter chapter : group.chapters()) {
            card(row, chapter.icon(), title(chapter), Component.translatable(Guide.KEY + "chapter." + chapter.id() + ".short"), () -> go(new View(chapter, null, 0), true));
        }
    }

    /** Linha alta, com o nome em cima e uma explicação embaixo, em quantas linhas couberem. */
    private void card(int height, ItemStack icon, Component label, Component about, Runnable click) {
        List<FormattedCharSequence> names = font.split(label, pageWidth - 28);
        List<FormattedCharSequence> lines = font.split(about, pageWidth - 28);
        int shown = Math.min(lines.size(), Math.max(0, (height - 6) / LINE - names.size()));
        if (shown > 0 && shown < lines.size()) {
            // Não coube tudo: a última linha termina em reticências, e não no meio da frase.
            String last = font.getSplitter().splitLines(about, pageWidth - 28, Style.EMPTY).get(shown - 1).getString().stripTrailing();
            lines = new ArrayList<>(lines.subList(0, shown));
            lines.set(shown - 1, Component.literal(font.plainSubstrByWidth(last, pageWidth - 28 - font.width("...")).replaceAll("[ ,]+$", "") + "...").getVisualOrderText());
        }
        List<FormattedCharSequence> body = lines;
        int tall = (names.size() + shown) * LINE;
        add(height, (graphics, x, y, mouseX, mouseY) -> {
            boolean over = inside(mouseX, mouseY, x - 2, y, pageWidth + 4, height - 2);
            int shift = over ? 3 : 0;
            if (over) {
                pointed = icon;
            }
            graphics.fill(x - 2, y, x + pageWidth + 2, y + height - 3, over ? 0x608F45F0 : 0x30504090);
            graphics.fill(x - 2, y, x - 1, y + height - 3, over ? CYAN : GOLD_DARK);
            graphics.renderItem(icon, x + 3 + shift, y + (height - 19) / 2);
            int line = y + (height - 2 - tall) / 2;
            for (FormattedCharSequence name : names) {
                graphics.drawString(font, name, x + 25 + shift, line, over ? 0xFFFFFFFF : GOLD, false);
                line += LINE;
            }
            for (int i = 0; i < shown; i++) {
                graphics.drawString(font, body.get(i), x + 25 + shift, line + i * LINE, MUTED, false);
            }
        }, click);
    }

    private void chapter(Chapter chapter) {
        add(70, (graphics, x, y, mouseX, mouseY) -> showcase(graphics, chapter.icon(), x + pageWidth / 2, y + 36, 40), null);
        heading(title(chapter));
        text(Guide.KEY + "chapter." + chapter.id() + ".text");
        nextPage();
        int row = Mth.clamp(pageHeight / chapter.entries().size(), 19, 24);
        for (Entry entry : chapter.entries()) {
            row(row, entry.icon(), title(entry), "", () -> open(entry));
        }
    }

    private void entry(Entry entry) {
        boolean large = entry.icon().getItem() instanceof BlockItem && entry.named();
        int size = large ? 76 : 50;
        if (entry.parts().stream().anyMatch(part -> part.kind() == Kind.CHAMBER || part.kind() == Kind.REACTOR || part.kind() == Kind.STAGES)) {
            heading(title(entry));
        } else {
            add(size, (graphics, x, y, mouseX, mouseY) ->
                    showcase(graphics, entry.icon(), x + pageWidth / 2, y + size / 2, large ? 44 : 32), null);
            heading(title(entry));
        }
        for (Part part : entry.parts()) {
            switch (part.kind()) {
                case TEXT -> text((String) part.data());
                case CRAFT -> craft((String) part.data());
                case PROCESS -> process(part.data());
                case LINE -> line();
                case FUELS -> fuels();
                case STAGES -> stages();
                case CHAMBER -> chamber(false);
                case REACTOR -> chamber(true);
                case MELTS -> melts((Fluid) part.data());
                case LORE -> lore((int) part.data());
            }
        }
    }

    /** Uma página do diário, ou o aviso de que ainda falta achar. */
    private void lore(int page) {
        boolean read = Quests.mine.did("read_page_" + page);
        text(Guide.KEY + (read ? "lost_page_" + page : "lost_page_missing") + ".text", page);
    }

    private void heading(Component title) {
        List<FormattedCharSequence> lines = font.split(title, pageWidth);
        add(lines.size() * LINE + 8, (graphics, x, y, mouseX, mouseY) -> {
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawString(font, lines.get(i), x + (pageWidth - font.width(lines.get(i))) / 2, y + i * LINE, GOLD, false);
            }
            rule(graphics, x, y + lines.size() * LINE + 2, pageWidth);
        }, null);
    }

    private void row(int height, ItemStack icon, Component label, String detail, Runnable click) {
        add(height, (graphics, x, y, mouseX, mouseY) -> {
            boolean over = inside(mouseX, mouseY, x - 2, y, pageWidth + 4, height - 2);
            int shift = over ? 3 : 0;
            if (over) {
                pointed = icon;
            }
            graphics.fill(x - 2, y, x + pageWidth + 2, y + height - 2, over ? 0x608F45F0 : 0x30504090);
            graphics.fill(x - 2, y, x - 1, y + height - 2, over ? CYAN : GOLD_DARK);
            graphics.renderItem(icon, x + 2 + shift, y + (height - 18) / 2);
            String name = font.plainSubstrByWidth(label.getString(), pageWidth - 26 - font.width(detail));
            graphics.drawString(font, name, x + 23 + shift, y + (height - 10) / 2, over ? 0xFFFFFFFF : TEXT, false);
            graphics.drawString(font, detail, x + pageWidth - font.width(detail) - 2, y + (height - 10) / 2, MUTED, false);
        }, click);
    }

    // ---------------------------------------------------------------- receitas

    private void craft(String id) {
        RecipeHolder<?> holder = minecraft.level.getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, id)).orElse(null);
        // Um datapack pode tirar ou trocar a receita: o livro mostra a que vale no servidor.
        if (holder == null) {
            return;
        }
        List<Ingredient> ingredients = holder.value().getIngredients();
        int columns = holder.value() instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        ItemStack result = holder.value().getResultItem(minecraft.level.registryAccess());
        space(3);
        add(70, (graphics, x, y, mouseX, mouseY) -> {
            graphics.drawString(font, Component.translatable(Guide.KEY + "crafting"), x, y, CYAN, false);
            int start = x + (pageWidth - 106) / 2;
            for (int i = 0; i < 9; i++) {
                slot(graphics, ItemStack.EMPTY, start + i % 3 * SLOT, y + 12 + i / 3 * SLOT, mouseX, mouseY);
            }
            for (int i = 0; i < ingredients.size() && i / columns < 3; i++) {
                slot(graphics, cycle(ingredients.get(i).getItems(), 1), start + i % columns * SLOT, y + 12 + i / columns * SLOT, mouseX, mouseY);
            }
            arrow(graphics, start + 60, y + 34);
            goldSlot(graphics, result, start + 86, y + 29, mouseX, mouseY);
        }, null);
        space(4);
    }

    private void process(Object data) {
        MachineType machine = data instanceof Guide.Made made ? made.machine() : (MachineType) data;
        for (RecipeHolder<ProcessingRecipe> holder : minecraft.level.getRecipeManager().getAllRecipesFor(ModRegistry.PROCESSING.get())) {
            ProcessingRecipe recipe = holder.value();
            if (recipe.machine() != machine || data instanceof Guide.Made made && !recipe.result().is(made.product())) {
                continue;
            }
            space(3);
            add(46, (graphics, x, y, mouseX, mouseY) -> {
                int count = Math.max(1, recipe.ingredients().size());
                int start = x + (pageWidth - count * SLOT - 48) / 2;
                panel(graphics, x, y, pageWidth, 42);
                if (recipe.ingredients().isEmpty()) {
                    slot(graphics, new ItemStack(ModRegistry.MACHINES.get(machine)), start, y + 5, mouseX, mouseY);
                }
                for (int i = 0; i < recipe.ingredients().size(); i++) {
                    SizedIngredient ingredient = recipe.ingredients().get(i);
                    slot(graphics, cycle(ingredient.ingredient().getItems(), ingredient.count()), start + i * SLOT, y + 5, mouseX, mouseY);
                }
                arrow(graphics, start + count * SLOT + 5, y + 10);
                goldSlot(graphics, recipe.result(), start + count * SLOT + 29, y + 5, mouseX, mouseY);
                Component cost = Component.translatable("jei.fabrica_galactica.cost", number(recipe.time() / 20.0), number((double) recipe.time() * recipe.energyPerTick()));
                graphics.drawString(font, cost, x + (pageWidth - font.width(cost)) / 2, y + 29, MUTED, false);
            }, null);
            space(2);
        }
    }

    private static String number(double value) {
        return value == Math.rint(value) ? String.format("%,d", (long) value) : String.valueOf(value);
    }

    /** A linha de produção inteira, em zigue-zague. */
    private void line() {
        List<ItemLike> steps = List.of(ModRegistry.MACHINES.get(MachineType.STAR_COLLECTOR), ModRegistry.MACHINES.get(MachineType.METEOR_CRUSHER),
                ModRegistry.MACHINES.get(MachineType.PLASMA_FURNACE), ModRegistry.MACHINES.get(MachineType.GRAVITY_PRESS),
                ModRegistry.MACHINES.get(MachineType.ORBITAL_ASSEMBLER), ModRegistry.MACHINES.get(MachineType.ORBITAL_ASSEMBLER),
                ModRegistry.MACHINES.get(MachineType.SINGULARITY_FORGE), net.minecraft.world.item.Items.CHEST);
        add(50, (graphics, x, y, mouseX, mouseY) -> {
            panel(graphics, x, y, pageWidth, 46);
            int gap = (pageWidth - 8 - 4 * SLOT) / 3;
            int lit = (int) (Util.getMillis() / 450 % steps.size());
            for (int i = 0; i < steps.size(); i++) {
                int px = x + 4 + i % 4 * (SLOT + gap);
                int py = y + 4 + i / 4 * 21;
                if (i == lit) {
                    graphics.fill(px - 1, py - 1, px + SLOT + 1, py + SLOT + 1, CYAN);
                }
                slot(graphics, new ItemStack(steps.get(i)), px, py, mouseX, mouseY);
                if (i % 4 < 3 && gap > 5) {
                    graphics.drawString(font, ">", px + SLOT + gap / 2 - 2, py + 5, GOLD, false);
                }
            }
        }, null);
        space(4);
    }

    private void fuels() {
        for (ItemStack stack : StarFuel.all()) {
            add(20, (graphics, x, y, mouseX, mouseY) -> {
                slot(graphics, stack, x, y, mouseX, mouseY);
                graphics.drawString(font, Component.translatable(Guide.KEY + "mass", StarFuel.mass(stack)), x + 24, y + 5, TEXT, false);
            }, null);
        }
        space(4);
    }

    /** Tudo que vira este líquido no Condensador, inclusive o que um datapack puser. */
    private void melts(Fluid fluid) {
        BuiltInRegistries.ITEM.getDataMap(Condensing.MAP).entrySet().stream()
                .filter(entry -> entry.getValue().fluid() == fluid)
                .sorted(Comparator.comparingInt(entry -> entry.getValue().amount()))
                .forEach(entry -> {
                    ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(entry.getKey()));
                    String amount = String.format("%,d mB", entry.getValue().amount());
                    add(20, (graphics, x, y, mouseX, mouseY) -> {
                        slot(graphics, stack, x, y, mouseX, mouseY);
                        arrow(graphics, x + 26, y + 5);
                        graphics.drawString(font, amount, x + 54, y + 5, TEXT, false);
                    }, null);
                });
        space(4);
    }

    private void stages() {
        int[] colors = {0, 0xFFFFA63C, 0xFFFFD978, 0xFFFF5A3C, 0xFFB06CFF};
        for (StarStage stage : StarStage.values()) {
            if (stage == StarStage.EMPTY) {
                continue;
            }
            add(28, (graphics, x, y, mouseX, mouseY) -> {
                panel(graphics, x, y, pageWidth, 25);
                float pulse = 0.5F + 0.5F * (float) Math.sin(Util.getMillis() / 400.0 + stage.ordinal());
                diamond(graphics, x + 12, y + 12, 7 + Math.round(pulse), 0x50000000 | colors[stage.ordinal()] & 0xFFFFFF);
                diamond(graphics, x + 12, y + 12, 5, colors[stage.ordinal()]);
                graphics.drawString(font, StarChamberBlockEntity.stageName(stage), x + 25, y + 4, colors[stage.ordinal()], false);
                Component detail = stage == StarStage.BLACK_HOLE ? Component.translatable(Guide.KEY + "stage.hole", stage.minMass())
                        : Component.translatable(Guide.KEY + "stage", stage.minMass(), stage.power());
                graphics.drawString(font, font.plainSubstrByWidth(detail.getString(), pageWidth - 26), x + 25, y + 14, MUTED, false);
            }, null);
        }
    }

    // ---------------------------------------------------------------- câmara em 3D

    private void chamber(boolean reactor) {
        nextPage();
        big = reactor;
        // O outro modelo pode ter deixado aberta uma camada que este não tem.
        layer = Math.min(layer, layers());
        add(pageHeight, this::drawChamber, null);
        viewer = placed.getLast();
    }

    private static int layers() {
        return big ? DwarfStructure.LAYERS : 5;
    }

    /** O que vai em uma camada do reator: o ícone e o número de cada bloco. */
    private void parts(GuiGraphics graphics, int x, int y) {
        int[] count = new int[DwarfStructure.Part.values().length];
        int kinds = 0;
        for (DwarfStructure.Cell cell : DwarfStructure.CELLS) {
            if (cell.part() != DwarfStructure.Part.AIR && cell.offset().getY() + DwarfStructure.RADIUS + 1 == layer && count[cell.part().ordinal()]++ == 0) {
                kinds++;
            }
        }
        int at = x + pageWidth / 2 - kinds * 15;
        for (DwarfStructure.Part part : DwarfStructure.Part.values()) {
            if (count[part.ordinal()] > 0) {
                graphics.pose().pushPose();
                graphics.pose().translate(at, y - 2, 0);
                graphics.pose().scale(0.75F, 0.75F, 1);
                graphics.renderItem(new ItemStack(part.block()), 0, 0);
                graphics.pose().popPose();
                graphics.drawString(font, String.valueOf(count[part.ordinal()]), at + 14, y, MUTED, false);
                at += 30;
            }
        }
    }

    /** Inteira e com estrela, ou montada até a camada escolhida. Arrastar gira. */
    private void drawChamber(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        int high = pageHeight - 32;
        panel(graphics, x, y, pageWidth, high);
        if (!dragging && Util.getMillis() - touched > 2500) {
            turn += 0.35F * minecraft.getTimer().getRealtimeDeltaTicks();
        }
        boolean whole = layer == 0;
        graphics.flush();
        graphics.enableScissor(x + 1, y + 1, x + pageWidth - 1, y + high - 1);
        if (big) {
            ReactorModel.draw(graphics, x + pageWidth / 2F, y + high / 2F, Math.min(pageWidth, high) / 21F, turn, layer);
        } else {
            ChamberModel.draw(graphics, x + pageWidth / 2F, y + high / 2F + 4, Math.min(pageWidth, high) / 8.6F, turn, layer);
        }
        graphics.disableScissor();
        Component label = whole ? Component.translatable(Guide.KEY + "whole") : Component.translatable(Guide.KEY + "layer", layer, layers());
        int by = y + high + 4;
        button(graphics, "<", x, by, mouseX, mouseY);
        button(graphics, ">", x + pageWidth - 14, by, mouseX, mouseY);
        graphics.drawString(font, label, x + (pageWidth - font.width(label)) / 2, by + 3, GOLD, false);
        if (big && !whole) {
            parts(graphics, x, by + 17);
            return;
        }
        Component detail = whole ? Component.translatable(Guide.KEY + "drag") : Component.translatable(Guide.KEY + "layer.count",
                layer == 1 || layer == 5 ? 16 : 4, layer == 1 || layer == 5 ? 9 : layer == 3 ? 11 : 12);
        graphics.drawString(font, font.plainSubstrByWidth(detail.getString(), pageWidth), x + (pageWidth - Math.min(pageWidth, font.width(detail))) / 2, by + 17, MUTED, false);
    }

    private void button(GuiGraphics graphics, String label, int x, int y, int mouseX, int mouseY) {
        boolean over = inside(mouseX, mouseY, x, y, 14, 14);
        graphics.fill(x, y, x + 14, y + 14, over ? CYAN : GOLD_DARK);
        graphics.fill(x + 1, y + 1, x + 13, y + 13, over ? 0xFF3A2A70 : 0xFF1F1840);
        graphics.drawString(font, label, x + 5, y + 3, over ? 0xFFFFFFFF : GOLD, false);
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fillGradient(0, 0, width, height, 0xA0080518, 0xC0140A30);
        stars(graphics, 0, 0, width, height, 90, 7);
        book(graphics, left, top, bookWidth, bookHeight);
        tabs(graphics, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        hovered = ItemStack.EMPTY;
        pointed = ItemStack.EMPTY;
        float open = Mth.clamp((Util.getMillis() - changed) / 220F, 0, 1);
        float ease = 1 - (1 - open) * (1 - open);
        int slide = Math.round((1 - ease) * 10 * direction);
        for (Placed piece : placed) {
            if (piece.page() / 2 == view.spread()) {
                piece.drawing().draw(graphics, pageX(piece.page()) + slide, top + 20 + piece.y(), mouseX, mouseY);
            }
        }
        // A página nova surge por baixo de um véu que clareia.
        if (ease < 1) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 600);
            graphics.fill(left + 7, top + 7, left + bookWidth - 7, top + bookHeight - 7, (int) ((1 - ease) * 230) << 24 | 0x1A1436);
            graphics.pose().popPose();
        }
        footer(graphics, mouseX, mouseY);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        ItemFx.hover(hovered.isEmpty() ? pointed : hovered);
        if (!hovered.isEmpty()) {
            graphics.renderTooltip(font, hovered, mouseX, mouseY);
        } else if (hint != null) {
            graphics.renderTooltip(font, hint, mouseX, mouseY);
        }
        graphics.pose().popPose();
    }

    private int pageX(int page) {
        return page % 2 == 0 ? left + 15 : left + bookWidth / 2 + 12;
    }

    static void book(GuiGraphics graphics, int left, int top, int bookWidth, int bookHeight) {
        int right = left + bookWidth;
        int bottom = top + bookHeight;
        int middle = left + bookWidth / 2;
        graphics.fill(left - 3, top + 3, right + 3, bottom + 5, 0x80000000);
        graphics.fill(left - 2, top - 2, right + 2, bottom + 2, GOLD_DARK);
        graphics.fill(left - 1, top - 1, right + 1, bottom + 1, GOLD);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF0B0819);
        graphics.fillGradient(left + 4, top + 4, middle, bottom - 4, 0xFF241C4C, 0xFF151030);
        graphics.fillGradient(middle, top + 4, right - 4, bottom - 4, 0xFF241C4C, 0xFF151030);
        stars(graphics, left + 6, top + 6, bookWidth - 12, bookHeight - 12, 46, 3);
        // Moldura fina de cada página e a dobra no meio.
        outline(graphics, left + 7, top + 7, middle - 5, bottom - 7, 0xFF5B49A0);
        outline(graphics, middle + 5, top + 7, right - 7, bottom - 7, 0xFF5B49A0);
        for (int i = 0; i < 5; i++) {
            int shade = (90 - i * 18) << 24;
            graphics.fill(middle - 1 - i, top + 4, middle - i, bottom - 4, shade);
            graphics.fill(middle + i, top + 4, middle + 1 + i, bottom - 4, shade);
        }
        for (int[] corner : new int[][] {{left, top}, {right, top}, {left, bottom}, {right, bottom}}) {
            diamond(graphics, corner[0], corner[1], 9, GOLD_DARK);
            diamond(graphics, corner[0], corner[1], 7, GOLD);
            diamond(graphics, corner[0], corner[1], 4, 0xFF26C4C8);
            diamond(graphics, corner[0] - 1, corner[1] - 1, 1, 0xFFDCFFF8);
        }
        for (int y : new int[] {top, bottom}) {
            diamond(graphics, middle, y, 7, GOLD_DARK);
            diamond(graphics, middle, y, 5, GOLD);
            diamond(graphics, middle, y, 3, VIOLET);
        }
    }

    /** Uma aba por categoria, na lateral direita. A primeira volta à capa. */
    private void tabs(GuiGraphics graphics, int mouseX, int mouseY) {
        hint = null;
        for (int i = 0; i <= Guide.GROUPS.size(); i++) {
            Group group = i == 0 ? null : Guide.GROUPS.get(i - 1);
            int y = tabY(i);
            boolean active = view.group() == group;
            boolean over = inside(mouseX, mouseY, left + bookWidth + 1, y, TAB, TAB);
            int x = left + bookWidth + (active || over ? 2 : -1);
            graphics.fill(x, y, x + TAB, y + TAB, active ? CYAN : over ? GOLD : GOLD_DARK);
            graphics.fill(x, y + 1, x + TAB - 1, y + TAB - 1, active ? 0xFF3A2A70 : 0xFF1F1840);
            if (group == null) {
                diamond(graphics, x + 12, y + 12, 7, GOLD);
                diamond(graphics, x + 12, y + 12, 3, VIOLET);
            } else {
                graphics.renderItem(group.icon(), x + 4, y + 4);
            }
            if (over) {
                hint = group == null ? Component.translatable(Guide.KEY + "home") : title(group);
            }
        }
        boolean over = inside(mouseX, mouseY, left - 24, top + 11, 23, 19);
        QuestScreen.ribbon(graphics, font, left, top + 11, over, new ItemStack(ModRegistry.STAR_CRYSTAL.get()), QuestScreen.waiting());
        if (over) {
            hint = Component.translatable(QuestScreen.KEY + "title");
        }
        ClientConfig.ModLanguageChoice language = LanguageTabs.draw(graphics, font, left, top + 38, mouseX, mouseY);
        if (language != null) {
            hint = language.getTranslatedName();
        }
    }

    private int tabY(int index) {
        return top + 12 + index * Math.min(TAB + 7, (bookHeight - 24) / (Guide.GROUPS.size() + 1));
    }

    private void footer(GuiGraphics graphics, int mouseX, int mouseY) {
        int y = top + bookHeight - 22;
        if (view.group() != null) {
            Component back = Component.literal("< ").append(Component.translatable(Guide.KEY + "back"));
            boolean over = overBack(mouseX, mouseY);
            graphics.drawString(font, back, left + 15, y, over ? CYAN : GOLD, false);
        } else {
            Component motion = Component.translatable(Guide.KEY + (ClientConfig.REDUCE_MOTION.get() ? "motion.off" : "motion.on"));
            graphics.drawString(font, motion, left + 15, y, overMotion(mouseX, mouseY) ? CYAN : MUTED, false);
        }
        if (pages > 2) {
            String count = view.spread() + 1 + "/" + (pages + 1) / 2;
            int x = left + bookWidth - 15 - 14;
            if ((view.spread() + 1) * 2 < pages) {
                button(graphics, ">", x, y - 4, mouseX, mouseY);
            }
            graphics.drawString(font, count, x - 6 - font.width(count), y, MUTED, false);
            if (view.spread() > 0) {
                button(graphics, "<", x - 26 - font.width(count), y - 4, mouseX, mouseY);
            }
        }
    }

    private boolean overBack(double mouseX, double mouseY) {
        return view.group() != null && inside(mouseX, mouseY, left + 13, top + bookHeight - 26, 60, 15);
    }

    /** Na capa, o rodapé liga e desliga o movimento dos itens. */
    private boolean overMotion(double mouseX, double mouseY) {
        return view.group() == null && inside(mouseX, mouseY, left + 13, top + bookHeight - 26, pageWidth, 15);
    }

    private void drawCover(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        int cx = x + pageWidth / 2;
        int cy = y + pageHeight / 2 - 16;
        double time = Util.getMillis() / 1000.0;
        PoseStack pose = graphics.pose();
        // Os materiais orbitam o Núcleo Galáctico, passando por trás e pela frente dele.
        List<ItemLike> orbit = List.of(ModRegistry.RAW_STARDUST, ModRegistry.STARDUST, ModRegistry.STELLAR_INGOT, ModRegistry.STELLAR_PLATE,
                ModRegistry.NEBULA_CIRCUIT, ModRegistry.STELLAR_CORE, ModRegistry.DARK_MATTER);
        float radius = Math.min(pageWidth / 2F - 12, 58);
        for (int i = 0; i < 90; i++) {
            double angle = i * Math.PI / 45;
            int px = cx + (int) Math.round(Math.cos(angle) * radius);
            int py = cy + (int) Math.round(Math.sin(angle) * radius * 0.42);
            graphics.fill(px, py, px + 1, py + 1, Math.sin(angle) < 0 ? 0x605B49A0 : 0xC08F45F0);
        }
        for (int i = 0; i < 4; i++) {
            diamond(graphics, cx, cy, 34 - i * 6 + (int) Math.round(2 * Math.sin(time * 2 + i)), 0x188F45F0);
        }
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < orbit.size(); i++) {
                double angle = time * 0.6 + i * 2 * Math.PI / orbit.size();
                boolean front = Math.sin(angle) >= 0;
                if (front == (pass == 1)) {
                    float size = (float) (0.95 + 0.25 * Math.sin(angle));
                    pose.pushPose();
                    pose.translate(cx + Math.cos(angle) * radius, cy + Math.sin(angle) * radius * 0.42, front ? 200 : -50);
                    pose.scale(size, size, 1);
                    graphics.renderItem(new ItemStack(orbit.get(i)), -8, -8);
                    pose.popPose();
                }
            }
            if (pass == 0) {
                pose.pushPose();
                pose.translate(cx, cy + 2 * Math.sin(time * 1.6), 50);
                pose.scale(3.6F, 3.6F, 1);
                graphics.renderItem(new ItemStack(ModRegistry.GALACTIC_CORE.get()), -8, -8);
                pose.popPose();
            }
        }
        Component name = Component.translatable("itemGroup.fabrica_galactica");
        float scale = Math.min(1.6F, pageWidth / (float) font.width(name));
        pose.pushPose();
        pose.translate(cx, y + 2, 0);
        pose.scale(scale, scale, 1);
        graphics.drawString(font, name, -font.width(name) / 2, 0, GOLD, true);
        pose.popPose();
        rule(graphics, x + 10, y + 20, pageWidth - 20);
        List<FormattedCharSequence> lines = font.split(Component.translatable(Guide.KEY + "subtitle"), pageWidth);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), cx - font.width(lines.get(i)) / 2, y + pageHeight - (lines.size() - i) * LINE + 2, MUTED, false);
        }
    }

    /** Bloco girando em 3D, ou item grande flutuando. */
    private void showcase(GuiGraphics graphics, ItemStack stack, int cx, int cy, int size) {
        double time = Util.getMillis() / 1000.0;
        for (int i = 0; i < 3; i++) {
            diamond(graphics, cx, cy, size * 3 / 4 - i * 7 + (int) Math.round(1.5 * Math.sin(time * 2 + i)), 0x1C8F45F0);
        }
        PoseStack pose = graphics.pose();
        pose.pushPose();
        if (stack.getItem() instanceof BlockItem) {
            graphics.flush();
            pose.translate(cx, cy, 200);
            pose.scale(size, -size, size);
            pose.mulPose(Axis.XP.rotationDegrees(26));
            pose.mulPose(Axis.YP.rotationDegrees((float) (time * 28 % 360)));
            ChamberModel.frontLight();
            minecraft.getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    pose, graphics.bufferSource(), minecraft.level, 0);
            graphics.flush();
            Lighting.setupFor3DItems();
        } else {
            float scale = size / 16F;
            pose.translate(cx, cy + 2 * Math.sin(time * 1.8), 50);
            pose.scale(scale, scale, 1);
            graphics.renderItem(stack, -8, -8);
        }
        pose.popPose();
    }

    private void slot(GuiGraphics graphics, ItemStack stack, int x, int y, int mouseX, int mouseY) {
        graphics.fill(x, y, x + SLOT, y + SLOT, 0xFF5B49A0);
        graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xFF100B24);
        if (stack.isEmpty()) {
            return;
        }
        graphics.renderItem(stack, x + 1, y + 1);
        graphics.renderItemDecorations(font, stack, x + 1, y + 1);
        if (inside(mouseX, mouseY, x, y, SLOT, SLOT)) {
            graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x50FFFFFF);
            hovered = stack;
        }
    }

    private void goldSlot(GuiGraphics graphics, ItemStack stack, int x, int y, int mouseX, int mouseY) {
        graphics.fill(x - 1, y - 1, x + SLOT + 1, y + SLOT + 1, GOLD);
        slot(graphics, stack, x, y, mouseX, mouseY);
    }

    static ItemStack cycle(ItemStack[] options, int count) {
        return options.length == 0 ? ItemStack.EMPTY : options[(int) (Util.getMillis() / 1000 % options.length)].copyWithCount(count);
    }

    private void arrow(GuiGraphics graphics, int x, int y) {
        int run = (int) (Util.getMillis() / 60 % 22);
        graphics.fill(x, y + 3, x + 12, y + 5, GOLD_DARK);
        graphics.fill(x, y + 3, x + Math.min(12, run), y + 5, CYAN);
        for (int i = 0; i < 4; i++) {
            graphics.fill(x + 12 + i, y + i, x + 13 + i, y + 8 - i, run > 12 ? CYAN : GOLD_DARK);
        }
    }

    static void panel(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, 0x90100B24);
        outline(graphics, x, y, x + w, y + h, 0xFF41337A);
    }

    static void outline(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        graphics.fill(x0, y0, x1, y0 + 1, color);
        graphics.fill(x0, y1 - 1, x1, y1, color);
        graphics.fill(x0, y0, x0 + 1, y1, color);
        graphics.fill(x1 - 1, y0, x1, y1, color);
    }

    static void rule(GuiGraphics graphics, int x, int y, int w) {
        graphics.fill(x, y, x + w, y + 1, GOLD_DARK);
        diamond(graphics, x + w / 2, y, 3, GOLD);
        diamond(graphics, x + w / 2, y, 1, CYAN);
    }

    static void diamond(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int i = -radius; i <= radius; i++) {
            int half = radius - Math.abs(i);
            graphics.fill(cx - half, cy + i, cx + half + 1, cy + i + 1, color);
        }
    }

    /** Estrelas sempre nos mesmos lugares, piscando. */
    static void stars(GuiGraphics graphics, int x, int y, int w, int h, int count, int seed) {
        Random random = new Random(seed);
        double time = Util.getMillis() / 1000.0;
        for (int i = 0; i < count; i++) {
            int px = x + random.nextInt(Math.max(1, w));
            int py = y + random.nextInt(Math.max(1, h));
            int color = switch (random.nextInt(4)) {
                case 0 -> 0x6FF2E0;
                case 1 -> 0xBD7BFF;
                default -> 0xFFFFFF;
            };
            int alpha = (int) (50 + 45 * Math.sin(time * (0.6 + random.nextDouble()) + i));
            graphics.fill(px, py, px + 1, py + 1, alpha << 24 | color);
        }
    }

    static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    // ---------------------------------------------------------------- mouse e teclado

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            back();
            return true;
        }
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        for (int i = 0; i <= Guide.GROUPS.size(); i++) {
            if (inside(mouseX, mouseY, left + bookWidth + 1, tabY(i), TAB, TAB)) {
                go(new View(i == 0 ? null : Guide.GROUPS.get(i - 1), null, null, 0), true);
                return true;
            }
        }
        if (inside(mouseX, mouseY, left - 24, top + 11, 23, 19)) {
            QuestScreen.open();
            return true;
        }
        if (LanguageTabs.click(left, top + 38, mouseX, mouseY)) {
            // Os textos já postos nas páginas são do outro idioma.
            layout();
            return true;
        }
        if (overMotion(mouseX, mouseY)) {
            ClientConfig.REDUCE_MOTION.set(!ClientConfig.REDUCE_MOTION.get());
            ClientConfig.SPEC.save();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
            return true;
        }
        if (overBack(mouseX, mouseY)) {
            back();
            return true;
        }
        if (pages > 2) {
            int y = top + bookHeight - 26;
            int next = left + bookWidth - 29;
            int width = font.width(view.spread() + 1 + "/" + (pages + 1) / 2);
            if (inside(mouseX, mouseY, next, y, 14, 14)) {
                flip(1);
                return true;
            }
            if (inside(mouseX, mouseY, next - 26 - width, y, 14, 14)) {
                flip(-1);
                return true;
            }
        }
        if (viewer != null && viewer.page() / 2 == view.spread()) {
            int x = pageX(viewer.page());
            int y = top + 20 + pageHeight - 28;
            if (inside(mouseX, mouseY, x, y, 14, 14) || inside(mouseX, mouseY, x + pageWidth - 14, y, 14, 14)) {
                layer = Math.floorMod(layer + (mouseX < x + 14 ? -1 : 1), layers() + 1);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
                return true;
            }
            if (inside(mouseX, mouseY, x, top + 20, pageWidth, pageHeight - 32)) {
                dragging = true;
                return true;
            }
        }
        Entry about = hovered.isEmpty() ? null : Guide.about(hovered);
        if (about != null && about != view.entry()) {
            open(about);
            return true;
        }
        for (Placed piece : placed) {
            if (piece.click() != null && piece.page() / 2 == view.spread()
                    && inside(mouseX, mouseY, pageX(piece.page()) - 2, top + 20 + piece.y(), pageWidth + 4, piece.height() - 2)) {
                piece.click().run();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            turn += (float) dragX;
            touched = Util.getMillis();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        flip(scrollY < 0 ? 1 : -1);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case InputConstants.KEY_RIGHT, InputConstants.KEY_PAGEDOWN -> flip(1);
            case InputConstants.KEY_LEFT, InputConstants.KEY_PAGEUP -> flip(-1);
            case InputConstants.KEY_BACKSPACE -> back();
            default -> {
                if (minecraft.options.keyInventory.matches(key, scan)) {
                    onClose();
                    return true;
                }
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }
}

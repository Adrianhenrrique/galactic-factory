package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.entity.ArchiveBlockEntity;
import br.com.fabricagalactica.block.entity.NetworkFluids;
import br.com.fabricagalactica.block.entity.TerminalBlockEntity;
import br.com.fabricagalactica.item.StarControllerItem;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.CraftJob;
import br.com.fabricagalactica.storage.CraftPlan;
import br.com.fabricagalactica.storage.ItemKey;
import br.com.fabricagalactica.storage.PatternData;
import br.com.fabricagalactica.storage.StorageNetwork;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerListener;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.network.PacketDistributor;

/** Terminal da rede. Os itens guardados não são slots: vão por {@link Packets}, e cada clique vira uma ação no servidor. */
public class TerminalMenu extends DeviceMenu {
    public static final int COLUMNS = 11;
    public static final int WIDTH = 230;
    public static final int GRID_X = 8;
    public static final int GRID_Y = 18;
    public static final int INVENTORY_X = 34;
    public static final int RESULT_X = 126;

    // Ações.
    /** Pegar na mão: amount 0 uma pilha, 1 meia, 2 um só. */
    public static final int TAKE = 0;
    public static final int TAKE_TO_INVENTORY = 1;
    /** Guardar o que está na mão: amount 0 tudo, 1 um só. */
    public static final int PUT = 2;
    public static final int PLAN = 3;
    public static final int START = 4;
    /** amount: número da fabricação. */
    public static final int CANCEL = 5;
    public static final int CLEAR_GRID = 6;
    /** Ensinar para a rede a receita que está na bancada. */
    public static final int TEACH = 7;
    /** Quanto dá para fabricar no máximo. */
    public static final int MOST = 8;
    /** amount: quanto manter do item, 0 para parar. */
    public static final int QUOTA = 9;
    /** Guardar o inventário, menos a barra: amount 0 só o que a rede já tem, 1 tudo. */
    public static final int STORE = 10;
    /** Muda a urgência do pedido {@code amount}, ou, com zero, a do item no estoque mínimo: normal, alta, baixa. */
    public static final int LEVEL = 11;

    /** Encher o que está na mão com o líquido {@code item}. */
    public static final int FILL = 12;
    /** Despejar na rede o líquido do balde ou tanque que está na mão. */
    public static final int POUR = 13;

    public static final int LEAST_ROWS = 6;
    public static final int LEAST_CRAFTING_ROWS = 4;
    /** Quantas linhas cabem na janela do jogo. O cliente troca; o servidor não precisa saber. */
    public static IntUnaryOperator fit = crafting -> crafting == 1 ? LEAST_CRAFTING_ROWS : LEAST_ROWS;

    // Estados da rede.
    public static final int NO_ARCHIVE = 0;
    public static final int NO_POWER = 1;
    public static final int READY = 2;

    private static final int CHUNK = 128;
    /** Ticks entre uma atualização da lista e outra, com a rede trabalhando. */
    private static final int VIEW_INTERVAL = 4;
    private static final int STATUS_INTERVAL = 10;

    /** Peso máximo de uma mensagem, em bytes. Mil caixas cheias vão em várias. */
    private static final int LOAD = 256 * 1024;

    /** O que o cliente sabe de um item. */
    public record Entry(int id, ItemStack stack, long count, boolean craftable, boolean trimmed) {}

    private record Shown(long count, boolean craftable) {}

    private final Player player;
    private final boolean crafting;
    /** Nulo no cliente. */
    private final TerminalBlockEntity terminal;
    /** De onde um Controle Estelar abriu, ou nulo se o jogador está na frente do terminal. */
    private final GlobalPos remote;
    private final Container grid;
    private final ResultContainer result = new ResultContainer();
    private final ContainerListener listener = container -> updateResult();
    private final int gridStart;
    private final int rows;
    private RecipeHolder<CraftingRecipe> recipe;
    /** Mexendo em várias casas de uma vez: o produto só é conferido no fim. */
    private boolean busy;

    // Servidor: o que já foi mandado.
    private final Map<ItemKey, Shown> sent = new HashMap<>();
    /** O número de cada item neste menu, a partir de 1. */
    private final Object2IntOpenHashMap<ItemKey> refs = new Object2IntOpenHashMap<>();
    private final List<ItemKey> known = new ArrayList<>();
    private StorageNetwork lastNetwork;
    private int lastVersion;
    private Packets.Status lastStatus;
    private int ticks;
    /** O jogador acabou de mexer: mostra já, sem esperar a vez. */
    private boolean touched = true;
    private int nextView;

    // Cliente: o que chegou.
    private final Int2ObjectMap<Entry> entries = new Int2ObjectOpenHashMap<>();
    /** Os mesmos, pelo item. Só é feito quando o JEI pergunta. */
    private Map<ItemKey, Entry> byItem;
    private Packets.Status status = new Packets.Status(0, READY, 0, 0, List.of(), List.of());
    private Packets.Plan plan;
    private Packets.Note note;
    private int changes;

    public TerminalMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), buf.readBoolean(), new SimpleContainer(PatternData.GRID), null, null);
    }

    public TerminalMenu(int id, Inventory inventory, TerminalBlockEntity terminal) {
        this(id, inventory, terminal, null);
    }

    public TerminalMenu(int id, Inventory inventory, TerminalBlockEntity terminal, GlobalPos remote) {
        this(id, inventory, terminal.getBlockPos(), terminal.crafting(), terminal.grid(), terminal, remote);
        if (crafting) {
            terminal.grid().addListener(listener);
            updateResult();
        }
    }

    private TerminalMenu(int id, Inventory inventory, BlockPos pos, boolean crafting, Container grid, TerminalBlockEntity terminal, GlobalPos remote) {
        super(ModRegistry.TERMINAL_MENU.get(), id, inventory, pos, crafting ? DeviceBlock.Kind.CRAFTING_TERMINAL : DeviceBlock.Kind.TERMINAL);
        this.player = inventory.player;
        this.crafting = crafting;
        this.grid = grid;
        this.terminal = terminal;
        this.remote = remote;
        this.rows = fit.applyAsInt(crafting ? 1 : 0);
        addInventory(inventory, INVENTORY_X, inventoryY());
        gridStart = slots.size();
        if (crafting) {
            for (int i = 0; i < PatternData.GRID; i++) {
                addSlot(new Slot(grid, i, INVENTORY_X + i % 3 * 18, craftY() + i / 3 * 18));
            }
            addSlot(new CraftedSlot(result, RESULT_X, craftY() + 18));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (remote == null) {
            return super.stillValid(player);
        }
        // De longe: enquanto o controle estiver com ele e a rede responder.
        return !terminal.isRemoved() && network().online() && network().wireless()
                && !StarControllerItem.find(player, stack -> remote.equals(stack.get(ModRegistry.TERMINAL_AT.get()))).isEmpty();
    }

    public int rows() {
        return rows;
    }

    public int craftY() {
        return GRID_Y + rows * 18 + 4;
    }

    public int inventoryY() {
        return GRID_Y + rows * 18 + below(crafting) - 82;
    }

    /** Altura de tudo o que fica embaixo da lista. */
    public static int below(boolean crafting) {
        return (crafting ? 62 : 6) + 82;
    }

    public boolean crafting() {
        return crafting;
    }

    // ---------------------------------------------------------------- cliente

    public Int2ObjectMap<Entry> entries() {
        return entries;
    }

    /** O que a rede tem deste item, ou nulo. */
    public Entry find(ItemStack stack) {
        if (byItem == null) {
            byItem = new HashMap<>();
            entries.values().stream().filter(entry -> !entry.trimmed).forEach(entry -> byItem.put(ItemKey.of(entry.stack), entry));
        }
        return byItem.get(ItemKey.of(stack));
    }

    public Packets.Status status() {
        return status;
    }

    public Packets.Plan plan() {
        return plan;
    }

    public void forgetPlan() {
        plan = null;
    }

    /** Muda quando a lista muda, para a tela saber quando reordenar. */
    public int changes() {
        return changes;
    }

    public void accept(Packets.View view) {
        if (view.reset()) {
            entries.clear();
        }
        for (Packets.Line line : view.lines()) {
            int id = line.item().id();
            Entry before = entries.get(id);
            ItemStack stack = !line.item().stack().isEmpty() ? line.item().stack() : before == null ? ItemStack.EMPTY : before.stack;
            if (line.count() == 0 && !line.craftable() || stack.isEmpty()) {
                entries.remove(id);
            } else {
                entries.put(id, new Entry(id, stack, line.count(), line.craftable(), line.trimmed()));
            }
        }
        byItem = null;
        changes++;
    }

    public void accept(Packets.Status status) {
        this.status = status;
    }

    public void accept(Packets.Plan plan) {
        this.plan = plan;
    }

    public void accept(Packets.Note note) {
        this.note = note;
    }

    /** O aviso que chegou, uma vez só. */
    public Packets.Note takeNote() {
        Packets.Note last = note;
        note = null;
        return last;
    }

    // ---------------------------------------------------------------- servidor

    private StorageNetwork network() {
        return terminal.network();
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (terminal != null && !terminal.isRemoved() && player instanceof ServerPlayer server) {
            sync(server);
        }
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        touched = true;
        super.clicked(slot, button, type, player);
    }

    /** O número deste item para o cliente. */
    public int ref(ItemKey key) {
        int id = refs.getInt(key);
        if (id == 0) {
            known.add(key);
            id = known.size();
            refs.put(key, id);
        }
        return id;
    }

    private Packets.Ref show(ItemKey key) {
        return new Packets.Ref(ref(key), face(key).stack());
    }

    private ItemKey.Face face(ItemKey key) {
        return key.face(player.registryAccess());
    }

    private void send(ServerPlayer server, boolean reset, List<Packets.Line> lines) {
        PacketDistributor.sendToPlayer(server, new Packets.View(containerId, reset, List.copyOf(lines)));
        lines.clear();
    }

    private void sync(ServerPlayer server) {
        StorageNetwork network = network();
        boolean reset = network != lastNetwork && lastNetwork == null;
        if ((touched || ticks >= nextView) && (network != lastNetwork || network.version() != lastVersion)) {
            touched = false;
            nextView = ticks + VIEW_INTERVAL;
            lastNetwork = network;
            lastVersion = network.version();
            Map<ItemKey, Shown> now = new HashMap<>();
            if (network.online()) {
                for (Object2LongMap.Entry<ItemKey> entry : network.contents().object2LongEntrySet()) {
                    now.put(entry.getKey(), new Shown(entry.getLongValue(), network.patterns().containsKey(entry.getKey())));
                }
                for (ItemKey key : network.patterns().keySet()) {
                    now.computeIfAbsent(key, made -> new Shown(0, true));
                }
            }
            List<Packets.Line> lines = new ArrayList<>();
            boolean first = reset;
            int bytes = 0;
            for (Map.Entry<ItemKey, Shown> entry : now.entrySet()) {
                Shown before = sent.get(entry.getKey());
                Shown shown = entry.getValue();
                if (shown.equals(before)) {
                    continue;
                }
                // O item só vai na primeira vez, que é a parte pesada.
                ItemKey.Face face = face(entry.getKey());
                int weight = before == null ? face.bytes() : 0;
                if (lines.size() >= CHUNK || bytes + weight > LOAD && !lines.isEmpty()) {
                    send(server, first, lines);
                    first = false;
                    bytes = 0;
                }
                bytes += weight;
                lines.add(new Packets.Line(new Packets.Ref(ref(entry.getKey()), before == null ? face.stack() : ItemStack.EMPTY), shown.count, shown.craftable, face.trimmed()));
            }
            for (ItemKey key : sent.keySet()) {
                if (!now.containsKey(key)) {
                    lines.add(new Packets.Line(new Packets.Ref(ref(key), ItemStack.EMPTY), 0, false, false));
                }
            }
            sent.clear();
            sent.putAll(now);
            if (first || !lines.isEmpty()) {
                send(server, first, lines);
            }
        }
        if (ticks++ % STATUS_INTERVAL == 0) {
            List<Packets.Job> jobs = network.jobs().stream().map(job -> new Packets.Job(job.id(), show(job.goal()), job.delivered(), job.amount(),
                    new Packets.Pace(job.progress(), job.eta(), job.automatic(), job.level()), job.steps(network).stream().limit(CHUNK)
                    .map(step -> new Packets.Step(face(ItemKey.of(step.product())).stack(), step.done(), step.total(), step.state().ordinal())).toList())).toList();
            List<Packets.Quota> quotas = network.quotas().entrySet().stream().map(quota -> new Packets.Quota(show(quota.getKey()), quota.getValue(), network.quotaLevel(quota.getKey()), network.stock(quota.getKey())))
                    .sorted(Comparator.comparingInt(quota -> -quota.level())).toList();
            Packets.Status status = new Packets.Status(containerId, !network.hasArchive() ? NO_ARCHIVE : network.online() ? READY : NO_POWER, network.used(), network.capacity(), jobs, quotas);
            if (!status.same(lastStatus)) {
                lastStatus = status;
                PacketDistributor.sendToPlayer(server, status);
            }
        }
    }

    public void act(Player player, Packets.Act act) {
        if (terminal == null) {
            return;
        }
        touched = true;
        StorageNetwork network = network();
        ItemKey key = act.item() < 1 || act.item() > known.size() ? null : known.get(act.item() - 1);
        switch (act.action()) {
            case TAKE, TAKE_TO_INVENTORY -> {
                if (key != null && key.liquid()) {
                    if (act.amount() < 2 && getCarried().isEmpty()) {
                        bucket(network, key, act.action() == TAKE_TO_INVENTORY);
                    }
                } else if (key != null && act.action() == TAKE) {
                    take(network, key, act.amount());
                } else if (key != null) {
                    ItemStack stack = key.toStack(network.extract(key, key.stack().getMaxStackSize(), false));
                    player.getInventory().add(stack);
                    giveBack(network, stack);
                }
            }
            case PUT -> {
                ItemStack carried = getCarried();
                if (act.amount() == 1 && carried.getCount() > 1) {
                    if (network.receive(carried.copyWithCount(1), false).isEmpty()) {
                        carried.shrink(1);
                        setCarried(carried);
                    }
                } else {
                    setCarried(network.receive(carried, false));
                }
            }
            case FILL -> {
                if (key != null && key.liquid()) {
                    move(network, FluidUtil.tryFillContainer(getCarried(), new NetworkFluids(() -> network, true, key), Integer.MAX_VALUE, player, true));
                }
            }
            case POUR -> move(network, FluidUtil.tryEmptyContainer(getCarried(), new NetworkFluids(() -> network, false, null), Integer.MAX_VALUE, player, true));
            case PLAN -> {
                if (key != null && network.online()) {
                    send(CraftPlan.of(network, key, act.amount()));
                }
            }
            case START -> {
                ArchiveBlockEntity lead = network.lead();
                if (key != null && lead != null && network.online()) {
                    CraftPlan plan = CraftPlan.of(network, key, act.amount());
                    // O estoque mudou desde a conta que o jogador viu: mostra a nova.
                    if (!lead.start(plan, player.getUUID())) {
                        send(plan);
                    } else if (player instanceof ServerPlayer server) {
                        Quests.action(server, "autocraft");
                    }
                }
                ticks = 0;
            }
            case CANCEL -> {
                for (CraftJob job : network.jobs()) {
                    if (job.id() == act.amount() && key != null && job.goal().equals(key)) {
                        job.cancel();
                    }
                }
                ticks = 0;
            }
            case CLEAR_GRID -> clearGrid(network);
            case TEACH -> {
                if (crafting && !result.getItem(0).isEmpty()) {
                    learn(network, new PatternData(false, gridItems().stream().map(stack -> stack.copyWithCount(Math.min(1, stack.getCount()))).toList(), List.of(result.getItem(0).copy())));
                } else {
                    note("empty", false);
                }
            }
            case MOST -> {
                if (key != null && network.online()) {
                    send(CraftPlan.most(network, key, CraftPlan.most(key), 100));
                }
            }
            case QUOTA -> {
                if (key != null) {
                    network.setQuota(key, Math.max(0, act.amount()));
                    ticks = 0;
                }
            }
            case LEVEL -> {
                if (key != null && act.amount() == 0) {
                    network.setQuotaLevel(key, nextLevel(network.quotaLevel(key)));
                } else if (key != null) {
                    network.jobs().stream().filter(job -> job.id() == act.amount() && job.goal().equals(key)).forEach(job -> job.setLevel(nextLevel(job.level())));
                }
                ticks = 0;
            }
            case STORE -> store(network, act.amount() == 1);
            default -> {}
        }
    }

    private static int nextLevel(int level) {
        return level == 0 ? 1 : level == 1 ? -1 : 0;
    }

    private void store(StorageNetwork network, boolean all) {
        for (int i = Inventory.getSelectionSize(); i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && (all || network.count(ItemKey.of(stack)) > 0)) {
                player.getInventory().setItem(i, network.receive(stack, false));
            }
        }
    }

    private void note(String key, boolean good, Object... values) {
        if (player instanceof ServerPlayer server && server.connection != null) {
            PacketDistributor.sendToPlayer(server, new Packets.Note(containerId, Component.translatable("gui.fabrica_galactica.archive.lesson." + key, values), good));
        }
    }

    private void learn(StorageNetwork network, PatternData pattern) {
        StorageNetwork.Lesson lesson = network.teach(pattern, () -> {
            ItemStack blank = new ItemStack(ModRegistry.BLANK_PATTERN.get());
            return player.hasInfiniteMaterials() || network.extract(ItemKey.of(blank), 1, false) == 1 || fromInventory(player, blank);
        });
        note(lesson.name().toLowerCase(Locale.ROOT), lesson == StorageNetwork.Lesson.LEARNED, pattern.outputs().getFirst().getHoverName());
    }

    /** Receita do JEI. */
    public void accept(Player player, Packets.Recipe recipe) {
        if (terminal == null) {
            return;
        }
        if (recipe.mode() != Packets.TEACH) {
            fill(player, recipe.grid());
            if (recipe.mode() == Packets.FILL_MOST) {
                fillMost();
            }
            return;
        }
        List<ItemStack> grid = new ArrayList<>(recipe.grid().stream().map(options -> options.isEmpty() ? ItemStack.EMPTY : options.getFirst()).toList());
        List<ItemStack> outputs = recipe.outputs().stream().filter(stack -> !stack.isEmpty()).toList();
        if (!recipe.machine()) {
            // Na bancada quem diz o produto é o servidor.
            while (grid.size() < PatternData.GRID) {
                grid.add(ItemStack.EMPTY);
            }
            grid.replaceAll(stack -> stack.isEmpty() ? stack : stack.copyWithCount(1));
            RecipeHolder<CraftingRecipe> found = PatternData.recipe(player.level(), grid);
            ItemStack made = found == null ? ItemStack.EMPTY : found.value().assemble(CraftingInput.of(3, 3, grid), player.level().registryAccess());
            outputs = made.isEmpty() ? List.of() : List.of(made);
        } else {
            grid.removeIf(ItemStack::isEmpty);
        }
        if (outputs.isEmpty() || outputs.size() > PatternData.OUTPUTS || grid.stream().allMatch(ItemStack::isEmpty)) {
            note("empty", false);
            return;
        }
        learn(network(), new PatternData(recipe.machine(), List.copyOf(grid), outputs));
    }

    /** Completa as pilhas da bancada, dividindo por igual o que há na rede. */
    private void fillMost() {
        if (!crafting) {
            return;
        }
        StorageNetwork network = network();
        Map<ItemKey, Integer> slots = new HashMap<>();
        gridItems().stream().filter(stack -> !stack.isEmpty()).forEach(stack -> slots.merge(ItemKey.of(stack), 1, Integer::sum));
        Map<ItemKey, Long> each = new HashMap<>();
        slots.forEach((key, count) -> each.put(key, network.count(key) / count));
        busy = true;
        for (int i = 0; i < PatternData.GRID; i++) {
            ItemStack stack = grid.getItem(i).copy();
            if (!stack.isEmpty()) {
                ItemKey key = ItemKey.of(stack);
                stack.grow((int) network.extract(key, Math.min(each.get(key), stack.getMaxStackSize() - stack.getCount()), false));
                grid.setItem(i, stack);
            }
        }
        busy = false;
        updateResult();
    }

    /** Repõe um ingrediente: o mesmo item ou, se acabou, outro que a receita aceita. */
    private ItemStack refill(StorageNetwork network, ItemKey key) {
        if (network.extract(key, 1, false) == 1) {
            return key.toStack(1);
        }
        if (recipe != null) {
            for (Ingredient ingredient : recipe.value().getIngredients()) {
                if (!ingredient.test(key.stack())) {
                    continue;
                }
                for (ItemStack option : ingredient.getItems()) {
                    ItemKey other = ItemKey.of(option);
                    if (network.extract(other, 1, false) == 1) {
                        return other.toStack(1);
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private void send(CraftPlan plan) {
        Set<ItemKey> keys = new LinkedHashSet<>(plan.missing().keySet());
        keys.addAll(plan.made().keySet());
        keys.addAll(plan.used().keySet());
        List<Packets.PlanLine> lines = keys.stream().limit(CHUNK).map(key -> new Packets.PlanLine(face(key).stack(), plan.used().getLong(key), plan.made().getLong(key), plan.missing().getLong(key))).toList();
        PacketDistributor.sendToPlayer((ServerPlayer) player, new Packets.Plan(containerId, face(plan.goal()).stack(), plan.amount(), plan.possible(), lines, plan.steps()));
    }

    private void take(StorageNetwork network, ItemKey key, long mode) {
        ItemStack carried = getCarried();
        int max = key.stack().getMaxStackSize();
        if (mode == 2 ? !carried.isEmpty() && (!ItemStack.isSameItemSameComponents(carried, key.stack()) || carried.getCount() >= max) : !carried.isEmpty()) {
            return;
        }
        long pile = Math.min(max, network.count(key));
        long taken = network.extract(key, mode == 2 ? 1 : mode == 1 ? Math.ceilDiv(pile, 2) : pile, false);
        if (taken > 0) {
            setCarried(key.toStack(carried.getCount() + taken));
        }
    }

    /** Um dos recipientes da mão ficou cheio ou vazio. */
    private void move(StorageNetwork network, FluidActionResult moved) {
        if (!moved.isSuccess()) {
            return;
        }
        ItemStack carried = getCarried();
        ItemStack rest = moved.getResult();
        if (!player.hasInfiniteMaterials() || carried.getCount() == 1) {
            carried.shrink(1);
        }
        if (carried.isEmpty()) {
            setCarried(rest);
        } else {
            setCarried(carried);
            if (!rest.isEmpty() && !player.getInventory().add(rest)) {
                giveBack(network, rest);
            }
        }
    }

    /** Com a mão vazia, um clique no líquido dá um balde cheio. O balde vazio vem da rede ou do inventário. */
    private void bucket(StorageNetwork network, ItemKey liquid, boolean toInventory) {
        ItemStack empty = new ItemStack(Items.BUCKET);
        FluidActionResult full = FluidUtil.tryFillContainer(empty, new NetworkFluids(() -> network, true, liquid), FluidType.BUCKET_VOLUME, player, false);
        if (!full.isSuccess()) {
            say(network.count(liquid) < FluidType.BUCKET_VOLUME ? "liquid.little" : "liquid.no_bucket");
            return;
        }
        boolean stored = network.extract(ItemKey.of(empty), 1, false) == 1;
        if (!stored && !fromInventory(player, empty) && !player.hasInfiniteMaterials()) {
            say("liquid.need_bucket");
            return;
        }
        ItemStack bucket = FluidUtil.tryFillContainer(empty, new NetworkFluids(() -> network, true, liquid), FluidType.BUCKET_VOLUME, player, true).getResult();
        if (!toInventory) {
            setCarried(bucket);
        } else if (!player.getInventory().add(bucket)) {
            giveBack(network, bucket);
        }
    }

    private void say(String key) {
        if (player instanceof ServerPlayer server && server.connection != null) {
            PacketDistributor.sendToPlayer(server, new Packets.Note(containerId, Component.translatable("gui.fabrica_galactica.archive." + key), false));
        }
    }

    /** O que não coube no jogador volta para a rede ou, se ela encheu, cai no chão. */
    private void giveBack(StorageNetwork network, ItemStack stack) {
        ItemStack rest = stack.isEmpty() ? stack : network.receive(stack, false);
        if (!rest.isEmpty()) {
            player.drop(rest, false);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (slot instanceof CraftedSlot crafted) {
            if (terminal != null) {
                craftStack(crafted);
            }
            return ItemStack.EMPTY;
        }
        // O cliente não sabe quanto a rede aceita: espera o servidor.
        if (terminal != null) {
            slot.set(network().receive(slot.getItem(), false));
            slot.setChanged();
        }
        return ItemStack.EMPTY;
    }

    // ---------------------------------------------------------------- bancada

    private List<ItemStack> gridItems() {
        List<ItemStack> items = NonNullList.withSize(PatternData.GRID, ItemStack.EMPTY);
        for (int i = 0; i < PatternData.GRID; i++) {
            items.set(i, grid.getItem(i));
        }
        return items;
    }

    private void updateResult() {
        if (terminal == null || busy) {
            return;
        }
        // A última receita é testada primeiro, que é quase sempre a certa.
        recipe = player.level().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, gridItems()), player.level(), recipe).orElse(null);
        ItemStack made = recipe == null || !result.setRecipeUsed(player.level(), (ServerPlayer) player, recipe) ? ItemStack.EMPTY
                : recipe.value().assemble(CraftingInput.of(3, 3, gridItems()), player.level().registryAccess());
        result.setItem(0, made.isItemEnabled(player.level().enabledFeatures()) ? made : ItemStack.EMPTY);
    }

    /** Gasta a grade uma vez e repõe da rede o que acabou, para dar para continuar fazendo. */
    private void consume() {
        CraftingInput.Positioned placed = CraftingInput.ofPositioned(3, 3, gridItems());
        List<ItemStack> left = recipe == null ? NonNullList.withSize(placed.input().size(), ItemStack.EMPTY) : recipe.value().getRemainingItems(placed.input());
        StorageNetwork network = network();
        ItemStack[] next = new ItemStack[PatternData.GRID];
        for (int i = 0; i < PatternData.GRID; i++) {
            next[i] = grid.getItem(i).copy();
        }
        for (int y = 0; y < placed.input().height(); y++) {
            for (int x = 0; x < placed.input().width(); x++) {
                int slot = x + placed.left() + (y + placed.top()) * 3;
                ItemStack rest = left.get(x + y * placed.input().width());
                ItemStack before = next[slot];
                if (!before.isEmpty()) {
                    ItemKey key = ItemKey.of(before);
                    before.shrink(1);
                    if (before.isEmpty() && rest.isEmpty()) {
                        next[slot] = refill(network, key);
                    }
                }
                if (rest.isEmpty()) {
                    continue;
                }
                if (next[slot].isEmpty()) {
                    next[slot] = rest;
                } else if (ItemStack.isSameItemSameComponents(next[slot], rest) && next[slot].getCount() + rest.getCount() <= rest.getMaxStackSize()) {
                    next[slot].grow(rest.getCount());
                } else if (!player.getInventory().add(rest)) {
                    giveBack(network, rest);
                }
            }
        }
        busy = true;
        for (int i = 0; i < PatternData.GRID; i++) {
            grid.setItem(i, next[i]);
        }
        busy = false;
        updateResult();
    }

    private void crafted(ItemStack stack) {
        stack.onCraftedBy(player.level(), player, stack.getCount());
        EventHooks.firePlayerCraftingEvent(player, stack, grid);
        result.awardUsedRecipes(player, gridItems());
        consume();
    }

    /** Shift no produto: faz até uma pilha, enquanto houver material e lugar. */
    private void craftStack(CraftedSlot slot) {
        ItemStack first = slot.getItem().copy();
        int limit = Math.max(1, first.getMaxStackSize() / first.getCount());
        for (int i = 0; i < limit; i++) {
            ItemStack made = slot.getItem().copy();
            if (made.isEmpty() || !ItemStack.isSameItemSameComponents(made, first) || !fits(made)) {
                return;
            }
            crafted(made);
            moveItemStackTo(made, 0, gridStart, true);
        }
    }

    private boolean fits(ItemStack stack) {
        int room = 0;
        for (int i = 0; i < gridStart; i++) {
            ItemStack there = slots.get(i).getItem();
            room += there.isEmpty() ? stack.getMaxStackSize() : ItemStack.isSameItemSameComponents(there, stack) ? stack.getMaxStackSize() - there.getCount() : 0;
        }
        return room >= stack.getCount();
    }

    private void clearGrid(StorageNetwork network) {
        if (!crafting) {
            return;
        }
        for (int i = 0; i < PatternData.GRID; i++) {
            ItemStack rest = network.receive(grid.getItem(i).copy(), false);
            if (!rest.isEmpty()) {
                player.getInventory().add(rest);
            }
            grid.setItem(i, rest);
        }
    }

    /** Monta na grade uma receita do JEI, com itens da rede e do inventário. */
    public void fill(Player player, List<List<ItemStack>> recipe) {
        if (terminal == null || !crafting) {
            return;
        }
        StorageNetwork network = network();
        clearGrid(network);
        busy = true;
        for (int i = 0; i < Math.min(recipe.size(), PatternData.GRID); i++) {
            if (!grid.getItem(i).isEmpty()) {
                continue;
            }
            for (ItemStack option : recipe.get(i)) {
                if (option.isEmpty()) {
                    continue;
                }
                ItemKey key = ItemKey.of(option);
                if (network.extract(key, 1, false) == 1 || fromInventory(player, option)) {
                    grid.setItem(i, key.toStack(1));
                    break;
                }
            }
        }
        busy = false;
        updateResult();
    }

    private static boolean fromInventory(Player player, ItemStack wanted) {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (ItemStack.isSameItemSameComponents(stack, wanted)) {
                player.getInventory().removeItem(i, 1);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof CraftedSlot);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (terminal != null && crafting) {
            terminal.grid().removeListener(listener);
        }
    }

    /** Produto da bancada. */
    private class CraftedSlot extends Slot {
        CraftedSlot(Container container, int x, int y) {
            super(container, 0, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public ItemStack remove(int amount) {
            // Sempre o produto inteiro: metade de uma receita não existe.
            return super.remove(getItem().getCount());
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            if (terminal != null) {
                crafted(stack);
            }
            super.onTake(player, stack);
        }
    }
}

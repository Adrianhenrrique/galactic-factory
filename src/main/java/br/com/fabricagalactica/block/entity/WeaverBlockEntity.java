package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.menu.WeaverMenu;
import br.com.fabricagalactica.recipe.ProcessingRecipe;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.ItemKey;
import br.com.fabricagalactica.storage.PatternData;
import br.com.fabricagalactica.storage.StorageNetwork;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/**
 * Lê os padrões e trabalha. Receita de bancada ele mesmo faz; receita de máquina ele entrega na máquina encostada, de qualquer mod,
 * e busca o produto quando fica pronto.
 */
public class WeaverBlockEntity extends NetworkNodeBlockEntity implements MenuProvider {
    public static final int PATTERNS = 9;
    /** Ticks por trabalho de bancada, seja qual for o tamanho do lote. */
    private static final int WORK = 10;
    private static final int COLLECT = 5;
    /** Ticks sem perguntar de novo para máquinas que estavam cheias. */
    private static final int REST = 4;
    private static final int MOST_REFUSED = 64;

    private final ItemStackHandler patterns = new ItemStackHandler(PATTERNS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            read = null;
            if (level != null && !level.isClientSide && current() != null) {
                current().refreshPatterns();
            }
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return PatternData.of(stack) != null;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    private final IItemHandler items = new NetworkHandler(this, false);
    private final Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> neighbors = new EnumMap<>(Direction.class);
    private List<PatternData> read;
    /** Produtos de receitas de máquina: só isto é buscado nas máquinas. */
    private final Set<ItemKey> wanted = new HashSet<>();
    /** Produtos de padrões que ignoram os dados: qualquer versão. Verdadeiro se o item também é ingrediente. */
    private final Map<Item, Boolean> wantedAny = new HashMap<>();
    /** Pronto, esperando o tempo de trabalho ou lugar na rede. */
    private final List<ItemStack> done = new ArrayList<>();
    /** Ingredientes que a máquina prometeu aceitar e não aceitou inteiros. */
    private final List<ItemStack> stuck = new ArrayList<>();
    private Set<MachineType> beside = Set.of();
    private RecipeManager recipes;
    private boolean auto = true;
    private int learned;
    private int work;
    private int next;
    /** O que nenhuma máquina quis agora há pouco, e até quando nem perguntar. Muitos pedidos dividem o mesmo padrão. */
    private final Map<PatternData, Long> refused = new IdentityHashMap<>();

    public WeaverBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.WEAVER_BE.get(), pos, state);
    }

    public ItemStackHandler patternSlots() {
        return patterns;
    }

    public IItemHandler items() {
        return items;
    }

    public List<PatternData> patterns() {
        if (read == null) {
            read = new ArrayList<>();
            wanted.clear();
            wantedAny.clear();
            for (int slot = 0; slot < PATTERNS; slot++) {
                PatternData pattern = PatternData.of(patterns.getStackInSlot(slot));
                if (pattern != null) {
                    read.add(pattern);
                }
            }
            beside = machines();
            recipes = level.getRecipeManager();
            learned = 0;
            for (PatternData pattern : beside.isEmpty() ? List.<PatternData>of() : learn(beside)) {
                if (!read.contains(pattern)) {
                    read.add(pattern);
                    learned++;
                }
            }
            read.stream().filter(PatternData::machine).forEach(pattern -> wanted.addAll(pattern.products().keySet()));
            read.stream().filter(pattern -> pattern.machine() && pattern.loose()).forEach(pattern -> pattern.outputs().forEach(output ->
                    wantedAny.merge(output.getItem(), pattern.grid().stream().anyMatch(input -> input.is(output.getItem())), Boolean::logicalOr)));
        }
        return read;
    }

    /** Verdadeiro: aprende sozinho as receitas das máquinas do mod encostadas nele. */
    public boolean auto() {
        return auto;
    }

    public void setAuto(boolean auto) {
        this.auto = auto;
        reread();
    }

    /** Quantas receitas veio aprendendo sozinho. */
    public int learned() {
        patterns();
        return learned;
    }

    public int freeSlot() {
        for (int slot = 0; slot < PATTERNS; slot++) {
            if (patterns.getStackInSlot(slot).isEmpty()) {
                return slot;
            }
        }
        return -1;
    }

    /** Tem encostada uma máquina que aceitaria os ingredientes agora? */
    public boolean serves(PatternData pattern) {
        for (Direction side : Direction.values()) {
            IItemHandler handler = neighbor(side);
            if (handler != null && accepts(handler, pattern)) {
                return true;
            }
        }
        return false;
    }

    private void reread() {
        read = null;
        setChanged();
        if (level != null && !level.isClientSide && current() != null) {
            current().refreshPatterns();
        }
    }

    private Set<MachineType> machines() {
        Set<MachineType> found = EnumSet.noneOf(MachineType.class);
        for (Direction side : auto ? Direction.values() : new Direction[0]) {
            BlockPos pos = worldPosition.relative(side);
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof MachineBlockEntity machine && !machine.closed(side.getOpposite())) {
                found.add(machine.machine());
            }
        }
        return found;
    }

    /**
     * Uma receita por produto, a principal: fazer poeira com cristal, por exemplo, só com um padrão, para a rede não gastar sozinha
     * o que é raro.
     */
    private List<PatternData> learn(Set<MachineType> machines) {
        List<RecipeHolder<ProcessingRecipe>> recipes = level.getRecipeManager().getAllRecipesFor(ModRegistry.PROCESSING.get()).stream()
                .filter(holder -> machines.contains(holder.value().machine()) && !holder.value().ingredients().isEmpty())
                .sorted(Comparator.comparing((RecipeHolder<ProcessingRecipe> holder) -> !holder.id().getNamespace().equals(FabricaGalactica.ID))
                        .thenComparing(holder -> holder.id().getPath().startsWith("compat/")).thenComparing(RecipeHolder::id)).toList();
        Set<ItemKey> products = new HashSet<>();
        List<PatternData> found = new ArrayList<>();
        for (RecipeHolder<ProcessingRecipe> holder : recipes) {
            List<ItemStack> grid = new ArrayList<>();
            for (SizedIngredient ingredient : holder.value().ingredients()) {
                ItemStack[] options = ingredient.getItems();
                grid.add(options.length == 0 ? ItemStack.EMPTY : options[0].copyWithCount(ingredient.count()));
            }
            if (grid.stream().noneMatch(ItemStack::isEmpty) && products.add(ItemKey.of(holder.value().result()))) {
                found.add(new PatternData(true, List.copyOf(grid), List.of(holder.value().result().copy())));
            }
        }
        return found;
    }

    public boolean idle() {
        return work == 0 && done.isEmpty();
    }

    /** Começa um lote de bancada. Os ingredientes já foram gastos. */
    public void weave(List<ItemStack> outputs, int times) {
        for (ItemStack output : outputs) {
            for (int left = output.getCount() * times; left > 0; left -= output.getMaxStackSize()) {
                done.add(output.copyWithCount(Math.min(left, output.getMaxStackSize())));
            }
        }
        work = WORK;
        setChanged();
    }

    private IItemHandler neighbor(Direction side) {
        BlockPos pos = worldPosition.relative(side);
        // Outro bloco da rede não é uma máquina: entregar nele seria devolver para o estoque.
        if (!level.isLoaded(pos) || level.getBlockEntity(pos) instanceof NetworkNodeBlockEntity) {
            return null;
        }
        // Nas máquinas do mod o Tecelão entrega e busca por qualquer lado que não esteja fechado: ele é os dois ao mesmo tempo.
        if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            return machine.closed(side.getOpposite()) ? null : machine.automation();
        }
        // As fornalhas do jogo recebem por cima e entregam por baixo. Um Tecelão encostado em qualquer lado faz as duas coisas.
        if (level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace) {
            return new InvWrapper(furnace);
        }
        return neighbors.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, (ServerLevel) level,
                worldPosition.relative(key), key.getOpposite())).getCapability();
    }

    /** Entrega os ingredientes de uma volta em uma máquina encostada. Falso se nenhuma aceitar tudo agora. */
    public boolean push(PatternData pattern) {
        long now = level.getGameTime();
        if (!stuck.isEmpty() || refused.getOrDefault(pattern, now) > now) {
            return false;
        }
        Direction[] sides = Direction.values();
        for (int i = 0; i < sides.length; i++) {
            IItemHandler handler = neighbor(sides[(next + i) % sides.length]);
            if (handler == null || !accepts(handler, pattern)) {
                continue;
            }
            // Reveza entre máquinas iguais.
            next = (next + i + 1) % sides.length;
            for (Object2LongMap.Entry<ItemKey> input : pattern.inputs().object2LongEntrySet()) {
                ItemStack rest = ItemHandlerHelper.insertItem(handler, input.getKey().toStack(input.getLongValue()), false);
                if (!rest.isEmpty()) {
                    stuck.add(rest);
                }
            }
            setChanged();
            return true;
        }
        if (refused.size() >= MOST_REFUSED) {
            refused.clear();
        }
        refused.put(pattern, now + REST);
        return false;
    }

    private static boolean accepts(IItemHandler handler, PatternData pattern) {
        for (Object2LongMap.Entry<ItemKey> input : pattern.inputs().object2LongEntrySet()) {
            if (!ItemHandlerHelper.insertItem(handler, input.getKey().toStack(input.getLongValue()), true).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void serverTick() {
        super.serverTick();
        if (work > 0) {
            work--;
        }
        if (work == 0 && !done.isEmpty()) {
            StorageNetwork network = network();
            done.replaceAll(stack -> network.receive(stack, false));
            done.removeIf(ItemStack::isEmpty);
            setChanged();
        }
        if ((level.getGameTime() + worldPosition.asLong()) % COLLECT == 0) {
            retry();
            // Puseram ou tiraram uma máquina, ou usaram o /reload.
            if (read != null && (recipes != level.getRecipeManager() || !beside.equals(machines()))) {
                reread();
            }
            collect();
        }
    }

    private void retry() {
        if (stuck.isEmpty()) {
            return;
        }
        for (Direction side : Direction.values()) {
            IItemHandler handler = neighbor(side);
            if (handler != null) {
                stuck.replaceAll(stack -> ItemHandlerHelper.insertItem(handler, stack, false));
                stuck.removeIf(ItemStack::isEmpty);
            }
        }
        setChanged();
    }

    private boolean wants(IItemHandler handler, int slot, ItemStack stack) {
        Boolean used = wantedAny.get(stack.getItem());
        // Se o mesmo item entra e sai, por exemplo para encantar, só vale o que está em um slot de saída.
        return used == null ? wanted.contains(ItemKey.of(stack)) : !used || !handler.isItemValid(slot, stack);
    }

    private void collect() {
        patterns();
        if (wanted.isEmpty()) {
            return;
        }
        StorageNetwork network = network();
        if (!network.online()) {
            return;
        }
        for (Direction side : Direction.values()) {
            IItemHandler handler = neighbor(side);
            if (handler == null) {
                continue;
            }
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack there = handler.extractItem(slot, 64, true);
                if (there.isEmpty() || !wants(handler, slot, there)) {
                    continue;
                }
                int fits = there.getCount() - network.receive(there, true).getCount();
                if (fits > 0) {
                    ItemStack rest = network.receive(handler.extractItem(slot, fits, false), false);
                    if (!rest.isEmpty()) {
                        done.add(rest);
                    }
                }
            }
        }
    }

    @Override
    public void dropContents() {
        List<ItemStack> all = new ArrayList<>(done);
        all.addAll(stuck);
        for (int slot = 0; slot < PATTERNS; slot++) {
            all.add(patterns.getStackInSlot(slot));
        }
        all.forEach(stack -> Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack));
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new WeaverMenu(id, inventory, this);
    }

    private static ListTag save(List<ItemStack> stacks, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        stacks.forEach(stack -> list.add(stack.save(registries)));
        return list;
    }

    private static void load(ListTag list, List<ItemStack> stacks, HolderLookup.Provider registries) {
        stacks.clear();
        for (Tag tag : list) {
            ItemStack.parse(registries, tag).ifPresent(stacks::add);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("patterns", patterns.serializeNBT(registries));
        tag.put("done", save(done, registries));
        tag.put("stuck", save(stuck, registries));
        tag.putInt("work", work);
        tag.putBoolean("auto", auto);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        patterns.deserializeNBT(registries, tag.getCompound("patterns"));
        read = null;
        load(tag.getList("done", Tag.TAG_COMPOUND), done, registries);
        load(tag.getList("stuck", Tag.TAG_COMPOUND), stuck, registries);
        work = tag.getInt("work");
        auto = !tag.contains("auto") || tag.getBoolean("auto");
    }
}

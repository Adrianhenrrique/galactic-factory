package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.MachineBlock;
import br.com.fabricagalactica.block.MachineTier;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.block.Side;
import br.com.fabricagalactica.block.SideConfig;
import br.com.fabricagalactica.block.SideMode;
import br.com.fabricagalactica.menu.MachineMenu;
import br.com.fabricagalactica.recipe.MachineInput;
import br.com.fabricagalactica.recipe.ProcessingRecipe;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

public class MachineBlockEntity extends BlockEntity implements MenuProvider {
    public static final int OUTPUT = MachineType.MAX_INPUTS;
    public static final int SLOTS = OUTPUT + 1;
    /** Duração do clarão de subir de nível, em ticks. */
    private static final int FLASH = 24;
    /** Intervalo do trabalho caro (vizinhos, céu e busca de receita), para não pesar no TPS. */
    private static final int SLOW_INTERVAL = 10;
    /** Tempo parado antes de apagar, para a máquina não piscar entre dois itens. */
    private static final int LIT_DELAY = 60;
    /** A partir desta altura conta como órbita. */
    private static final int ORBIT = 200;

    public enum Status { IDLE, RUNNING, NO_ENERGY, OUTPUT_FULL, NO_SKY }

    private final MachineType machine;
    private final EnergyBuffer energy = new EnergyBuffer(MachineTier.BASIC.capacity(), MachineTier.BASIC.maxReceive(), 0, this::markUnsaved);
    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            recipeDirty = true;
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return level != null && ProcessingRecipe.isValidInput(level, machine, slot, stack);
        }
    };
    /** Slot 0: velocidade. Slot 1: eficiência. Fica fora dos canos e do inventário principal. */
    private final ItemStackHandler upgrades = new UpgradeHandler() {
        @Override
        protected void onContentsChanged(int slot) {
            recipeDirty = true;
            setChanged();
        }
    };
    private final IItemHandler automation = new AutomationHandler(null);
    /** Um acesso por lado, cada um com as suas regras. */
    private final Map<Direction, IItemHandler> sided = new EnumMap<>(Direction.class);
    private final SideConfig sides = SideConfig.rightOutput(SideMode.FREE);

    private final MachineAnimation animation = new MachineAnimation();

    private RecipeHolder<ProcessingRecipe> recipe;
    private ResourceLocation lastRecipe;
    private boolean recipeDirty = true;
    /** De onde veio a receita atual. O /reload troca este objeto inteiro. */
    private RecipeManager recipes;
    private final Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> neighbors = new EnumMap<>(Direction.class);
    private boolean seesSky;
    /** Contas da receita atual, refeitas de tempos em tempos: receita, melhorias, nível e configuração mudam pouco. */
    private int cost;
    private int duration;
    private int progress;
    private int idleTicks;
    /** Só no cliente. */
    private int flash;
    private Status status = Status.IDLE;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> recipe == null ? 0 : duration(recipe.value());
                // O jogo manda só 16 bits por número: a energia vai em duas metades.
                case 2 -> energy.getEnergyStored() & 0xFFFF;
                case 3 -> status.ordinal();
                case 4 -> sides.packed();
                case 5 -> energy.getEnergyStored() >>> 16;
                case 6 -> tier().ordinal();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return MachineMenu.DATA_COUNT;
        }
    };

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.MACHINE_BE.get(), pos, state);
        this.machine = ((MachineBlock) state.getBlock()).machine();
        energy.resize(tier().capacity(), tier().maxReceive());
    }

    public MachineTier tier() {
        return getBlockState().getValue(MachineBlock.TIER);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        MachineTier before = tier();
        super.setBlockState(state);
        if (tier() != before) {
            energy.resize(tier().capacity(), tier().maxReceive());
            flash = tier().compareTo(before) > 0 ? FLASH : 0;
            recipeDirty = true;
        }
    }

    /** De 1 a 0 logo depois de subir de nível. */
    public float flash(float partialTick) {
        return Math.max(0, flash - partialTick) / FLASH;
    }

    public MachineType machine() {
        return machine;
    }

    public ItemStackHandler upgrades() {
        return upgrades;
    }

    public MachineAnimation animation() {
        return animation;
    }

    public void clientTick() {
        animation.tick(getBlockState().getValue(MachineBlock.LIT));
        flash = Math.max(0, flash - 1);
    }

    /** Sem lado, valem as regras gerais: entra ingrediente e sai produto. */
    public IItemHandler automation() {
        return automation;
    }

    public IItemHandler automation(Direction side) {
        return side == null ? automation : sided.computeIfAbsent(side, AutomationHandler::new);
    }

    public SideConfig sides() {
        return sides;
    }

    public boolean closed(Direction side) {
        return mode(side) == SideMode.CLOSED;
    }

    private SideMode mode(Direction side) {
        return sides.get(Side.of(getBlockState().getValue(MachineBlock.FACING), side));
    }

    /** Botão da tela de lados. */
    public boolean pressSide(int button) {
        if (!sides.press(button, true)) {
            return false;
        }
        setChanged();
        return true;
    }

    public EnergyBuffer energy() {
        return energy;
    }

    private void markUnsaved() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    public void serverTick() {
        boolean slowTick = (level.getGameTime() + worldPosition.asLong()) % SLOW_INTERVAL == 0;
        if (slowTick) {
            seesSky = machine.needsSky() && level.canSeeSky(worldPosition.above());
            moveItems();
            shareEnergy();
            recipeDirty |= recipes != level.getRecipeManager();
            measure();
        }
        if (recipeDirty) {
            findRecipe();
        }
        status = work();
        updateLit();
    }

    private void findRecipe() {
        recipeDirty = false;
        recipes = level.getRecipeManager();
        recipe = ProcessingRecipe.find(level, input()).orElse(null);
        if (recipe == null) {
            progress = 0;
            lastRecipe = null;
        } else {
            if (lastRecipe != null && !lastRecipe.equals(recipe.id())) {
                progress = 0;
            }
            lastRecipe = recipe.id();
        }
        measure();
    }

    private void measure() {
        if (recipe != null) {
            cost = cost(recipe.value());
            duration = duration(recipe.value());
        }
    }

    private MachineInput input() {
        return new MachineInput(machine,
                List.of(items.getStackInSlot(0), items.getStackInSlot(1), items.getStackInSlot(2)));
    }

    private Status work() {
        if (recipe == null) {
            return Status.IDLE;
        }
        if (machine.needsSky() && !seesSky) {
            return Status.NO_SKY;
        }
        ProcessingRecipe current = recipe.value();
        if (!fitsOutput(current.result())) {
            return Status.OUTPUT_FULL;
        }
        if (energy.getEnergyStored() < cost) {
            return Status.NO_ENERGY;
        }
        // Se outro mod mexeu nas pilhas sem avisar, nada é fabricado de graça.
        if (progress + 1 >= duration && !current.matches(input(), level)) {
            recipeDirty = true;
            return Status.IDLE;
        }
        if (cost > 0) {
            // Gastar energia já marca o chunk para salvar.
            energy.add(-cost);
        } else {
            markUnsaved();
        }
        progress++;
        if (progress >= duration) {
            progress = 0;
            craft(current);
        }
        return Status.RUNNING;
    }

    private int cost(ProcessingRecipe recipe) {
        double upgraded = (1 + 0.75 * upgrades.getStackInSlot(UpgradeHandler.SPEED).getCount())
                * Math.pow(0.8, upgrades.getStackInSlot(UpgradeHandler.EFFICIENCY).getCount());
        return (int) Math.ceil(recipe.energyPerTick() * Config.ENERGY_COST.get() * upgraded * tier().cost());
    }

    /** Resumo para mostrar fora da tela da máquina, como na caixa do Jade. */
    public void writeStatus(CompoundTag tag) {
        tag.putInt("status", status.ordinal());
        tag.putInt("sides", sides.packed());
        if (recipe != null) {
            tag.putString("product", recipe.value().result().getDescriptionId());
            tag.putInt("progress", progress);
            tag.putInt("duration", duration(recipe.value()));
            tag.putInt("cost", cost(recipe.value()));
        }
    }

    /** Lá no alto, mais perto das estrelas, o Coletor rende mais. */
    private double orbit() {
        return machine.needsSky() && worldPosition.getY() >= ORBIT ? Config.ORBIT_SPEED.get() : 1;
    }

    private int duration(ProcessingRecipe recipe) {
        double speed = 1 + 0.5 * upgrades.getStackInSlot(UpgradeHandler.SPEED).getCount();
        return Math.max(1, (int) Math.round(recipe.time() / (Config.SPEED.get() * speed * tier().speed() * orbit())));
    }

    private boolean fitsOutput(ItemStack result) {
        ItemStack output = items.getStackInSlot(OUTPUT);
        return output.isEmpty() || (ItemStack.isSameItemSameComponents(output, result)
                && output.getCount() + result.getCount() <= output.getMaxStackSize());
    }

    private void craft(ProcessingRecipe current) {
        for (int slot = 0; slot < current.ingredients().size(); slot++) {
            items.extractItem(slot, current.ingredients().get(slot).count(), false);
        }
        ItemStack output = items.getStackInSlot(OUTPUT);
        items.setStackInSlot(OUTPUT, output.isEmpty()
                ? current.result().copy()
                : output.copyWithCount(output.getCount() + current.result().getCount()));
    }

    /** Linha de montagem: entrega e puxa dos blocos encostados, conforme o modo de cada lado. */
    private void moveItems() {
        for (Side side : Side.values()) {
            SideMode mode = sides.get(side);
            if (mode == SideMode.OUTPUT) {
                pushOutput(side.direction(getBlockState().getValue(MachineBlock.FACING)));
            } else if (mode == SideMode.INPUT) {
                pullInput(side.direction(getBlockState().getValue(MachineBlock.FACING)));
            }
        }
    }

    /** Nulo sem inventário ali, ou com o vizinho em chunk descarregado. */
    private IItemHandler neighbor(Direction side) {
        return neighbors.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, (ServerLevel) level,
                worldPosition.relative(key), key.getOpposite())).getCapability();
    }

    private void pushOutput(Direction side) {
        ItemStack output = items.getStackInSlot(OUTPUT);
        if (output.isEmpty()) {
            return;
        }
        IItemHandler handler = neighbor(side);
        if (handler == null) {
            return;
        }
        int accepted = output.getCount() - ItemHandlerHelper.insertItem(handler, output.copy(), true).getCount();
        if (accepted <= 0) {
            return;
        }
        // Retira antes de entregar: se o vizinho puxar deste slot durante a entrega, nada duplica nem se perde.
        ItemStack rest = ItemHandlerHelper.insertItem(handler, items.extractItem(OUTPUT, accepted, false), false);
        giveBack(rest);
    }

    private void giveBack(ItemStack rest) {
        if (!rest.isEmpty()) {
            items.setStackInSlot(OUTPUT, rest.copyWithCount(items.getStackInSlot(OUTPUT).getCount() + rest.getCount()));
        }
    }

    /** Puxa até uma pilha por vez do primeiro slot do vizinho que serve para a máquina. */
    private void pullInput(Direction side) {
        boolean room = false;
        for (int slot = 0; slot < machine.inputs(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            room |= stack.isEmpty() || stack.getCount() < stack.getMaxStackSize();
        }
        IItemHandler handler = room ? neighbor(side) : null;
        if (handler == null) {
            return;
        }
        for (int from = 0; from < handler.getSlots(); from++) {
            ItemStack offered = handler.extractItem(from, 64, true);
            if (offered.isEmpty()) {
                continue;
            }
            for (int slot = 0; slot < machine.inputs(); slot++) {
                int fits = offered.getCount() - automation.insertItem(slot, offered, true).getCount();
                if (fits > 0) {
                    ItemStack taken = handler.extractItem(from, fits, false);
                    ItemStack rest = automation.insertItem(slot, taken, false);
                    if (!rest.isEmpty() && !(rest = ItemHandlerHelper.insertItem(handler, rest, false)).isEmpty()) {
                        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), rest);
                    }
                    return;
                }
            }
        }
    }

    /** Máquinas encostadas igualam quanto cada uma está cheia, então a linha funciona sem cabos, mesmo com níveis diferentes. */
    private void shareEnergy() {
        for (Direction side : Direction.values()) {
            BlockPos target = worldPosition.relative(side);
            if (level.isLoaded(target) && level.getBlockEntity(target) instanceof MachineBlockEntity other) {
                long mine = energy.getMaxEnergyStored();
                long theirs = other.energy.getMaxEnergyStored();
                int moved = (int) ((energy.getEnergyStored() * theirs - other.energy.getEnergyStored() * mine) / (mine + theirs));
                if (moved > 0) {
                    energy.add(-moved);
                    other.energy.add(moved);
                }
            }
        }
    }

    private void updateLit() {
        idleTicks = status == Status.RUNNING ? 0 : Math.min(idleTicks + 1, LIT_DELAY);
        BlockState state = getBlockState();
        boolean lit = state.getValue(MachineBlock.LIT);
        boolean shouldBeLit = status == Status.RUNNING || (lit && idleTicks < LIT_DELAY);
        if (lit != shouldBeLit) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, shouldBeLit), 3);
        }
    }

    public void dropContents() {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    items.getStackInSlot(slot));
        }
        for (int slot = 0; slot < upgrades.getSlots(); slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    upgrades.getStackInSlot(slot));
        }
    }

    public int comparatorSignal() {
        return ItemHandlerHelper.calcRedstoneFromInventory(items);
    }

    @Override
    public Component getDisplayName() {
        return tier().name(getBlockState().getBlock().getName());
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineMenu(id, inventory, machine, items, upgrades, data, worldPosition, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.put("upgrades", upgrades.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
        tag.putInt("sides", sides.packed());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        // Máquinas salvas antes da 1.2 não têm este campo.
        if (tag.contains("upgrades")) {
            upgrades.deserializeNBT(registries, tag.getCompound("upgrades"));
        }
        energy.set(tag.getInt("energy"));
        progress = tag.getInt("progress");
        // Máquinas salvas antes da 0.3 não têm lados.
        if (tag.contains("sides")) {
            sides.load(tag.getInt("sides"));
        }
        recipeDirty = true;
    }

    /** O que canos e funis enxergam: entram só ingredientes válidos e sai só o produto, se o lado deixar. */
    private class AutomationHandler implements IItemHandler, PreferredTarget {
        private final Direction side;

        AutomationHandler(Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack.isEmpty() || !isItemValid(slot, stack) ? stack : items.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == OUTPUT && (side == null || mode(side).out()) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return level != null && slot < OUTPUT && (side == null || mode(side).in()) && ProcessingRecipe.fitsWith(level, input(), slot, stack);
        }
    }
}

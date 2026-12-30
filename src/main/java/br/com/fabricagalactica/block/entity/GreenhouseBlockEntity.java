package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.StarBloomBlock;
import br.com.fabricagalactica.menu.GreenhouseMenu;
import br.com.fabricagalactica.registry.ModFluids;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

/** Cultiva Flores Estelares e colhe sozinha. À noite usa as estrelas de graça; fora disso, gasta energia para imitar a luz delas. */
public class GreenhouseBlockEntity extends GadgetBlockEntity {
    public static final int SLOTS = 10;
    public static final int MAX_SEEDS = 4;
    public static final int CAPACITY = 50_000;
    public static final int NEBULA = 4_000;
    public static final int COST = 40;

    public static final int NO_SEED = 0;
    public static final int NO_LIGHT = 1;
    public static final int FULL = 2;
    public static final int STARS = 3;
    public static final int LAMPS = 4;

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, 1_000, 0, this::markUnsaved);
    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && stack.is(ModRegistry.STAR_SEED.get());
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? MAX_SEEDS : super.getSlotLimit(slot);
        }
    };
    /** Canos põem semente e tiram o que foi colhido. */
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return items.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == 0 ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return items.isItemValid(slot, stack);
        }
    };
    /** Nebulosa líquida dobra a velocidade, gastando 1 mB por tick. */
    private final FluidTank nebula = new FluidTank(NEBULA, stack -> stack.is(ModFluids.NEBULA.still.get())) {
        @Override
        protected void onContentsChanged() {
            markUnsaved();
        }
    };
    private int progress;
    private int state;
    private boolean starlight;
    /** O tamanho da planta que o cliente mostra, ou -1 sem semente. */
    private int stage = -1;

    public GreenhouseBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.GREENHOUSE_BE.get(), pos, state);
    }

    public FluidTank nebula() {
        return nebula;
    }

    /** Quanto cresce neste tick. */
    private int speed() {
        return nebula.drain(1, FluidTank.FluidAction.EXECUTE).isEmpty() ? 1 : 2;
    }

    public EnergyBuffer energy() {
        return energy;
    }

    public ItemStackHandler items() {
        return items;
    }

    public IItemHandler automation() {
        return automation;
    }

    public int state() {
        return state;
    }

    public int stage() {
        return stage;
    }

    public int percent() {
        return Math.min(100, progress * 100 / Config.GREENHOUSE_TICKS.get());
    }

    @Override
    public void serverTick() {
        if ((level.getGameTime() + worldPosition.asLong()) % 20 == 0) {
            starlight = StarBloomBlock.starlight(level, worldPosition.above());
        }
        int seeds = items.getStackInSlot(0).getCount();
        if (seeds == 0) {
            progress = 0;
            state = NO_SEED;
        } else if (progress >= Config.GREENHOUSE_TICKS.get()) {
            state = harvest(seeds) ? state : FULL;
        } else if (starlight) {
            state = STARS;
            progress += speed();
        } else if (energy.getEnergyStored() >= COST) {
            state = LAMPS;
            energy.add(-COST);
            progress += speed();
        } else {
            state = NO_LIGHT;
        }
        setLit(state >= STARS);
        int now = seeds == 0 ? -1 : Math.min(3, progress * 4 / Config.GREENHOUSE_TICKS.get());
        if (now != stage) {
            stage = now;
            sync();
        }
    }

    /** De 1 a 3 de Poeira por semente. Só colhe se o máximo couber. */
    private boolean harvest(int seeds) {
        IItemHandler output = new RangedWrapper(items, 1, SLOTS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return true;
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return put(slot + 1, stack, simulate);
            }
        };
        if (!ItemHandlerHelper.insertItem(output, new ItemStack(ModRegistry.STARDUST.get(), seeds * 3), true).isEmpty()) {
            return false;
        }
        int dust = 0;
        for (int i = 0; i < seeds; i++) {
            dust += 1 + level.random.nextInt(3);
        }
        ItemHandlerHelper.insertItem(output, new ItemStack(ModRegistry.STARDUST.get(), dust), false);
        progress = 0;
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.5F, 1.5F);
        return true;
    }

    /** Põe na saída sem passar pela regra de que ali não entra nada. */
    private ItemStack put(int slot, ItemStack stack, boolean simulate) {
        ItemStack there = items.getStackInSlot(slot);
        if (!there.isEmpty() && !ItemStack.isSameItemSameComponents(there, stack)) {
            return stack;
        }
        int fits = Math.min(stack.getCount(), stack.getMaxStackSize() - there.getCount());
        if (fits > 0 && !simulate) {
            items.setStackInSlot(slot, stack.copyWithCount(there.getCount() + fits));
        }
        return stack.copyWithCount(stack.getCount() - fits);
    }

    @Override
    public void dropContents() {
        for (int slot = 0; slot < SLOTS; slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(slot));
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new GreenhouseMenu(id, inventory, this);
    }

    @Override
    protected void shared(CompoundTag tag) {
        tag.putInt("stage", stage);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        shared(tag);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
        tag.put("nebula", nebula.writeToNBT(registries, new CompoundTag()));
        tag.put("items", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stage = tag.contains("stage") ? tag.getInt("stage") : -1;
        energy.set(tag.getInt("energy"));
        progress = tag.getInt("progress");
        nebula.readFromNBT(registries, tag.getCompound("nebula"));
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
    }
}

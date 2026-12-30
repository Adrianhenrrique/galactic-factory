package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.fluid.Condensing;
import br.com.fabricagalactica.fluid.FluidFlow;
import br.com.fabricagalactica.menu.CondenserMenu;
import br.com.fabricagalactica.menu.PanelMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Derrete itens em líquido e entrega sozinho para o que estiver encostado. */
public class CondenserBlockEntity extends FluidPanelBlockEntity {
    public static final int CAPACITY = 100_000;
    public static final int TANK = 16_000;
    public static final int TIME = 40;
    private static final int PUSH = 500;

    private final FluidFlow.Neighbors neighbors = new FluidFlow.Neighbors();

    private final ItemStackHandler items = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return Condensing.of(stack) != null;
        }
    };
    private final IFluidHandler output = new FluidFlow.Output(tank);
    private int progress;

    public CondenserBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.CONDENSER_BE.get(), pos, state, CAPACITY, 5_000, 0, TANK, stack -> true);
    }

    public ItemStackHandler items() {
        return items;
    }

    public IFluidHandler output() {
        return output;
    }

    @Override
    public void serverTick() {
        Condensing recipe = Condensing.of(items.getStackInSlot(0));
        int cost = recipe == null ? 0 : Math.ceilDiv(recipe.energy(), TIME);
        // Líquido diferente do que está no tanque espera o tanque esvaziar.
        boolean running = recipe != null && energy.getEnergyStored() >= cost && tank.fill(recipe.result(), FluidTank.FluidAction.SIMULATE) == recipe.amount();
        if (running) {
            energy.add(-cost);
            if (++progress >= TIME) {
                progress = 0;
                tank.fill(recipe.result(), FluidTank.FluidAction.EXECUTE);
                items.extractItem(0, 1, false);
            }
        } else if (recipe == null) {
            progress = 0;
        }
        setLit(running);
        if (!tank.isEmpty() && level.getGameTime() % 5 == 0) {
            neighbors.push((ServerLevel) level, worldPosition, tank, PUSH);
        }
    }

    @Override
    public int value(int index) {
        return index == 3 ? progress * 100 / TIME : super.value(index);
    }

    @Override
    public boolean press(ServerPlayer player, int button) {
        if (button != 0 || tank.isEmpty()) {
            return false;
        }
        tank.drain(TANK, FluidTank.FluidAction.EXECUTE);
        return true;
    }

    @Override
    protected MenuType<PanelMenu> menu() {
        throw new UnsupportedOperationException();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CondenserMenu(id, inventory, this);
    }

    @Override
    public void dropContents() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(0));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("progress", progress);
        tag.put("items", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        progress = tag.getInt("progress");
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
    }
}

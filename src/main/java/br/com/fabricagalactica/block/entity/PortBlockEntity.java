package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.menu.PortMenu;
import br.com.fabricagalactica.menu.Samples;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.ItemKey;
import br.com.fabricagalactica.storage.StorageNetwork;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Importador e Exportador: levam itens e líquidos entre a rede e os baús, tanques e máquinas encostados, de qualquer mod. */
public class PortBlockEntity extends NetworkNodeBlockEntity implements MenuProvider {
    public static final int FILTERS = 9;
    /** Por vez e por lado. */
    private static final int ITEMS = 64;
    private static final int LIQUID = 4_000;
    private static final int BUSY = 4;
    /** Sem nada para fazer, pergunta menos. */
    private static final int IDLE = 20;

    /** Quando trabalha: sempre, só com sinal de redstone, ou só sem. */
    public enum Signal { ALWAYS, WITH, WITHOUT }

    private final Samples filters = new Samples(FILTERS);
    private final Surroundings around = new Surroundings(this);
    /** Itens que saíram de um lado e não entraram no outro, por culpa de um inventário que mudou de ideia. */
    private ItemStack held = ItemStack.EMPTY;
    private Signal signal = Signal.ALWAYS;
    /** Importador: leva tudo menos o que está marcado. */
    private boolean except;
    private long next;
    private int turn;
    private int moved;

    public PortBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.PORT_BE.get(), pos, state);
        filters.addListener(container -> {
            setChanged();
            next = 0;
        });
    }

    /** Verdadeiro: puxa para a rede. Falso: empurra da rede para fora. */
    public boolean importing() {
        return getBlockState().getBlock() instanceof DeviceBlock device && device.kind() == DeviceBlock.Kind.IMPORTER;
    }

    public Samples filters() {
        return filters;
    }

    public Signal signal() {
        return signal;
    }

    public void nextSignal() {
        signal = Signal.values()[(signal.ordinal() + 1) % Signal.values().length];
        setChanged();
    }

    public boolean except() {
        return except;
    }

    public void toggleExcept() {
        except = !except;
        next = 0;
        setChanged();
    }

    /** Levou algo da última vez? Para a tela. */
    public boolean moving() {
        return moved > 0;
    }

    @Override
    public void serverTick() {
        super.serverTick();
        long now = level.getGameTime();
        if (now < next) {
            return;
        }
        moved = 0;
        StorageNetwork network = network();
        if (network.online() && (signal == Signal.ALWAYS || level.hasNeighborSignal(worldPosition) == (signal == Signal.WITH))) {
            if (!held.isEmpty()) {
                held = network.receive(held, false);
                setChanged();
            }
            if (held.isEmpty()) {
                moved = importing() ? pull(network) : push(network);
            }
        }
        next = now + (moved > 0 ? BUSY : IDLE);
    }

    private boolean takes(ItemKey key) {
        boolean any = false;
        for (ItemStack sample : filters.getItems()) {
            if (!sample.isEmpty()) {
                any = true;
                if (ItemKey.of(sample).equals(key)) {
                    return !except;
                }
            }
        }
        return except || !any;
    }

    private int pull(StorageNetwork network) {
        int all = 0;
        for (Direction side : Direction.values()) {
            all += pullItems(network, side) + pullLiquid(network, around.fluids(side));
        }
        return all;
    }

    private int pullItems(StorageNetwork network, Direction side) {
        IItemHandler from = around.items(side);
        boolean furnace = around.furnace(side) != null;
        int left = ITEMS;
        for (int slot = 0; from != null && slot < from.getSlots() && left > 0 && held.isEmpty(); slot++) {
            if (furnace && slot != 2) {
                // De uma fornalha, só o que está pronto.
                continue;
            }
            ItemStack there = from.extractItem(slot, left, true);
            if (there.isEmpty() || !takes(ItemKey.of(there))) {
                continue;
            }
            int fits = there.getCount() - network.receive(there, true).getCount();
            ItemStack got = fits <= 0 ? ItemStack.EMPTY : from.extractItem(slot, fits, false);
            if (!got.isEmpty()) {
                left -= got.getCount();
                held = network.receive(got, false);
            }
        }
        return ITEMS - left;
    }

    private int pullLiquid(StorageNetwork network, IFluidHandler from) {
        int left = LIQUID;
        for (int tank = 0; from != null && tank < from.getTanks() && left > 0 && held.isEmpty(); tank++) {
            FluidStack there = from.getFluidInTank(tank);
            if (there.isEmpty() || !takes(ItemKey.of(there))) {
                continue;
            }
            FluidStack out = from.drain(there.copyWithAmount(Math.min(left, there.getAmount())), FluidAction.SIMULATE);
            long fits = out.isEmpty() ? 0 : network.receive(ItemKey.of(out), out.getAmount(), true);
            FluidStack got = fits <= 0 ? FluidStack.EMPTY : from.drain(out.copyWithAmount((int) fits), FluidAction.EXECUTE);
            if (!got.isEmpty()) {
                left -= got.getAmount();
                held = network.receive(LiquidItem.pack(got), false);
            }
        }
        return LIQUID - left;
    }

    private int push(StorageNetwork network) {
        List<ItemStack> wanted = filters.filled();
        int all = 0;
        // Cada vez começa por um, para o primeiro não ficar com todo o lugar.
        for (int i = 0; i < wanted.size() && held.isEmpty(); i++) {
            ItemKey key = ItemKey.of(wanted.get((turn + i) % wanted.size()));
            for (Direction side : Direction.values()) {
                if (held.isEmpty()) {
                    all += key.liquid() ? pushLiquid(network, around.fluids(side), key) : pushItems(network, side, key);
                }
            }
        }
        turn = (turn + 1) % 5040;
        return all;
    }

    private int pushItems(StorageNetwork network, Direction side, ItemKey key) {
        IItemHandler to = around.items(side);
        long there = to == null ? 0 : network.extract(key, Math.min(ITEMS, key.stack().getMaxStackSize()), true);
        if (there <= 0) {
            return 0;
        }
        int fits = (int) there - insert(to, side, key.toStack(there), true).getCount();
        long got = fits <= 0 ? 0 : network.extract(key, fits, false);
        if (got > 0) {
            held = insert(to, side, key.toStack(got), false);
        }
        return (int) got;
    }

    private ItemStack insert(IItemHandler to, Direction side, ItemStack stack, boolean simulate) {
        if (around.furnace(side) == null) {
            return ItemHandlerHelper.insertItemStacked(to, stack, simulate);
        }
        // Combustível no lugar do combustível, o resto para assar.
        return to.insertItem(AbstractFurnaceBlockEntity.isFuel(stack) ? 1 : 0, stack, simulate);
    }

    private int pushLiquid(StorageNetwork network, IFluidHandler to, ItemKey key) {
        long there = to == null ? 0 : network.extract(key, LIQUID, true);
        int fits = there <= 0 ? 0 : to.fill(key.fluid(there), FluidAction.SIMULATE);
        long got = fits <= 0 ? 0 : network.extract(key, fits, false);
        if (got > 0) {
            int in = to.fill(key.fluid(got), FluidAction.EXECUTE);
            held = LiquidItem.pack(key.fluid(got - in));
        }
        return (int) got;
    }

    @Override
    public void dropContents() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), held);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PortMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("filters", filters.write(registries));
        tag.putInt("signal", signal.ordinal());
        tag.putBoolean("except", except);
        if (!held.isEmpty()) {
            tag.put("held", held.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        filters.read(tag.getCompound("filters"), registries);
        signal = Signal.values()[Math.clamp(tag.getInt("signal"), 0, Signal.values().length - 1)];
        except = tag.getBoolean("except");
        held = tag.contains("held") ? ItemStack.parseOptional(registries, tag.getCompound("held")) : ItemStack.EMPTY;
    }
}

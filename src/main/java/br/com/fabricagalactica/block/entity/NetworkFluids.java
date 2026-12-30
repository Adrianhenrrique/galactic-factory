package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.storage.ItemKey;
import br.com.fabricagalactica.storage.StorageNetwork;
import java.util.List;
import java.util.function.Supplier;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A rede vista como um tanque: um lugar vazio para receber e um por líquido guardado, se puder tirar. {@code only}: só este líquido, ou nulo. */
public record NetworkFluids(Supplier<StorageNetwork> source, boolean extract, ItemKey only) implements IFluidHandler {
    private StorageNetwork network() {
        StorageNetwork network = source.get();
        return network != null && network.online() ? network : null;
    }

    private List<ItemKey> keys(StorageNetwork network) {
        return !extract || network == null ? List.of() : only == null ? network.liquids() : List.of(only);
    }

    @Override
    public int getTanks() {
        return 1 + keys(network()).size();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        StorageNetwork network = network();
        List<ItemKey> keys = keys(network);
        return tank < 1 || tank > keys.size() ? FluidStack.EMPTY : keys.get(tank - 1).fluid(network.count(keys.get(tank - 1)));
    }

    @Override
    public int getTankCapacity(int tank) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return true;
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        StorageNetwork network = network();
        return network == null || stack.isEmpty() ? 0 : (int) network.receive(ItemKey.of(stack), stack.getAmount(), action.simulate());
    }

    @Override
    public FluidStack drain(FluidStack stack, FluidAction action) {
        return stack.isEmpty() ? FluidStack.EMPTY : drain(ItemKey.of(stack), stack.getAmount(), action);
    }

    @Override
    public FluidStack drain(int amount, FluidAction action) {
        List<ItemKey> keys = keys(network());
        return keys.isEmpty() ? FluidStack.EMPTY : drain(keys.getFirst(), amount, action);
    }

    private FluidStack drain(ItemKey key, int amount, FluidAction action) {
        StorageNetwork network = network();
        if (!extract || network == null || only != null && !only.equals(key)) {
            return FluidStack.EMPTY;
        }
        long taken = network.extract(key, amount, action.simulate());
        return taken <= 0 ? FluidStack.EMPTY : key.fluid(taken);
    }
}

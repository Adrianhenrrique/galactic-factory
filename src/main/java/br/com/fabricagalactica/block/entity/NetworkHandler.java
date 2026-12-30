package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.storage.ItemKey;
import br.com.fabricagalactica.storage.StorageNetwork;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** A rede de armazenamento vista como um inventário: um slot vazio para receber e um por tipo guardado, se puder tirar. */
class NetworkHandler implements IItemHandler {
    private final NetworkNodeBlockEntity node;
    private final boolean extract;

    NetworkHandler(NetworkNodeBlockEntity node, boolean extract) {
        this.node = node;
        this.extract = extract;
    }

    private StorageNetwork network() {
        return node.getLevel() == null || node.getLevel().isClientSide || node.isRemoved() ? null : node.network();
    }

    private ItemKey key(StorageNetwork network, int slot) {
        List<ItemKey> keys = !extract || network == null || !network.online() ? List.of() : network.keys();
        return slot > 0 && slot <= keys.size() ? keys.get(slot - 1) : null;
    }

    @Override
    public int getSlots() {
        StorageNetwork network = network();
        return extract && network != null && network.online() ? 1 + network.keys().size() : 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        StorageNetwork network = network();
        ItemKey key = key(network, slot);
        return key == null ? ItemStack.EMPTY : key.toStack(network.count(key));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        StorageNetwork network = network();
        return network == null ? stack : network.receive(stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        StorageNetwork network = network();
        ItemKey key = key(network, slot);
        if (key == null || amount <= 0) {
            return ItemStack.EMPTY;
        }
        long taken = network.extract(key, Math.min(amount, key.stack().getMaxStackSize()), simulate);
        return taken == 0 ? ItemStack.EMPTY : key.toStack(taken);
    }

    @Override
    public int getSlotLimit(int slot) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }
}

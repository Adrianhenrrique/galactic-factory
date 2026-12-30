package br.com.fabricagalactica.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** O que o jogador escolheu no menu de uma ponta do duto. Neutra, entrada ou saída fica no próprio bloco. */
public class DuctEnd {
    public static final int FILTER_SLOTS = 9;
    /** Quando uma saída trabalha: sempre, só com sinal, só sem sinal. */
    public static final int REDSTONE_MODES = 3;

    /** Amostras do filtro. São cópias: nenhum item do jogador fica aqui. */
    private final SimpleContainer filter = new SimpleContainer(FILTER_SLOTS);
    private final Runnable changed;
    private boolean blocks;
    /** Único slot do vizinho que esta ponta usa. 0 usa todos; 1 é o primeiro. */
    private int slot;
    private int redstone;

    DuctEnd(Runnable changed) {
        this.changed = changed;
        filter.addListener(container -> changed.run());
    }

    public SimpleContainer filter() {
        return filter;
    }

    /** Falso: passam só os itens do filtro. Verdadeiro: passam todos menos eles. */
    public boolean blocks() {
        return blocks;
    }

    public void toggleBlocks() {
        blocks = !blocks;
        changed.run();
    }

    public int slot() {
        return slot;
    }

    /** Passa pelos slots que o vizinho tem, e depois do último volta para todos. */
    public void changeSlot(int step, int slots) {
        slot = Math.floorMod(Math.min(slot, slots) + step, slots + 1);
        changed.run();
    }

    boolean uses(int index) {
        return slot == 0 || slot == index + 1;
    }

    /** Põe no vizinho respeitando o slot escolhido. Devolve o que não coube. */
    ItemStack insert(IItemHandler handler, ItemStack stack, boolean simulate) {
        if (slot == 0) {
            return ItemHandlerHelper.insertItem(handler, stack, simulate);
        }
        return slot <= handler.getSlots() ? handler.insertItem(slot - 1, stack, simulate) : stack;
    }

    public int redstone() {
        return redstone;
    }

    public void nextRedstone() {
        redstone = (redstone + 1) % REDSTONE_MODES;
        changed.run();
    }

    boolean runs(Level level, BlockPos pos) {
        return redstone == 0 || level.hasNeighborSignal(pos) == (redstone == 1);
    }

    /** Filtro vazio deixa tudo passar. */
    public boolean allows(ItemStack stack) {
        boolean empty = true;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack sample = filter.getItem(i);
            if (sample.isEmpty()) {
                continue;
            }
            empty = false;
            if (ItemStack.isSameItem(sample, stack)) {
                return !blocks;
            }
        }
        return empty || blocks;
    }

    private boolean isDefault() {
        return filter.isEmpty() && !blocks && slot == 0 && redstone == 0;
    }

    /** Nulo se nada foi mexido, para um duto comum não ocupar espaço no mundo salvo. */
    CompoundTag save(HolderLookup.Provider registries) {
        if (isDefault()) {
            return null;
        }
        CompoundTag tag = new CompoundTag();
        for (int i = 0; i < FILTER_SLOTS; i++) {
            if (!filter.getItem(i).isEmpty()) {
                tag.put("filter" + i, filter.getItem(i).save(registries));
            }
        }
        tag.putBoolean("blocks", blocks);
        tag.putInt("slot", slot);
        tag.putInt("redstone", redstone);
        return tag;
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < FILTER_SLOTS; i++) {
            filter.getItems().set(i, ItemStack.parseOptional(registries, tag.getCompound("filter" + i)));
        }
        blocks = tag.getBoolean("blocks");
        slot = Math.max(0, tag.getInt("slot"));
        redstone = Mth.clamp(tag.getInt("redstone"), 0, REDSTONE_MODES - 1);
    }
}

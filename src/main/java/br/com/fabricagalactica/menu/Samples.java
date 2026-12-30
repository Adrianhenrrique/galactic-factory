package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.storage.PatternData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

/** Casas de amostra: guardam o desenho de um item ou líquido, nunca o de verdade. Um líquido pode passar de uma pilha. */
public class Samples extends SimpleContainer {
    /** Um menu com casas de amostra. O JEI arrasta itens e líquidos para elas. */
    public interface Holder {
        boolean isSample(int slot);

        /** Muda a casa {@code slot} do menu. */
        void sample(int slot, ItemStack stack);
    }

    public Samples(int size) {
        super(size);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return LiquidItem.is(stack) ? Integer.MAX_VALUE : super.getMaxStackSize(stack);
    }

    /** O líquido dentro do balde ou tanque que está na mão, na quantidade que ele tem. Vazio se não há. */
    public static ItemStack liquid(ItemStack stack) {
        if (LiquidItem.is(stack)) {
            FluidStack fluid = LiquidItem.fluid(stack);
            return LiquidItem.units(fluid, fluid.getAmount());
        }
        return stack.isEmpty() ? ItemStack.EMPTY : FluidUtil.getFluidContained(stack).filter(fluid -> !fluid.isEmpty())
                .map(fluid -> LiquidItem.units(fluid, fluid.getAmount())).orElse(ItemStack.EMPTY);
    }

    public CompoundTag write(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (int i = 0; i < getContainerSize(); i++) {
            int slot = i;
            if (!getItem(i).isEmpty()) {
                PatternData.STACK.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), getItem(i)).result().ifPresent(saved -> {
                    CompoundTag entry = new CompoundTag();
                    entry.putInt("slot", slot);
                    entry.put("stack", saved);
                    list.add(entry);
                });
            }
        }
        tag.put("samples", list);
        return tag;
    }

    public void read(CompoundTag tag, HolderLookup.Provider registries) {
        getItems().clear();
        for (Tag entry : tag.getList("samples", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            int slot = saved.getInt("slot");
            if (slot >= 0 && slot < getContainerSize()) {
                PatternData.STACK.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved.get("stack")).result().ifPresent(stack -> getItems().set(slot, stack));
            }
        }
    }

    public List<ItemStack> filled() {
        return new ArrayList<>(getItems().stream().filter(stack -> !stack.isEmpty()).toList());
    }

    /** Uma casa de amostra na tela. */
    public static class Box extends Slot {
        public Box(net.minecraft.world.Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}

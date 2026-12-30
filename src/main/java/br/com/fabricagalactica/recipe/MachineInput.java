package br.com.fabricagalactica.recipe;

import br.com.fabricagalactica.block.MachineType;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

public record MachineInput(MachineType machine, List<ItemStack> stacks) implements RecipeInput {
    @Override
    public ItemStack getItem(int index) {
        return stacks.get(index);
    }

    @Override
    public int size() {
        return stacks.size();
    }

    /** O Coletor trabalha sem ingredientes, então entrada vazia também é válida. */
    @Override
    public boolean isEmpty() {
        return false;
    }
}

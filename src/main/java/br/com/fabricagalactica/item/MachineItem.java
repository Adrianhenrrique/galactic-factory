package br.com.fabricagalactica.item;

import br.com.fabricagalactica.block.MachineTier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Máquina na mão: o nível aparece no nome. */
public class MachineItem extends BlockItem {
    public MachineItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return MachineTier.of(stack).name(super.getName(stack));
    }
}

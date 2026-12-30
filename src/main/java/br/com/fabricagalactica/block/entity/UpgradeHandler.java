package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Dois slots de melhoria, até quatro cartões em cada. */
public class UpgradeHandler extends ItemStackHandler {
    public static final int SPEED = 0;
    public static final int EFFICIENCY = 1;
    public static final int LIMIT = 4;

    public UpgradeHandler() {
        super(2);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return stack.is(slot == SPEED ? ModRegistry.SPEED_UPGRADE.get() : ModRegistry.EFFICIENCY_UPGRADE.get());
    }

    @Override
    public int getSlotLimit(int slot) {
        return LIMIT;
    }
}

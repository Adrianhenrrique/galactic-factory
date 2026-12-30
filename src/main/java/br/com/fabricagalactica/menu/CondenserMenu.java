package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.entity.CondenserBlockEntity;
import br.com.fabricagalactica.fluid.Condensing;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Item à esquerda, líquido à direita. */
public class CondenserMenu extends PanelMenu {
    public CondenserMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), null, new ItemStackHandler(1), new SimpleContainerData(VALUES + 2));
    }

    public CondenserMenu(int id, Inventory inventory, CondenserBlockEntity condenser) {
        this(id, inventory, condenser.getBlockPos(), condenser, condenser.items(), values(condenser));
    }

    private CondenserMenu(int id, Inventory inventory, BlockPos pos, CondenserBlockEntity condenser, IItemHandlerModifiable items, ContainerData data) {
        super(ModRegistry.CONDENSER_MENU.get(), id, inventory, pos, condenser, data);
        addSlot(new SlotItemHandler(items, 0, 20, 36) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return Condensing.of(stack) != null;
            }
        });
        addInventory(inventory, 8, 116);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return shift(player, index, 1);
    }
}

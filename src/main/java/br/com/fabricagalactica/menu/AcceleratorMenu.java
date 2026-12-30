package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.entity.AcceleratorBlockEntity;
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

/** Os cristais colhidos e o estado do Acelerador. */
public class AcceleratorMenu extends DeviceMenu {
    private static final int VALUES = 5;
    private final ContainerData data;

    public AcceleratorMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new ItemStackHandler(AcceleratorBlockEntity.SLOTS), new SimpleContainerData(VALUES));
    }

    public AcceleratorMenu(int id, Inventory inventory, AcceleratorBlockEntity accelerator) {
        this(id, inventory, accelerator.getBlockPos(), accelerator.items(), new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> accelerator.energy().getEnergyStored() & 0xFFFF;
                    case 1 -> accelerator.energy().getEnergyStored() >>> 16;
                    case 2 -> accelerator.geodes();
                    case 3 -> accelerator.percent();
                    default -> accelerator.nebula().getFluidAmount();
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return VALUES;
            }
        });
    }

    private AcceleratorMenu(int id, Inventory inventory, BlockPos pos, IItemHandlerModifiable items, ContainerData data) {
        super(ModRegistry.ACCELERATOR_MENU.get(), id, inventory, pos, ModRegistry.GADGETS.get(GadgetBlock.Kind.ACCELERATOR).get());
        this.data = data;
        for (int i = 0; i < AcceleratorBlockEntity.SLOTS; i++) {
            addSlot(new SlotItemHandler(items, i, 8 + i * 18, 24) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        addInventory(inventory, 8, 104);
        addDataSlots(data);
    }

    public int energy() {
        return data.get(0) & 0xFFFF | data.get(1) << 16;
    }

    public int geodes() {
        return data.get(2);
    }

    public int nebula() {
        return data.get(4);
    }

    public int percent() {
        return data.get(3);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return index < AcceleratorBlockEntity.SLOTS ? shift(player, index, AcceleratorBlockEntity.SLOTS) : ItemStack.EMPTY;
    }
}

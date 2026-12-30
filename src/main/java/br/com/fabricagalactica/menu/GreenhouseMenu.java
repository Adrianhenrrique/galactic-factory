package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.entity.GreenhouseBlockEntity;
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

/** Sementes à esquerda, colheita embaixo. */
public class GreenhouseMenu extends DeviceMenu {
    private static final int VALUES = 5;
    private final ContainerData data;

    public GreenhouseMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new ItemStackHandler(GreenhouseBlockEntity.SLOTS), new SimpleContainerData(VALUES));
    }

    public GreenhouseMenu(int id, Inventory inventory, GreenhouseBlockEntity greenhouse) {
        this(id, inventory, greenhouse.getBlockPos(), greenhouse.items(), new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> greenhouse.energy().getEnergyStored() & 0xFFFF;
                    case 1 -> greenhouse.energy().getEnergyStored() >>> 16;
                    case 2 -> greenhouse.state();
                    case 3 -> greenhouse.percent();
                    default -> greenhouse.nebula().getFluidAmount();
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

    private GreenhouseMenu(int id, Inventory inventory, BlockPos pos, IItemHandlerModifiable items, ContainerData data) {
        super(ModRegistry.GREENHOUSE_MENU.get(), id, inventory, pos, ModRegistry.GADGETS.get(GadgetBlock.Kind.GREENHOUSE).get());
        this.data = data;
        addSlot(new SlotItemHandler(items, 0, 8, 22) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModRegistry.STAR_SEED.get());
            }

            @Override
            public int getMaxStackSize() {
                return GreenhouseBlockEntity.MAX_SEEDS;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return GreenhouseBlockEntity.MAX_SEEDS;
            }
        });
        for (int i = 1; i < GreenhouseBlockEntity.SLOTS; i++) {
            addSlot(new SlotItemHandler(items, i, 8 + (i - 1) * 18, 46) {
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

    public int state() {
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
        return shift(player, index, GreenhouseBlockEntity.SLOTS);
    }
}

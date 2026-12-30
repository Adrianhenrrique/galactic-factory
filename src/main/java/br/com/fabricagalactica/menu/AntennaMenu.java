package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.entity.AntennaBlockEntity;
import br.com.fabricagalactica.item.EntangledStarItem;
import br.com.fabricagalactica.item.StarControllerItem;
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

/** A estrela da Antena, e onde está a outra metade. */
public class AntennaMenu extends DeviceMenu {
    /** 0 procurando, 1 conectada. */
    public static final int LINKED = 0;
    public static final int X = 1;
    public static final int Y = 2;
    public static final int Z = 3;
    public static final int DIMENSION = 4;
    public static final int CHUNKS = 5;
    public static final int COST = 6;
    private static final int VALUES = 7;

    private final ContainerData data;

    public AntennaMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new ItemStackHandler(1) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return EntangledStarItem.pair(stack) != null;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }
        }, new SimpleContainerData(VALUES * LongData.PARTS));
    }

    public AntennaMenu(int id, Inventory inventory, AntennaBlockEntity antenna) {
        this(id, inventory, antenna.getBlockPos(), antenna.star(), new LongData(() -> antenna.partners().isEmpty() ? 0 : 1, () -> other(antenna).getX(), () -> other(antenna).getY(),
                () -> other(antenna).getZ(), () -> antenna.partners().isEmpty() ? 0 : StarControllerItem.dimensionIndex(antenna.partners().getFirst().getLevel().dimension()),
                antenna::held, Config.ANTENNA_ENERGY::get));
    }

    private static BlockPos other(AntennaBlockEntity antenna) {
        return antenna.partners().isEmpty() ? BlockPos.ZERO : antenna.partners().getFirst().getBlockPos();
    }

    private AntennaMenu(int id, Inventory inventory, BlockPos pos, IItemHandlerModifiable star, ContainerData data) {
        super(ModRegistry.ANTENNA_MENU.get(), id, inventory, pos, DeviceBlock.Kind.ANTENNA);
        this.data = data;
        addSlot(new MachineMenu.MachineSlot(star, 0, 14, 28));
        addInventory(inventory, 8, 104);
        addDataSlots(data);
    }

    public long value(int index) {
        return LongData.read(data, index);
    }

    public boolean filled() {
        return slots.getFirst().hasItem();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return shift(player, index, 1);
    }
}

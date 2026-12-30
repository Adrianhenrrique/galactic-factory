package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.entity.ArchiveBlockEntity;
import br.com.fabricagalactica.item.MemoryCrystalItem;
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

/** Cristais do Arquivo e o resumo da rede. */
public class ArchiveMenu extends DeviceMenu {
    public static final int ENERGY = 0;
    public static final int USED = 1;
    public static final int CAPACITY = 2;
    public static final int DEVICES = 3;
    public static final int ONLINE = 4;
    public static final int MAX_ENERGY = 5;
    public static final int PRIORITY = 6;
    private static final int VALUES = 7;

    private final ContainerData data;
    /** Nulo no cliente. */
    private final ArchiveBlockEntity archive;

    public ArchiveMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new ItemStackHandler(ArchiveBlockEntity.CRYSTALS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.getItem() instanceof MemoryCrystalItem;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }
        }, new SimpleContainerData(VALUES * LongData.PARTS), null);
    }

    public ArchiveMenu(int id, Inventory inventory, ArchiveBlockEntity archive) {
        this(id, inventory, archive.getBlockPos(), archive.crystals(), new LongData(() -> archive.energy().getEnergyStored(), () -> archive.network().used(),
                () -> archive.network().capacity(), () -> archive.network().devices(), () -> archive.network().online() ? 1 : 0, () -> archive.energy().getMaxEnergyStored(),
                archive::priority), archive);
    }

    private ArchiveMenu(int id, Inventory inventory, BlockPos pos, IItemHandlerModifiable crystals, ContainerData data, ArchiveBlockEntity archive) {
        super(ModRegistry.ARCHIVE_MENU.get(), id, inventory, pos, DeviceBlock.Kind.ARCHIVE);
        this.data = data;
        this.archive = archive;
        for (int i = 0; i < ArchiveBlockEntity.CRYSTALS; i++) {
            addSlot(new MachineMenu.MachineSlot(crystals, i, 17 + i * 18, 24));
        }
        addInventory(inventory, 8, 122);
        addDataSlots(data);
    }

    public long value(int index) {
        return LongData.read(data, index);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return prioritize(archive, button);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return shift(player, index, ArchiveBlockEntity.CRYSTALS);
    }
}

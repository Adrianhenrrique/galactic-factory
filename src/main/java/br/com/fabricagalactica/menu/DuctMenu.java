package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.DuctBlock;
import br.com.fabricagalactica.block.DuctBlock.End;
import br.com.fabricagalactica.block.entity.DuctBlockEntity;
import br.com.fabricagalactica.block.entity.DuctEnd;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Menu de uma ponta do duto: o que ela faz, filtro, slot e redstone. */
public class DuctMenu extends AbstractContainerMenu {
    public static final int MODE = 0;
    public static final int BLOCKS = 1;
    public static final int SLOT = 2;
    public static final int REDSTONE = 3;
    private static final int DATA_COUNT = 4;

    // De 0 a 2, os três modos na ordem de End, sem NONE.
    public static final int BUTTON_BLOCKS = 3;
    public static final int BUTTON_LESS = 4;
    public static final int BUTTON_MORE = 5;
    public static final int BUTTON_REDSTONE = 6;
    public static final int BUTTON_CLEAR = 7;

    public static final int FILTER_Y = 65;
    public static final int INVENTORY_Y = 118;

    private final ContainerData data;
    private final Container filter;
    private final DuctBlockEntity duct;
    private final Direction side;

    /** Lado do cliente. */
    public DuctMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, new SimpleContainer(DuctEnd.FILTER_SLOTS), new SimpleContainerData(DATA_COUNT), null, null);
    }

    /** Lado do servidor. */
    public DuctMenu(int id, Inventory inventory, DuctBlockEntity duct, Direction side) {
        this(id, inventory, duct.end(side).filter(), data(duct, side), duct, side);
    }

    private DuctMenu(int id, Inventory inventory, Container filter, ContainerData data, DuctBlockEntity duct, Direction side) {
        super(ModRegistry.DUCT_MENU.get(), id);
        this.filter = filter;
        this.data = data;
        this.duct = duct;
        this.side = side;
        for (int i = 0; i < DuctEnd.FILTER_SLOTS; i++) {
            addSlot(new SampleSlot(filter, i, 8 + i * 18, FILTER_Y));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
        addDataSlots(data);
    }

    private static ContainerData data(DuctBlockEntity duct, Direction side) {
        DuctEnd end = duct.end(side);
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case MODE -> duct.getBlockState().getValue(DuctBlock.ENDS.get(side)).ordinal();
                    case BLOCKS -> end.blocks() ? 1 : 0;
                    case SLOT -> end.slot();
                    case REDSTONE -> end.redstone();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    public End mode() {
        return End.values()[Mth.clamp(data.get(MODE), 0, End.values().length - 1)];
    }

    public int get(int index) {
        return data.get(index);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (duct == null) {
            return false;
        }
        DuctEnd end = duct.end(side);
        switch (button) {
            case 0, 1, 2 -> DuctBlock.setEnd(duct.getLevel(), duct.getBlockPos(), side, End.values()[button + 1]);
            case BUTTON_BLOCKS -> end.toggleBlocks();
            case BUTTON_LESS -> end.changeSlot(-1, duct.neighborSlots(side));
            case BUTTON_MORE -> end.changeSlot(1, duct.neighborSlots(side));
            case BUTTON_REDSTONE -> end.nextRedstone();
            case BUTTON_CLEAR -> end.filter().clearContent();
            default -> {
                return false;
            }
        }
        return true;
    }

    /** No filtro, o clique só copia o item. O do jogador continua na mão dele. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot < 0 || slot >= DuctEnd.FILTER_SLOTS) {
            super.clicked(slot, button, type, player);
        } else if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) {
            filter.setItem(slot, button == 1 || type == ClickType.QUICK_MOVE ? ItemStack.EMPTY : getCarried().copyWithCount(1));
        }
    }

    /** Shift no inventário põe uma amostra no primeiro lugar livre do filtro. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack stack = slots.get(index).getItem();
        if (index < DuctEnd.FILTER_SLOTS || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int free = -1;
        for (int i = DuctEnd.FILTER_SLOTS - 1; i >= 0; i--) {
            if (ItemStack.isSameItem(filter.getItem(i), stack)) {
                return ItemStack.EMPTY;
            }
            if (filter.getItem(i).isEmpty()) {
                free = i;
            }
        }
        if (free >= 0) {
            filter.setItem(free, stack.copyWithCount(1));
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof SampleSlot);
    }

    @Override
    public boolean stillValid(Player player) {
        return duct == null || !duct.isRemoved() && duct.getBlockState().getValue(DuctBlock.ENDS.get(side)) != End.NONE
                && player.canInteractWithBlock(duct.getBlockPos(), 4.0);
    }

    private static class SampleSlot extends Slot {
        SampleSlot(Container filter, int index, int x, int y) {
            super(filter, index, x, y);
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

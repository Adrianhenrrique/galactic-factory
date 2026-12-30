package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.entity.PortBlockEntity;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** O que o Importador ou o Exportador leva, e quando. */
public class PortMenu extends DeviceMenu implements Samples.Holder {
    public static final int BUTTON_SIGNAL = 0;
    public static final int BUTTON_EXCEPT = 1;
    public static final int FILTER_Y = 36;
    private static final int VALUES = 3;

    private final Container filters;
    private final ContainerData data;
    private final boolean importing;
    /** Nulo no cliente. */
    private final PortBlockEntity port;

    public PortMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new Samples(PortBlockEntity.FILTERS), new SimpleContainerData(VALUES), null);
    }

    public PortMenu(int id, Inventory inventory, PortBlockEntity port) {
        this(id, inventory, port.getBlockPos(), port.filters(), new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) { case 0 -> port.signal().ordinal(); case 1 -> port.except() ? 1 : 0; default -> port.moving() ? 1 : 0; };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return VALUES;
            }
        }, port);
    }

    private PortMenu(int id, Inventory inventory, BlockPos pos, Container filters, ContainerData data, PortBlockEntity port) {
        super(ModRegistry.PORT_MENU.get(), id, inventory, pos, kind(inventory.player.level().getBlockState(pos)));
        this.filters = filters;
        this.data = data;
        this.port = port;
        this.importing = kind(inventory.player.level().getBlockState(pos)) == DeviceBlock.Kind.IMPORTER;
        for (int i = 0; i < PortBlockEntity.FILTERS; i++) {
            addSlot(new Samples.Box(filters, i, 8 + i * 18, FILTER_Y));
        }
        addInventory(inventory, 8, 110);
        addDataSlots(data);
    }

    private static DeviceBlock.Kind kind(BlockState state) {
        return state.getBlock() instanceof DeviceBlock device ? device.kind() : DeviceBlock.Kind.IMPORTER;
    }

    public boolean importing() {
        return importing;
    }

    public PortBlockEntity.Signal signal() {
        return PortBlockEntity.Signal.values()[data.get(0)];
    }

    public boolean except() {
        return data.get(1) != 0;
    }

    public boolean moving() {
        return data.get(2) != 0;
    }

    public boolean blank() {
        return filters.isEmpty();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (port == null) {
            return false;
        }
        switch (button) {
            case BUTTON_SIGNAL -> port.nextSignal();
            case BUTTON_EXCEPT -> port.toggleExcept();
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean isSample(int slot) {
        return slot >= 0 && slot < PortBlockEntity.FILTERS;
    }

    @Override
    public void sample(int slot, ItemStack stack) {
        if (isSample(slot)) {
            filters.setItem(slot, stack.copyWithCount(1));
        }
    }

    /** Clicar com um item marca o item; com o direito e um balde cheio, o líquido. De mão vazia, apaga. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (!isSample(slot)) {
            super.clicked(slot, button, type, player);
        } else if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) {
            ItemStack liquid = button == 1 || LiquidItem.is(getCarried()) ? Samples.liquid(getCarried()) : ItemStack.EMPTY;
            sample(slot, type == ClickType.QUICK_MOVE ? ItemStack.EMPTY : liquid.isEmpty() ? getCarried() : liquid);
        }
    }

    /** Shift em um item do inventário marca ele na primeira casa livre. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack stack = isSample(index) ? ItemStack.EMPTY : slots.get(index).getItem();
        for (int i = 0; !stack.isEmpty() && i < PortBlockEntity.FILTERS; i++) {
            if (ItemStack.isSameItemSameComponents(filters.getItem(i), stack)) {
                break;
            }
            if (filters.getItem(i).isEmpty()) {
                sample(i, stack);
                break;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof Samples.Box);
    }
}

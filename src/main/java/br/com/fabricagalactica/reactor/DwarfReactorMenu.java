package br.com.fabricagalactica.reactor;

import br.com.fabricagalactica.block.entity.StarFuel;
import br.com.fabricagalactica.menu.MachineMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Tela do Reator de Estrela Anã. */
public class DwarfReactorMenu extends AbstractContainerMenu {
    public static final int FORMED = 0;
    public static final int LIT = 1;
    public static final int SAFE = 2;
    public static final int POWER = 3;
    public static final int COOLING = 4;
    public static final int MASS = 5;
    public static final int HEAT = 6;
    public static final int STABILITY = 7;
    public static final int OUTPUT_LOW = 8;
    public static final int OUTPUT_HIGH = 9;
    public static final int ENERGY_LOW = 10;
    public static final int ENERGY_HIGH = 11;
    /** Metade do líquido, que assim cabe em um número curto. */
    public static final int COOLANT = 12;
    public static final int WATER = 13;
    public static final int BUILDING = 14;
    public static final int IGNITION_LOW = 15;
    public static final int IGNITION_HIGH = 16;
    public static final int MISSING = 17;
    public static final int DATA_COUNT = MISSING + DwarfStructure.Part.values().length;

    public static final int BUTTON_LIGHT = 0;
    public static final int BUTTON_POWER_UP = 1;
    public static final int BUTTON_POWER_DOWN = 2;
    public static final int BUTTON_COOL_UP = 3;
    public static final int BUTTON_COOL_DOWN = 4;
    public static final int BUTTON_SAFE = 5;
    public static final int BUTTON_BUILD = 6;

    public static final int WIDTH = 226;
    public static final int FUEL_X = 112;
    public static final int FUEL_Y = 98;
    public static final int INVENTORY_X = 32;
    public static final int INVENTORY_Y = 148;

    private final ContainerData data;
    private final DwarfReactorBlockEntity reactor;

    public DwarfReactorMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, new ItemStackHandler(1) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return StarFuel.mass(stack) > 0;
            }
        }, new SimpleContainerData(DATA_COUNT), null);
    }

    public DwarfReactorMenu(int id, Inventory inventory, IItemHandlerModifiable items, ContainerData data, DwarfReactorBlockEntity reactor) {
        super(ModRegistry.DWARF_REACTOR_MENU.get(), id);
        this.data = data;
        this.reactor = reactor;
        addSlot(new MachineMenu.MachineSlot(items, 0, FUEL_X, FUEL_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        }
        addDataSlots(data);
    }

    public int get(int index) {
        return data.get(index);
    }

    public boolean on(int index) {
        return data.get(index) != 0;
    }

    public int whole(int low) {
        return data.get(low + 1) << 15 | data.get(low);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return reactor != null && player instanceof ServerPlayer server && reactor.press(server, button);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < 1 ? !moveItemStackTo(stack, 1, slots.size(), true) : !moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        // As portas do outro lado também abrem esta tela.
        return reactor == null || !reactor.isRemoved() && player.canInteractWithBlock(reactor.getBlockPos(), 20.0);
    }
}

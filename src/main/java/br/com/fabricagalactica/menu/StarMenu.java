package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.block.entity.StarFuel;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Painel do Controlador: combustível, Matéria Escura e os dois botões. */
public class StarMenu extends AbstractContainerMenu {
    // Ordem dos números mandados ao cliente. A energia vai em duas metades.
    public static final int FORMED = 0;
    public static final int MASS = 1;
    public static final int STAGE = 2;
    public static final int ENERGY_LOW = 3;
    public static final int ENERGY_HIGH = 4;
    public static final int FRAMES = 5;
    public static final int GLASS = 6;
    public static final int MISPLACED = 7;
    public static final int FEEDING = 8;
    public static final int SAFE = 9;
    public static final int DATA_COUNT = 10;

    public static final int BUTTON_FEEDING = 0;
    public static final int BUTTON_SAFE = 1;

    public static final int FUEL_X = 88;
    public static final int OUTPUT_X = 146;
    public static final int SLOT_Y = 46;
    public static final int INVENTORY_Y = 126;

    private final ContainerData data;
    private final StarChamberBlockEntity chamber;

    /** Lado do cliente. */
    public StarMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, new ItemStackHandler(2) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot == 0 && StarFuel.mass(stack) > 0;
            }
        }, new SimpleContainerData(DATA_COUNT), null);
    }

    /** Lado do servidor. */
    public StarMenu(int id, Inventory inventory, IItemHandlerModifiable items, ContainerData data, StarChamberBlockEntity chamber) {
        super(ModRegistry.STAR_MENU.get(), id);
        this.data = data;
        this.chamber = chamber;
        addSlot(new MachineMenu.MachineSlot(items, 0, FUEL_X, SLOT_Y));
        addSlot(new MachineMenu.MachineSlot(items, 1, OUTPUT_X, SLOT_Y));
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

    public int get(int index) {
        return data.get(index);
    }

    public boolean on(int index) {
        return data.get(index) != 0;
    }

    public StarStage stage() {
        return StarStage.values()[Mth.clamp(data.get(STAGE), 0, StarStage.values().length - 1)];
    }

    public int energy() {
        return data.get(ENERGY_HIGH) << 15 | data.get(ENERGY_LOW);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return chamber != null && chamber.press(button);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < 2 ? !moveItemStackTo(stack, 2, slots.size(), true) : !moveItemStackTo(stack, 0, 1, false)) {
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
        // Dá para abrir por qualquer bloco, então o controlador pode estar do outro lado do cubo.
        return chamber == null || !chamber.isRemoved() && player.canInteractWithBlock(chamber.getBlockPos(), 9.0);
    }
}

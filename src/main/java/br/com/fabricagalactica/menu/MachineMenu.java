package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.MachineBlock;
import br.com.fabricagalactica.block.MachineTier;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.block.entity.MachineBlockEntity;
import br.com.fabricagalactica.block.entity.UpgradeHandler;
import br.com.fabricagalactica.recipe.ProcessingRecipe;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class MachineMenu extends AbstractContainerMenu implements SidesMenu {
    public static final int DATA_COUNT = 7;
    public static final int SLOT_Y = 35;
    public static final int OUTPUT_X = 118;
    /** Aba de melhorias, colada na direita do painel. */
    public static final int UPGRADE_X = 180;
    public static final int UPGRADE_Y = 22;

    private final MachineType machine;
    private final ContainerData data;
    private final Level level;
    private final BlockPos pos;
    private final int machineSlots;
    /** Nulo no cliente. */
    private final MachineBlockEntity owner;

    /** Lado do cliente: inventário vazio que o servidor preenche. */
    public MachineMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readEnum(MachineType.class), buf.readBlockPos(), inventory.player.level());
    }

    private MachineMenu(int id, Inventory inventory, MachineType machine, BlockPos pos, Level level) {
        this(id, inventory, machine, new ItemStackHandler(MachineBlockEntity.SLOTS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return ProcessingRecipe.isValidInput(level, machine, slot, stack);
            }
        }, new UpgradeHandler(), new SimpleContainerData(DATA_COUNT), pos, null);
    }

    /** Lado do servidor. */
    public MachineMenu(int id, Inventory inventory, MachineType machine, IItemHandlerModifiable items,
                       IItemHandlerModifiable upgrades, ContainerData data, BlockPos pos, MachineBlockEntity owner) {
        super(ModRegistry.MACHINE_MENU.get(), id);
        this.machine = machine;
        this.data = data;
        this.level = inventory.player.level();
        this.pos = pos;
        this.owner = owner;

        for (int i = 0; i < machine.inputs(); i++) {
            addSlot(new MachineSlot(items, i, inputX(machine, i), SLOT_Y));
        }
        addSlot(new MachineSlot(items, MachineBlockEntity.OUTPUT, OUTPUT_X, SLOT_Y));
        for (int i = 0; i < upgrades.getSlots(); i++) {
            addSlot(new MachineSlot(upgrades, i, UPGRADE_X, UPGRADE_Y + i * 18));
        }
        this.machineSlots = machine.inputs() + 1 + upgrades.getSlots();

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
    }

    /** Entradas encostadas na seta de progresso. */
    public static int inputX(MachineType machine, int index) {
        return 64 - 20 * (machine.inputs() - 1 - index);
    }

    public MachineType machine() {
        return machine;
    }

    /** Progresso de 0 a 1. */
    public float progress() {
        return data.get(1) == 0 ? 0 : (float) data.get(0) / data.get(1);
    }

    public int energy() {
        return data.get(2) & 0xFFFF | data.get(5) << 16;
    }

    public MachineTier tier() {
        return MachineTier.values()[data.get(6)];
    }

    @Override
    public int packedSides() {
        return data.get(4);
    }

    @Override
    public BlockPos blockPos() {
        return pos;
    }

    @Override
    public boolean allowsFree() {
        return true;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return owner != null && owner.pressSide(button);
    }

    public MachineBlockEntity.Status status() {
        return MachineBlockEntity.Status.values()[data.get(3)];
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < machineSlots
                ? moveItemStackTo(stack, machineSlots, slots.size(), true)
                : moveItemStackTo(stack, machine.inputs() + 1, machineSlots, false)
                        || moveItemStackTo(stack, 0, machine.inputs(), false);
        if (!moved) {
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
        return level.getBlockState(pos).getBlock() instanceof MachineBlock block && block.machine() == machine
                && player.canInteractWithBlock(pos, 4.0);
    }

    /**
     * O shift-click altera a pilha direto e só chama setChanged, que o SlotItemHandler não repassa ao inventário.
     * Sem este aviso a máquina usaria uma receita velha e o chunk poderia não ser salvo.
     */
    public static class MachineSlot extends SlotItemHandler {
        private final IItemHandlerModifiable items;
        private final int itemSlot;

        public MachineSlot(IItemHandlerModifiable items, int itemSlot, int x, int y) {
            super(items, itemSlot, x, y);
            this.items = items;
            this.itemSlot = itemSlot;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            items.setStackInSlot(itemSlot, items.getStackInSlot(itemSlot));
        }
    }
}

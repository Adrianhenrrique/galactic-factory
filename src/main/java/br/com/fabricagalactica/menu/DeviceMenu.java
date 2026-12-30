package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.entity.NetworkNodeBlockEntity;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** O que os menus dos aparelhos têm em comum: o inventário do jogador e a distância. */
public abstract class DeviceMenu extends AbstractContainerMenu {
    /** Botões da prioridade: o passo de cada um está em {@link #STEPS}. */
    public static final int BUTTON_PRIORITY = 20;
    private static final int[] STEPS = {-1, 1, -10, 10};

    protected final BlockPos pos;
    private final Level level;
    private final Block block;

    DeviceMenu(MenuType<?> type, int id, Inventory inventory, BlockPos pos, DeviceBlock.Kind kind) {
        this(type, id, inventory, pos, ModRegistry.DEVICES.get(kind).get());
    }

    DeviceMenu(MenuType<?> type, int id, Inventory inventory, BlockPos pos, Block block) {
        super(type, id);
        this.pos = pos;
        this.level = inventory.player.level();
        this.block = block;
    }

    public BlockPos blockPos() {
        return pos;
    }

    /** Muda a prioridade do aparelho, se for um dos botões dela. */
    protected static boolean prioritize(NetworkNodeBlockEntity node, int button) {
        int step = button - BUTTON_PRIORITY;
        if (node == null || step < 0 || step >= STEPS.length) {
            return false;
        }
        node.setPriority(node.priority() + STEPS[step]);
        return true;
    }

    protected void addInventory(Inventory inventory, int x, int y) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, x + col * 18, y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, x + col * 18, y + 58));
        }
    }

    /** Shift comum: dos {@code own} primeiros slots para o inventário, e do inventário para eles. */
    protected ItemStack shift(Player player, int index, int own) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!(index < own ? moveItemStackTo(stack, own, slots.size(), true) : moveItemStackTo(stack, 0, own, false))) {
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
        return level.getBlockState(pos).is(block) && player.canInteractWithBlock(pos, 4.0);
    }
}

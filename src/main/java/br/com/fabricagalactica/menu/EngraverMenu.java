package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.block.entity.EngraverBlockEntity;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.PatternData;
import java.util.List;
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
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Desenhar a receita e gravar no padrão. */
public class EngraverMenu extends DeviceMenu implements Samples.Holder {
    public static final int BUTTON_BENCH = 0;
    public static final int BUTTON_MACHINE = 1;
    public static final int BUTTON_ENGRAVE = 2;
    public static final int BUTTON_CLEAR = 3;
    public static final int BUTTON_LOOSE = 4;
    private static final int OWN = 2;
    /** mB por clique. */
    private static final int LIQUID_STEP = 50;
    private static final int MOST_LIQUID = 1_000_000;

    private final ContainerData data;
    private final Container samples;
    /** Nulo no cliente. */
    private final EngraverBlockEntity engraver;

    public EngraverMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new ItemStackHandler(OWN) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot == EngraverBlockEntity.BLANK && stack.is(ModRegistry.BLANK_PATTERN.get());
            }
        }, new Samples(EngraverBlockEntity.SAMPLES), new SimpleContainerData(3), null);
    }

    public EngraverMenu(int id, Inventory inventory, EngraverBlockEntity engraver) {
        this(id, inventory, engraver.getBlockPos(), engraver.items(), engraver.samples(), new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) { case 0 -> engraver.machine() ? 1 : 0; case 1 -> engraver.known(); default -> engraver.loose() ? 1 : 0; };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 3;
            }
        }, engraver);
    }

    private EngraverMenu(int id, Inventory inventory, BlockPos pos, IItemHandlerModifiable items, Container samples, ContainerData data, EngraverBlockEntity engraver) {
        super(ModRegistry.ENGRAVER_MENU.get(), id, inventory, pos, DeviceBlock.Kind.ENGRAVER);
        this.samples = samples;
        this.data = data;
        this.engraver = engraver;
        addSlot(new MachineMenu.MachineSlot(items, EngraverBlockEntity.BLANK, 148, 40));
        addSlot(new MachineMenu.MachineSlot(items, EngraverBlockEntity.RESULT, 148, 76));
        for (int i = 0; i < PatternData.GRID; i++) {
            addSlot(new Samples.Box(samples, i, 12 + i % 3 * 18, 40 + i / 3 * 18));
        }
        for (int i = 0; i < PatternData.OUTPUTS; i++) {
            addSlot(new Samples.Box(samples, PatternData.GRID + i, 96, 40 + i * 18));
        }
        addInventory(inventory, 8, 120);
        addDataSlots(data);
    }

    public boolean machine() {
        return data.get(0) != 0;
    }

    public boolean loose() {
        return data.get(2) != 0;
    }

    /** Se a receita desenhada foi reconhecida. */
    public boolean known() {
        return data.get(1) != 0;
    }

    /** A máquina do mod que faz a receita, ou nulo. */
    public MachineType knownMachine() {
        return data.get(1) < 2 ? null : MachineType.values()[data.get(1) - 2];
    }

    @Override
    public boolean isSample(int slot) {
        return slot >= OWN && slot < OWN + EngraverBlockEntity.SAMPLES;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (engraver == null) {
            return false;
        }
        switch (button) {
            case BUTTON_BENCH -> engraver.setMachine(false);
            case BUTTON_MACHINE -> engraver.setMachine(true);
            case BUTTON_ENGRAVE -> engraver.engrave();
            case BUTTON_CLEAR -> engraver.draw(engraver.machine(), List.of(), List.of());
            case BUTTON_LOOSE -> engraver.setLoose(!engraver.loose());
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Receita do JEI. */
    public void draw(Packets.Recipe recipe) {
        if (engraver != null) {
            engraver.draw(recipe.machine(), recipe.grid().stream().map(options -> options.isEmpty() ? ItemStack.EMPTY : options.getFirst()).toList(), recipe.outputs());
        }
    }

    /**
     * No desenho o clique copia o item da mão. Com a mão vazia, na bancada apaga; na máquina, o esquerdo soma um e o direito tira um.
     */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (!isSample(slot)) {
            super.clicked(slot, button, type, player);
            return;
        }
        int index = slot - OWN;
        // O produto só se escolhe à mão quando a receita não foi reconhecida.
        if (type != ClickType.PICKUP && type != ClickType.QUICK_MOVE || index >= PatternData.GRID && (!machine() || known())) {
            return;
        }
        ItemStack there = samples.getItem(index);
        ItemStack drawn;
        // Com o direito, um balde cheio desenha o líquido dele.
        ItemStack liquid = machine() && button == 1 ? Samples.liquid(getCarried()) : ItemStack.EMPTY;
        if (type == ClickType.QUICK_MOVE) {
            drawn = ItemStack.EMPTY;
        } else if (!liquid.isEmpty()) {
            drawn = liquid;
        } else if (!getCarried().isEmpty()) {
            drawn = getCarried().copyWithCount(machine() && button == 0 ? getCarried().getCount() : 1);
        } else if (!machine() || there.isEmpty()) {
            drawn = ItemStack.EMPTY;
        } else {
            boolean fluid = LiquidItem.is(there);
            int count = there.getCount() + (button == 0 ? 1 : -1) * (fluid ? LIQUID_STEP : 1);
            drawn = count <= 0 ? ItemStack.EMPTY : there.copyWithCount(Math.min(count, fluid ? MOST_LIQUID : there.getMaxStackSize()));
        }
        put(index, drawn);
    }

    @Override
    public void sample(int slot, ItemStack stack) {
        int index = slot - OWN;
        if (engraver != null && isSample(slot) && (index < PatternData.GRID || machine() && !known()) && (machine() || !LiquidItem.is(stack))) {
            put(index, engraver.sample(stack));
        }
    }

    private void put(int index, ItemStack drawn) {
        samples.setItem(index, drawn);
        if (engraver != null && index < PatternData.GRID) {
            engraver.recognize();
        } else if (engraver != null) {
            engraver.setChanged();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (isSample(index)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slots.get(index).getItem();
        if (index < OWN) {
            ItemStack original = stack.copy();
            if (stack.isEmpty() || !moveItemStackTo(stack, OWN + EngraverBlockEntity.SAMPLES, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slots.get(index).setByPlayer(ItemStack.EMPTY);
            } else {
                slots.get(index).setChanged();
            }
            return original;
        }
        // Do inventário só entram padrões vazios.
        return stack.is(ModRegistry.BLANK_PATTERN.get()) ? shift(player, index, 1) : ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof Samples.Box);
    }
}

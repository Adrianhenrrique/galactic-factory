package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.entity.EnergyPanel;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Tela de energia do painel, do reator e da bateria. Só mostra números, sem slots. */
public class EnergyMenu extends AbstractContainerMenu implements SidesMenu {
    private static final int STORED = 0;
    private static final int CAPACITY = 1;
    private static final int IN = 2;
    private static final int OUT = 3;
    private static final int VALUES = 4;
    private static final int SIDES = VALUES * 2;
    private static final int DATA_COUNT = SIDES + 1;

    private final ContainerData data;
    private final BlockPos pos;
    /** Nulo no cliente. */
    private final BlockEntity owner;

    /** Lado do cliente. */
    public EnergyMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, new SimpleContainerData(DATA_COUNT), buf.readBlockPos(), null);
    }

    /** Lado do servidor. */
    public <T extends BlockEntity & EnergyPanel> EnergyMenu(int id, T owner) {
        this(id, data(owner), owner.getBlockPos(), owner);
    }

    private EnergyMenu(int id, ContainerData data, BlockPos pos, BlockEntity owner) {
        super(ModRegistry.ENERGY_MENU.get(), id);
        this.data = data;
        this.pos = pos;
        this.owner = owner;
        addDataSlots(data);
    }

    /** O jogo manda só 16 bits por número: cada valor vai em duas metades. */
    private static ContainerData data(EnergyPanel panel) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (index == SIDES) {
                    return panel.sides() == null ? -1 : panel.sides().packed();
                }
                int value = switch (index / 2) {
                    case STORED -> panel.energy().getEnergyStored();
                    case CAPACITY -> panel.energy().getMaxEnergyStored();
                    case IN -> panel.rateIn();
                    default -> panel.rateOut();
                };
                return index % 2 == 0 ? value & 0xFFFF : value >>> 16;
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    private int value(int which) {
        return data.get(which * 2) & 0xFFFF | data.get(which * 2 + 1) << 16;
    }

    public int stored() {
        return value(STORED);
    }

    public int capacity() {
        return Math.max(1, value(CAPACITY));
    }

    public int rateIn() {
        return value(IN);
    }

    public int rateOut() {
        return value(OUT);
    }

    public boolean hasSides() {
        return data.get(SIDES) >= 0;
    }

    @Override
    public int packedSides() {
        return Math.max(0, data.get(SIDES));
    }

    @Override
    public BlockPos blockPos() {
        return pos;
    }

    @Override
    public boolean allowsFree() {
        return false;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return owner instanceof EnergyPanel panel && panel.pressSide(button);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return owner == null || !owner.isRemoved() && player.canInteractWithBlock(pos, 4.0);
    }
}

package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.entity.PanelBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.FluidStack;

/** Tela só de números e botões. */
public class PanelMenu extends DeviceMenu {
    public static final int VALUES = 6;

    private final ContainerData data;
    /** Nulo no cliente. */
    private final PanelBlockEntity panel;

    public PanelMenu(MenuType<?> type, int id, Inventory inventory, PanelBlockEntity panel) {
        this(type, id, inventory, panel.getBlockPos(), panel, values(panel));
    }

    protected static ContainerData values(PanelBlockEntity panel) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> panel.energy().getEnergyStored() & 0xFFFF;
                    case 1 -> panel.energy().getEnergyStored() >>> 16;
                    default -> panel.value(index - 2);
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return VALUES + 2;
            }
        };
    }

    protected PanelMenu(MenuType<?> type, int id, Inventory inventory, BlockPos pos, PanelBlockEntity panel, ContainerData data) {
        super(type, id, inventory, pos, inventory.player.level().getBlockState(pos).getBlock());
        this.panel = panel;
        this.data = data;
        addDataSlots(data);
    }

    public static MenuType<PanelMenu> type(Supplier<MenuType<PanelMenu>> self) {
        return IMenuTypeExtension.create((id, inventory, buf) -> new PanelMenu(self.get(), id, inventory, buf.readBlockPos(), null, new SimpleContainerData(VALUES + 2)));
    }

    public int energy() {
        return data.get(0) & 0xFFFF | data.get(1) << 16;
    }

    public int value(int index) {
        return data.get(index + 2);
    }

    /** O líquido de um aparelho com tanque. */
    public FluidStack fluid() {
        int amount = value(1) & 0xFFFF | value(2) << 16;
        return amount == 0 ? FluidStack.EMPTY : new FluidStack(BuiltInRegistries.FLUID.byId(value(0)), amount);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return panel != null && player instanceof ServerPlayer server && panel.press(server, button);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}

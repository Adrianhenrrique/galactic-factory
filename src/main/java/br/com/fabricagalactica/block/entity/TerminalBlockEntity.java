package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.menu.TerminalMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.PatternData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

/** Os dois terminais. O de Criação tem uma grade de bancada, que fica guardada no bloco. */
public class TerminalBlockEntity extends NetworkNodeBlockEntity implements MenuProvider {
    private final SimpleContainer grid = new SimpleContainer(PatternData.GRID);

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.TERMINAL_BE.get(), pos, state);
        grid.addListener(container -> setChanged());
    }

    public SimpleContainer grid() {
        return grid;
    }

    public boolean crafting() {
        return getBlockState().getBlock() instanceof DeviceBlock device && device.kind() == DeviceBlock.Kind.CRAFTING_TERMINAL;
    }

    @Override
    public void dropContents() {
        Containers.dropContents(level, worldPosition, grid);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TerminalMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, grid.getItems(), registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        grid.getItems().clear();
        ContainerHelper.loadAllItems(tag, grid.getItems(), registries);
    }
}

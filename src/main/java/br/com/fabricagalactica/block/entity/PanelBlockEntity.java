package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.menu.PanelMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Aparelho sem itens, com energia e uma tela de botões. */
public abstract class PanelBlockEntity extends GadgetBlockEntity {
    protected final EnergyBuffer energy;

    protected PanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity, int receive) {
        this(type, pos, state, capacity, receive, 0);
    }

    protected PanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity, int receive, int extract) {
        super(type, pos, state);
        energy = new EnergyBuffer(capacity, receive, extract, this::markUnsaved);
    }

    public EnergyBuffer energy() {
        return energy;
    }

    /** Números da tela, até 16 bits cada. */
    public abstract int value(int index);

    /** Botão da tela. Falso se ele não vale agora. */
    public abstract boolean press(ServerPlayer player, int button);

    protected abstract MenuType<PanelMenu> menu();

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PanelMenu(menu(), id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("energy"));
    }
}

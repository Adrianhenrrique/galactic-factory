package br.com.fabricagalactica.reactor;

import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Sabe de qual reator é. */
public class ReactorPortBlockEntity extends BlockEntity {
    private BlockPos controller;

    public ReactorPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.REACTOR_PORT_BE.get(), pos, state);
    }

    /** Nulo se a porta está solta ou se o controlador está em chunk descarregado. */
    public DwarfReactorBlockEntity reactor() {
        return controller != null && level != null && level.isLoaded(controller)
                && level.getBlockEntity(controller) instanceof DwarfReactorBlockEntity reactor && reactor.isFormed() ? reactor : null;
    }

    void link(BlockPos to) {
        if (!java.util.Objects.equals(controller, to)) {
            controller = to;
            setChanged();
            invalidateCapabilities();
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    BlockPos controller() {
        return controller;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (controller != null) {
            tag.putLong("controller", controller.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        controller = tag.contains("controller") ? BlockPos.of(tag.getLong("controller")) : null;
    }
}

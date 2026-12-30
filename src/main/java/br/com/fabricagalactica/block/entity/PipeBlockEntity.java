package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Como o cabo de energia: não guarda nada nem roda a cada tick. O que entra sai na hora para os tanques da rede. */
public class PipeBlockEntity extends BlockEntity {
    private final IFluidHandler[] sides = new IFluidHandler[Direction.values().length + 1];
    private PipeNetwork network;

    public PipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.PIPE_BE.get(), pos, state);
        sides[sides.length - 1] = new Side(null);
        for (Direction side : Direction.values()) {
            sides[side.ordinal()] = new Side(side);
        }
    }

    public IFluidHandler fluids(Direction side) {
        return sides[side == null ? sides.length - 1 : side.ordinal()];
    }

    private PipeNetwork network() {
        if (network == null || !network.isValid()) {
            PipeNetwork.build((ServerLevel) level, this);
        }
        return network;
    }

    void join(PipeNetwork network) {
        this.network = network;
    }

    private void invalidateNetworks() {
        drop();
        if (level == null || level.isClientSide) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos neighbor = worldPosition.relative(side);
            if (level.isLoaded(neighbor) && level.getBlockEntity(neighbor) instanceof PipeBlockEntity pipe) {
                pipe.drop();
            }
        }
    }

    private void drop() {
        if (network != null) {
            network.invalidate();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        invalidateNetworks();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        invalidateNetworks();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        drop();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        drop();
    }

    /** O que um vizinho enxerga por um lado. */
    private class Side implements IFluidHandler {
        private final Direction side;

        Side(Direction side) {
            this.side = side;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return PipeNetwork.limit();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack stack, FluidAction action) {
            if (level == null || level.isClientSide || isRemoved() || stack.isEmpty()) {
                return 0;
            }
            return network().distribute(stack, side == null ? null : worldPosition.relative(side), action);
        }

        @Override
        public FluidStack drain(FluidStack stack, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}

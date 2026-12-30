package br.com.fabricagalactica.fluid;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Entregar líquido para os vizinhos. */
public final class FluidFlow {
    private FluidFlow() {}

    /** Os seis vizinhos de um aparelho, lembrados até algum mudar. */
    public static final class Neighbors {
        private final List<BlockCapabilityCache<IFluidHandler, Direction>> caches = new ArrayList<>(6);

        /** Empurra até {@code max} mB para cada bloco encostado que aceitar. */
        public void push(ServerLevel level, BlockPos pos, IFluidHandler from, int max) {
            if (from.getFluidInTank(0).isEmpty()) {
                return;
            }
            if (caches.isEmpty()) {
                for (Direction side : Direction.values()) {
                    caches.add(BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, level, pos.relative(side), side.getOpposite()));
                }
            }
            for (BlockCapabilityCache<IFluidHandler, Direction> cache : caches) {
                IFluidHandler to = cache.getCapability();
                if (to != null) {
                    FluidUtil.tryFluidTransfer(to, from, max, true);
                }
            }
        }
    }

    /** Só sai: para o que o aparelho produz. */
    public record Output(IFluidHandler tank) implements IFluidHandler {
        @Override
        public int getTanks() {
            return tank.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int index) {
            return tank.getFluidInTank(index);
        }

        @Override
        public int getTankCapacity(int index) {
            return tank.getTankCapacity(index);
        }

        @Override
        public boolean isFluidValid(int index, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack stack, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack stack, FluidAction action) {
            return tank.drain(stack, action);
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            return tank.drain(amount, action);
        }
    }
}

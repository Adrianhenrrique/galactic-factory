package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.PipeFluidBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Canos ligados entre si e os tanques em que eles encostam. Qualquer mudança descarta a rede. */
class PipeNetwork {
    private final ServerLevel level;
    private final List<BlockCapabilityCache<IFluidHandler, Direction>> outlets = new ArrayList<>();
    private boolean valid = true;
    private boolean distributing;
    private int next;
    private long tick = -1;
    private int moved;

    private PipeNetwork(ServerLevel level) {
        this.level = level;
    }

    static int limit() {
        return Config.PIPE_TRANSFER.get();
    }

    static void build(ServerLevel level, PipeBlockEntity start) {
        PipeNetwork network = new PipeNetwork(level);
        Set<BlockPos> seen = new HashSet<>();
        Queue<PipeBlockEntity> queue = new ArrayDeque<>();
        seen.add(start.getBlockPos());
        queue.add(start);
        while (!queue.isEmpty()) {
            PipeBlockEntity pipe = queue.remove();
            pipe.join(network);
            for (Direction side : Direction.values()) {
                BlockPos neighbor = pipe.getBlockPos().relative(side);
                if (!pipe.getBlockState().getValue(PipeFluidBlock.PROPERTY_BY_DIRECTION.get(side)) || !level.isLoaded(neighbor)) {
                    continue;
                }
                if (level.getBlockEntity(neighbor) instanceof PipeBlockEntity other) {
                    if (seen.add(neighbor)) {
                        queue.add(other);
                    }
                } else {
                    network.outlets.add(BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, level, neighbor, side.getOpposite()));
                }
            }
        }
    }

    boolean isValid() {
        return valid;
    }

    void invalidate() {
        valid = false;
    }

    /** Reparte por igual entre quem aceita este líquido. Devolve quanto foi aceito. */
    int distribute(FluidStack stack, BlockPos source, FluidAction action) {
        // Um cano de outro mod ligado nas duas pontas pode devolver para cá no meio da entrega.
        if (distributing) {
            return 0;
        }
        distributing = true;
        try {
            if (level.getGameTime() != tick) {
                tick = level.getGameTime();
                moved = 0;
            }
            int budget = Math.min(stack.getAmount(), limit() - moved);
            if (budget <= 0) {
                return 0;
            }
            List<IFluidHandler> sinks = new ArrayList<>();
            for (BlockCapabilityCache<IFluidHandler, Direction> outlet : outlets) {
                IFluidHandler handler = outlet.pos().equals(source) ? null : outlet.getCapability();
                if (handler != null && handler.fill(stack.copyWithAmount(budget), FluidAction.SIMULATE) > 0) {
                    sinks.add(handler);
                }
            }
            int left = budget;
            int first = sinks.isEmpty() ? 0 : Math.floorMod(next, sinks.size());
            for (int i = 0; i < sinks.size() && left > 0; i++) {
                int share = Math.ceilDiv(left, sinks.size() - i);
                left -= sinks.get((first + i) % sinks.size()).fill(stack.copyWithAmount(share), action);
            }
            // Na conta de mentira a segunda volta contaria o mesmo espaço duas vezes.
            for (int i = 0; i < sinks.size() && left > 0 && action.execute(); i++) {
                left -= sinks.get((first + i) % sinks.size()).fill(stack.copyWithAmount(left), action);
            }
            if (action.execute()) {
                next++;
                moved += budget - left;
            }
            return budget - left;
        } finally {
            distributing = false;
        }
    }
}

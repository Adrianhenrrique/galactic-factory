package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.DuctBlock;
import br.com.fabricagalactica.block.DuctBlock.End;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Dutos ligados entre si e onde eles entregam. O item vai direto de um bloco ao outro, então nada fica no caminho
 * nem se perde. Como nos cabos, qualquer mudança descarta a rede e a próxima é montada do zero.
 */
public class DuctNetwork {
    private record Target(BlockCapabilityCache<IItemHandler, Direction> cache, boolean first, DuctEnd end) {}

    private final List<Target> targets = new ArrayList<>();
    private int ducts;
    private int next;
    private boolean valid = true;
    private boolean moving;

    private DuctNetwork() {}

    static void build(ServerLevel level, DuctBlockEntity start) {
        DuctNetwork network = new DuctNetwork();
        Set<BlockPos> seen = new HashSet<>();
        Queue<DuctBlockEntity> queue = new ArrayDeque<>();
        seen.add(start.getBlockPos());
        queue.add(start);
        while (!queue.isEmpty()) {
            DuctBlockEntity duct = queue.remove();
            duct.join(network);
            network.ducts++;
            for (Direction side : Direction.values()) {
                BlockPos neighbor = duct.getBlockPos().relative(side);
                End end = duct.getBlockState().getValue(DuctBlock.ENDS.get(side));
                if (end == End.NONE || !level.isLoaded(neighbor)) {
                    continue;
                }
                if (level.getBlockEntity(neighbor) instanceof DuctBlockEntity other) {
                    if (seen.add(neighbor)) {
                        queue.add(other);
                    }
                } else if (end != End.OUTPUT) {
                    network.targets.add(new Target(
                            BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, neighbor, side.getOpposite()), end == End.INPUT, duct.end(side)));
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

    public int ducts() {
        return ducts;
    }

    /** Entrega nas entradas, depois nas máquinas e por fim nos baús. Devolve o que não coube. */
    ItemStack insert(ItemStack stack, BlockPos source, boolean simulate) {
        // Um cano de outro mod ligado nas duas pontas pode devolver o item para cá no meio da entrega.
        if (moving || stack.isEmpty() || targets.isEmpty()) {
            return stack;
        }
        moving = true;
        try {
            // Começa por um destino diferente a cada vez, para dividir entre máquinas iguais.
            int first = Math.floorMod(simulate ? next : next++, targets.size());
            ItemStack left = stack;
            for (int turn = 0; turn < 3 && !left.isEmpty(); turn++) {
                for (int i = 0; i < targets.size() && !left.isEmpty(); i++) {
                    Target target = targets.get((first + i) % targets.size());
                    if (target.cache.pos().equals(source) || !target.end.allows(left)) {
                        continue;
                    }
                    IItemHandler handler = target.cache.getCapability();
                    if (handler != null && turn == (target.first ? 0 : handler instanceof PreferredTarget ? 1 : 2)) {
                        left = target.end.insert(handler, left, simulate);
                    }
                }
            }
            return left;
        } finally {
            moving = false;
        }
    }
}

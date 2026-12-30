package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.CableBlock;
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
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Cabos ligados entre si e os blocos em que eles encostam. Qualquer mudança descarta a rede, e a próxima é montada do zero. */
public class CableNetwork {
    /** Menor pedaço de energia que vale uma entrega. */
    private static final int SHARE = 64;

    private final ServerLevel level;
    private final List<BlockCapabilityCache<IEnergyStorage, Direction>> outlets = new ArrayList<>();
    /** Saídas que recebem energia, conferidas uma vez por tick. Sem isto, cada painel perguntaria a todos os outros painéis. */
    private final List<BlockCapabilityCache<IEnergyStorage, Direction>> receivers = new ArrayList<>();
    private long receiversTick = -1;
    private int cables;
    private boolean valid = true;
    private boolean distributing;
    private int next;
    private long tick = -1;
    /** Tick em que todos os destinos já recusaram energia: os outros geradores nem precisam tentar. */
    private long fullTick = -1;
    private boolean sourceIsSink;
    private int movedThisTick;
    private int movedLastTick;

    private CableNetwork(ServerLevel level) {
        this.level = level;
    }

    static void build(ServerLevel level, CableBlockEntity start) {
        CableNetwork network = new CableNetwork(level);
        Set<BlockPos> seen = new HashSet<>();
        Queue<CableBlockEntity> queue = new ArrayDeque<>();
        seen.add(start.getBlockPos());
        queue.add(start);
        while (!queue.isEmpty()) {
            CableBlockEntity cable = queue.remove();
            cable.join(network);
            network.cables++;
            for (Direction side : Direction.values()) {
                BlockPos neighbor = cable.getBlockPos().relative(side);
                if (!cable.getBlockState().getValue(CableBlock.PROPERTY_BY_DIRECTION.get(side)) || !level.isLoaded(neighbor)) {
                    continue;
                }
                if (level.getBlockEntity(neighbor) instanceof CableBlockEntity other) {
                    if (seen.add(neighbor)) {
                        queue.add(other);
                    }
                } else {
                    network.outlets.add(BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, neighbor, side.getOpposite()));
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

    public int cables() {
        return cables;
    }

    /** FE que passou no último tick completo. */
    public int flow() {
        startTick();
        return Math.max(movedLastTick, movedThisTick);
    }

    private void startTick() {
        long now = level.getGameTime();
        if (now != tick) {
            movedLastTick = now == tick + 1 ? movedThisTick : 0;
            movedThisTick = 0;
            tick = now;
        }
    }

    /** Reparte a energia por igual entre quem aceita. Devolve quanto foi aceito. */
    int distribute(int amount, BlockPos source, boolean simulate) {
        // Um cabo de outro mod ligado nas duas pontas pode devolver a energia para cá no meio da entrega.
        if (distributing) {
            return 0;
        }
        distributing = true;
        try {
            startTick();
            if (fullTick == tick) {
                return 0;
            }
            int budget = Math.min(amount, Config.CABLE_TRANSFER.get() - movedThisTick);
            if (budget <= 0) {
                return 0;
            }
            findReceivers();
            sourceIsSink = false;
            int moved = simulate ? simulate(source, budget) : deliver(source, budget);
            if (!simulate) {
                movedThisTick += moved;
                if (moved < budget && !sourceIsSink) {
                    fullTick = tick;
                }
            }
            return moved;
        } finally {
            distributing = false;
        }
    }

    private void findReceivers() {
        if (receiversTick == tick) {
            return;
        }
        receiversTick = tick;
        receivers.clear();
        for (BlockCapabilityCache<IEnergyStorage, Direction> outlet : outlets) {
            IEnergyStorage storage = outlet.getCapability();
            if (storage != null && storage.canReceive()) {
                receivers.add(outlet);
            }
        }
    }

    /** Quem está nesta posição da lista, ou nulo se não recebe agora ou se é quem mandou a energia. */
    private IEnergyStorage sink(int index, BlockPos source) {
        BlockCapabilityCache<IEnergyStorage, Direction> outlet = receivers.get(index);
        IEnergyStorage storage = outlet.getCapability();
        if (storage == null || !storage.canReceive()) {
            return null;
        }
        if (outlet.pos().equals(source)) {
            sourceIsSink = true;
            return null;
        }
        return storage;
    }

    private int simulate(BlockPos source, int budget) {
        int accepted = 0;
        for (int i = 0; i < receivers.size() && accepted < budget; i++) {
            IEnergyStorage sink = sink(i, source);
            if (sink != null) {
                accepted += sink.receiveEnergy(budget - accepted, true);
            }
        }
        return Math.min(accepted, budget);
    }

    /**
     * Pouca energia vai para poucos por vez, cada entrega continuando de onde a outra parou: com cem painéis e cem máquinas, dividir
     * cada punhado por todo mundo seriam dez mil entregas por tick. Muita energia continua dividida por igual entre todos.
     */
    private int deliver(BlockPos source, int budget) {
        int count = receivers.size();
        int left = budget;
        int first = count == 0 ? 0 : Math.floorMod(next, count);
        int share = Math.max(SHARE, Math.ceilDiv(budget, Math.max(1, count)));
        for (int i = 0; i < count && left > 0; i++) {
            int index = (first + i) % count;
            IEnergyStorage sink = sink(index, source);
            if (sink != null) {
                left -= sink.receiveEnergy(Math.min(share, left), false);
                next = index + 1;
            }
        }
        // Segunda volta com o que alguém não quis.
        for (int i = 0; i < count && left > 0; i++) {
            IEnergyStorage sink = sink((first + i) % count, source);
            if (sink != null) {
                left -= sink.receiveEnergy(left, false);
            }
        }
        return budget - left;
    }
}

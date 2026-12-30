package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Um cabo não guarda energia nem roda a cada tick: o que entra por um lado sai na hora para as máquinas da rede.
 * Por isso uma malha grande não pesa no servidor quando está parada.
 */
public class CableBlockEntity extends BlockEntity {
    private final IEnergyStorage[] sides = new IEnergyStorage[Direction.values().length + 1];
    private CableNetwork network;

    public CableBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.CABLE_BE.get(), pos, state);
        sides[sides.length - 1] = new Side(null);
        for (Direction side : Direction.values()) {
            sides[side.ordinal()] = new Side(side);
        }
    }

    public IEnergyStorage energy(Direction side) {
        return sides[side == null ? sides.length - 1 : side.ordinal()];
    }

    /** A rede atual, montada na primeira vez que alguém precisa dela depois de uma mudança. */
    public CableNetwork network() {
        if (network == null || !network.isValid()) {
            CableNetwork.build((ServerLevel) level, this);
        }
        return network;
    }

    void join(CableNetwork network) {
        this.network = network;
    }

    private void invalidateNetworks() {
        if (network != null) {
            network.invalidate();
        }
        if (level == null || level.isClientSide) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos neighbor = worldPosition.relative(side);
            if (level.isLoaded(neighbor) && level.getBlockEntity(neighbor) instanceof CableBlockEntity cable && cable.network != null) {
                cable.network.invalidate();
            }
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
        if (network != null) {
            network.invalidate();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (network != null) {
            network.invalidate();
        }
    }

    /** O que um vizinho enxerga por um lado. Lembrar do lado evita devolver a energia para quem a mandou. */
    private class Side implements IEnergyStorage {
        private final Direction side;

        Side(Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            if (level == null || level.isClientSide || isRemoved() || amount <= 0) {
                return 0;
            }
            return network().distribute(amount, side == null ? null : worldPosition.relative(side), simulate);
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return 0;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}

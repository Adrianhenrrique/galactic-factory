package br.com.fabricagalactica.block.entity;

import net.minecraft.util.Mth;
import net.neoforged.neoforge.energy.EnergyStorage;

/** Buffer de FE. Os métodos internos ignoram os limites de entrada e saída, que valem só para cabos de fora. */
public class EnergyBuffer extends EnergyStorage {
    private final Runnable onChange;

    public EnergyBuffer(int capacity, int maxReceive, int maxExtract, Runnable onChange) {
        super(capacity, maxReceive, maxExtract);
        this.onChange = onChange;
    }

    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        int moved = super.receiveEnergy(amount, simulate);
        if (moved > 0 && !simulate) {
            onChange.run();
        }
        return moved;
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        int moved = super.extractEnergy(amount, simulate);
        if (moved > 0 && !simulate) {
            onChange.run();
        }
        return moved;
    }

    /** Muda os limites sem mexer no que está guardado. */
    public void resize(int capacity, int maxReceive) {
        this.capacity = capacity;
        this.maxReceive = maxReceive;
    }

    public void add(int amount) {
        set(energy + amount);
    }

    public void set(int amount) {
        int clamped = Mth.clamp(amount, 0, capacity);
        if (clamped != energy) {
            energy = clamped;
            onChange.run();
        }
    }
}

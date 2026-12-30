package br.com.fabricagalactica.menu;

import java.util.function.LongSupplier;
import net.minecraft.world.inventory.ContainerData;

/** Números grandes em um menu. O jogo manda só 16 bits por número, então cada um vai em quatro partes. */
final class LongData implements ContainerData {
    static final int PARTS = 4;

    private final LongSupplier[] values;

    LongData(LongSupplier... values) {
        this.values = values;
    }

    static long read(ContainerData data, int index) {
        long value = 0;
        for (int part = 0; part < PARTS; part++) {
            value |= (data.get(index * PARTS + part) & 0xFFFFL) << 16 * part;
        }
        return value;
    }

    @Override
    public int get(int index) {
        return (int) (values[index / PARTS].getAsLong() >>> 16 * (index % PARTS) & 0xFFFF);
    }

    @Override
    public void set(int index, int value) {}

    @Override
    public int getCount() {
        return values.length * PARTS;
    }
}

package br.com.fabricagalactica.block.entity;

/** Média de um segundo do que passou. */
final class EnergyMeter {
    private long sum;
    private int ticks;
    private int rate;

    void add(int amount) {
        sum += amount;
    }

    void tick() {
        if (++ticks >= 20) {
            rate = (int) Math.min(Integer.MAX_VALUE, Math.round(sum / 20.0));
            sum = 0;
            ticks = 0;
        }
    }

    int rate() {
        return rate;
    }
}

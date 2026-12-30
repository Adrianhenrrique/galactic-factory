package br.com.fabricagalactica.block.entity;

import net.minecraft.util.Mth;

/** Estado visual, só do cliente: a máquina acelera ao ligar e desacelera ao parar. */
public class MachineAnimation {
    /** Dois segundos entre parada e velocidade cheia. */
    private static final float STEP = 1 / 40F;

    private float power;
    private float previousPower;
    private double clock;
    private double previousClock;

    public void tick(boolean running) {
        previousPower = power;
        previousClock = clock;
        power = Mth.clamp(power + (running ? STEP : -STEP), 0, 1);
        clock += smooth(power);
    }

    /** 0 parada, 1 em velocidade cheia, com começo e fim suaves. */
    public float power(float partialTick) {
        return smooth(Mth.lerp(partialTick, previousPower, power));
    }

    /** Ticks de movimento acumulados. Para junto com a máquina, então nada pula de posição. */
    public double clock(float partialTick) {
        return Mth.lerp(partialTick, previousClock, clock);
    }

    private static float smooth(float x) {
        return x * x * (3 - 2 * x);
    }
}

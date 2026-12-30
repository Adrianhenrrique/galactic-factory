package br.com.fabricagalactica.block;

import br.com.fabricagalactica.Config;

/** Vida da estrela artificial. A massa decide a fase; passar do limite da gigante vira buraco negro. */
public enum StarStage {
    EMPTY(0, 0, 0),
    PROTOSTAR(100, 400, 0.05F),
    MAIN_SEQUENCE(1_000, 3_000, 0.4F),
    RED_GIANT(4_000, 8_000, 1.2F),
    BLACK_HOLE(8_000, 0, 8_000 / 2_400F);

    public static final float COLLAPSE_MASS = 8_000;
    /** O buraco negro solta uma Matéria Escura a cada intervalo, oito no total. */
    public static final int DARK_MATTER_INTERVAL = 300;

    private final int minMass;
    private final int power;
    private final float burn;

    StarStage(int minMass, int power, float burn) {
        this.minMass = minMass;
        this.power = power;
        this.burn = burn;
    }

    public int minMass() {
        return minMass;
    }

    /** Massa gasta por tick. */
    public float burn() {
        return burn;
    }

    /** FE por tick, já com a configuração do servidor. */
    public int power() {
        return (int) (power * Config.STAR_POWER.get());
    }

    public static StarStage of(float mass) {
        StarStage stage = EMPTY;
        for (StarStage candidate : values()) {
            if (mass >= candidate.minMass) {
                stage = candidate;
            }
        }
        return stage;
    }
}

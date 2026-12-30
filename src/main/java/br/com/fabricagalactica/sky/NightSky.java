package br.com.fabricagalactica.sky;

import br.com.fabricagalactica.Config;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/** O que o céu mostra em cada noite. Tudo sai do número do mundo e da noite, então o Telescópio pode prever. */
public final class NightSky {
    public static final int DAY = 24_000;
    /** Do anoitecer ao amanhecer, no relógio do jogo. */
    private static final int DUSK = 13_000;
    private static final int DAWN = 23_000;
    public static final int VISIBLE = 3;

    private NightSky() {}

    public static long night(Level level) {
        return Math.floorDiv(level.getDayTime(), (long) DAY);
    }

    public static int hour(Level level) {
        return (int) Math.floorMod(level.getDayTime(), (long) DAY);
    }

    public static boolean isNight(Level level) {
        int hour = hour(level);
        return hour >= DUSK && hour < DAWN;
    }

    private static RandomSource random(ServerLevel level, long night, long salt) {
        RandomSource random = RandomSource.create(level.getSeed() * 31 + night * 0x9E3779B97F4A7C15L + salt);
        // Sementes vizinhas começam parecidas: gasta as primeiras.
        random.nextLong();
        random.nextLong();
        return random;
    }

    public static boolean showerOn(ServerLevel level, long night) {
        return random(level, night, 71).nextDouble() < Config.SHOWER_CHANCE.get();
    }

    /** As constelações desta noite, um bit por posição em {@link Constellation}. */
    public static int constellations(ServerLevel level, long night) {
        RandomSource random = random(level, night, 137);
        int mask = 0;
        while (Integer.bitCount(mask) < VISIBLE) {
            mask |= 1 << random.nextInt(Constellation.values().length);
        }
        return mask;
    }
}

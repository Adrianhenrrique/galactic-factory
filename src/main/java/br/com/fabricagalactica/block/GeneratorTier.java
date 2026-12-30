package br.com.fabricagalactica.block;

import br.com.fabricagalactica.Config;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

public enum GeneratorTier implements StringRepresentable {
    STELLAR_PANEL("stellar_panel", 20_000, 0) {
        @Override
        public int production(Level level, BlockPos pos) {
            if (!level.canSeeSky(pos.above())) {
                return 0;
            }
            // Level.isDay() vira falso em tempestade, o que daria a produção noturna em pleno dia.
            float time = level.getTimeOfDay(1.0F);
            int rate = time < 0.25F || time > 0.75F ? Config.SOLAR_DAY.get() : Config.SOLAR_NIGHT.get();
            return level.isRaining() ? rate / 2 : rate;
        }
    },
    GALACTIC_REACTOR("galactic_reactor", 1_000_000, 15) {
        @Override
        public int production(Level level, BlockPos pos) {
            return Config.REACTOR.get();
        }
    };

    public static final Codec<GeneratorTier> CODEC = StringRepresentable.fromEnum(GeneratorTier::values);

    private final String id;
    private final int capacity;
    private final int light;

    GeneratorTier(String id, int capacity, int light) {
        this.id = id;
        this.capacity = capacity;
        this.light = light;
    }

    /** FE por tick nas condições atuais. */
    public abstract int production(Level level, BlockPos pos);

    public int capacity() {
        return capacity;
    }

    public int light() {
        return light;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}

package br.com.fabricagalactica.world;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.FabricaGalactica;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Quantos veios de um minério nascem em cada chunk. O número vem da configuração. */
public class OreVeins extends RepeatingPlacement {
    private static final DeferredRegister<PlacementModifierType<?>> TYPES =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, FabricaGalactica.ID);
    private static final MapCodec<OreVeins> CODEC = Ore.CODEC.fieldOf("ore").xmap(OreVeins::new, veins -> veins.ore);
    private static final Supplier<PlacementModifierType<OreVeins>> TYPE = TYPES.register("ore_veins", () -> () -> CODEC);

    public enum Ore implements StringRepresentable {
        STARDUST("stardust", Config.STARDUST_VEINS),
        SOLAR("solar", Config.SOLAR_VEINS),
        VOID("void", Config.VOID_VEINS);

        static final Codec<Ore> CODEC = StringRepresentable.fromEnum(Ore::values);

        private final String id;
        private final IntSupplier veins;

        Ore(String id, IntSupplier veins) {
            this.id = id;
            this.veins = veins;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    private final Ore ore;

    private OreVeins(Ore ore) {
        this.ore = ore;
    }

    @Override
    protected int count(RandomSource random, BlockPos pos) {
        return ore.veins.getAsInt();
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE.get();
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}

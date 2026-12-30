package br.com.fabricagalactica.armor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Um módulo em uma estrela da peça. {@code level} zero é desligado. */
public record Installed(int star, ArmorModule module, int level) {
    private static final Codec<Installed> ONE = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, 15).fieldOf("star").forGetter(Installed::star),
            ArmorModule.CODEC.fieldOf("module").forGetter(Installed::module),
            Codec.intRange(0, 15).optionalFieldOf("level", 1).forGetter(Installed::level)).apply(i, Installed::new));
    public static final Codec<List<Installed>> CODEC = ONE.listOf(0, 16);
    public static final StreamCodec<io.netty.buffer.ByteBuf, List<Installed>> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Installed::star, ArmorModule.STREAM_CODEC, Installed::module, ByteBufCodecs.VAR_INT, Installed::level, Installed::new)
            .apply(ByteBufCodecs.list(16));

    public Installed {
        level = Math.clamp(level, 0, module.levels());
    }
}

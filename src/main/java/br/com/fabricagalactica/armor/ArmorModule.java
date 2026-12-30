package br.com.fabricagalactica.armor;

import com.mojang.serialization.Codec;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ArmorItem;

/** O que se encaixa nas estrelas da armadura. */
public enum ArmorModule implements StringRepresentable {
    DEFENSE("defense", 1, 0xFFE08A, ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS),
    ENERGY("energy", 1, 0xFFB83C, ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS),
    SUNLIGHT("sunlight", 1, 0xFFD566, ArmorItem.Type.HELMET),
    NIGHT_VISION("night_vision", 1, 0xC38BFF, ArmorItem.Type.HELMET),
    BREATHING("breathing", 1, 0x6F8CFF, ArmorItem.Type.HELMET),
    FLIGHT("flight", 1, 0x3FD8FF, ArmorItem.Type.CHESTPLATE),
    REGENERATION("regeneration", 1, 0xFF5DF0, ArmorItem.Type.CHESTPLATE),
    SPEED("speed", 3, 0x6FF2E0, ArmorItem.Type.LEGGINGS),
    LEAP("leap", 3, 0x9BFF7A, ArmorItem.Type.BOOTS),
    LANDING("landing", 1, 0xD8E4FF, ArmorItem.Type.BOOTS);

    public static final Codec<ArmorModule> CODEC = StringRepresentable.fromEnum(ArmorModule::values);
    public static final StreamCodec<io.netty.buffer.ByteBuf, ArmorModule> STREAM_CODEC =
            ByteBufCodecs.idMapper(ByIdMap.continuous(ArmorModule::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), ArmorModule::ordinal);

    private final String id;
    private final int levels;
    private final int color;
    private final Set<ArmorItem.Type> fits;

    ArmorModule(String id, int levels, int color, ArmorItem.Type first, ArmorItem.Type... others) {
        this.id = id;
        this.levels = levels;
        this.color = color;
        this.fits = EnumSet.of(first, others);
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public String itemId() {
        return id + "_module";
    }

    /** Força máxima. A zero é desligado. */
    public int levels() {
        return levels;
    }

    public int color() {
        return color;
    }

    public boolean fits(ArmorItem.Type piece) {
        return fits.contains(piece);
    }

    public Set<ArmorItem.Type> pieces() {
        return fits;
    }

    public Component title() {
        return Component.translatable("item.fabrica_galactica." + itemId());
    }
}

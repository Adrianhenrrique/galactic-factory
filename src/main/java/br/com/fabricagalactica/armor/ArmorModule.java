package br.com.fabricagalactica.armor;

import br.com.fabricagalactica.tool.ToolKind;
import com.mojang.serialization.Codec;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ArmorItem;

/** O que se encaixa nas estrelas da armadura e das ferramentas. */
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
    LANDING("landing", 1, 0xD8E4FF, ArmorItem.Type.BOOTS),
    ORBIT("orbit", 3, 0xFFF3B0, ArmorItem.Type.HELMET),
    BOND("bond", 1, 0xFF9BC2, ArmorItem.Type.HELMET),
    HORIZON("horizon", 1, 0x8A5BFF, ArmorItem.Type.CHESTPLATE),
    REWIND("rewind", 1, 0x54FFC4, ArmorItem.Type.CHESTPLATE),
    STARPATH("starpath", 1, 0x7FC8FF, ArmorItem.Type.LEGGINGS),
    METEOR("meteor", 1, 0xFF7A3C, ArmorItem.Type.BOOTS),
    PULSE("pulse", 3, 0xFFE46A, ToolKind.PICKAXE, ToolKind.SWORD, ToolKind.BOW),
    VEIN("vein", 1, 0x54FFC4, ToolKind.PICKAXE),
    /** 1 é 3 por 3, 2 é 5 por 5. */
    AREA("area", 2, 0x6FC8FF, ToolKind.PICKAXE),
    SMELTING("smelting", 1, 0xFF8A3C, ToolKind.PICKAXE),
    /** 1 é Fortuna, 2 é Toque Suave. */
    MIDAS("midas", 2, 0xFFD566, ToolKind.PICKAXE),
    POCKET("pocket", 1, 0xC38BFF, ToolKind.PICKAXE),
    SLASH("slash", 3, 0x4FE3E6, ToolKind.SWORD),
    HARVEST("harvest", 3, 0x9BFF7A, ToolKind.SWORD),
    MARK("mark", 1, 0xFF5D7C, ToolKind.SWORD),
    BLINK("blink", 1, 0xB48CFF, ToolKind.SWORD),
    SIPHON("siphon", 1, 0xFF5DB0, ToolKind.SWORD),
    RAIN("rain", 1, 0x7FC8FF, ToolKind.BOW),
    GRAVITY("gravity", 1, 0x8A5BFF, ToolKind.BOW),
    PIERCE("pierce", 3, 0xFFFFFF, ToolKind.BOW),
    SEEKER("seeker", 1, 0xFF8BEA, ToolKind.BOW);

    public static final Codec<ArmorModule> CODEC = StringRepresentable.fromEnum(ArmorModule::values);
    public static final StreamCodec<io.netty.buffer.ByteBuf, ArmorModule> STREAM_CODEC =
            ByteBufCodecs.idMapper(ByIdMap.continuous(ArmorModule::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), ArmorModule::ordinal);

    private final String id;
    private final int levels;
    private final int color;
    private final Set<ArmorItem.Type> fits;
    private final Set<ToolKind> tools;

    ArmorModule(String id, int levels, int color, ArmorItem.Type first, ArmorItem.Type... others) {
        this.id = id;
        this.levels = levels;
        this.color = color;
        this.fits = EnumSet.of(first, others);
        this.tools = EnumSet.noneOf(ToolKind.class);
    }

    ArmorModule(String id, int levels, int color, ToolKind first, ToolKind... others) {
        this.id = id;
        this.levels = levels;
        this.color = color;
        this.fits = EnumSet.noneOf(ArmorItem.Type.class);
        this.tools = EnumSet.of(first, others);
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

    public boolean fits(ToolKind tool) {
        return tools.contains(tool);
    }

    public Set<ToolKind> tools() {
        return tools;
    }

    public Set<ArmorItem.Type> pieces() {
        return fits;
    }

    public Component title() {
        return Component.translatable("item.fabrica_galactica." + itemId());
    }
}

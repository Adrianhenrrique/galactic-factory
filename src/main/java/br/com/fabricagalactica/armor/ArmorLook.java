package br.com.fabricagalactica.armor;

import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.tool.StarTool;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * A aparência que cada um escolhe: duas cores de luz, o desenho das asas, a aura em volta e se as asas aparecem também no chão.
 * Fica guardada nas peças, então os outros jogadores também veem.
 */
public record ArmorLook(int first, int second, int wings, int aura, boolean always) {
    public static final int WINGS = 6;
    public static final int AURAS = 6;
    /** Sem asas, e sem aura: sempre a última opção. */
    public static final int NONE = 5;
    public static final ArmorLook DEFAULT = new ArmorLook(0x3FD8FF, 0xFF5DF0, 0, 0, false);

    public static final Codec<ArmorLook> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("first").forGetter(ArmorLook::first),
            Codec.INT.fieldOf("second").forGetter(ArmorLook::second),
            Codec.INT.optionalFieldOf("wings", 0).forGetter(ArmorLook::wings),
            Codec.INT.optionalFieldOf("aura", 0).forGetter(ArmorLook::aura),
            Codec.BOOL.optionalFieldOf("always", false).forGetter(ArmorLook::always)).apply(i, ArmorLook::new));
    public static final StreamCodec<ByteBuf, ArmorLook> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ArmorLook::first, ByteBufCodecs.INT, ArmorLook::second, ByteBufCodecs.VAR_INT, ArmorLook::wings,
            ByteBufCodecs.VAR_INT, ArmorLook::aura, ByteBufCodecs.BOOL, ArmorLook::always, ArmorLook::new);

    public ArmorLook {
        first &= 0xFFFFFF;
        second &= 0xFFFFFF;
        wings = Math.clamp(wings, 0, WINGS - 1);
        aura = Math.clamp(aura, 0, AURAS - 1);
    }

    /** As cores de fábrica têm as texturas próprias, e não passam pela troca de cor. */
    public boolean painted() {
        return first != DEFAULT.first || second != DEFAULT.second;
    }

    public ArmorLook colors(int first, int second) {
        return new ArmorLook(first, second, wings, aura, always);
    }

    /** A primeira peça que tiver uma aparência manda no conjunto. Sem armadura, a ferramenta na mão. */
    public static ArmorLook of(LivingEntity entity) {
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            ArmorLook look = ArmorSuit.worn(entity, slot).get(ModRegistry.LOOK.get());
            if (look != null) {
                return look;
            }
        }
        return ArmorSuit.wearing(entity) ? DEFAULT : StarTool.held(entity).getOrDefault(ModRegistry.LOOK.get(), DEFAULT);
    }

    public void wear(LivingEntity entity) {
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            ItemStack piece = ArmorSuit.worn(entity, slot);
            put(piece);
        }
        for (InteractionHand hand : InteractionHand.values()) {
            if (entity.getItemInHand(hand).getItem() instanceof StarTool) {
                put(entity.getItemInHand(hand));
            }
        }
    }

    private void put(ItemStack piece) {
        if (piece.isEmpty() || equals(piece.getOrDefault(ModRegistry.LOOK.get(), DEFAULT))) {
            return;
        }
        if (equals(DEFAULT)) {
            piece.remove(ModRegistry.LOOK.get());
        } else {
            piece.set(ModRegistry.LOOK.get(), this);
        }
    }
}

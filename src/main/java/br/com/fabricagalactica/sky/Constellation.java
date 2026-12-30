package br.com.fabricagalactica.sky;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

/** O que dá para ver no Telescópio. As estrelas vão na ordem em que se ligam, em uma tela de 200 por 100. */
public enum Constellation implements StringRepresentable {
    FORGE("forge", 0xFFB83C, List.of(new Gift(MobEffects.DIG_SPEED, 1)),
            40, 70, 62, 38, 92, 50, 118, 26, 150, 34, 136, 62, 104, 76),
    COMET("comet", 0x3FD8FF, List.of(new Gift(MobEffects.MOVEMENT_SPEED, 1), new Gift(MobEffects.JUMP, 0)),
            26, 24, 58, 40, 84, 34, 108, 56, 140, 60, 170, 80),
    WHALE("whale", 0x6F8CFF, List.of(new Gift(MobEffects.WATER_BREATHING, 0), new Gift(MobEffects.DOLPHINS_GRACE, 0)),
            30, 46, 60, 28, 98, 24, 134, 40, 158, 62, 178, 40, 150, 78, 100, 72, 56, 66),
    GUARDIAN("guardian", 0xFFE08A, List.of(new Gift(MobEffects.DAMAGE_RESISTANCE, 0), new Gift(MobEffects.FIRE_RESISTANCE, 0)),
            60, 22, 100, 14, 140, 22, 136, 58, 100, 88, 64, 58),
    OWL("owl", 0xC38BFF, List.of(new Gift(MobEffects.NIGHT_VISION, 0), new Gift(MobEffects.SLOW_FALLING, 0)),
            48, 18, 78, 36, 100, 28, 122, 36, 152, 18, 138, 66, 100, 86, 62, 66),
    HUNTER("hunter", 0xFF5DF0, List.of(new Gift(MobEffects.DAMAGE_BOOST, 0), new Gift(MobEffects.REGENERATION, 0)),
            50, 86, 74, 60, 96, 44, 128, 20, 144, 50, 120, 78, 96, 44);

    /** Efeito e força, em que 0 é o nível I. */
    public record Gift(Holder<MobEffect> effect, int amplifier) {}

    private final String id;
    private final int color;
    private final List<Gift> gifts;
    private final int[] stars;

    Constellation(String id, int color, List<Gift> gifts, int... stars) {
        this.id = id;
        this.color = color;
        this.gifts = gifts;
        this.stars = stars;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public int color() {
        return color;
    }

    public List<Gift> gifts() {
        return gifts;
    }

    public int stars() {
        return stars.length / 2;
    }

    public int x(int star) {
        return stars[star * 2];
    }

    public int y(int star) {
        return stars[star * 2 + 1];
    }

    public Component title() {
        return Component.translatable("constellation.fabrica_galactica." + id);
    }

    public Component description() {
        return Component.translatable("constellation.fabrica_galactica." + id + ".desc");
    }
}

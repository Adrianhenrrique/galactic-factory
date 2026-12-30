package br.com.fabricagalactica.armor;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * As constelações que acordam quando certos módulos estão ligados ao mesmo tempo, em qualquer peça. Cada uma dá um dom e desenha a figura
 * dela atrás de quem veste. Não cabem todas de uma vez: escolher é montar a própria armadura.
 */
public enum ArmorSky {
    /** Fogo e lava não ferem, e o Retorno recarrega na metade do tempo. */
    PHOENIX("phoenix", 0xFF8A3C, new int[] {50, 6, 50, 30, 30, 22, 8, 34, 70, 22, 92, 34, 50, 58, 36, 82, 64, 82, 50, 96},
            new int[] {0, 1, 1, 2, 2, 3, 1, 4, 4, 5, 1, 6, 6, 7, 6, 8, 7, 9, 8, 9}, ArmorModule.REGENERATION, ArmorModule.SUNLIGHT, ArmorModule.REWIND),
    /** As estrelas em órbita atiram no dobro do ritmo e ferem mais. */
    DRACO("draco", 0x9BFF7A, new int[] {18, 10, 34, 4, 40, 20, 24, 26, 54, 34, 74, 26, 90, 42, 80, 62, 58, 58, 40, 70, 48, 92},
            new int[] {0, 1, 1, 2, 2, 3, 3, 0, 2, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10}, ArmorModule.FLIGHT, ArmorModule.ORBIT, ArmorModule.METEOR),
    /** Nada como um golfinho e trabalha embaixo da água como em terra. */
    AQUARIUS("aquarius", 0x4FA8FF, new int[] {50, 6, 32, 20, 68, 18, 50, 34, 22, 50, 42, 60, 62, 52, 80, 62, 30, 84, 54, 92, 76, 86},
            new int[] {0, 1, 0, 2, 1, 3, 2, 3, 3, 5, 4, 5, 5, 6, 6, 7, 4, 8, 8, 9, 9, 10}, ArmorModule.BREATHING, ArmorModule.NIGHT_VISION, ArmorModule.SPEED),
    /** Nada empurra, o soco pesa mais e a Queda de Meteoro alcança mais longe. */
    HERCULES("hercules", 0xFFD566, new int[] {34, 34, 62, 30, 68, 58, 36, 62, 18, 16, 8, 36, 82, 14, 94, 4, 84, 80, 90, 96, 22, 80, 28, 96},
            new int[] {0, 1, 1, 2, 2, 3, 3, 0, 0, 4, 4, 5, 1, 6, 6, 7, 2, 8, 8, 9, 3, 10, 10, 11}, ArmorModule.DEFENSE, ArmorModule.LEAP, ArmorModule.METEOR),
    /** Quem está ligado pelo Elo se cura junto. */
    GEMINI("gemini", 0xFF8BEA, new int[] {30, 8, 70, 8, 30, 34, 70, 34, 12, 40, 88, 40, 32, 64, 68, 64, 22, 94, 42, 92, 58, 92, 78, 94},
            new int[] {0, 2, 1, 3, 2, 3, 2, 4, 3, 5, 2, 6, 3, 7, 6, 8, 6, 9, 7, 10, 7, 11}, ArmorModule.BOND, ArmorModule.HORIZON, ArmorModule.REGENERATION),
    /** A Trilha Estelar não gasta energia e dura muito mais. */
    ARGO("argo", 0x6FF2E0, new int[] {6, 66, 24, 88, 72, 88, 94, 62, 48, 68, 48, 6, 78, 30, 74, 58, 26, 40},
            new int[] {0, 1, 1, 2, 2, 3, 3, 4, 4, 0, 4, 5, 5, 6, 6, 7, 5, 8, 8, 4}, ArmorModule.STARPATH, ArmorModule.SPEED, ArmorModule.LANDING);

    public static final int SIZE = 100;

    private final String id;
    private final int color;
    private final int[] stars;
    private final int[] lines;
    private final Set<ArmorModule> modules;

    ArmorSky(String id, int color, int[] stars, int[] lines, ArmorModule first, ArmorModule... others) {
        this.id = id;
        this.color = color;
        this.stars = stars;
        this.lines = lines;
        this.modules = EnumSet.of(first, others);
    }

    public int color() {
        return color;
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

    public int lines() {
        return lines.length / 2;
    }

    public int from(int line) {
        return lines[line * 2];
    }

    public int to(int line) {
        return lines[line * 2 + 1];
    }

    public Set<ArmorModule> modules() {
        return modules;
    }

    public Component title() {
        return Component.translatable("armor_sky.fabrica_galactica." + id);
    }

    public Component gift() {
        return Component.translatable("armor_sky.fabrica_galactica." + id + ".gift");
    }

    public boolean awake(Set<ArmorModule> on) {
        return on.containsAll(modules);
    }

    /** Os módulos ligados em todas as peças. */
    public static Set<ArmorModule> on(LivingEntity entity) {
        Set<ArmorModule> on = EnumSet.noneOf(ArmorModule.class);
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            List<Installed> modules = ArmorSuit.modules(ArmorSuit.worn(entity, slot));
            for (Installed each : modules) {
                if (each.level() > 0) {
                    on.add(each.module());
                }
            }
        }
        return on;
    }

    public static Set<ArmorSky> all(LivingEntity entity) {
        Set<ArmorModule> on = on(entity);
        Set<ArmorSky> awake = EnumSet.noneOf(ArmorSky.class);
        if (on.size() > 2) {
            for (ArmorSky sky : values()) {
                if (sky.awake(on)) {
                    awake.add(sky);
                }
            }
        }
        return awake;
    }
}

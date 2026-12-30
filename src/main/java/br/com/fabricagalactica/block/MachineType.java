package br.com.fabricagalactica.block;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** As seis etapas da fábrica. O nome é o id do bloco e o valor de "machine" nas receitas. */
public enum MachineType implements StringRepresentable {
    STAR_COLLECTOR("star_collector", 0, true),
    METEOR_CRUSHER("meteor_crusher", 1, false),
    PLASMA_FURNACE("plasma_furnace", 1, false),
    GRAVITY_PRESS("gravity_press", 1, false),
    ORBITAL_ASSEMBLER("orbital_assembler", 3, false),
    SINGULARITY_FORGE("singularity_forge", 3, false);

    public static final Codec<MachineType> CODEC = StringRepresentable.fromEnum(MachineType::values);
    public static final int MAX_INPUTS = 3;

    private final String id;
    private final int inputs;
    private final boolean needsSky;

    MachineType(String id, int inputs, boolean needsSky) {
        this.id = id;
        this.inputs = inputs;
        this.needsSky = needsSky;
    }

    public int inputs() {
        return inputs;
    }

    public boolean needsSky() {
        return needsSky;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}

package br.com.fabricagalactica.tool;

import net.minecraft.util.StringRepresentable;

public enum ToolKind implements StringRepresentable {
    PICKAXE("pickaxe"),
    SWORD("sword"),
    BOW("bow");

    private final String id;

    ToolKind(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}

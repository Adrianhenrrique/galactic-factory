package br.com.fabricagalactica.block;

import java.util.Locale;

/** O que um lado do bloco deixa passar. */
public enum SideMode {
    /** Canos põem e tiram, e a máquina não faz nada sozinha. */
    FREE,
    /** Só entra. A máquina puxa sozinha do bloco encostado. */
    INPUT,
    /** Só sai. A máquina entrega sozinha no bloco encostado. */
    OUTPUT,
    CLOSED;

    public boolean in() {
        return this == FREE || this == INPUT;
    }

    public boolean out() {
        return this == FREE || this == OUTPUT;
    }

    public String key() {
        return "side_mode.fabrica_galactica." + name().toLowerCase(Locale.ROOT);
    }
}

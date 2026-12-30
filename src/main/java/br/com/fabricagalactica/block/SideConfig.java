package br.com.fabricagalactica.block;

/** O modo dos seis lados. Cabe em um número: dois bits por lado. */
public final class SideConfig {
    private static final SideMode[] MODES = SideMode.values();
    private static final Side[] SIDES = Side.values();

    private final int standard;
    private int packed;

    private SideConfig(int standard) {
        this.standard = standard;
        this.packed = standard;
    }

    /** Todos os lados no mesmo modo, menos a direita, que entrega. */
    public static SideConfig rightOutput(SideMode others) {
        SideConfig config = new SideConfig(0);
        for (Side side : SIDES) {
            config.set(side, side == Side.RIGHT ? SideMode.OUTPUT : others);
        }
        return new SideConfig(config.packed);
    }

    public SideMode get(Side side) {
        return mode(packed, side);
    }

    public static SideMode mode(int packed, Side side) {
        return MODES[packed >> side.ordinal() * 2 & 3];
    }

    public void set(Side side, SideMode mode) {
        int shift = side.ordinal() * 2;
        packed = packed & ~(3 << shift) | mode.ordinal() << shift;
    }

    public int packed() {
        return packed;
    }

    public void load(int value) {
        packed = value & 0xFFF;
    }

    public void reset() {
        packed = standard;
    }

    /** Botão do menu: 0 a 23 escolhe um modo para um lado, 24 volta ao padrão. */
    public boolean press(int button, boolean free) {
        if (button == RESET) {
            reset();
            return true;
        }
        if (button < 0 || button > RESET || !free && MODES[button & 3] == SideMode.FREE) {
            return false;
        }
        set(SIDES[button >> 2], MODES[button & 3]);
        return true;
    }

    public static final int RESET = 24;

    public static int button(Side side, SideMode mode) {
        return side.ordinal() << 2 | mode.ordinal();
    }
}

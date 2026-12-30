package br.com.fabricagalactica.block;

import net.minecraft.core.Direction;

/** Lado visto de quem olha para a frente do bloco. Girar o bloco leva os lados junto. */
public enum Side {
    FRONT, BACK, RIGHT, LEFT, UP, DOWN;

    public Direction direction(Direction facing) {
        return switch (this) {
            case FRONT -> facing;
            case BACK -> facing.getOpposite();
            case RIGHT -> facing.getCounterClockWise();
            case LEFT -> facing.getClockWise();
            case UP -> Direction.UP;
            case DOWN -> Direction.DOWN;
        };
    }

    public static Side of(Direction facing, Direction direction) {
        for (Side side : values()) {
            if (side.direction(facing) == direction) {
                return side;
            }
        }
        return FRONT;
    }

    public String key() {
        return "side.fabrica_galactica." + name().toLowerCase(java.util.Locale.ROOT);
    }
}

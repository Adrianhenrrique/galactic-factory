package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.Side;
import br.com.fabricagalactica.block.SideConfig;
import br.com.fabricagalactica.block.SideMode;
import net.minecraft.core.BlockPos;

/** Menu de um bloco com lados que se escolhem. */
public interface SidesMenu {
    int packedSides();

    BlockPos blockPos();

    /** Se o modo Livre existe. Na bateria não: a energia ficaria indo e voltando. */
    boolean allowsFree();

    default SideMode mode(Side side) {
        return SideConfig.mode(packedSides(), side);
    }
}

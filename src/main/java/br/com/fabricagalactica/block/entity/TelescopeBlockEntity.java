package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.menu.TelescopeMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.sky.NightSky;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

/** Aceso à noite, com o céu aberto em cima. */
public class TelescopeBlockEntity extends GadgetBlockEntity {
    private static final int CHECK = 40;

    public TelescopeBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.TELESCOPE_BE.get(), pos, state);
    }

    public boolean seesSky() {
        return level.dimensionType().hasSkyLight() && !level.dimensionType().hasFixedTime() && level.canSeeSky(worldPosition.above());
    }

    @Override
    public void serverTick() {
        if ((level.getGameTime() + worldPosition.asLong()) % CHECK == 0) {
            setLit(NightSky.isNight(level) && seesSky());
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TelescopeMenu(id, inventory, this);
    }
}

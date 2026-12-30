package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.menu.PanelMenu;
import br.com.fabricagalactica.registry.ModFluids;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Queima 1 mB de plasma por tick e entrega a energia para os vizinhos. Cheio, para de queimar. */
public class PlasmaGeneratorBlockEntity extends FluidPanelBlockEntity {
    public static final int CAPACITY = 200_000;
    public static final int TANK = 8_000;

    private final List<BlockCapabilityCache<IEnergyStorage, Direction>> neighbors = new ArrayList<>(6);

    public PlasmaGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.PLASMA_GENERATOR_BE.get(), pos, state, CAPACITY, 0, CAPACITY, TANK, stack -> stack.is(ModFluids.PLASMA.still.get()));
    }

    @Override
    public void serverTick() {
        int power = Config.PLASMA_POWER.get();
        boolean burning = !tank.isEmpty() && energy.getEnergyStored() + power <= CAPACITY;
        if (burning) {
            tank.drain(1, FluidTank.FluidAction.EXECUTE);
            energy.add(power);
        }
        // Se a energia sai no mesmo ritmo em que entra, não fica piscando.
        setLit(burning);
        if (neighbors.isEmpty()) {
            for (Direction side : Direction.values()) {
                neighbors.add(BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, (ServerLevel) level, worldPosition.relative(side), side.getOpposite()));
            }
        }
        for (BlockCapabilityCache<IEnergyStorage, Direction> neighbor : neighbors) {
            IEnergyStorage storage = energy.getEnergyStored() == 0 ? null : neighbor.getCapability();
            if (storage != null && storage.canReceive()) {
                energy.extractEnergy(storage.receiveEnergy(energy.getEnergyStored(), false), false);
            }
        }
    }

    @Override
    public int value(int index) {
        return index == 3 ? Config.PLASMA_POWER.get() : super.value(index);
    }

    @Override
    public boolean press(ServerPlayer player, int button) {
        return false;
    }

    @Override
    protected MenuType<PanelMenu> menu() {
        return ModRegistry.PLASMA_GENERATOR_MENU.get();
    }
}

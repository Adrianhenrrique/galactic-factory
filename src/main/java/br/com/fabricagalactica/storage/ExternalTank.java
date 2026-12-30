package br.com.fabricagalactica.storage;

import br.com.fabricagalactica.block.entity.LinkBlockEntity;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Um tanque de qualquer mod encostado em um Elo. O líquido continua lá dentro. */
public final class ExternalTank extends ExternalStorage {
    public ExternalTank(LinkBlockEntity link, Direction side) {
        super(link, side);
    }

    @Override
    boolean liquid() {
        return true;
    }

    @Override
    Spot place() {
        BlockPos pos = link.tankPlace(side);
        return pos == null ? null : new Spot(GlobalPos.of(link.getLevel().dimension(), pos), true);
    }

    @Override
    Object2LongOpenHashMap<ItemKey> look(long time, boolean taken) {
        IFluidHandler tank = taken ? null : link.tank(side);
        seen = time;
        this.taken = taken;
        refused.clear();
        slots = tank == null ? 0 : tank.getTanks();
        Object2LongOpenHashMap<ItemKey> now = new Object2LongOpenHashMap<>();
        for (int i = 0; i < slots; i++) {
            FluidStack fluid = tank.getFluidInTank(i);
            // Só conta o que o dono deixa tirar.
            if (!fluid.isEmpty() && !tank.drain(fluid.copyWithAmount(1), FluidAction.SIMULATE).isEmpty()) {
                now.addTo(ItemKey.of(fluid), fluid.getAmount());
            }
        }
        link.countTank(side, tank == null ? -1 : now.size());
        return now;
    }

    @Override
    long extract(ItemKey key, long count) {
        IFluidHandler tank = link.tank(side);
        refused.clear();
        return tank == null ? 0 : tank.drain(key.fluid(count), FluidAction.EXECUTE).getAmount();
    }

    @Override
    long insert(ItemKey key, long count, boolean simulate) {
        IFluidHandler tank = taken || at == null || count <= 0 || refused.contains(key) ? null : link.tank(side);
        if (tank == null) {
            return 0;
        }
        int moved = tank.fill(key.fluid(count), simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE);
        if (moved <= 0) {
            refused.add(key);
        }
        return Math.max(0, moved);
    }
}

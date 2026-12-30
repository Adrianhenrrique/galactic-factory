package br.com.fabricagalactica.block.entity;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** Os inventários e tanques encostados em um aparelho da rede, de qualquer mod. Outro bloco da rede não conta: seria mexer no próprio estoque. */
final class Surroundings {
    private final NetworkNodeBlockEntity owner;
    private final Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> items = new EnumMap<>(Direction.class);
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> fluids = new EnumMap<>(Direction.class);

    Surroundings(NetworkNodeBlockEntity owner) {
        this.owner = owner;
    }

    private BlockPos pos(Direction side) {
        BlockPos pos = owner.getBlockPos().relative(side);
        return !owner.getLevel().isLoaded(pos) || owner.getLevel().getBlockEntity(pos) instanceof NetworkNodeBlockEntity ? null : pos;
    }

    AbstractFurnaceBlockEntity furnace(Direction side) {
        BlockPos pos = pos(side);
        return pos != null && owner.getLevel().getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace ? furnace : null;
    }

    IItemHandler items(Direction side) {
        BlockPos pos = pos(side);
        if (pos == null) {
            return null;
        }
        // Nas máquinas do mod dá para entregar e buscar por qualquer lado que não esteja fechado.
        if (owner.getLevel().getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            return machine.closed(side.getOpposite()) ? null : machine.automation();
        }
        // As fornalhas do jogo recebem por cima e entregam por baixo. Aqui, qualquer lado faz as duas coisas.
        if (owner.getLevel().getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace) {
            return new InvWrapper(furnace);
        }
        return items.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, (ServerLevel) owner.getLevel(), pos, key.getOpposite())).getCapability();
    }

    IFluidHandler fluids(Direction side) {
        BlockPos pos = pos(side);
        return pos == null || owner.getLevel().getBlockState(pos).isAir() ? null
                : fluids.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, (ServerLevel) owner.getLevel(), pos, key.getOpposite())).getCapability();
    }
}

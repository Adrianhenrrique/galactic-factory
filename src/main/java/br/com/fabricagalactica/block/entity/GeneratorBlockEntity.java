package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.GeneratorBlock;
import br.com.fabricagalactica.block.GeneratorTier;
import br.com.fabricagalactica.block.SideConfig;
import br.com.fabricagalactica.menu.EnergyMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

public class GeneratorBlockEntity extends BlockEntity implements MenuProvider, EnergyPanel {
    private static final int CHECK_INTERVAL = 20;

    private final GeneratorTier tier;
    private final EnergyBuffer energy;
    /** Vizinhos em cache: a busca completa em seis lados, todo tick, pesaria com centenas de geradores. */
    private final List<BlockCapabilityCache<IEnergyStorage, Direction>> neighbors = new ArrayList<>(6);
    private final EnergyMeter out = new EnergyMeter();
    private int production = -1;

    public GeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.GENERATOR_BE.get(), pos, state);
        this.tier = ((GeneratorBlock) state.getBlock()).tier();
        this.energy = new EnergyBuffer(tier.capacity(), 0, tier.capacity(), this::markUnsaved);
    }

    public GeneratorTier tier() {
        return tier;
    }

    @Override
    public EnergyBuffer energy() {
        return energy;
    }

    /** FE por tick na última checagem. */
    public int production() {
        return Math.max(0, production);
    }

    @Override
    public int rateIn() {
        return production();
    }

    @Override
    public int rateOut() {
        return out.rate();
    }

    @Override
    public SideConfig sides() {
        return null;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new EnergyMenu(id, this);
    }

    private void markUnsaved() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    public void serverTick() {
        if (production < 0 || (level.getGameTime() + worldPosition.asLong()) % CHECK_INTERVAL == 0) {
            production = tier.production(level, worldPosition);
        }
        energy.add(production);
        out.tick();
        if (neighbors.isEmpty()) {
            for (Direction side : Direction.values()) {
                neighbors.add(BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, (ServerLevel) level,
                        worldPosition.relative(side), side.getOpposite()));
            }
        }
        for (BlockCapabilityCache<IEnergyStorage, Direction> neighbor : neighbors) {
            if (energy.getEnergyStored() == 0) {
                return;
            }
            // Nulo em chunk descarregado. Geradores não recebem energia, então não se carregam entre si.
            IEnergyStorage storage = neighbor.getCapability();
            if (storage != null && storage.canReceive()) {
                out.add(energy.extractEnergy(storage.receiveEnergy(energy.getEnergyStored(), false), false));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("energy"));
    }
}

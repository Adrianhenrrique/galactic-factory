package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.DuctBlock;
import br.com.fabricagalactica.block.DuctBlock.End;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Um duto não guarda itens. Só trabalha sozinho quando alguma ponta dele é de saída. */
public class DuctBlockEntity extends BlockEntity {
    private static final int INTERVAL = 10;
    /** Espera maior quando nada saiu do lugar: destino cheio ou baú vazio. */
    private static final int IDLE_INTERVAL = 20;

    private final IItemHandler[] sides = new IItemHandler[Direction.values().length + 1];
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IItemHandler, Direction>[] sources = new BlockCapabilityCache[Direction.values().length];
    private final DuctEnd[] ends = new DuctEnd[Direction.values().length];
    private DuctNetwork network;
    private int wait;
    /** Sobra de uma entrega que o destino recusou depois de aceitar, sem volta para a origem. Quase sempre vazia. */
    private ItemStack stuck = ItemStack.EMPTY;

    public DuctBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DUCT_BE.get(), pos, state);
        sides[sides.length - 1] = new Side(null);
        for (Direction side : Direction.values()) {
            sides[side.ordinal()] = new Side(side);
            ends[side.ordinal()] = new DuctEnd(this::settingsChanged);
        }
    }

    public IItemHandler items(Direction side) {
        return sides[side == null ? sides.length - 1 : side.ordinal()];
    }

    /** O que o menu desta ponta guarda. */
    public DuctEnd end(Direction side) {
        return ends[side.ordinal()];
    }

    /** Quantos slots tem o bloco desta ponta, para o menu percorrer. */
    public int neighborSlots(Direction side) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(side), side.getOpposite());
        return handler == null ? 0 : handler.getSlots();
    }

    private int turn() {
        return Math.floorMod(worldPosition.getX() * 7 + worldPosition.getY() * 3 + worldPosition.getZ(), INTERVAL);
    }

    private void settingsChanged() {
        wait = 0;
        setChanged();
    }

    public DuctNetwork network() {
        if (network == null || !network.isValid()) {
            DuctNetwork.build((ServerLevel) level, this);
        }
        return network;
    }

    void join(DuctNetwork network) {
        this.network = network;
    }

    public void serverTick() {
        if (wait-- > 0) {
            return;
        }
        boolean moved = false;
        if (!stuck.isEmpty()) {
            stuck = network().insert(stuck, null, false);
            setChanged();
        }
        for (Direction side : Direction.values()) {
            if (stuck.isEmpty() && getBlockState().getValue(DuctBlock.ENDS.get(side)) == End.OUTPUT) {
                moved |= pull(side);
            }
        }
        wait = (moved ? INTERVAL : IDLE_INTERVAL) - 1;
    }

    private boolean pull(Direction side) {
        BlockPos from = worldPosition.relative(side);
        if (sources[side.ordinal()] == null) {
            sources[side.ordinal()] = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, (ServerLevel) level, from, side.getOpposite());
        }
        IItemHandler source = sources[side.ordinal()].getCapability();
        DuctEnd end = end(side);
        if (source == null || !end.runs(level, worldPosition)) {
            return false;
        }
        int budget = Config.DUCT_ITEMS.get();
        int left = budget;
        ItemStack refused = ItemStack.EMPTY;
        for (int slot = 0; slot < source.getSlots() && left > 0; slot++) {
            if (!end.uses(slot)) {
                continue;
            }
            ItemStack offer = source.extractItem(slot, left, true);
            // Um baú cheio do mesmo item recusado não pergunta de novo a cada slot.
            if (offer.isEmpty() || !end.allows(offer) || ItemStack.isSameItemSameComponents(offer, refused)) {
                continue;
            }
            int accepted = offer.getCount() - network().insert(offer.copy(), from, true).getCount();
            if (accepted <= 0) {
                refused = offer;
                continue;
            }
            ItemStack taken = source.extractItem(slot, accepted, false);
            left -= taken.getCount();
            ItemStack rest = network().insert(taken, from, false);
            if (!rest.isEmpty()) {
                rest = ItemHandlerHelper.insertItem(source, rest, false);
            }
            if (!rest.isEmpty()) {
                stuck = rest;
                setChanged();
                break;
            }
        }
        return left < budget;
    }

    public void dropContents() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stuck);
        stuck = ItemStack.EMPTY;
    }

    private void invalidateNetworks() {
        if (network != null) {
            network.invalidate();
        }
        if (level == null || level.isClientSide) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos neighbor = worldPosition.relative(side);
            if (level.isLoaded(neighbor) && level.getBlockEntity(neighbor) instanceof DuctBlockEntity duct && duct.network != null) {
                duct.network.invalidate();
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        wait = turn();
        invalidateNetworks();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        // Cada duto em um tick: centenas puxando juntos dariam um tranco a cada meio segundo.
        wait = turn();
        invalidateNetworks();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (network != null) {
            network.invalidate();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (network != null) {
            network.invalidate();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!stuck.isEmpty()) {
            tag.put("stuck", stuck.save(registries));
        }
        for (Direction side : Direction.values()) {
            CompoundTag end = end(side).save(registries);
            if (end != null) {
                tag.put("end_" + side.getSerializedName(), end);
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stuck = ItemStack.parseOptional(registries, tag.getCompound("stuck"));
        for (Direction side : Direction.values()) {
            end(side).load(tag.getCompound("end_" + side.getSerializedName()), registries);
        }
    }

    /** O que uma máquina, funil ou cano vizinho enxerga: um lugar sempre vazio que entrega na hora. */
    private class Side implements IItemHandler {
        private final Direction side;

        Side(Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (level == null || level.isClientSide || isRemoved()) {
                return stack;
            }
            return network().insert(stack, side == null ? null : worldPosition.relative(side), simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }
}

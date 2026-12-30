package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.CrystalClusterBlock;
import br.com.fabricagalactica.block.GeodeBlock;
import br.com.fabricagalactica.menu.AcceleratorMenu;
import br.com.fabricagalactica.registry.ModFluids;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Encostado em Geodos, faz os cristais crescerem depressa e colhe os maduros. */
public class AcceleratorBlockEntity extends GadgetBlockEntity {
    public static final int SLOTS = 9;
    public static final int CAPACITY = 50_000;
    public static final int NEBULA = 4_000;
    /** FE por tick enquanto há o que fazer crescer. */
    public static final int COST = 60;
    private static final int SCAN = 20;

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, 1_000, 0, this::markUnsaved);
    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IItemHandler output = new OutputHandler(items);
    /** Geodos encostados, na última olhada. */
    private int geodes;
    /** Nebulosa líquida dobra a velocidade, gastando 1 mB por tick. */
    private final FluidTank nebula = new FluidTank(NEBULA, stack -> stack.is(ModFluids.NEBULA.still.get())) {
        @Override
        protected void onContentsChanged() {
            markUnsaved();
        }
    };
    private int progress;
    private int next;
    private boolean working;

    public AcceleratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ACCELERATOR_BE.get(), pos, state);
    }

    public FluidTank nebula() {
        return nebula;
    }

    /** Quanto cresce neste tick. */
    private int speed() {
        return nebula.drain(1, FluidTank.FluidAction.EXECUTE).isEmpty() ? 1 : 2;
    }

    public EnergyBuffer energy() {
        return energy;
    }

    public ItemStackHandler items() {
        return items;
    }

    /** Para canos: só sai. */
    public IItemHandler output() {
        return output;
    }

    public int geodes() {
        return geodes;
    }

    /** Quanto falta para o próximo crescimento, de 0 a 100. */
    public int percent() {
        return Math.min(100, progress * 100 / Config.CRYSTAL_INTERVAL.get());
    }

    @Override
    public void serverTick() {
        if ((level.getGameTime() + worldPosition.asLong()) % SCAN == 0) {
            harvest();
            List<Spot> spots = spots();
            working = !spots.isEmpty();
        }
        boolean powered = energy.getEnergyStored() >= COST;
        setLit(working && powered);
        if (!working || !powered) {
            return;
        }
        energy.add(-COST);
        progress += speed();
        if (progress >= Config.CRYSTAL_INTERVAL.get()) {
            progress = 0;
            List<Spot> spots = spots();
            if (!spots.isEmpty()) {
                Spot spot = spots.get(Math.floorMod(next++, spots.size()));
                GeodeBlock.grow((ServerLevel) level, spot.geode, spot.side);
            }
        }
    }

    private record Spot(BlockPos geode, Direction side) {}

    private List<BlockPos> neighbors() {
        List<BlockPos> found = new ArrayList<>();
        for (Direction side : Direction.values()) {
            BlockPos pos = worldPosition.relative(side);
            if (level.isLoaded(pos) && level.getBlockState(pos).is(ModRegistry.STAR_GEODE.get())) {
                found.add(pos);
            }
        }
        geodes = found.size();
        return found;
    }

    /** Lados em que ainda dá para crescer. */
    private List<Spot> spots() {
        List<Spot> spots = new ArrayList<>();
        for (BlockPos geode : neighbors()) {
            for (Direction side : Direction.values()) {
                BlockPos pos = geode.relative(side);
                if (!level.isLoaded(pos)) {
                    continue;
                }
                BlockState there = level.getBlockState(pos);
                if (there.isAir() || cluster(there, side) && !CrystalClusterBlock.ripe(there)) {
                    spots.add(new Spot(geode, side));
                }
            }
        }
        return spots;
    }

    private static boolean cluster(BlockState state, Direction side) {
        return state.is(ModRegistry.STAR_CRYSTAL_CLUSTER.get()) && state.getValue(CrystalClusterBlock.FACING) == side;
    }

    /** Colhe os maduros que couberem. Cheio, eles ficam onde estão. */
    private void harvest() {
        for (BlockPos geode : neighbors()) {
            for (Direction side : Direction.values()) {
                BlockPos pos = geode.relative(side);
                if (!level.isLoaded(pos)) {
                    continue;
                }
                BlockState there = level.getBlockState(pos);
                if (!cluster(there, side) || !CrystalClusterBlock.ripe(there)) {
                    continue;
                }
                List<ItemStack> drops = Block.getDrops(there, (ServerLevel) level, pos, null);
                // O sorteio pode dar até 4: só colhe se o maior caberia.
                if (!ItemHandlerHelper.insertItem(items, new ItemStack(ModRegistry.STAR_CRYSTAL.get(), 4), true).isEmpty()) {
                    return;
                }
                level.removeBlock(pos, false);
                level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.7F, 1.2F);
                for (ItemStack drop : drops) {
                    ItemStack rest = ItemHandlerHelper.insertItem(items, drop, false);
                    if (!rest.isEmpty()) {
                        Block.popResource(level, pos, rest);
                    }
                }
            }
        }
    }

    @Override
    public void dropContents() {
        for (int slot = 0; slot < SLOTS; slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(slot));
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new AcceleratorMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
        tag.put("nebula", nebula.writeToNBT(registries, new CompoundTag()));
        tag.put("items", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("energy"));
        progress = tag.getInt("progress");
        nebula.readFromNBT(registries, tag.getCompound("nebula"));
        items.deserializeNBT(registries, tag.getCompound("items"));
    }
}

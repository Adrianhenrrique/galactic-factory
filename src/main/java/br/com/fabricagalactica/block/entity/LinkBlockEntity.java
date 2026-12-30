package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.menu.LinkMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.ExternalStorage;
import br.com.fabricagalactica.storage.ExternalTank;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Elo de Armazenamento: os inventários encostados nele, de qualquer mod, passam a fazer parte da rede sem os itens saírem do lugar. */
public class LinkBlockEntity extends NetworkNodeBlockEntity implements MenuProvider {
    /** MIXED guarda lá o que já existe lá, e o resto só quando os cristais enchem. FIRST guarda tudo lá primeiro. */
    public enum Mode { MIXED, FIRST, READ }

    private final Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> neighbors = new EnumMap<>(Direction.class);
    /** Tipos de item em cada lado, -1 se não há inventário. Para a tela. */
    private final int[] kinds = new int[Direction.values().length];
    private final int[] liquids = new int[Direction.values().length];
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> tanks = new EnumMap<>(Direction.class);
    private final BlockState[] states = new BlockState[Direction.values().length];
    private final boolean[] ignored = new boolean[Direction.values().length];
    private final List<ExternalStorage> storages = Stream.concat(Arrays.stream(Direction.values()).map(side -> new ExternalStorage(this, side)),
            Arrays.stream(Direction.values()).map(side -> new ExternalTank(this, side))).toList();
    private Mode mode = Mode.MIXED;

    public LinkBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.LINK_BE.get(), pos, state);
        Arrays.fill(kinds, -1);
        Arrays.fill(liquids, -1);
    }

    public Mode mode() {
        return mode;
    }

    public void nextMode() {
        mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
        setChanged();
    }

    public int kinds(int side) {
        return kinds[side] < 0 && liquids[side] < 0 ? -1 : Math.max(0, kinds[side]) + Math.max(0, liquids[side]);
    }

    public void countTank(Direction side, int found) {
        liquids[side.ordinal()] = found;
    }

    public void count(Direction side, int found) {
        kinds[side.ordinal()] = found;
    }

    /** Dois por lado, um para itens e um para líquidos, sempre os mesmos. */
    public List<ExternalStorage> storages() {
        return storages;
    }

    /** As máquinas e os aparelhos do mod não são baús, e uma fornalha ou um funil estão só de passagem com o item. */
    private static boolean ignores(BlockState state) {
        return state.isAir() || state.getBlock() instanceof HopperBlock || state.getBlock() instanceof AbstractFurnaceBlock
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(FabricaGalactica.ID);
    }

    /** O bloco deste lado, ou nulo se ele não interessa. */
    private BlockState neighbor(Direction side) {
        BlockPos pos = worldPosition.relative(side);
        if (isRemoved() || !level.isLoaded(pos)) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        // A resposta só muda junto com o bloco.
        if (state != states[side.ordinal()]) {
            states[side.ordinal()] = state;
            ignored[side.ordinal()] = ignores(state);
        }
        return ignored[side.ordinal()] ? null : state;
    }

    private IItemHandler capability(Direction side) {
        BlockCapabilityCache<IItemHandler, Direction> cache = neighbors.get(side);
        if (cache == null) {
            cache = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, (ServerLevel) level, worldPosition.relative(side), side.getOpposite());
            neighbors.put(side, cache);
        }
        return cache.getCapability();
    }

    /** Do próprio mod, só o Tanque Cósmico: os outros aparelhos estão usando o líquido deles. */
    public IFluidHandler tank(Direction side) {
        BlockPos pos = worldPosition.relative(side);
        if (isRemoved() || !level.isLoaded(pos) || level.getBlockState(pos).isAir()) {
            return null;
        }
        if (neighbor(side) == null && !(level.getBlockEntity(pos) instanceof TankBlockEntity)) {
            return null;
        }
        return tanks.computeIfAbsent(side, any -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, (ServerLevel) level, pos, side.getOpposite())).getCapability();
    }

    public BlockPos tankPlace(Direction side) {
        return tank(side) == null ? null : worldPosition.relative(side);
    }

    public IItemHandler handler(Direction side) {
        return neighbor(side) == null ? null : capability(side);
    }

    public BlockPos place(Direction side) {
        BlockState state = neighbor(side);
        if (state == null || capability(side) == null) {
            return null;
        }
        BlockPos pos = worldPosition.relative(side);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            return pos.compareTo(other) < 0 ? pos : other;
        }
        return pos;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new LinkMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("mode", mode.ordinal());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        mode = Mode.values()[Math.clamp(tag.getInt("mode"), 0, Mode.values().length - 1)];
    }
}

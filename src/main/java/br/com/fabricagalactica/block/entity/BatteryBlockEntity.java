package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.block.BatteryBlock;
import br.com.fabricagalactica.block.Side;
import br.com.fabricagalactica.block.SideConfig;
import br.com.fabricagalactica.block.SideMode;
import br.com.fabricagalactica.menu.EnergyMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Recebe pelos lados de entrada e empurra pelos de saída. */
public class BatteryBlockEntity extends BlockEntity implements MenuProvider, EnergyPanel {
    public static final int CAPACITY = 5_000_000;
    /** Por lado e por tick. */
    public static final int TRANSFER = 20_000;
    /** O cliente só sabe o nível nestes degraus, para a carga não virar tráfego de rede. */
    private static final int STEPS = 50;
    private static final int SYNC_INTERVAL = 10;
    /** Até onde carrega a armadura de quem está perto, sem encostar. */
    private static final double AURA = 4;

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, CAPACITY, CAPACITY, this::markUnsaved);
    private final SideConfig sides = SideConfig.rightOutput(SideMode.INPUT);
    private final Map<Direction, IEnergyStorage> sided = new EnumMap<>(Direction.class);
    private final Map<Direction, BlockCapabilityCache<IEnergyStorage, Direction>> neighbors = new EnumMap<>(Direction.class);
    private final EnergyMeter in = new EnergyMeter();
    private final EnergyMeter out = new EnergyMeter();
    private int sentStep = -1;
    private int lastSignal = -1;

    // Só do cliente.
    private float shown = -1;
    private float previousShown;

    public BatteryBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.BATTERY_BE.get(), pos, state);
        for (Direction side : Direction.values()) {
            sided.put(side, new SideStorage(side));
        }
    }

    @Override
    public EnergyBuffer energy() {
        return energy;
    }

    /** Sem lado, só mostra quanto tem. */
    public IEnergyStorage energy(Direction side) {
        return side == null ? new SideStorage(null) : sided.get(side);
    }

    @Override
    public int rateIn() {
        return in.rate();
    }

    @Override
    public int rateOut() {
        return out.rate();
    }

    @Override
    public SideConfig sides() {
        return sides;
    }

    @Override
    public boolean pressSide(int button) {
        if (!sides.press(button, false)) {
            return false;
        }
        setChanged();
        return true;
    }

    private SideMode mode(Direction side) {
        return sides.get(Side.of(getBlockState().getValue(BatteryBlock.FACING), side));
    }

    private void markUnsaved() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    public void serverTick() {
        for (Side side : Side.values()) {
            if (sides.get(side) == SideMode.OUTPUT && energy.getEnergyStored() > 0) {
                push(side.direction(getBlockState().getValue(BatteryBlock.FACING)));
            }
        }
        if ((level.getGameTime() + worldPosition.asLong()) % SYNC_INTERVAL == 0) {
            chargeArmor();
        }
        in.tick();
        out.tick();
        if ((level.getGameTime() + worldPosition.asLong()) % SYNC_INTERVAL == 0) {
            int step = Math.round((float) energy.getEnergyStored() / CAPACITY * STEPS);
            if (step != sentStep) {
                sentStep = step;
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
            }
            if (comparatorSignal() != lastSignal) {
                lastSignal = comparatorSignal();
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    private void chargeArmor() {
        long most = (long) Config.ARMOR_BATTERY.get() * SYNC_INTERVAL;
        for (ServerPlayer player : ((ServerLevel) level).players()) {
            int offer = (int) Math.min(most, energy.getEnergyStored());
            if (offer <= 0) {
                return;
            }
            if (player.isSpectator() || player.distanceToSqr(worldPosition.getCenter()) > AURA * AURA) {
                continue;
            }
            int moved = ArmorSuit.charge(player, offer);
            if (moved > 0) {
                energy.add(-moved);
                out.add(moved);
                ((ServerLevel) level).sendParticles(ModRegistry.PIXEL.get(), player.getX(), player.getY() + 1, player.getZ(), 4, 0.3, 0.5, 0.3, 0);
            }
        }
    }

    private void push(Direction side) {
        IEnergyStorage storage = neighbors.computeIfAbsent(side, key -> BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK,
                (ServerLevel) level, worldPosition.relative(key), key.getOpposite())).getCapability();
        if (storage != null && storage.canReceive()) {
            int offer = Math.min(TRANSFER, energy.getEnergyStored());
            // Sai antes de entregar: uma rede de cabos pode trazer a mesma energia de volta por outro lado.
            energy.add(-offer);
            int moved = Mth.clamp(storage.receiveEnergy(offer, false), 0, offer);
            energy.add(offer - moved);
            out.add(moved);
        }
    }

    public int comparatorSignal() {
        int stored = energy.getEnergyStored();
        return stored == 0 ? 0 : 1 + (int) (14L * stored / CAPACITY);
    }

    public void clientTick() {
        float level = (float) energy.getEnergyStored() / CAPACITY;
        if (shown < 0) {
            shown = level;
        }
        previousShown = shown;
        shown += (level - shown) * 0.15F;
    }

    /** Nível de 0 a 1, já suave, para o desenho. */
    public float level(float partialTick) {
        return shown < 0 ? (float) energy.getEnergyStored() / CAPACITY : Mth.lerp(partialTick, previousShown, shown);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new EnergyMenu(id, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("sides", sides.packed());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("energy"));
        if (tag.contains("sides")) {
            sides.load(tag.getInt("sides"));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        energy.set(input.getOrDefault(ModRegistry.ENERGY.get(), 0));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (energy.getEnergyStored() > 0) {
            components.set(ModRegistry.ENERGY.get(), energy.getEnergyStored());
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("energy");
    }

    private class SideStorage implements IEnergyStorage {
        private final Direction side;

        SideStorage(Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int moved = canReceive() ? energy.receiveEnergy(Math.min(amount, TRANSFER), simulate) : 0;
            if (!simulate) {
                in.add(moved);
            }
            return moved;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            int moved = canExtract() ? energy.extractEnergy(Math.min(amount, TRANSFER), simulate) : 0;
            if (!simulate) {
                out.add(moved);
            }
            return moved;
        }

        @Override
        public int getEnergyStored() {
            return energy.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return CAPACITY;
        }

        @Override
        public boolean canExtract() {
            return side != null && mode(side).out();
        }

        @Override
        public boolean canReceive() {
            return side != null && mode(side).in();
        }
    }
}

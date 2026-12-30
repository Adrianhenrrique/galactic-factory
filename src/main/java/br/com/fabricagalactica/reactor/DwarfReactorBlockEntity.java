package br.com.fabricagalactica.reactor;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.entity.EnergyBuffer;
import br.com.fabricagalactica.block.entity.PreferredTarget;
import br.com.fabricagalactica.block.entity.StarFuel;
import br.com.fabricagalactica.registry.ModFluids;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.reactor.DwarfStructure.Cell;
import br.com.fabricagalactica.reactor.DwarfStructure.Part;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * A estrela anã acesa. O jogador escolhe a potência e o resfriamento, de 0 a 5.
 * O calor para em 75% quando os dois são iguais, o melhor ponto seguro. Acima de 90% a estrela perde estabilidade.
 */
public class DwarfReactorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 200_000_000;
    public static final int MAX_MASS = 10_000;
    public static final int TANK = 32_000;
    public static final int LEVELS = 5;
    /** Limite de potência com a trava de segurança ligada. */
    public static final int SAFE_LEVEL = 3;
    public static final float BEST = 75;
    public static final float DANGER = 90;
    private static final float SCRAM = 88;
    private static final int POWER = 20_000;
    private static final float HEAT_RATE = 0.05F;
    private static final int COOLANT_USE = 2;
    private static final int BUILD_RANGE = 40;

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, 0, CAPACITY, this::markUnsaved);
    private final ItemStackHandler items = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return StarFuel.mass(stack) > 0;
        }
    };
    private final FluidTank coolant = new FluidTank(TANK, stack -> stack.is(ModFluids.NEBULA.still.get()) || stack.is(Fluids.WATER)) {
        @Override
        protected void onContentsChanged() {
            markUnsaved();
        }
    };
    /** O que cabos veem nas portas. */
    private final IEnergyStorage outside = new Outside();
    /** O que canos veem: só entra. */
    private final IFluidHandler inlet = new Inlet();

    /** Canos colocam combustível, e não tiram. */
    private final IItemHandler automation = new Feeder();

    private boolean formed;
    private boolean checked;
    private boolean lit;
    private boolean safe = true;
    private int power = 1;
    private int cooling = 1;
    private float mass;
    private float heat;
    private float stability = 100;
    private int output;
    private int[] missing = new int[Part.values().length];
    private int lastSignal;
    private int sent;
    private List<BlockCapabilityCache<IEnergyStorage, Direction>> outlets = List.of();
    /** Quem apertou Montar, e o quanto da lista já foi visto. */
    private ServerPlayer builder;
    private int built;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DwarfReactorMenu.FORMED -> formed ? 1 : 0;
                case DwarfReactorMenu.LIT -> lit ? 1 : 0;
                case DwarfReactorMenu.SAFE -> safe ? 1 : 0;
                case DwarfReactorMenu.POWER -> power;
                case DwarfReactorMenu.COOLING -> cooling;
                case DwarfReactorMenu.MASS -> (int) mass;
                case DwarfReactorMenu.HEAT -> (int) (heat * 100);
                case DwarfReactorMenu.STABILITY -> (int) (stability * 100);
                case DwarfReactorMenu.OUTPUT_LOW -> output & 0x7FFF;
                case DwarfReactorMenu.OUTPUT_HIGH -> output >> 15;
                case DwarfReactorMenu.ENERGY_LOW -> energy.getEnergyStored() & 0x7FFF;
                case DwarfReactorMenu.ENERGY_HIGH -> energy.getEnergyStored() >> 15;
                case DwarfReactorMenu.COOLANT -> coolant.getFluidAmount() >> 1;
                case DwarfReactorMenu.WATER -> coolant.getFluid().is(Fluids.WATER) ? 1 : 0;
                case DwarfReactorMenu.BUILDING -> builder != null ? 1 : 0;
                case DwarfReactorMenu.IGNITION_LOW -> ignition() & 0x7FFF;
                case DwarfReactorMenu.IGNITION_HIGH -> ignition() >> 15;
                default -> index >= DwarfReactorMenu.MISSING && index < DwarfReactorMenu.DATA_COUNT ? missing[index - DwarfReactorMenu.MISSING] : 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DwarfReactorMenu.DATA_COUNT;
        }
    };

    // Só do cliente.
    private int age;
    private float shownHeat;
    private float shownPower;
    private float previousPower;
    private int burst;

    public DwarfReactorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DWARF_REACTOR_BE.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public IItemHandler automation() {
        return automation;
    }

    public FluidTank coolant() {
        return coolant;
    }

    public IFluidHandler inlet() {
        return inlet;
    }

    public IEnergyStorage outside() {
        return outside;
    }

    public EnergyBuffer energy() {
        return energy;
    }

    public boolean isFormed() {
        return formed;
    }

    public boolean isLit() {
        return lit;
    }

    public float heat() {
        return heat;
    }

    public float stability() {
        return stability;
    }

    public float mass() {
        return mass;
    }

    public int output() {
        return output;
    }

    public int power() {
        return power;
    }

    public int cooling() {
        return cooling;
    }

    public boolean isSafe() {
        return safe;
    }

    public int[] missing() {
        return missing;
    }

    /** Confere a estrutura agora, sem esperar a vez. */
    public void checkNow() {
        checked = false;
    }

    /** Para testes e comandos. */
    public void set(float mass, float heat, int power, int cooling, boolean safe) {
        this.mass = mass;
        this.heat = heat;
        this.power = power;
        this.cooling = cooling;
        this.safe = safe;
        setChanged();
    }

    public Direction facing() {
        return getBlockState().getValue(DwarfReactorBlock.FACING);
    }

    public BlockPos center() {
        return DwarfStructure.center(worldPosition, facing());
    }

    public static int ignition() {
        return Config.REACTOR_IGNITION.get();
    }

    private void markUnsaved() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    public int signal() {
        return Mth.ceil(heat * 15 / 100);
    }

    // ---------------------------------------------------------------- no servidor

    public void serverTick() {
        ServerLevel server = (ServerLevel) level;
        long time = level.getGameTime() + worldPosition.asLong();
        if (!checked || time % (formed ? 20 : 10) == 0) {
            check(server);
        }
        if (builder != null) {
            build(server);
        }
        feed();
        if (lit) {
            burn(server, time);
        } else {
            output = 0;
            heat = Math.max(0, heat - 0.05F);
            stability = Math.min(100, stability + 0.2F);
        }
        push(server);
        if (time % 10 == 0) {
            sync();
        }
    }

    /** Vira os cristais para fora e põe as braçadeiras de ouro nos anéis. */
    private void dress() {
        for (Cell cell : DwarfStructure.CELLS) {
            if (cell.part() == Part.CRYSTAL || cell.part() == Part.RING) {
                BlockPos pos = center().offset(cell.offset());
                if (level.getBlockState(pos) != cell.state()) {
                    level.setBlock(pos, cell.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    private void check(ServerLevel server) {
        int[] count = DwarfStructure.countWrong(level, center());
        if (count == null) {
            return;
        }
        boolean first = !checked;
        checked = true;
        missing = count;
        int wrong = 0;
        for (int part : count) {
            wrong += part;
        }
        boolean now = wrong == 0;
        if (getBlockState().getValue(DwarfReactorBlock.LIT) != lit) {
            level.setBlock(worldPosition, getBlockState().setValue(DwarfReactorBlock.LIT, lit), 3);
        }
        boolean changed = now != formed;
        formed = now;
        if (now) {
            link(facing(), worldPosition);
            if (first || changed) {
                dress();
            }
        }
        if (!changed) {
            return;
        }
        outlets = List.of();
        if (now) {
            builder = null;
            effect(server, ModSounds.STAR_FORM.get(), 1.5F, 0.8F);
            Quests.actionNear(server, worldPosition, "dwarf_form");
        } else {
            // Um bloco quebrado só apaga a estrela: ninguém perde a base por engano.
            shut(server);
            link(facing(), null);
        }
        setChanged();
        sync();
    }

    private void link(Direction facing, BlockPos to) {
        BlockPos center = DwarfStructure.center(worldPosition, facing);
        for (BlockPos offset : DwarfStructure.PORTS) {
            BlockPos pos = center.offset(offset);
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ReactorPortBlockEntity port
                    && (to != null || worldPosition.equals(port.controller()))) {
                port.link(to);
            }
        }
    }

    /** As portas podem estar em outro chunk, com canos que lembram delas sem reator. */
    private void forget() {
        if (level instanceof ServerLevel server) {
            for (BlockPos offset : DwarfStructure.PORTS) {
                server.invalidateCapabilities(center().offset(offset));
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        forget();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        forget();
    }

    /** O controlador saiu ou virou para outro lado. */
    void release(Direction facing) {
        if (level instanceof ServerLevel server) {
            if (lit) {
                light(DwarfStructure.center(worldPosition, facing), false);
                lit = false;
                server.playSound(null, worldPosition, ModSounds.STAR_OUT.get(), SoundSource.BLOCKS, 1, 0.8F);
            }
            link(facing, null);
            formed = false;
            checked = false;
            outlets = List.of();
        }
    }

    /** Botões da tela. */
    public boolean press(ServerPlayer player, int button) {
        ServerLevel server = (ServerLevel) level;
        switch (button) {
            case DwarfReactorMenu.BUTTON_LIGHT -> {
                if (lit) {
                    shut(server);
                } else {
                    ignite(server);
                }
            }
            case DwarfReactorMenu.BUTTON_POWER_UP -> power = Math.min(safe ? SAFE_LEVEL : LEVELS, power + 1);
            case DwarfReactorMenu.BUTTON_POWER_DOWN -> power = Math.max(1, power - 1);
            case DwarfReactorMenu.BUTTON_COOL_UP -> cooling = Math.min(LEVELS, cooling + 1);
            case DwarfReactorMenu.BUTTON_COOL_DOWN -> cooling = Math.max(0, cooling - 1);
            case DwarfReactorMenu.BUTTON_SAFE -> {
                safe = !safe;
                if (safe) {
                    power = Math.min(power, SAFE_LEVEL);
                }
            }
            case DwarfReactorMenu.BUTTON_BUILD -> {
                builder = builder != null || formed ? null : player;
                built = 0;
            }
            default -> {
                return false;
            }
        }
        setChanged();
        sync();
        return true;
    }

    /** Falso se falta algo: estrutura, massa ou a energia do primeiro empurrão. */
    public boolean ignite(ServerLevel server) {
        if (lit || !formed || mass < 1 || energy.getEnergyStored() < ignition() || level.hasNeighborSignal(worldPosition)) {
            return false;
        }
        energy.add(-ignition());
        lit = true;
        stability = 100;
        light(center(), true);
        level.setBlock(worldPosition, getBlockState().setValue(DwarfReactorBlock.LIT, true), 3);
        effect(server, ModSounds.REACTOR_IGNITE.get(), 3, 1);
        Quests.actionNear(server, worldPosition, "dwarf_ignite");
        sync();
        return true;
    }

    private void shut(ServerLevel server) {
        if (!lit) {
            return;
        }
        lit = false;
        output = 0;
        light(center(), false);
        if (getBlockState().getValue(DwarfReactorBlock.LIT)) {
            level.setBlock(worldPosition, getBlockState().setValue(DwarfReactorBlock.LIT, false), 3);
        }
        effect(server, ModSounds.STAR_OUT.get(), 2, 0.8F);
        setChanged();
        sync();
    }

    private void light(BlockPos center, boolean on) {
        BlockState state = level.getBlockState(center);
        if (on && state.isAir()) {
            level.setBlock(center, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
        } else if (!on && state.is(Blocks.LIGHT)) {
            level.removeBlock(center, false);
        }
    }

    private void feed() {
        ItemStack fuel = items.getStackInSlot(0);
        int each = StarFuel.mass(fuel);
        // Um item por tick basta: o mais fraco já dá mais que o gasto de um tick.
        if (formed && each > 0 && mass + each <= MAX_MASS) {
            mass += each;
            items.extractItem(0, 1, false);
        }
    }

    /** FE por tick em um calor. Mais quente rende mais. */
    public static int output(int power, float heat) {
        return (int) (POWER * power * (0.5F + heat / BEST) * Config.REACTOR_POWER.get());
    }

    private void burn(ServerLevel server, long time) {
        if (level.hasNeighborSignal(worldPosition) || mass <= 0 || safe && heat >= SCRAM) {
            shut(server);
            return;
        }
        mass = Math.max(0, mass - power);
        int want = cooling * COOLANT_USE;
        float strength = 0;
        if (want > 0 && !coolant.isEmpty()) {
            boolean water = coolant.getFluid().is(Fluids.WATER);
            strength = cooling * (water ? 0.5F : 1) * coolant.drain(want, IFluidHandler.FluidAction.EXECUTE).getAmount() / want;
        }
        // O frio tira calor conforme a estrela está quente: por isso o calor para sozinho em um ponto.
        heat = Mth.clamp(heat + HEAT_RATE * (power - strength * heat / BEST), 0, 100);
        output = output(power, heat);
        energy.add(output);
        if (heat >= DANGER) {
            stability -= 0.05F + (heat - DANGER) * 0.025F;
            if (time % 20 == 0) {
                server.playSound(null, worldPosition, ModSounds.REACTOR_ALARM.get(), SoundSource.BLOCKS, 2.5F, 1);
            }
            if (stability <= 0) {
                meltdown(server);
                return;
            }
        } else {
            stability = Math.min(100, stability + 0.1F);
        }
        if (time % 10 == 0) {
            Vec3 at = Vec3.atCenterOf(center());
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, 7, 7, 7), living -> living.distanceToSqr(at) < 9)) {
                living.igniteForSeconds(4);
                living.hurt(level.damageSources().inFire(), 6);
            }
        }
        if (power == LEVELS && heat > 70 && heat < DANGER && time % 40 == 0) {
            Quests.actionNear(server, worldPosition, "dwarf_peak");
        }
        markUnsaved();
    }

    private void meltdown(ServerLevel server) {
        Vec3 at = Vec3.atCenterOf(center());
        shut(server);
        mass = 0;
        heat = 100;
        stability = 100;
        server.playSound(null, center(), ModSounds.STAR_COLLAPSE.get(), SoundSource.BLOCKS, 6, 0.8F);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 6, 3, 3, 3, 0);
        if (Config.REACTOR_MELTDOWN.get()) {
            checked = false;
            level.explode(null, at.x, at.y, at.z, Config.REACTOR_BLAST.get().floatValue(), true, Level.ExplosionInteraction.BLOCK);
        }
        setChanged();
        sync();
    }

    private void push(ServerLevel server) {
        if (!formed || outside.extractEnergy(1, true) == 0) {
            return;
        }
        if (outlets.isEmpty()) {
            List<BlockCapabilityCache<IEnergyStorage, Direction>> found = new ArrayList<>();
            for (BlockPos offset : DwarfStructure.PORTS) {
                for (Direction side : Direction.values()) {
                    found.add(BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, server, center().offset(offset).relative(side), side.getOpposite()));
                }
            }
            outlets = found;
        }
        for (BlockCapabilityCache<IEnergyStorage, Direction> outlet : outlets) {
            IEnergyStorage to = outlet.getCapability();
            if (to != null && to.canReceive()) {
                int left = outside.extractEnergy(Integer.MAX_VALUE, true);
                if (left == 0) {
                    return;
                }
                energy.extractEnergy(to.receiveEnergy(left, false), false);
            }
        }
    }

    // ---------------------------------------------------------------- montar sozinho

    /** Dois blocos por tick, de baixo para cima, com o que o jogador tem na mochila. */
    private void build(ServerLevel server) {
        ServerPlayer player = builder;
        if (player.isRemoved() || player.level() != level || player.isSpectator()
                || player.distanceToSqr(Vec3.atCenterOf(worldPosition)) > BUILD_RANGE * BUILD_RANGE) {
            builder = null;
            return;
        }
        int left = 2;
        while (left > 0 && built < DwarfStructure.CELLS.size()) {
            Cell cell = DwarfStructure.CELLS.get(built++);
            if (cell.part() == Part.AIR) {
                continue;
            }
            BlockPos pos = center().offset(cell.offset());
            BlockState now = level.getBlockState(pos);
            if (cell.matches(now) || !now.canBeReplaced() || level.isOutsideBuildHeight(pos) || !level.isLoaded(pos)) {
                continue;
            }
            int slot = player.hasInfiniteMaterials() ? -1 : slot(player, cell.part().block());
            if (slot < 0 && !player.hasInfiniteMaterials()) {
                continue;
            }
            BlockState state = cell.state();
            if (!level.mayInteract(player, pos) || !level.isUnobstructed(state, pos, net.minecraft.world.phys.shapes.CollisionContext.empty())) {
                continue;
            }
            BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
            level.setBlock(pos, state, 3);
            // Quem protege terreno decide: se negar, volta como estava.
            if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
                before.restore(3);
                continue;
            }
            if (slot >= 0) {
                player.getInventory().removeItem(slot, 1);
            }
            left--;
            if (left == 0) {
                level.playSound(null, pos, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.8F + level.random.nextFloat() * 0.3F);
                server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.02);
            }
        }
        if (built >= DwarfStructure.CELLS.size()) {
            builder = null;
            check(server);
        }
    }

    private static int slot(Player player, Block block) {
        for (int slot = 0; slot < 36; slot++) {
            if (player.getInventory().getItem(slot).is(block.asItem())) {
                return slot;
            }
        }
        return -1;
    }

    private void effect(ServerLevel server, SoundEvent sound, float volume, float pitch) {
        BlockPos center = center();
        server.playSound(null, center, sound, SoundSource.BLOCKS, volume, pitch);
        server.sendParticles(ParticleTypes.END_ROD, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 120, 0.5, 0.5, 0.5, 0.4);
    }

    // ---------------------------------------------------------------- cliente e gravação

    private void sync() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (signal() != lastSignal) {
            lastSignal = signal();
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        int now = java.util.Objects.hash(formed, lit, power, (int) heat, (int) (stability / 5));
        if (now != sent) {
            sent = now;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    public void clientTick() {
        age++;
        previousPower = shownPower;
        float want = lit ? 0.4F + 0.6F * power / LEVELS : 0;
        if (want > 0 && shownPower < 0.02F && age > 5) {
            burst = 40;
        }
        burst = Math.max(0, burst - 1);
        shownPower += (want - shownPower) * 0.06F;
        shownHeat += (heat - shownHeat) * 0.1F;
    }

    public int age() {
        return age;
    }

    /** De 0, apagada, a 1, na potência 5. */
    public float shownPower(float partialTick) {
        return Mth.lerp(partialTick, previousPower, shownPower);
    }

    public float shownHeat() {
        return shownHeat;
    }

    /** De 1 a 0 logo depois de acender. */
    public float burst(float partialTick) {
        return Math.max(0, burst - partialTick) / 40;
    }

    public void writeStatus(CompoundTag tag) {
        tag.putBoolean("formed", formed);
        tag.putBoolean("lit", lit);
        tag.putFloat("heat", heat);
        tag.putFloat("stability", stability);
        tag.putInt("mass", (int) mass);
        tag.putInt("output", output);
        tag.putIntArray("missing", missing);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.put("coolant", coolant.writeToNBT(registries, new CompoundTag()));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putFloat("mass", mass);
        tag.putInt("cooling", cooling);
        tag.putBoolean("safe", safe);
        writeStar(tag);
    }

    private void writeStar(CompoundTag tag) {
        tag.putBoolean("formed", formed);
        tag.putBoolean("lit", lit);
        tag.putInt("power", power);
        tag.putFloat("heat", heat);
        tag.putFloat("stability", stability);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
            coolant.readFromNBT(registries, tag.getCompound("coolant"));
            energy.set(tag.getInt("energy"));
            mass = tag.getFloat("mass");
            cooling = tag.getInt("cooling");
            safe = !tag.contains("safe") || tag.getBoolean("safe");
        }
        formed = tag.getBoolean("formed");
        lit = tag.getBoolean("lit");
        power = tag.contains("power") ? Mth.clamp(tag.getInt("power"), 1, LEVELS) : 1;
        heat = tag.getFloat("heat");
        stability = tag.contains("stability") ? tag.getFloat("stability") : 100;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        writeStar(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        outlets = List.of();
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new DwarfReactorMenu(id, inventory, items, data, this);
    }

    /** Apagado, guarda a energia de acender e aceita carga até ela. Aceso, só entrega. */
    private class Outside implements IEnergyStorage {
        private int free() {
            return lit ? energy.getEnergyStored() : Math.max(0, energy.getEnergyStored() - ignition());
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int moved = canReceive() ? Math.max(0, Math.min(amount, ignition() - energy.getEnergyStored())) : 0;
            if (!simulate) {
                energy.add(moved);
            }
            return moved;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return energy.extractEnergy(Math.min(amount, free()), simulate);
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
            return true;
        }

        @Override
        public boolean canReceive() {
            return !lit && energy.getEnergyStored() < ignition();
        }
    }

    /** Canos só colocam. */
    private class Inlet implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int index) {
            return coolant.getFluidInTank(index);
        }

        @Override
        public int getTankCapacity(int index) {
            return TANK;
        }

        @Override
        public boolean isFluidValid(int index, FluidStack stack) {
            return coolant.isFluidValid(index, stack);
        }

        @Override
        public int fill(FluidStack stack, FluidAction action) {
            return coolant.fill(stack, action);
        }

        @Override
        public FluidStack drain(FluidStack stack, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    private class Feeder extends net.neoforged.neoforge.items.wrapper.ForwardingItemHandler implements PreferredTarget {
        Feeder() {
            super(items);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }
    }
}

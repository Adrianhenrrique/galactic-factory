package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.StarChamberBlock;
import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.StarStructure;
import br.com.fabricagalactica.menu.StarMenu;
import br.com.fabricagalactica.quest.Quests;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public class StarChamberBlockEntity extends BlockEntity implements MenuProvider {
    private static final int FUEL = 0;
    private static final int PRODUCT = 1;
    public static final int CAPACITY = 10_000_000;
    private static final int CHECK_INTERVAL = 10;
    private static final int SYNC_INTERVAL = 20;
    private static final int FEED_INTERVAL = 5;

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, 0, CAPACITY, this::markUnsaved);
    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == FUEL && StarFuel.mass(stack) > 0;
        }
    };
    private final IItemHandler automation = new Automation();

    /** Onde a energia sai: montada, em volta do cubo inteiro; sem estrutura, só na frente. */
    private List<BlockCapabilityCache<IEnergyStorage, Direction>> outlets = List.of();
    /** Entre girar ou quebrar o controlador e a próxima conferência, o cubo antigo já não é desta câmara. */
    private boolean released;
    private boolean formed;
    private int wrongBlocks = -1;
    private float mass;
    private StarStage stage = StarStage.EMPTY;
    private int darkMatterTimer;
    private int lastSignal;
    /** Massa no último aviso aos clientes. Montagem e fase avisam na hora em que mudam. */
    private float sentMass = -1;
    private boolean feeding = true;
    /** Trava: para de alimentar antes de a estrela colapsar. */
    private boolean safe;
    private int[] missing = new int[3];
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case StarMenu.FORMED -> formed ? 1 : 0;
                case StarMenu.MASS -> (int) mass;
                case StarMenu.STAGE -> stage.ordinal();
                case StarMenu.ENERGY_LOW -> energy.getEnergyStored() & 0x7FFF;
                case StarMenu.ENERGY_HIGH -> energy.getEnergyStored() >> 15;
                case StarMenu.FRAMES -> missing[0];
                case StarMenu.GLASS -> missing[1];
                case StarMenu.MISPLACED -> missing[2];
                case StarMenu.FEEDING -> feeding ? 1 : 0;
                case StarMenu.SAFE -> safe ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return StarMenu.DATA_COUNT;
        }
    };

    // Só do cliente: tamanho e giro suaves entre dois avisos do servidor.
    private float shownMass;
    private float previousShownMass;
    private int age;
    /** Duração do clarão de mudar de fase, em ticks. */
    private static final int BURST = 60;
    private StarStage shownStage;
    private StarStage stageBefore = StarStage.EMPTY;
    private int burst;

    public StarChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.STAR_CHAMBER_BE.get(), pos, state);
    }

    public EnergyBuffer energy() {
        return energy;
    }

    public IItemHandler automation() {
        return automation;
    }

    public StarStage stage() {
        return stage;
    }

    public boolean isFormed() {
        return formed;
    }

    public float mass() {
        return mass;
    }

    /** Para testes e para carregar uma estrela pronta por comando. */
    public void setMass(float mass) {
        this.mass = mass;
        updateStage();
    }

    public Direction facing() {
        return getBlockState().getValue(StarChamberBlock.FACING);
    }

    private void markUnsaved() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    public void serverTick() {
        long time = level.getGameTime() + worldPosition.asLong();
        if (wrongBlocks < 0 || time % CHECK_INTERVAL == 0) {
            checkStructure();
        }
        if (formed) {
            if (time % FEED_INTERVAL == 0) {
                feed();
            }
            burn();
        }
        pushEnergy();
        // Sem mudança não há o que avisar. Quem chega depois recebe a estrela junto com o chunk.
        if (time % SYNC_INTERVAL == 0 && mass != sentMass) {
            sync();
        }
    }

    private void checkStructure() {
        int[] count = StarStructure.countWrong(level, worldPosition, facing());
        // Com parte descarregada não dá para julgar: a estrela fica como está.
        if (count == null) {
            return;
        }
        int wrong = count[0] + count[1] + count[2];
        boolean first = wrongBlocks < 0;
        released = false;
        boolean changed = formed != (wrong == 0);
        wrongBlocks = wrong;
        formed = wrong == 0;
        if (changed) {
            outlets = List.of();
        }
        missing = count;
        // Montada, confere sempre: um bloco trocado entre duas checagens volta solto.
        if (first || changed || formed) {
            StarStructure.settle((ServerLevel) level, this, facing(), formed);
        }
        if (getBlockState().getValue(StarChamberBlock.FORMED) != formed) {
            level.setBlock(worldPosition, getBlockState().setValue(StarChamberBlock.FORMED, formed),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        if (!changed) {
            return;
        }
        if (formed) {
            effect(ModSounds.STAR_FORM.get(), 1);
            Quests.actionNear((ServerLevel) level, worldPosition, "form_star");
        } else if (mass > 0) {
            // A estrela se apaga sem explodir, para um bloco quebrado não destruir a base de ninguém.
            mass = 0;
            effect(ModSounds.STAR_OUT.get(), 1);
        }
        updateStage();
        setChanged();
        sync();
    }

    /** Botões do painel. */
    public boolean press(int button) {
        if (button == StarMenu.BUTTON_FEEDING) {
            feeding = !feeding;
        } else if (button == StarMenu.BUTTON_SAFE) {
            safe = !safe;
        } else {
            return false;
        }
        setChanged();
        return true;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("config.jade.plugin_fabrica_galactica.star");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new StarMenu(id, inventory, items, data, this);
    }

    /** Solta as partes do cubo para onde o controlador olhava. */
    public void releaseStructure(Direction oldFacing) {
        released = true;
        if (formed && level instanceof ServerLevel server) {
            StarStructure.settle(server, this, oldFacing, false);
        }
        // Se o controlador só girou, confere o cubo novo no próximo tick.
        wrongBlocks = -1;
    }

    private void feed() {
        ItemStack fuel = items.getStackInSlot(FUEL);
        if (feeding && stage != StarStage.BLACK_HOLE && !fuel.isEmpty()
                && !(safe && mass + StarFuel.mass(fuel) >= StarStage.COLLAPSE_MASS)) {
            mass += StarFuel.mass(fuel);
            items.extractItem(FUEL, 1, false);
        }
    }

    private void burn() {
        if (mass <= 0) {
            return;
        }
        if (stage == StarStage.BLACK_HOLE) {
            ItemStack product = items.getStackInSlot(PRODUCT);
            if (++darkMatterTimer >= StarStage.DARK_MATTER_INTERVAL && product.getCount() < 64) {
                darkMatterTimer = 0;
                items.setStackInSlot(PRODUCT, new ItemStack(ModRegistry.DARK_MATTER.get(), product.getCount() + 1));
            }
        } else {
            energy.add(stage.power());
        }
        mass = Math.max(0, mass - stage.burn());
        updateStage();
        markUnsaved();
    }

    private void updateStage() {
        StarStage next;
        if (stage == StarStage.BLACK_HOLE && mass > 0) {
            // Depois do colapso não tem volta: ele evapora até o fim.
            next = StarStage.BLACK_HOLE;
        } else {
            next = StarStage.of(mass);
        }
        if (next == stage) {
            return;
        }
        if (next == StarStage.BLACK_HOLE) {
            mass = StarStage.COLLAPSE_MASS;
            darkMatterTimer = 0;
            effect(ModSounds.STAR_COLLAPSE.get(), 4);
        }
        if (level instanceof ServerLevel server && next != StarStage.EMPTY && (stage == StarStage.EMPTY || next == StarStage.BLACK_HOLE)) {
            Quests.actionNear(server, worldPosition, next == StarStage.BLACK_HOLE ? "black_hole" : "light_star");
        }
        stage = next;
        boolean lit = stage != StarStage.EMPTY;
        if (level != null && !level.isClientSide && getBlockState().getValue(StarChamberBlock.LIT) != lit) {
            level.setBlock(worldPosition, getBlockState().setValue(StarChamberBlock.LIT, lit), 3);
        }
        setChanged();
        sync();
    }

    private void effect(net.minecraft.sounds.SoundEvent sound, float volume) {
        if (level instanceof ServerLevel server) {
            BlockPos center = StarStructure.center(worldPosition, facing());
            server.playSound(null, center, sound, SoundSource.BLOCKS, volume, 1);
            server.sendParticles(ParticleTypes.FLASH, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 3, 0.5, 0.5, 0.5, 0);
            server.sendParticles(ParticleTypes.END_ROD, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 80, 0.3, 0.3, 0.3, 0.25);
        }
    }

    private void pushEnergy() {
        if (energy.getEnergyStored() == 0) {
            return;
        }
        if (outlets.isEmpty()) {
            outlets = findOutlets();
        }
        for (BlockCapabilityCache<IEnergyStorage, Direction> outlet : outlets) {
            IEnergyStorage storage = outlet.getCapability();
            if (storage != null && storage.canReceive()) {
                energy.extractEnergy(storage.receiveEnergy(energy.getEnergyStored(), false), false);
                if (energy.getEnergyStored() == 0) {
                    return;
                }
            }
        }
    }

    private List<BlockCapabilityCache<IEnergyStorage, Direction>> findOutlets() {
        List<BlockCapabilityCache<IEnergyStorage, Direction>> found = new ArrayList<>();
        // A frente do controlador vem primeiro, como sempre foi.
        found.add(outlet(worldPosition.relative(facing()), facing()));
        if (formed) {
            BlockPos center = StarStructure.center(worldPosition, facing());
            StarStructure.forEach(worldPosition, facing(), (pos, part) -> {
                for (Direction side : Direction.values()) {
                    BlockPos offset = pos.subtract(center);
                    if (offset.getX() * side.getStepX() + offset.getY() * side.getStepY() + offset.getZ() * side.getStepZ() == 2) {
                        found.add(outlet(pos.relative(side), side));
                    }
                }
            });
        }
        return found;
    }

    private BlockCapabilityCache<IEnergyStorage, Direction> outlet(BlockPos pos, Direction side) {
        return BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, (ServerLevel) level, pos, side.getOpposite());
    }

    public boolean isReleased() {
        return released;
    }

    private void forgetLinks() {
        if (level instanceof ServerLevel server) {
            StarStructure.forgetLinks(server, worldPosition, facing());
        }
    }

    /** Os blocos da casca podem estar em outro chunk, com canos que ainda apontam para esta câmara. */
    @Override
    public void onLoad() {
        super.onLoad();
        forgetLinks();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        forgetLinks();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        outlets = List.of();
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            sentMass = mass;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
            if (comparatorSignal() != lastSignal) {
                lastSignal = comparatorSignal();
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    public void clientTick() {
        age++;
        previousShownMass = shownMass;
        shownMass += (mass - shownMass) * 0.08F;
        burst = Math.max(0, burst - 1);
        if (shownStage != stage) {
            // Quem acabou de chegar vê a estrela como está, sem clarão.
            if (shownStage != null) {
                stageBefore = shownStage;
                burst = BURST;
            }
            shownStage = stage;
        }
    }

    public float shownMass(float partialTick) {
        return Mth.lerp(partialTick, previousShownMass, shownMass);
    }

    /** De 1 a 0 depois de mudar de fase. */
    public float burst(float partialTick) {
        return Math.max(0, burst - partialTick) / BURST;
    }

    public StarStage stageBefore() {
        return stageBefore;
    }

    public int age() {
        return age;
    }

    public ItemStack insertFuel(ItemStack stack) {
        return items.insertItem(FUEL, stack.copy(), false);
    }

    public Component describe() {
        if (!formed) {
            return Component.translatable("message.fabrica_galactica.star.unformed", Math.max(0, wrongBlocks));
        }
        return Component.translatable("message.fabrica_galactica.star", stageName(stage),
                (int) mass, (int) StarStage.COLLAPSE_MASS, stage.power());
    }

    public static Component stageName(StarStage stage) {
        return Component.translatable("star.fabrica_galactica." + stage.name().toLowerCase(java.util.Locale.ROOT));
    }

    public void writeStatus(CompoundTag tag) {
        tag.putBoolean("formed", formed);
        tag.putInt("wrong", Math.max(0, wrongBlocks));
        if (!formed && wrongBlocks >= 0) {
            tag.putInt("frames", missing[0]);
            tag.putInt("glass", missing[1]);
            tag.putInt("misplaced", missing[2]);
        }
        tag.putInt("stage", stage.ordinal());
        tag.putInt("mass", (int) mass);
        tag.putInt("power", stage.power());
    }

    public int comparatorSignal() {
        return mass <= 0 ? 0 : 1 + (int) (14 * Math.min(1, mass / StarStage.COLLAPSE_MASS));
    }

    public void dropContents() {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(slot));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("darkMatterTimer", darkMatterTimer);
        tag.putBoolean("feeding", feeding);
        tag.putBoolean("safe", safe);
        writeStar(tag);
    }

    private void writeStar(CompoundTag tag) {
        tag.putBoolean("formed", formed);
        tag.putFloat("mass", mass);
        tag.putInt("stage", stage.ordinal());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // O aviso ao cliente traz só a estrela, sem inventário nem energia.
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
            energy.set(tag.getInt("energy"));
            darkMatterTimer = tag.getInt("darkMatterTimer");
            // Câmara da versão antiga não tem estes dois: alimenta sempre, como antes.
            feeding = !tag.contains("feeding") || tag.getBoolean("feeding");
            safe = tag.getBoolean("safe");
        }
        formed = tag.getBoolean("formed");
        mass = tag.getFloat("mass");
        stage = StarStage.values()[Mth.clamp(tag.getInt("stage"), 0, StarStage.values().length - 1)];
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

    /** Canos colocam combustível e tiram só a Matéria Escura. */
    private class Automation implements IItemHandler, PreferredTarget {
        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return items.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == PRODUCT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return items.isItemValid(slot, stack);
        }
    }
}

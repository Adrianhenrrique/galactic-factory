package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.menu.PanelMenu;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/** A base do Elevador e a doca da plataforma. Pular na base sobe, agachar na doca desce. */
public class ElevatorBlockEntity extends PanelBlockEntity {
    public static final int CAPACITY = 200_000;
    public static final int BUILD_COST = 100_000;
    public static final int RIDE_COST = 2_000;
    public static final int BUTTON_BUILD = 0;
    public static final int BUTTON_RETRACT = 1;
    public static final int BUTTON_RIDE = 2;
    /** Folga mínima entre a base e a plataforma. */
    private static final int CLEARANCE = 24;
    private static final double RADIUS = 5.4;
    private static final int NONE = Integer.MIN_VALUE;
    private static final int COOLDOWN = 25;
    private static final String TAG = "fabrica_galactica:elevator";

    /** Altura da outra ponta. */
    private int link = NONE;

    public ElevatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ELEVATOR_BE.get(), pos, state, CAPACITY, 5_000);
    }

    public boolean dock() {
        return getBlockState().getBlock() instanceof GadgetBlock gadget && gadget.kind() == GadgetBlock.Kind.DOCK;
    }

    public boolean linked() {
        return link != NONE;
    }

    /** Quantos blocos o feixe sobe, para o desenho. Zero na doca ou sem plataforma. */
    public int rise() {
        return linked() ? Math.max(0, link - worldPosition.getY()) : 0;
    }

    private BlockPos other() {
        return worldPosition.atY(link);
    }

    @Override
    public void serverTick() {
        if (level.getGameTime() % 20 == 0 && linked() && !(level.getBlockEntity(other()) instanceof ElevatorBlockEntity)) {
            link = NONE;
            sync();
        }
        setLit(linked());
        if (dock() && linked()) {
            for (Player player : level.getEntitiesOfClass(Player.class, new AABB(worldPosition.above()))) {
                if (player.isShiftKeyDown() && player instanceof ServerPlayer server) {
                    ride(server);
                }
            }
        }
    }

    public static void jumped(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().getBlockEntity(player.getOnPos()) instanceof ElevatorBlockEntity elevator
                && !elevator.dock() && elevator.linked()) {
            elevator.ride(player);
        }
    }

    /** Leva para a outra ponta. Descer é sempre de graça: ninguém fica preso lá em cima. */
    public boolean ride(ServerPlayer player) {
        if (!linked() || !(level.getBlockEntity(other()) instanceof ElevatorBlockEntity)) {
            return false;
        }
        long now = level.getGameTime();
        long last = player.getPersistentData().getLong(TAG);
        if (player.getPersistentData().contains(TAG) && now >= last && now - last < COOLDOWN) {
            return false;
        }
        if (!dock()) {
            if (energy.getEnergyStored() < RIDE_COST) {
                player.displayClientMessage(Component.translatable("gui.fabrica_galactica.elevator.no_energy", String.format("%,d", RIDE_COST)), true);
                return false;
            }
            energy.add(-RIDE_COST);
        }
        player.getPersistentData().putLong(TAG, now);
        spark(worldPosition);
        BlockPos to = other();
        player.stopRiding();
        player.teleportTo((ServerLevel) level, to.getX() + 0.5, to.getY() + 1, to.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        spark(to);
        Quests.action(player, "ride_elevator");
        return true;
    }

    private void spark(BlockPos at) {
        ((ServerLevel) level).sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 1.8, at.getZ() + 0.5, 40, 0.3, 0.9, 0.3, 0.05);
        level.playSound(null, at, ModSounds.COLLECTOR_SHOT.get(), SoundSource.BLOCKS, 1, 0.8F);
    }

    /** Onde a plataforma ficaria. */
    private int height() {
        return Math.min(Math.max(Config.ORBIT_HEIGHT.get(), worldPosition.getY() + CLEARANCE), level.getMaxBuildHeight() - 5);
    }

    private static void disk(BlockPos center, Consumer<BlockPos> action) {
        int r = (int) Math.ceil(RADIUS);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z <= RADIUS * RADIUS && (x != 0 || z != 0)) {
                    action.accept(center.offset(x, 0, z));
                }
            }
        }
    }

    /** O que impede a construção, ou nulo se dá. */
    private String problem() {
        int y = height();
        if (y < worldPosition.getY() + CLEARANCE / 2) {
            return "too_high";
        }
        if (energy.getEnergyStored() < BUILD_COST) {
            return "no_build_energy";
        }
        for (BlockPos pos = worldPosition.above(); pos.getY() <= y + 3; pos = pos.above()) {
            if (pos.getY() < level.getMaxBuildHeight() && !level.getBlockState(pos).canBeReplaced()) {
                return "blocked";
            }
        }
        return null;
    }

    private boolean build(ServerPlayer player) {
        String problem = linked() ? "built" : problem();
        BlockPos top = worldPosition.atY(height());
        if (problem == null && !place(player, top, ModRegistry.GADGETS.get(GadgetBlock.Kind.DOCK).get().defaultBlockState())) {
            problem = "protected";
        }
        if (problem != null) {
            player.displayClientMessage(Component.translatable("gui.fabrica_galactica.elevator." + problem, String.format("%,d", BUILD_COST)), true);
            return false;
        }
        disk(top, pos -> place(player, pos, ModRegistry.ORBITAL_PLATE.get().defaultBlockState()));
        energy.add(-BUILD_COST);
        link = top.getY();
        sync();
        if (level.getBlockEntity(top) instanceof ElevatorBlockEntity other) {
            other.link = worldPosition.getY();
            other.sync();
        }
        level.playSound(null, worldPosition, ModSounds.STAR_FORM.get(), SoundSource.BLOCKS, 1, 1);
        return true;
    }

    /** Vale como o jogador colocando o bloco, para respeitar terreno protegido. */
    private boolean place(ServerPlayer player, BlockPos pos, BlockState state) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced()
                || EventHooks.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, pos), Direction.DOWN)) {
            return false;
        }
        return level.setBlockAndUpdate(pos, state);
    }

    private boolean retract(ServerPlayer player) {
        if (!linked()) {
            return false;
        }
        BlockPos top = other();
        if (!level.getEntitiesOfClass(Player.class, new AABB(top).inflate(RADIUS + 1, 6, RADIUS + 1)).isEmpty()) {
            player.displayClientMessage(Component.translatable("gui.fabrica_galactica.elevator.occupied"), true);
            return false;
        }
        disk(top, pos -> {
            if (level.isLoaded(pos) && level.getBlockState(pos).is(ModRegistry.ORBITAL_PLATE.get())) {
                level.removeBlock(pos, false);
            }
        });
        level.removeBlock(top, false);
        link = NONE;
        sync();
        return true;
    }

    @Override
    public int value(int index) {
        return switch (index) {
            case 0 -> linked() ? 1 : 0;
            // O cliente recebe 16 bits com sinal, o que basta para qualquer altura.
            case 1 -> linked() ? link : height();
            default -> 0;
        };
    }

    @Override
    public boolean press(ServerPlayer player, int button) {
        return switch (button) {
            case BUTTON_BUILD -> build(player);
            case BUTTON_RETRACT -> retract(player);
            case BUTTON_RIDE -> ride(player);
            default -> false;
        };
    }

    @Override
    protected MenuType<PanelMenu> menu() {
        return ModRegistry.ELEVATOR_MENU.get();
    }

    @Override
    protected void shared(CompoundTag tag) {
        if (linked()) {
            tag.putInt("link", link);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        shared(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        link = tag.contains("link") ? tag.getInt("link") : NONE;
    }
}

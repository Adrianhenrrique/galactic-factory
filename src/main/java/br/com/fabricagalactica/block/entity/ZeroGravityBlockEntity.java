package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.menu.PanelMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import br.com.fabricagalactica.sky.ZeroGravity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Segura os jogadores em volta sem peso: voando de vez, ou só flutuando a cada pulo. */
public class ZeroGravityBlockEntity extends PanelBlockEntity {
    public static final int CAPACITY = 100_000;
    public static final int BUTTON_ON = 0;
    public static final int BUTTON_FLY = 1;
    public static final int BUTTON_LESS = 2;
    public static final int BUTTON_MORE = 3;
    public static final int MIN = 4;
    public static final int MAX = 20;
    private static final int STEP = 2;

    private int radius = 8;
    private boolean on = true;
    private boolean fly = true;

    public ZeroGravityBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ZERO_GRAVITY_BE.get(), pos, state, CAPACITY, 2_000);
    }

    public int radius() {
        return radius;
    }

    /** FE por tick. Campo maior e voo livre custam mais. */
    public static int cost(int radius, boolean fly) {
        return radius * (fly ? 8 : 4);
    }

    public boolean covers(Player player) {
        return player.position().add(0, 0.9, 0).distanceToSqr(Vec3.atCenterOf(worldPosition)) <= radius * radius;
    }

    @Override
    public void serverTick() {
        int cost = cost(radius, fly);
        boolean running = on && energy.getEnergyStored() >= cost;
        setLit(running);
        if (!running) {
            return;
        }
        energy.add(-cost);
        if (level.getGameTime() % ZeroGravity.RENEW == 0) {
            for (Player player : level.getEntitiesOfClass(Player.class, new AABB(worldPosition).inflate(radius))) {
                if (!player.isSpectator() && covers(player)) {
                    ZeroGravity.hold(player, fly);
                }
            }
        }
    }

    @Override
    public int value(int index) {
        return switch (index) {
            case 0 -> on ? 1 : 0;
            case 1 -> fly ? 1 : 0;
            case 2 -> radius;
            default -> 0;
        };
    }

    @Override
    public boolean press(ServerPlayer player, int button) {
        switch (button) {
            case BUTTON_ON -> {
                on = !on;
                level.playSound(null, worldPosition, (on ? ModSounds.MAGNET_ON : ModSounds.MAGNET_OFF).get(), SoundSource.BLOCKS, 0.7F, 0.7F);
            }
            case BUTTON_FLY -> fly = !fly;
            case BUTTON_LESS -> radius = Math.max(MIN, radius - STEP);
            case BUTTON_MORE -> radius = Math.min(MAX, radius + STEP);
            default -> {
                return false;
            }
        }
        sync();
        return true;
    }

    @Override
    protected MenuType<PanelMenu> menu() {
        return ModRegistry.ZERO_GRAVITY_MENU.get();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        shared(tag);
        tag.putBoolean("on", on);
        tag.putBoolean("fly", fly);
    }

    /** O cliente só precisa do tamanho, para desenhar o campo. */
    @Override
    protected void shared(CompoundTag tag) {
        tag.putInt("radius", radius);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        radius = Math.clamp(tag.getInt("radius"), MIN, MAX);
        on = tag.getBoolean("on");
        fly = tag.getBoolean("fly");
    }
}

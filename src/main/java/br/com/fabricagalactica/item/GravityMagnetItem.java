package br.com.fabricagalactica.item;

import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ligado, puxa os itens do chão até o jogador, de qualquer lugar do inventário. */
public class GravityMagnetItem extends TooltipItem {
    private static final double RANGE = 7;
    private static final int INTERVAL = 4;
    /** Marca que outros mods usam em itens que não podem ser puxados, como os de esteiras. */
    private static final String NO_PULL = "PreventRemoteMovement";
    private static final String PULLED_BY = "fabrica_galactica_pulled_by";
    private static final String PULLED_AT = "fabrica_galactica_pulled_at";

    public GravityMagnetItem(Properties properties) {
        super(properties);
    }

    private static boolean isOn(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.ENABLED.get(), false);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            boolean on = !isOn(stack);
            stack.set(ModRegistry.ENABLED.get(), on);
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.magnet." + (on ? "on" : "off")), true);
            level.playSound(null, player.blockPosition(), (on ? ModSounds.MAGNET_ON : ModSounds.MAGNET_OFF).get(), SoundSource.PLAYERS, 0.7F, 1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !isOn(stack) || !(entity instanceof Player player) || player.isSpectator() || player.isShiftKeyDown()
                || player.tickCount % INTERVAL != 0 || player.getCooldowns().isOnCooldown(this)) {
            return;
        }
        // Só um ímã trabalha por vez, mesmo com vários no inventário.
        player.getCooldowns().addCooldown(this, 2);
        Vec3 target = player.position().add(0, 0.75, 0);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(RANGE))) {
            if (item.hasPickUpDelay() || item.getPersistentData().getBoolean(NO_PULL) || !mayPull(player, item)) {
                continue;
            }
            Vec3 path = target.subtract(item.position());
            item.setDeltaMovement(path.normalize().scale(Math.min(0.6, path.length())));
            item.hurtMarked = true;
        }
    }

    /** Item no terreno dos outros fica onde está. O que já vinha no ar para este jogador termina o caminho, mesmo passando por cima da divisa. */
    private static boolean mayPull(Player player, ItemEntity item) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return true;
        }
        CompoundTag data = item.getPersistentData();
        long now = player.level().getGameTime();
        boolean coming = data.hasUUID(PULLED_BY) && data.getUUID(PULLED_BY).equals(player.getUUID()) && now - data.getLong(PULLED_AT) <= INTERVAL * 2;
        if (!coming && !Claims.mayTake(serverPlayer, item)) {
            return false;
        }
        data.putUUID(PULLED_BY, player.getUUID());
        data.putLong(PULLED_AT, now);
        return true;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isOn(stack);
    }
}

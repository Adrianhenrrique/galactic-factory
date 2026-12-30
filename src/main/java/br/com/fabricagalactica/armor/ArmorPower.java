package br.com.fabricagalactica.armor;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** O que se ganha com as quatro constelações completas: o Dash de Luz e a Explosão de Estrelas. */
public final class ArmorPower {
    /** Raio da explosão, em blocos. O desenho usa o mesmo. */
    public static final double REACH = 8;
    private static final double DASH_SPEED = 2.4;
    /** Parado no ar ele sai para a frente; no chão, quase sem subir. */
    private static final double DASH_LIFT = 0.18;
    private static final int DASH_COOLDOWN = 40;
    /** Durante o dash ele é luz: nada acerta. */
    private static final int LIGHT_TICKS = 8;
    private static final int GLOW_TICKS = 100;

    private static final Map<UUID, Long> LIGHT = new HashMap<>();

    private ArmorPower() {}

    /** As quatro peças vestidas, com um módulo em cada estrela. Desligado também conta. */
    public static boolean complete(LivingEntity entity) {
        for (EquipmentSlot slot : ArmorSuit.SLOTS) {
            ItemStack piece = ArmorSuit.worn(entity, slot);
            if (!(piece.getItem() instanceof ConstellationArmorItem item) || ArmorSuit.modules(piece).size() < item.sign().sockets()) {
                return false;
            }
        }
        return true;
    }

    /** De qual item é a espera: a das botas é do dash, a do peitoral é da explosão. O jogo já manda isso para o cliente. */
    public static Item clock(boolean burst) {
        return ModRegistry.ARMOR.get(burst ? ArmorItem.Type.CHESTPLATE : ArmorItem.Type.BOOTS).get();
    }

    public static boolean light(Player player) {
        Long until = LIGHT.get(player.getUUID());
        return until != null && player.level().getGameTime() <= until;
    }

    public static void use(ServerPlayer player, boolean burst) {
        if (!Config.ARMOR_POWERS.get() || !ArmorSuit.wearing(player) || !player.isAlive() || player.isPassenger() || player.isSleeping()) {
            return;
        }
        if (!complete(player)) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.armor.incomplete"), true);
            return;
        }
        if (player.getCooldowns().isOnCooldown(clock(burst))) {
            return;
        }
        if (!ArmorSuit.pay(player, (burst ? Config.ARMOR_BURST_COST : Config.ARMOR_DASH_COST).get())) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.armor.weak"), true);
            player.playNotifySound(ModSounds.ARMOR_EMPTY.get(), SoundSource.PLAYERS, 0.4F, 1.3F);
            return;
        }
        player.getCooldowns().addCooldown(clock(burst), burst ? Config.ARMOR_BURST_SECONDS.get() * 20 : DASH_COOLDOWN);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Packets.ArmorFlash(player.getId(), player.position(), Vec3.ZERO,
                burst ? Packets.ArmorFlash.Kind.BURST : Packets.ArmorFlash.Kind.DASH));
        if (burst) {
            burst(player);
        } else {
            dash(player);
        }
        Quests.action(player, burst ? "armor_burst" : "armor_dash");
    }

    private static void dash(ServerPlayer player) {
        Vec3 way = player.getLookAngle();
        if (player.onGround()) {
            way = new Vec3(way.x, Math.max(way.y, DASH_LIFT), way.z).normalize();
        }
        player.setDeltaMovement(way.scale(DASH_SPEED));
        player.hurtMarked = true;
        player.resetFallDistance();
        LIGHT.put(player.getUUID(), player.level().getGameTime() + LIGHT_TICKS);
        player.level().playSound(null, player.blockPosition(), ModSounds.ARMOR_DASH.get(), SoundSource.PLAYERS, 0.9F, 0.95F + player.getRandom().nextFloat() * 0.1F);
    }

    private static void burst(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 heart = player.position().add(0, player.getBbHeight() / 2, 0);
        float most = Config.ARMOR_BURST_DAMAGE.get().floatValue();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(REACH), target -> hostile(player, target))) {
            double distance = target.position().add(0, target.getBbHeight() / 2, 0).distanceTo(heart);
            if (distance > REACH) {
                continue;
            }
            // Na borda chega a metade.
            float near = (float) (1 - 0.5 * distance / REACH);
            if (most > 0) {
                target.hurt(level.damageSources().playerAttack(player), most * near);
            }
            target.knockback(1.6 * near, player.getX() - target.getX(), player.getZ() - target.getZ());
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS), player);
        }
        level.playSound(null, player.blockPosition(), ModSounds.ARMOR_BURST.get(), SoundSource.PLAYERS, 1.2F, 1);
    }

    /** Só monstros e quem está atrás dele. Bichos mansos, de estimação e outros jogadores ficam de fora. */
    public static boolean hostile(ServerPlayer player, LivingEntity target) {
        if (target instanceof Player || !target.isAlive() || target instanceof OwnableEntity pet && pet.getOwnerUUID() != null || player.isAlliedTo(target)) {
            return false;
        }
        return target instanceof Enemy || target instanceof Mob mob && mob.getTarget() == player;
    }

    static void forget(UUID player) {
        LIGHT.remove(player);
    }

    static void reset() {
        LIGHT.clear();
    }
}

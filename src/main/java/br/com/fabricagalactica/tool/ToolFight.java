package br.com.fabricagalactica.tool;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.armor.ArmorGifts;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorPower;
import br.com.fabricagalactica.armor.ArmorSky;
import br.com.fabricagalactica.entity.LightArrow;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** O que a espada e o arco fazem. Só no servidor. */
public final class ToolFight {
    /** Blocos por tick da onda. O desenho anda junto. */
    public static final double WAVE_SPEED = 1.3;
    private static final double WAVE_HALF = 1.7;
    public static final double WELL_REACH = 6;
    public static final int WELL_TICKS = 44;
    private static final double BLINK_REACH = 14;
    private static final int BLINK_WAIT = 50;
    private static final int MARK_TICKS = 200;
    private static final int RAIN_ARROWS = 9;
    private static final int RAIN_HEIGHT = 14;

    private static final class Wave {
        private final ServerPlayer player;
        private final Vec3 way;
        private final int life;
        private final float damage;
        private final boolean fire;
        private final Set<Integer> hit = new HashSet<>();
        private Vec3 at;
        private int age;

        Wave(ServerPlayer player, Vec3 at, Vec3 way, int life, float damage, boolean fire) {
            this.player = player;
            this.at = at;
            this.way = way;
            this.life = life;
            this.damage = damage;
            this.fire = fire;
        }
    }

    private static final class Well {
        private final ServerPlayer player;
        private final Vec3 at;
        private int age;

        Well(ServerPlayer player, Vec3 at) {
            this.player = player;
            this.at = at;
        }
    }

    private static final class Rain {
        private final ServerPlayer player;
        private final ItemStack bow;
        private final Vec3 at;
        private final int color;
        private int age;

        Rain(ServerPlayer player, ItemStack bow, Vec3 at, int color) {
            this.player = player;
            this.bow = bow;
            this.at = at;
            this.color = color;
        }
    }

    private static final List<Wave> WAVES = new ArrayList<>();
    private static final List<Well> WELLS = new ArrayList<>();
    private static final List<Rain> RAINS = new ArrayList<>();
    private static final Map<UUID, Long> SWUNG = new HashMap<>();
    /** Quem está marcado, por quem, e até quando. */
    private static final Map<UUID, Mark> MARKS = new HashMap<>();

    private record Mark(UUID player, long until) {}

    private ToolFight() {}

    private static void show(ServerPlayer player, Vec3 at, Vec3 to, Packets.ArmorFlash.Kind kind) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Packets.ArmorFlash(player.getId(), at, to, kind));
    }

    private static void sound(Level level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static Vec3 heart(Entity entity) {
        return entity.position().add(0, entity.getBbHeight() * 0.5, 0);
    }

    // Espada.

    static void swing(ServerPlayer player, ItemStack stack) {
        int level = StarTool.level(stack, ArmorModule.SLASH);
        long now = player.level().getGameTime();
        if (level == 0 || player.isSpectator() || player.isShiftKeyDown() || now < SWUNG.getOrDefault(player.getUUID(), 0L)) {
            return;
        }
        // Segurando o botão em um bloco o braço não para: ali não sai onda.
        if (player.pick(player.blockInteractionRange(), 1, false).getType() == HitResult.Type.BLOCK && player.getAttackStrengthScale(0.5F) < 0.2F && !fighting(player)) {
            return;
        }
        if (!Tools.pay(player, stack, Config.TOOL_SLASH_COST.get())) {
            return;
        }
        int wait = Math.max(5, 12 - 2 * StarTool.level(stack, ArmorModule.PULSE));
        SWUNG.put(player.getUUID(), now + wait);
        boolean phoenix = ArmorGifts.awake(player, ArmorSky.PHOENIX);
        Vec3 way = player.getLookAngle();
        Vec3 from = player.getEyePosition().add(0, -0.45, 0).add(way.scale(1.1));
        int life = (int) Math.ceil((4 + 4 * level) / WAVE_SPEED);
        float damage = (float) (Config.TOOL_SLASH_DAMAGE.get() * (1 + 0.25 * (level - 1)) * (phoenix ? 1.5 : 1));
        WAVES.add(new Wave(player, from, way, life, damage, phoenix));
        show(player, from, way.scale(life * WAVE_SPEED), phoenix ? Packets.ArmorFlash.Kind.FIRE_SLASH : Packets.ArmorFlash.Kind.SLASH);
        sound(player.level(), from, ModSounds.TOOL_SLASH.get(), 0.6F, 0.95F + player.getRandom().nextFloat() * 0.12F);
        Quests.action(player, "tool_slash");
    }

    private static boolean fighting(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(6), other -> ArmorPower.hostile(player, other)).isEmpty();
    }

    /** Devolve falso quando a onda acabou. */
    private static boolean move(Wave wave) {
        ServerPlayer player = wave.player;
        if (++wave.age > wave.life || !player.isAlive()) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        Vec3 next = wave.at.add(wave.way.scale(WAVE_SPEED));
        HitResult wall = level.clip(new ClipContext(wave.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? next : wall.getLocation();
        AABB box = new AABB(wave.at, end).inflate(WAVE_HALF, 0.9, WAVE_HALF);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, other -> ArmorPower.hostile(player, other))) {
            if (!wave.hit.add(target.getId())) {
                continue;
            }
            // Vem logo atrás do golpe da lâmina, que deixaria o alvo protegido.
            target.invulnerableTime = 0;
            if (wave.fire) {
                target.igniteForSeconds(5);
            }
            target.hurt(level.damageSources().playerAttack(player), wave.damage);
            target.knockback(0.3, -wave.way.x, -wave.way.z);
        }
        wave.at = end;
        return wall.getType() == HitResult.Type.MISS;
    }

    static boolean blink(ServerPlayer player, ItemStack stack) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 far = eye.add(look.scale(BLINK_REACH));
        HitResult wall = player.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, player.getBoundingBox().expandTowards(look.scale(BLINK_REACH)).inflate(1),
                other -> other instanceof LivingEntity living && ArmorPower.hostile(player, living), 0.45F);
        if (hit == null) {
            return false;
        }
        Entity target = hit.getEntity();
        Vec3 spot = null;
        // Atrás dele; se ali não couber, dos lados.
        for (int turn : new int[] {0, 45, -45, 90, -90}) {
            Vec3 way = new Vec3(look.x, 0, look.z).normalize().yRot(turn * Mth.DEG_TO_RAD).scale(target.getBbWidth() / 2 + 1.1);
            for (double up = 0; up <= 1 && spot == null; up += 0.5) {
                Vec3 at = target.position().add(way).add(0, up, 0);
                if (player.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(at))) {
                    spot = at;
                }
            }
            if (spot != null) {
                break;
            }
        }
        if (spot == null || !Tools.pay(player, stack, Config.TOOL_BLINK_COST.get())) {
            return false;
        }
        Vec3 from = player.position();
        Vec3 face = heart(target).subtract(spot.add(0, player.getEyeHeight(), 0));
        float yaw = (float) (Mth.atan2(face.z, face.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(face.y, face.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.stopRiding();
        player.teleportTo(player.serverLevel(), spot.x, spot.y, spot.z, yaw, pitch);
        player.resetFallDistance();
        player.getCooldowns().addCooldown(stack.getItem(), BLINK_WAIT);
        show(player, from, spot, Packets.ArmorFlash.Kind.BLINK);
        sound(player.level(), spot, ModSounds.TOOL_BLINK.get(), 0.8F, 1);
        Quests.action(player, "tool_blink");
        return true;
    }

    /** Se este está marcado pela espada deste jogador. */
    public static boolean marked(ServerPlayer player, LivingEntity target) {
        Mark mark = MARKS.get(target.getUUID());
        return mark != null && mark.player.equals(player.getUUID()) && target.level().getGameTime() <= mark.until;
    }

    public static void hurting(LivingDamageEvent.Pre event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && marked(player, event.getEntity())) {
            event.setNewDamage(event.getNewDamage() * 1.25F);
        }
    }

    public static void hurt(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypes.PLAYER_ATTACK) || event.getNewDamage() <= 0 || event.getEntity() == player) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!StarTool.is(stack, ToolKind.SWORD)) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (StarTool.level(stack, ArmorModule.MARK) > 0 && target.isAlive()) {
            MARKS.put(target.getUUID(), new Mark(player.getUUID(), target.level().getGameTime() + MARK_TICKS));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_TICKS, 0, false, false), player);
        }
        if (StarTool.level(stack, ArmorModule.SIPHON) > 0 && player.getHealth() < player.getMaxHealth() && Tools.pay(player, stack, Config.TOOL_SIPHON_COST.get())) {
            player.heal(Math.min(2, event.getNewDamage() * 0.15F));
            show(player, heart(target), Vec3.ZERO, Packets.ArmorFlash.Kind.SIPHON);
        }
    }

    public static void experience(LivingExperienceDropEvent event) {
        if (event.getAttackingPlayer() instanceof ServerPlayer player) {
            int level = StarTool.is(player.getMainHandItem(), ToolKind.SWORD) ? StarTool.level(player.getMainHandItem(), ArmorModule.HARVEST) : 0;
            if (level > 0) {
                event.setDroppedExperience(Math.round(event.getDroppedExperience() * (1 + 0.5F * level)));
            }
        }
    }

    // Arco.

    static void shoot(ServerPlayer player, ItemStack stack, float power) {
        if (!Tools.pay(player, stack, Config.TOOL_ARROW_COST.get())) {
            return;
        }
        boolean twin = ArmorGifts.awake(player, ArmorSky.GEMINI);
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < (twin ? 2 : 1); i++) {
            LightArrow arrow = new LightArrow(level, player, stack, false);
            arrow.setBaseDamage(Config.TOOL_ARROW_DAMAGE.get());
            arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, power * 3.4F, 0.4F);
            if (twin) {
                Vec3 side = new Vec3(-Mth.cos(player.getYRot() * Mth.DEG_TO_RAD), 0, -Mth.sin(player.getYRot() * Mth.DEG_TO_RAD)).scale(i == 0 ? 0.28 : -0.28);
                arrow.setPos(arrow.position().add(side));
            }
            arrow.setCritArrow(power >= 1);
            level.addFreshEntity(arrow);
        }
        sound(level, player.getEyePosition(), ModSounds.TOOL_SHOT.get(), 0.7F, 0.8F + power * 0.25F);
        Quests.action(player, "tool_shot");
    }

    /** A primeira coisa que a flecha acertou: ali cai a chuva e abre o poço. */
    public static void landed(ServerPlayer player, ItemStack bow, Vec3 at, int color) {
        boolean both = false;
        if (StarTool.level(bow, ArmorModule.RAIN) > 0 && spend(player, Config.TOOL_RAIN_COST.get())) {
            RAINS.add(new Rain(player, bow, at, color));
            show(player, at, Vec3.ZERO, Packets.ArmorFlash.Kind.RAIN);
            both = true;
        }
        if (StarTool.level(bow, ArmorModule.GRAVITY) > 0 && spend(player, Config.TOOL_WELL_COST.get())) {
            WELLS.add(new Well(player, at));
            show(player, at, Vec3.ZERO, Packets.ArmorFlash.Kind.WELL);
            sound(player.level(), at, ModSounds.TOOL_WELL.get(), 1, 1);
            if (both) {
                Quests.action(player, "tool_storm");
            }
        }
    }

    /** A flecha leva uma cópia do arco: quem paga é o que está na mão. */
    private static boolean spend(ServerPlayer player, double cost) {
        ItemStack bow = StarTool.held(player);
        return StarTool.is(bow, ToolKind.BOW) && Tools.pay(player, bow, cost);
    }

    private static boolean pour(Rain rain) {
        ServerPlayer player = rain.player;
        if (!player.isAlive() || player.hasDisconnected() || rain.age++ > RAIN_ARROWS * 2 + 6) {
            return false;
        }
        if (rain.age < 7 || rain.age % 2 == 0) {
            return true;
        }
        ServerLevel level = player.serverLevel();
        double turn = rain.age * 2.4;
        double out = 0.4 + 2.6 * player.getRandom().nextDouble();
        Vec3 aim = rain.at.add(Math.cos(turn) * out, 0.3, Math.sin(turn) * out);
        // Embaixo de um teto ela sai do teto.
        HitResult roof = level.clip(new ClipContext(aim, aim.add(0, RAIN_HEIGHT, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 from = roof.getType() == HitResult.Type.MISS ? aim.add(0, RAIN_HEIGHT, 0) : roof.getLocation().add(0, -0.6, 0);
        if (from.y - aim.y < 1) {
            return true;
        }
        LightArrow arrow = new LightArrow(level, player, rain.bow, true);
        arrow.setPos(from);
        arrow.setBaseDamage(Config.TOOL_ARROW_DAMAGE.get() * 0.6);
        arrow.shoot(0, -1, 0, 2.4F, 0);
        level.addFreshEntity(arrow);
        return true;
    }

    private static boolean pull(Well well) {
        ServerPlayer player = well.player;
        if (++well.age > WELL_TICKS || !player.isAlive() || player.hasDisconnected()) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        AABB box = AABB.ofSize(well.at, WELL_REACH * 2, WELL_REACH * 2, WELL_REACH * 2);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, other -> ArmorPower.hostile(player, other) && !other.getType().is(Tags.EntityTypes.BOSSES))) {
            Vec3 way = well.at.add(0, 0.4, 0).subtract(heart(target));
            double distance = way.length();
            if (distance > WELL_REACH || distance < 0.05) {
                continue;
            }
            double hold = 1 - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
            if (hold <= 0) {
                continue;
            }
            Vec3 speed = target.getDeltaMovement().scale(0.7).add(way.normalize().scale(Math.min(0.24, distance * 0.12) * hold));
            target.setDeltaMovement(distance < 1 ? speed.scale(0.5) : speed);
            target.resetFallDistance();
            target.hurtMarked = true;
        }
        return true;
    }

    public static void serverTick(ServerTickEvent.Post event) {
        WAVES.removeIf(wave -> !move(wave));
        WELLS.removeIf(well -> !pull(well));
        RAINS.removeIf(rain -> !pour(rain));
        if (!MARKS.isEmpty() && event.getServer().getTickCount() % 100 == 0) {
            long now = event.getServer().overworld().getGameTime();
            for (Iterator<Mark> all = MARKS.values().iterator(); all.hasNext();) {
                if (all.next().until < now) {
                    all.remove();
                }
            }
        }
    }

    public static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID who = event.getEntity().getUUID();
        SWUNG.remove(who);
        WAVES.removeIf(wave -> wave.player.getUUID().equals(who));
        WELLS.removeIf(well -> well.player.getUUID().equals(who));
        RAINS.removeIf(rain -> rain.player.getUUID().equals(who));
    }

    public static void reset() {
        WAVES.clear();
        WELLS.clear();
        RAINS.clear();
        SWUNG.clear();
        MARKS.clear();
    }
}

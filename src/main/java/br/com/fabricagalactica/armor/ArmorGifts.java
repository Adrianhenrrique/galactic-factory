package br.com.fabricagalactica.armor;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.StarPathBlock;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import br.com.fabricagalactica.tool.ToolFight;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Os módulos que mudam o jeito de jogar: Órbita, Horizonte, Retorno, Elo, Trilha e Meteoro. E as constelações que acordam. Só no servidor. */
public final class ArmorGifts {
    public static final double ORBIT_REACH = 10;
    public static final double BOND_REACH = 12;
    private static final int SHOT_TICKS = 30;
    private static final int SHOT_COST = 1_500;
    private static final int CATCH_COST = 2_000;
    private static final int METEOR_COST = 20_000;
    private static final int PATH_COST = 200;
    /** Quanto do golpe em quem está ligado o Elo segura. */
    private static final float BOND_SHARE = 0.4F;

    /** O Retorno lembra de um ponto a cada tantos ticks, e volta ao mais velho. */
    private static final int MEMORY_STEP = 5;
    private static final int MEMORY = 20;
    private static final String REWIND_AT = "fabrica_galactica:rewind";

    private static final int CATCH_TICKS = 18;
    private static final int CATCH_MOST = 8;
    private static final double CATCH_RADIUS = 1.7;

    private static final int PATH_LIFE = 60;
    private static final int PATH_LIFE_LONG = 300;

    private record Moment(ResourceKey<Level> level, Vec3 at, float yaw, float pitch, float health, boolean ground) {}

    private static final class State {
        private final ArrayDeque<Moment> past = new ArrayDeque<>();
        private Set<ArmorSky> skies;
        private int shot;
        private int star;
        private boolean plunging;
        private double plungeFrom;
    }

    private static final class Caught {
        private final Projectile projectile;
        private final ServerPlayer player;
        private final Entity shooter;
        private final double speed;
        private final double angle;
        private int age;

        Caught(Projectile projectile, ServerPlayer player, int before) {
            this.projectile = projectile;
            this.player = player;
            shooter = projectile.getOwner();
            speed = Mth.clamp(projectile.getDeltaMovement().length(), 1.2, 3);
            angle = Math.atan2(projectile.getZ() - player.getZ(), projectile.getX() - player.getX()) + before * 0.8;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final List<Caught> CAUGHT = new ArrayList<>();

    private ArmorGifts() {}

    private static State state(Player player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    /** Se este dom está acordado agora. */
    public static boolean awake(LivingEntity entity, ArmorSky sky) {
        return Config.ARMOR_SKIES.get() && ArmorSuit.powered(entity) && sky.awake(ArmorSky.on(entity));
    }

    private static void show(ServerPlayer player, Vec3 at, Vec3 to, Packets.ArmorFlash.Kind kind) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Packets.ArmorFlash(player.getId(), at, to, kind));
    }

    private static void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Uma vez por tick em cada jogador que veste alguma peça. {@code on} é se ela tem energia. */
    static void tick(ServerPlayer player, boolean on) {
        State state = state(player);
        Set<ArmorSky> skies = on && Config.ARMOR_SKIES.get() ? ArmorSky.all(player) : EnumSet.noneOf(ArmorSky.class);
        skies(player, state, skies);
        remember(player, state);
        if (!on) {
            state.plunging = false;
            return;
        }
        int orbit = ArmorSuit.level(player, ArmorModule.ORBIT);
        if (orbit > 0) {
            orbit(player, state, orbit, skies.contains(ArmorSky.DRACO));
        }
        meteor(player, state, skies.contains(ArmorSky.HERCULES));
        if (Config.ARMOR_PATH.get() && ArmorSuit.level(player, ArmorModule.STARPATH) > 0) {
            path(player, skies.contains(ArmorSky.ARGO));
        }
    }

    private static void skies(ServerPlayer player, State state, Set<ArmorSky> now) {
        boolean hercules = now.contains(ArmorSky.HERCULES);
        boolean aquarius = now.contains(ArmorSky.AQUARIUS);
        ArmorSuit.set(player, Attributes.KNOCKBACK_RESISTANCE, "armor_hercules", hercules ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        ArmorSuit.set(player, Attributes.ATTACK_DAMAGE, "armor_hercules", hercules ? 4 : 0, AttributeModifier.Operation.ADD_VALUE);
        ArmorSuit.set(player, NeoForgeMod.SWIM_SPEED, "armor_aquarius", aquarius ? 1.2 : 0, AttributeModifier.Operation.ADD_VALUE);
        ArmorSuit.set(player, Attributes.SUBMERGED_MINING_SPEED, "armor_aquarius", aquarius ? 0.8 : 0, AttributeModifier.Operation.ADD_VALUE);
        if (now.contains(ArmorSky.PHOENIX) && player.isOnFire()) {
            player.clearFire();
        }
        // Quem acabou de entrar já vem com elas acordadas.
        if (state.skies != null) {
            for (ArmorSky sky : now) {
                if (!state.skies.contains(sky)) {
                    player.displayClientMessage(Component.translatable("message.fabrica_galactica.armor.awake", sky.title().copy().withStyle(style -> style.withColor(sky.color()))), true);
                    show(player, player.position(), new Vec3(sky.ordinal(), 0, 0), Packets.ArmorFlash.Kind.AWAKE);
                    sound(player, ModSounds.STAR_AWAKE.get(), 0.7F, 1);
                    Quests.action(player, "armor_sky");
                }
            }
        }
        state.skies = now;
    }

    // Órbita: estrelas que giram em volta e atiram no monstro mais perto.

    private static void orbit(ServerPlayer player, State state, int stars, boolean draco) {
        // Agachado ele segura o fogo.
        if (player.isShiftKeyDown() || --state.shot > 0) {
            return;
        }
        ServerLevel level = player.serverLevel();
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(ORBIT_REACH), other -> menace(player, other) || ToolFight.marked(player, other)).stream()
                .filter(other -> other.distanceToSqr(player) < ORBIT_REACH * ORBIT_REACH && player.hasLineOfSight(other))
                .min(Comparator.<LivingEntity>comparingInt(other -> ToolFight.marked(player, other) ? 0 : 1).thenComparingDouble(other -> other.distanceToSqr(player))).orElse(null);
        if (target == null) {
            state.shot = 5;
            return;
        }
        if (!ArmorSuit.pay(player, SHOT_COST)) {
            state.shot = 40;
            return;
        }
        state.shot = Math.max(4, SHOT_TICKS / stars / (draco ? 2 : 1));
        state.star = (state.star + 1) % stars;
        float damage = Config.ARMOR_STAR_DAMAGE.get().floatValue() * (draco ? 1.5F : 1) * (ToolFight.marked(player, target) ? 2 : 1);
        target.hurt(level.damageSources().indirectMagic(player, player), damage);
        // A estrela não rouba o golpe de quem está batendo.
        target.invulnerableTime = 0;
        show(player, new Vec3(state.star, stars, 0), target.position().add(0, target.getBbHeight() * 0.6, 0), Packets.ArmorFlash.Kind.STAR);
        sound(player, ModSounds.STAR_SHOT.get(), 0.35F, 0.95F + player.getRandom().nextFloat() * 0.1F);
    }

    /** Quem só ataca se for provocado fica em paz até atacar. */
    private static boolean menace(ServerPlayer player, LivingEntity other) {
        if (!ArmorPower.hostile(player, other)) {
            return false;
        }
        return other instanceof Mob mob && mob.getTarget() == player || other instanceof Enemy && !(other instanceof NeutralMob) && !(other instanceof AbstractPiglin);
    }

    // Horizonte: o que ia acertar é apanhado, dá uma volta e retorna a quem atirou.

    public static void impact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide) {
            return;
        }
        if (CAUGHT.stream().anyMatch(caught -> caught.projectile == projectile)) {
            event.setCanceled(true);
            return;
        }
        if (!Config.ARMOR_HORIZON.get() || !(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer player)
                || projectile.getOwner() == player || projectile instanceof ThrownTrident || !(projectile instanceof AbstractArrow || projectile instanceof AbstractHurtingProjectile)
                || !player.isAlive() || ArmorSuit.level(player, ArmorModule.HORIZON) == 0 || !ArmorSuit.powered(player)
                || CAUGHT.stream().filter(caught -> caught.player == player).count() >= CATCH_MOST || !ArmorSuit.pay(player, CATCH_COST)) {
            return;
        }
        event.setCanceled(true);
        CAUGHT.add(new Caught(projectile, player, (int) CAUGHT.stream().filter(caught -> caught.player == player).count()));
        if (projectile instanceof AbstractArrow arrow) {
            arrow.setNoPhysics(true);
        }
        projectile.setNoGravity(true);
        show(player, projectile.position(), projectile.position(), Packets.ArmorFlash.Kind.CATCH);
        sound(player, ModSounds.HORIZON_CATCH.get(), 0.7F, 1);
    }

    public static void serverTick(ServerTickEvent.Post event) {
        for (Iterator<Caught> all = CAUGHT.iterator(); all.hasNext();) {
            Caught caught = all.next();
            if (caught.projectile.isRemoved()) {
                all.remove();
            } else if (++caught.age >= CATCH_TICKS || !caught.player.isAlive() || caught.player.level() != caught.projectile.level()) {
                all.remove();
                release(caught);
            } else {
                double turn = caught.angle + caught.age * 0.55;
                Vec3 at = caught.player.position().add(Math.cos(turn) * CATCH_RADIUS, 1.1 + 0.3 * Math.sin(turn), Math.sin(turn) * CATCH_RADIUS);
                move(caught.projectile, at, new Vec3(-Math.sin(turn), 0.1 * Math.cos(turn), Math.cos(turn)).scale(0.6));
            }
        }
    }

    private static void move(Projectile projectile, Vec3 at, Vec3 way) {
        projectile.setPos(at);
        projectile.setDeltaMovement(way);
        projectile.setYRot((float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
        projectile.setXRot((float) (Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
        projectile.hasImpulse = true;
    }

    private static void release(Caught caught) {
        ServerPlayer player = caught.player;
        Projectile projectile = caught.projectile;
        if (projectile instanceof AbstractArrow arrow) {
            arrow.setNoPhysics(false);
            projectile.setNoGravity(false);
        }
        boolean back = caught.shooter != null && caught.shooter.isAlive() && caught.shooter.level() == projectile.level() && caught.shooter.distanceToSqr(player) < 64 * 64;
        Vec3 from = player.getEyePosition();
        Vec3 way = back ? caught.shooter.getBoundingBox().getCenter().subtract(from) : player.getLookAngle();
        if (projectile instanceof AbstractArrow && back) {
            // A flecha cai no caminho: mira um pouco acima.
            way = way.add(0, way.horizontalDistanceSqr() * 0.025 / (caught.speed * caught.speed), 0);
        }
        way = way.normalize();
        projectile.setOwner(player);
        move(projectile, from.add(way.scale(0.9)), way.scale(caught.speed));
        sound(player, ModSounds.STAR_SHOT.get(), 0.6F, 0.7F);
    }

    // Retorno: o golpe que mataria volta o tempo.

    private static void remember(ServerPlayer player, State state) {
        if (ArmorSuit.level(player, ArmorModule.REWIND) == 0) {
            state.past.clear();
        } else if (player.tickCount % MEMORY_STEP == 0 && !player.isDeadOrDying()) {
            state.past.addLast(new Moment(player.level().dimension(), player.position(), player.getYRot(), player.getXRot(), player.getHealth(), player.onGround()));
            if (state.past.size() > MEMORY) {
                state.past.pollFirst();
            }
        }
    }

    /** Segundos que faltam para o Retorno, ou zero. */
    public static int rewindWait(Player player) {
        long left = player.getPersistentData().getLong(REWIND_AT) - player.level().getServer().overworld().getGameTime();
        return left <= 0 ? 0 : (int) (left + 19) / 20;
    }

    public static void dying(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypes.GENERIC_KILL) || Config.ARMOR_REWIND_SECONDS.get() == 0
                || !ArmorSuit.wearing(player) || ArmorSuit.level(player, ArmorModule.REWIND) == 0) {
            return;
        }
        State state = state(player);
        boolean abyss = event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD);
        Moment then = null;
        for (Moment moment : state.past) {
            // Quem cai no vazio volta para o último chão. Os outros, para o ponto mais antigo.
            if (abyss ? moment.ground : then == null) {
                then = moment;
            }
        }
        ServerLevel level = then == null ? null : player.server.getLevel(then.level);
        if (level == null || rewindWait(player) > 0 || !ArmorSuit.pay(player, Config.ARMOR_REWIND_COST.get())) {
            return;
        }
        event.setCanceled(true);
        boolean phoenix = awake(player, ArmorSky.PHOENIX);
        player.getPersistentData().putLong(REWIND_AT, player.server.overworld().getGameTime() + Config.ARMOR_REWIND_SECONDS.get() * 20L / (phoenix ? 2 : 1));
        Vec3 fell = player.position();
        player.setHealth(Math.clamp(then.health, Math.min(8, player.getMaxHealth()), player.getMaxHealth()));
        for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
            MobEffect what = effect.getEffect().value();
            if (what.getCategory() == MobEffectCategory.HARMFUL) {
                player.removeEffect(effect.getEffect());
            }
        }
        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.stopRiding();
        player.teleportTo(level, then.at.x, then.at.y, then.at.z, then.yaw, then.pitch);
        player.invulnerableTime = 60;
        state.past.clear();
        state.plunging = false;
        show(player, then.level == player.level().dimension() ? fell : then.at, then.at, Packets.ArmorFlash.Kind.REWIND);
        sound(player, ModSounds.ARMOR_REWIND.get(), 1, 1);
        player.displayClientMessage(Component.translatable("message.fabrica_galactica.armor.rewind"), true);
        Quests.action(player, "armor_rewind");
    }

    // Elo: quem anda com você também é protegido.

    /** Bichos dele, e jogadores do mesmo time ou que também usam o Elo. */
    public static boolean bonded(Player player, LivingEntity other) {
        if (other == player || !other.isAlive() || other.level() != player.level() || other.distanceToSqr(player) > BOND_REACH * BOND_REACH) {
            return false;
        }
        if (other instanceof Player friend) {
            return player.isAlliedTo(friend) || ArmorSuit.powered(friend) && ArmorSuit.level(friend, ArmorModule.BOND) > 0;
        }
        return other instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID());
    }

    /** Segura parte do golpe em quem está ligado a alguém com o Elo. Devolve o que sobrou. */
    static float share(LivingEntity victim, float damage) {
        if (!(victim.level() instanceof ServerLevel level) || !(victim instanceof Player || victim instanceof OwnableEntity)) {
            return damage;
        }
        for (ServerPlayer player : level.players()) {
            if (player != victim && player.isAlive() && !player.isSpectator() && ArmorSuit.level(player, ArmorModule.BOND) > 0 && bonded(player, victim)) {
                float held = damage * BOND_SHARE;
                if (ArmorSuit.pay(player, (int) Math.ceil(held * Config.ARMOR_DEFENSE_COST.get()))) {
                    show(player, victim.position().add(0, victim.getBbHeight() / 2, 0), Vec3.ZERO, Packets.ArmorFlash.Kind.BOND);
                    return damage - held;
                }
            }
        }
        return damage;
    }

    /** Gêmeos: a cura de um chega aos outros. */
    static void healed(ServerPlayer player) {
        if (ArmorSuit.level(player, ArmorModule.BOND) > 0 && awake(player, ArmorSky.GEMINI)) {
            for (LivingEntity other : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(BOND_REACH), other -> bonded(player, other))) {
                other.heal(1);
            }
        }
    }

    // Meteoro: agachar no ar despenca, e o chão responde.

    private static void meteor(ServerPlayer player, State state, boolean hercules) {
        boolean stopped = player.onGround() || player.isInWater() || player.isInLava() || player.getAbilities().flying || player.isFallFlying() || player.isPassenger() || player.onClimbable();
        if (state.plunging) {
            if (stopped) {
                state.plunging = false;
                if (player.onGround()) {
                    slam(player, state.plungeFrom - player.getY(), hercules);
                }
                return;
            }
            fall(player);
            return;
        }
        if (stopped || !player.isShiftKeyDown() || player.fallDistance < 2.5F || ArmorSuit.level(player, ArmorModule.METEOR) == 0 || !ArmorSuit.pay(player, METEOR_COST)) {
            return;
        }
        state.plunging = true;
        state.plungeFrom = player.getY();
        fall(player);
        show(player, player.position(), Vec3.ZERO, Packets.ArmorFlash.Kind.PLUNGE);
    }

    private static void fall(ServerPlayer player) {
        if (player.getKnownMovement().y > -2.2) {
            player.setDeltaMovement(0, -2.8, 0);
            player.hurtMarked = true;
        }
    }

    public static double slamReach(double height, boolean hercules) {
        return Math.min(8, 3 + height * 0.15) + (hercules ? 2 : 0);
    }

    static void slam(ServerPlayer player, double height, boolean hercules) {
        double reach = slamReach(Math.max(0, height), hercules);
        float damage = (float) (Math.min(24, 5 + Math.max(0, height) * 0.6) * Config.ARMOR_METEOR_DAMAGE.get());
        ServerLevel level = player.serverLevel();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach, 2, reach), other -> ArmorPower.hostile(player, other))) {
            double distance = Math.sqrt(target.distanceToSqr(player.getX(), target.getY(), player.getZ()));
            if (distance > reach) {
                continue;
            }
            float near = (float) (1 - 0.5 * distance / reach);
            if (damage > 0) {
                target.hurt(level.damageSources().playerAttack(player), damage * near);
            }
            target.push(0, 0.55 * near, 0);
            target.hurtMarked = true;
        }
        show(player, player.position(), new Vec3(reach, 0, 0), Packets.ArmorFlash.Kind.SLAM);
        sound(player, ModSounds.METEOR_SLAM.get(), 1.1F, 0.95F + player.getRandom().nextFloat() * 0.1F);
        Quests.action(player, "armor_meteor");
    }

    /** O mergulho não machuca quem mergulhou. */
    public static void landed(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && STATES.containsKey(player.getUUID()) && state(player).plunging) {
            event.setDamageMultiplier(0);
        }
    }

    // Trilha: correndo para fora da borda, o caminho aparece.

    private static void path(ServerPlayer player, boolean argo) {
        BlockPos under = BlockPos.containing(player.getX(), player.getY() - 0.5, player.getZ());
        boolean walking = player.onGround() || player.level().getBlockState(under).is(ModRegistry.STAR_PATH.get());
        if (!walking || !player.isSprinting() || player.isShiftKeyDown() || player.getAbilities().flying || player.isPassenger() || player.isInWater()) {
            return;
        }
        Vec3 way = Vec3.directionFromRotation(0, player.getYRot());
        ServerLevel level = player.serverLevel();
        int y = Mth.floor(player.getY() - 0.5);
        for (int step = 0; step <= 4; step++) {
            for (int side = -1; side <= 1; side++) {
                BlockPos at = BlockPos.containing(player.getX() + way.x * step - way.z * side * 0.6, y, player.getZ() + way.z * step + way.x * side * 0.6);
                BlockState there = level.getBlockState(at);
                if (there.is(ModRegistry.STAR_PATH.get())) {
                    continue;
                }
                // Só sobre um vão de verdade: um degrau de terra não vira ponte.
                if (!there.isAir() || !level.getBlockState(at.below()).isAir() || !level.getBlockState(at.below(2)).isAir() || !level.mayInteract(player, at)
                        || !argo && !ArmorSuit.pay(player, PATH_COST)) {
                    continue;
                }
                BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, at);
                StarPathBlock.place(level, at, ModRegistry.STAR_PATH.get().defaultBlockState(), argo ? PATH_LIFE_LONG : PATH_LIFE);
                if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
                    level.setBlockAndUpdate(at, there);
                }
            }
        }
    }

    /** Se este jogador está em cima e com a Trilha ligada, o chão espera. */
    public static boolean holds(Player player) {
        return ArmorSuit.powered(player) && ArmorSuit.level(player, ArmorModule.STARPATH) > 0;
    }

    /** Fênix: fogo não fere. */
    static boolean fireproof(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
        return source.is(DamageTypeTags.IS_FIRE) && awake(player, ArmorSky.PHOENIX);
    }

    static void forget(UUID player) {
        STATES.remove(player);
        CAUGHT.removeIf(caught -> {
            if (caught.player.getUUID().equals(player)) {
                release(caught);
                return true;
            }
            return false;
        });
    }

    /** Tirou a armadura: os dons vão embora. */
    static void off(ServerPlayer player) {
        State state = STATES.remove(player.getUUID());
        if (state != null) {
            skies(player, new State(), EnumSet.noneOf(ArmorSky.class));
        }
    }

    static void reset() {
        STATES.clear();
        CAUGHT.clear();
    }
}

package br.com.fabricagalactica.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.registry.ModEntities;
import br.com.fabricagalactica.registry.ModSounds;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.joml.Vector3f;

/** Guardião do Observatório: flutua, luta perto do coração que protege e nunca estraga blocos. */
public class StarGuardian extends Monster {
    public static final int AWAKENING = 60;
    public static final int DYING = 50;
    public static final int NONE = 0;
    public static final int PUNCH_LEFT = 1;
    public static final int PUNCH_RIGHT = 2;
    public static final int VOLLEY = 3;
    public static final int PULSE = 4;
    public static final int BEAM = 5;
    public static final int RAIN = 6;
    /** Metade da vida: ele se recolhe e estoura mais forte. */
    public static final int RAGE = 7;
    /** Ticks de aviso antes de cada golpe acertar. */
    public static final int PUNCH_HIT = 14;
    public static final int PULSE_HIT = 40;
    public static final int BEAM_FIRE = 26;
    public static final int BEAM_END = 76;
    public static final int RAGE_BURST = 30;
    private static final int[] LENGTH = {0, 28, 28, 36, 56, 88, 62, 46};
    private static final int VOLLEY_FIRST = 16;
    private static final int VOLLEY_GAP = 5;

    private static final double LEASH = 22;
    private static final double BAR = 32;
    public static final double PULSE_REACH = 7;
    private static final double BEAM_REACH = 26;
    private static final float HEALTH = 300;
    private static final double PUNCH = 14;
    /** O jogo não aceita vida máxima maior que esta. */
    private static final double MOST_HEALTH = 1024;
    private static final int MOST_FRIENDS = 5;
    private static final int CALM = 200;
    private static final int LOST = 100;
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.75F, 0.3F, 1), 1.6F);

    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(StarGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AWAKE_IN = SynchedEntityData.defineId(StarGuardian.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Float> BEAM_PITCH = SynchedEntityData.defineId(StarGuardian.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> RAGED = SynchedEntityData.defineId(StarGuardian.class, EntityDataSerializers.BOOLEAN);

    /** Chamado quando ele termina de cair, com o lugar do coração que guardava. */
    public static BiConsumer<ServerLevel, BlockPos> onFallen = (level, heart) -> {};

    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private BlockPos home;
    /** Quantas vezes a vida dele é maior do que o jogo aceita. */
    private float bulk = 1;
    private int attackAge;
    private int cooldown = 30;
    private int pulseCooldown = 60;
    private int beamCooldown = 80;
    private int rainCooldown = 60;
    /** Só no cliente: o que o desenho precisa, sempre com o valor do tick anterior. */
    private float leanX;
    private float leanXBefore;
    private float leanZ;
    private float leanZBefore;
    private float pitchBefore;
    private float pitchNow;
    private float reach;
    private float reachBefore;
    private float anger;
    private float angerBefore;
    private double ground;
    private int calm;
    private int lost;
    private int strafe = 1;
    private boolean leftNext;

    public StarGuardian(EntityType<? extends StarGuardian> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ARMOR, 10).add(Attributes.ARMOR_TOUGHNESS, 4)
                .add(Attributes.ATTACK_DAMAGE, PUNCH).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.STEP_HEIGHT, 1);
    }

    /** Acorda ao lado do coração, virado para quem chamou. Quanto mais gente perto, mais vida. */
    public static void summon(ServerLevel level, BlockPos heart) {
        StarGuardian guardian = ModEntities.STAR_GUARDIAN.get().create(level);
        if (guardian == null) {
            return;
        }
        Vec3 center = heart.getCenter();
        Player near = level.getNearestPlayer(center.x, center.y, center.z, LEASH, false);
        double start = near == null ? 0 : Math.atan2(near.getZ() - center.z, near.getX() - center.x);
        Vec3 spot = guardian.freeSpot(center, start, 6, 10);
        if (spot == null) {
            spot = center.add(0, 4, 0);
        }
        guardian.home = heart.immutable();
        float yaw = near == null ? 0 : (float) Math.toDegrees(Math.atan2(near.getZ() - spot.z, near.getX() - spot.x)) - 90;
        guardian.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        guardian.yBodyRot = guardian.yHeadRot = yaw;
        int friends = Math.min(MOST_FRIENDS, level.getEntitiesOfClass(ServerPlayer.class, new AABB(heart).inflate(LEASH), player -> !player.isSpectator()).size() - 1);
        guardian.setUp(Math.max(0, friends));
        guardian.entityData.set(AWAKE_IN, AWAKENING);
        level.addFreshEntity(guardian);
        level.playSound(null, spot.x, spot.y, spot.z, ModSounds.STAR_FORM.get(), guardian.getSoundSource(), 2, 0.7F);
    }

    /** Vida e armadura vêm da configuração. */
    private void setUp(int friends) {
        double health = Config.GUARDIAN_HEALTH.get() + Config.GUARDIAN_HEALTH_PER_PLAYER.get() * friends;
        bulk = (float) Math.max(1, health / MOST_HEALTH);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health / bulk);
        getAttribute(Attributes.ARMOR).setBaseValue(Config.GUARDIAN_ARMOR.get());
        setHealth(getMaxHealth());
    }

    /** Com o ovo ou com o comando. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType type, SpawnGroupData group) {
        setUp(0);
        return super.finalizeSpawn(level, difficulty, type, group);
    }

    /** Acima do limite de vida do jogo, cada golpe tira menos: dá na mesma. */
    public static void damaged(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof StarGuardian guardian && guardian.bulk > 1) {
            event.setNewDamage(event.getNewDamage() / guardian.bulk);
        }
    }

    @Override
    protected int getBaseExperienceReward() {
        return Config.GUARDIAN_XP.get();
    }

    private double pause() {
        return Config.GUARDIAN_PAUSE.get();
    }

    /** Um lugar onde ele cabe em volta de um ponto, ou nulo. */
    private Vec3 freeSpot(Vec3 center, double start, int from, int to) {
        for (int step = 0; step < 16; step++) {
            // 0, 1, -1, 2, -2...: primeiro os lados mais próximos do pedido.
            double angle = start + (step % 2 == 0 ? -1 : 1) * ((step + 1) / 2) * Math.PI / 8;
            for (int reach = from; reach <= to; reach += 2) {
                for (int up : new int[] {-2, 0, 2, 4}) {
                    Vec3 spot = center.add(Math.cos(angle) * reach, up, Math.sin(angle) * reach);
                    if (level().noCollision(this, getType().getDimensions().makeBoundingBox(spot).inflate(0.3))) {
                        return spot;
                    }
                }
            }
        }
        return null;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, null));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ATTACK, NONE);
        builder.define(AWAKE_IN, 0);
        builder.define(BEAM_PITCH, 0F);
        builder.define(RAGED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(ATTACK)) {
            attackAge = 0;
        }
    }

    public int attack() {
        return entityData.get(ATTACK);
    }

    public float attackAge(float partialTick) {
        return attackAge + partialTick;
    }

    /** De 1, recém-chamado, a 0, pronto para lutar. */
    public float asleep(float partialTick) {
        int left = entityData.get(AWAKE_IN);
        return left <= 0 ? 0 : Mth.clamp((left - partialTick) / AWAKENING, 0, 1);
    }

    @Override
    public void tick() {
        super.tick();
        attackAge++;
        if (level().isClientSide) {
            clientTick();
        }
    }

    private void clientTick() {
        if (isAlive() && random.nextInt(3) == 0) {
            level().addParticle(DUST, getRandomX(0.8), getY() + random.nextDouble() * 1.4, getRandomZ(0.8), 0, -0.02, 0);
        }
        double moveX = getX() - xo;
        double moveZ = getZ() - zo;
        double turn = Math.toRadians(yBodyRot);
        leanXBefore = leanX;
        leanZBefore = leanZ;
        // Para a frente e para o lado dele, com peso: o corpo demora a acompanhar.
        leanX += (float) ((-moveX * Math.sin(turn) + moveZ * Math.cos(turn) - leanX) * 0.18);
        leanZ += (float) ((moveX * Math.cos(turn) + moveZ * Math.sin(turn) - leanZ) * 0.18);
        angerBefore = anger;
        anger = Mth.approach(anger, raged() && (attack() != RAGE || attackAge >= RAGE_BURST) ? 1 : 0, 0.12F);
        pitchBefore = pitchNow;
        pitchNow += (entityData.get(BEAM_PITCH) - pitchNow) * 0.5F;
        reachBefore = reach;
        if (attack() == BEAM) {
            Vec3 from = muzzle(1);
            Vec3 to = from.add(beamWay(1).scale(BEAM_REACH));
            var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            reach = (float) hit.getLocation().distanceTo(from);
            if (attackAge >= BEAM_FIRE && attackAge < BEAM_END) {
                Vec3 end = hit.getLocation();
                for (int i = 0; i < 3; i++) {
                    level().addParticle(ParticleTypes.END_ROD, end.x, end.y, end.z, random.nextGaussian() * 0.12, 0.05 + random.nextDouble() * 0.15, random.nextGaussian() * 0.12);
                }
                level().addParticle(ParticleTypes.LAVA, end.x, end.y, end.z, 0, 0, 0);
            }
        } else if (attackAge == 1 || attack() == PULSE && attackAge % 5 == 0) {
            ground = floor(level());
        }
        if (attack() == VOLLEY && attackAge < VOLLEY_FIRST || attack() == BEAM && attackAge < BEAM_FIRE || attack() == RAGE && attackAge < RAGE_BURST) {
            // A energia em volta corre para o núcleo.
            for (int i = 0; i < 3; i++) {
                Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(2.6);
                level().addParticle(ParticleTypes.PORTAL, getX(), getY() + 2.4, getZ(), way.x, way.y, way.z);
            }
        }
    }

    public boolean raged() {
        return entityData.get(RAGED);
    }

    /** De 0, calmo, a 1, com raiva. Só no cliente. */
    public float anger(float partialTick) {
        return Mth.lerp(partialTick, angerBefore, anger);
    }

    /** Quanto ele anda para a frente e para o lado, em blocos por tick. Só no cliente. */
    public float leanX(float partialTick) {
        return Mth.lerp(partialTick, leanXBefore, leanX);
    }

    public float leanZ(float partialTick) {
        return Mth.lerp(partialTick, leanZBefore, leanZ);
    }

    /** Altura do chão embaixo dele. Só no cliente. */
    public double ground() {
        return ground;
    }

    /** Até onde o raio vai antes de bater. Só no cliente. */
    public float beamReach(float partialTick) {
        return Mth.lerp(partialTick, reachBefore, reach);
    }

    /** De onde sai o raio: o núcleo do peito. */
    public Vec3 muzzle(float partialTick) {
        return getPosition(partialTick).add(Vec3.directionFromRotation(0, Mth.rotLerp(partialTick, yBodyRotO, yBodyRot)).scale(0.6)).add(0, 3.1, 0);
    }

    public Vec3 beamWay(float partialTick) {
        float pitch = level().isClientSide ? Mth.lerp(partialTick, pitchBefore, pitchNow) : entityData.get(BEAM_PITCH);
        return Vec3.directionFromRotation(pitch, Mth.rotLerp(partialTick, yBodyRotO, yBodyRot));
    }

    /** Sem os freios de quem anda no chão: a velocidade é decidida em fly. */
    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance()) {
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.9));
        }
        calculateEntityAnimation(false);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        bar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 10 == 0) {
            watchers(level);
        }
        int left = entityData.get(AWAKE_IN);
        if (left > 0) {
            entityData.set(AWAKE_IN, left - 1);
            setDeltaMovement(Vec3.ZERO);
            double turn = left * 0.4;
            level.sendParticles(DUST, getX() + Math.cos(turn) * left / 15, getY() + 2.5, getZ() + Math.sin(turn) * left / 15, 3, 0.1, 1, 0.1, 0);
            if (left == 1) {
                playSound(ModSounds.STAR_COLLAPSE.get(), 1.5F, 1.2F);
                level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2.5, getZ(), 40, 0.5, 1.2, 0.5, 0.15);
            }
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && !canAttack(target)) {
            setTarget(null);
            target = null;
        }
        rest(target);
        fly(target);
        fight(level, target);
    }

    private void watchers(ServerLevel level) {
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
            if (player.level() != level || player.distanceToSqr(this) > BAR * BAR) {
                bar.removePlayer(player);
            }
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) <= BAR * BAR) {
                bar.addPlayer(player);
            }
        }
    }

    private void rest(LivingEntity target) {
        calm = target == null ? calm + 1 : 0;
        if (calm > CALM && Config.GUARDIAN_HEALS.get() && tickCount % 10 == 0 && getHealth() < getMaxHealth()) {
            heal(getMaxHealth() / 60);
        }
    }

    private void fly(LivingEntity target) {
        double pace = (raged() ? 0.33 : 0.25) * Config.GUARDIAN_SPEED.get();
        Vec3 goal;
        if (target == null) {
            goal = home == null ? position() : home.getCenter().add(Math.cos(tickCount * 0.01) * 8, -1, Math.sin(tickCount * 0.01) * 8);
            Vec3 way = goal.subtract(position());
            if (way.horizontalDistanceSqr() > 1) {
                face(way, 4);
            }
        } else {
            boolean still = attack() == BEAM || attack() == RAIN || attack() == RAGE;
            // O raio varre devagar: quem corre para o lado escapa.
            face(target.position().subtract(position()), attack() == NONE ? 12 : attack() == BEAM && attackAge >= BEAM_FIRE - 6 ? 1.5F : 5);
            if (tickCount % 80 == 0 && random.nextBoolean() || horizontalCollision && tickCount % 20 == 0) {
                strafe = -strafe;
            }
            Vec3 away = position().subtract(target.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            boolean punching = attack() == PUNCH_LEFT || attack() == PUNCH_RIGHT;
            double keep = punching ? 2 : attack() == PULSE ? 0 : 4;
            Vec3 side = new Vec3(-away.z, 0, away.x).scale(attack() == NONE ? strafe * 2.5 : 0);
            goal = target.position().add(away.scale(keep)).add(side).add(0, 0.7, 0);
            if (attack() == PULSE || still) {
                goal = attack() == RAIN ? position().add(0, attackAge < 16 ? 0.6 : 0, 0) : position();
            }
        }
        if (home != null) {
            Vec3 heart = home.getCenter();
            Vec3 far = goal.subtract(heart);
            goal = far.length() > LEASH ? heart.add(far.normalize().scale(LEASH)) : goal;
        }
        // Preso atrás de alguma coisa: sobe para passar por cima e, se não der, aparece do outro lado.
        boolean stuck = target != null && attack() == NONE && (horizontalCollision || !hasLineOfSight(target)) && distanceToSqr(target) > 9;
        lost = stuck ? lost + 1 : Math.max(0, lost - 2);
        if (lost > 15) {
            goal = goal.add(0, 5, 0);
        }
        if (lost > LOST || home != null && position().distanceTo(home.getCenter()) > LEASH + 8) {
            blink(target);
            return;
        }
        Vec3 way = goal.subtract(position());
        Vec3 wish = way.length() < 0.4 ? Vec3.ZERO : way.normalize().scale(Math.min(pace, way.length() * 0.15));
        setDeltaMovement(getDeltaMovement().lerp(wish, 0.15));
    }

    private void face(Vec3 way, float most) {
        float yaw = Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, most);
        setYRot(yaw);
        yBodyRot = yHeadRot = yaw;
    }

    private void blink(LivingEntity target) {
        lost = 0;
        Vec3 center = target != null ? target.position().add(0, 1, 0) : home != null ? home.getCenter() : position();
        Vec3 spot = freeSpot(center, random.nextDouble() * Math.PI * 2, 4, 8);
        if (spot == null) {
            return;
        }
        ServerLevel level = (ServerLevel) level();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 2.3, getZ(), 60, 0.6, 1.4, 0.6, 0.1);
        teleportTo(spot.x, spot.y, spot.z);
        setDeltaMovement(Vec3.ZERO);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, spot.x, spot.y + 2.3, spot.z, 60, 0.6, 1.4, 0.6, 0.1);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 0.6F);
        cooldown = Math.max(cooldown, 20);
    }

    private void fight(ServerLevel level, LivingEntity target) {
        cooldown--;
        pulseCooldown--;
        beamCooldown--;
        rainCooldown--;
        if (!raged() && getHealth() <= getMaxHealth() * Config.GUARDIAN_RAGE.get()) {
            entityData.set(RAGED, true);
            begin(RAGE, ModSounds.STAR_FORM.get(), 1.3F);
            return;
        }
        if (attack() != NONE) {
            strike(level, target);
            if (attackAge >= LENGTH[attack()]) {
                cooldown = (int) (((raged() ? 10 : 22) + random.nextInt(12)) * pause());
                // Com raiva, um soco puxa o outro.
                if (raged() && attack() == PUNCH_LEFT) {
                    cooldown = 2;
                }
                entityData.set(ATTACK, NONE);
            }
            return;
        }
        if (target == null || cooldown > 0) {
            return;
        }
        double distance = Math.sqrt(distanceToSqr(target));
        boolean sees = hasLineOfSight(target);
        if (raged() && pulseCooldown <= 0 && distance < PULSE_REACH + 1) {
            pulseCooldown = (int) (240 * pause());
            begin(PULSE, ModSounds.STAR_OUT.get(), 0.6F);
        } else if (distance < 5.5 && random.nextInt(4) != 0) {
            leftNext = !leftNext;
            begin(leftNext ? PUNCH_LEFT : PUNCH_RIGHT, SoundEvents.IRON_GOLEM_ATTACK, 0.6F);
        } else if (raged() && rainCooldown <= 0) {
            rainCooldown = (int) (300 * pause());
            begin(RAIN, SoundEvents.BEACON_POWER_SELECT, 0.7F);
        } else if (sees && beamCooldown <= 0) {
            beamCooldown = (int) ((raged() ? 220 : 320) * pause());
            entityData.set(BEAM_PITCH, aim(target));
            begin(BEAM, SoundEvents.BEACON_ACTIVATE, 0.6F);
        } else if (sees) {
            begin(VOLLEY, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F);
        }
    }

    private void begin(int attack, SoundEvent sound, float pitch) {
        entityData.set(ATTACK, attack);
        attackAge = 0;
        playSound(sound, 1.5F, pitch);
    }

    private void strike(ServerLevel level, LivingEntity target) {
        switch (attack()) {
            case PUNCH_LEFT, PUNCH_RIGHT -> {
                if (attackAge == PUNCH_HIT) {
                    punch(level);
                }
            }
            case VOLLEY -> {
                int shot = attackAge - VOLLEY_FIRST;
                if (shot >= 0 && shot % VOLLEY_GAP == 0 && shot / VOLLEY_GAP < 3) {
                    shoot(level, shot / VOLLEY_GAP, target);
                }
            }
            case PULSE -> pulse(level);
            case BEAM -> beam(level, target);
            case RAIN -> rain(level);
            case RAGE -> rage(level);
            default -> {}
        }
    }

    private float aim(LivingEntity target) {
        Vec3 way = target.position().add(0, target.getBbHeight() / 2, 0).subtract(muzzle(1));
        return (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
    }

    /** Carrega, mostra um fio por onde vai passar e dispara. Paredes e pilares seguram. */
    private void beam(ServerLevel level, LivingEntity target) {
        if (target != null) {
            entityData.set(BEAM_PITCH, Mth.approach(entityData.get(BEAM_PITCH), aim(target), attackAge < BEAM_FIRE ? 6 : 1));
        }
        if (attackAge == BEAM_FIRE) {
            playSound(ModSounds.STAR_COLLAPSE.get(), 1.4F, 1.6F);
        }
        if (attackAge < BEAM_FIRE || attackAge >= BEAM_END) {
            return;
        }
        if (attackAge % 6 == 0) {
            playSound(SoundEvents.BEACON_AMBIENT, 1.6F, 1.8F);
        }
        Vec3 from = muzzle(1);
        Vec3 to = level.clip(new ClipContext(from, from.add(beamWay(1).scale(BEAM_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1), this::enemy)) {
            if (victim.getBoundingBox().inflate(0.35).clip(from, to).isPresent() && victim.hurt(damageSources().indirectMagic(this, this), Config.GUARDIAN_RAY.get().floatValue())) {
                victim.igniteForSeconds(2);
            }
        }
    }

    /** Estrelas caem onde os jogadores estão. A primeira mira neles, as outras cercam. */
    private void rain(ServerLevel level) {
        if (attackAge < 14 || attackAge > 46 || attackAge % 4 != 2) {
            return;
        }
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(LEASH), this::enemy)) {
            boolean direct = attackAge % 12 == 2;
            double angle = random.nextDouble() * Math.PI * 2;
            double far = direct ? 0 : 2 + random.nextDouble() * 3.5;
            FallingStar.drop(this, player.position().add(Math.cos(angle) * far, 0, Math.sin(angle) * far));
        }
    }

    private void rage(ServerLevel level) {
        if (attackAge != RAGE_BURST) {
            return;
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8), this::enemy)) {
            Vec3 way = victim.position().subtract(position()).multiply(1, 0, 1);
            way = way.lengthSqr() < 0.01 ? forward() : way.normalize();
            victim.push(way.x * 1.3, 0.4, way.z * 1.3);
            victim.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2.6, getZ(), 90, 0.4, 0.8, 0.4, 0.45);
        playSound(ModSounds.STAR_COLLAPSE.get(), 2, 0.9F);
    }

    private Vec3 forward() {
        return Vec3.directionFromRotation(0, getYRot());
    }

    private void punch(ServerLevel level) {
        Vec3 fist = position().add(forward().scale(2.4)).add(0, 1.4, 0);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(fist, 3.2, 3.6, 3.2), this::enemy)) {
            if (victim.hurt(damageSources().mobAttack(this), (float) (Config.GUARDIAN_PUNCH.get() * getAttributeValue(Attributes.ATTACK_DAMAGE) / PUNCH))) {
                Vec3 push = forward().scale(-1);
                victim.knockback(0.9, push.x, push.z);
            }
        }
        level.sendParticles(ParticleTypes.CRIT, fist.x, fist.y, fist.z, 16, 0.5, 0.5, 0.5, 0.3);
        playSound(ModSounds.PRESS_SLAM.get(), 1.2F, 1.1F);
    }

    /** Com mais gente por perto, cada estilhaço procura um. */
    private void shoot(ServerLevel level, int shot, LivingEntity target) {
        List<Player> players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(20), player -> enemy(player) && hasLineOfSight(player));
        LivingEntity aim = players.size() > 1 ? players.get(shot % players.size()) : target;
        if (aim == null) {
            return;
        }
        Vec3 side = forward().yRot((float) Math.PI / 2).scale((shot - 1) * 1.1);
        Vec3 from = position().add(forward().scale(1.4)).add(side).add(0, 3.6, 0);
        Vec3 way = aim.position().add(0, aim.getBbHeight() * 0.55, 0).subtract(from);
        CrystalShard shard = new CrystalShard(this, from);
        shard.shoot(way.x, way.y, way.z, 0.95F, 3);
        level.addFreshEntity(shard);
        playSound(ModSounds.COLLECTOR_SHOT.get(), 1, 1.3F);
    }

    /** Um anel no chão mostra o alcance; depois puxa e bate. Saindo do anel, não pega. */
    private void pulse(ServerLevel level) {
        double floor = floor(level);
        if (attackAge < PULSE_HIT && attackAge % 3 == 0) {
            for (int i = 0; i < 32; i++) {
                double angle = i * Math.PI / 16 + attackAge * 0.02;
                level.sendParticles(DUST, getX() + Math.cos(angle) * PULSE_REACH, floor + 0.15, getZ() + Math.sin(angle) * PULSE_REACH, 1, 0, 0, 0, 0);
            }
        }
        if (attackAge < PULSE_HIT - 10 || attackAge > PULSE_HIT) {
            return;
        }
        boolean hit = attackAge == PULSE_HIT;
        Vec3 center = new Vec3(getX(), floor, getZ());
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(PULSE_REACH, 4, PULSE_REACH), this::enemy)) {
            Vec3 way = center.subtract(victim.position()).multiply(1, 0, 1);
            double distance = way.length();
            if (distance > PULSE_REACH) {
                continue;
            }
            if (!hit) {
                if (distance > 1.5) {
                    victim.push(way.x / distance * 0.06, 0, way.z / distance * 0.06);
                    victim.hurtMarked = true;
                }
            } else if (victim.hurt(damageSources().indirectMagic(this, this), (float) (Config.GUARDIAN_PULSE.get() * (1 - 0.5 * distance / PULSE_REACH)))) {
                victim.push(-way.x / Math.max(0.5, distance) * 0.5, 0.45, -way.z / Math.max(0.5, distance) * 0.5);
                victim.hurtMarked = true;
            }
        }
        if (hit) {
            for (int i = 0; i < 48; i++) {
                double angle = i * Math.PI / 24;
                level.sendParticles(ParticleTypes.END_ROD, getX(), floor + 0.3, getZ(), 0, Math.cos(angle), 0.05, Math.sin(angle), 0.55);
            }
            playSound(ModSounds.METEOR_IMPACT.get(), 1.2F, 1.3F);
        }
    }

    private double floor(Level level) {
        BlockPos.MutableBlockPos pos = blockPosition().mutable();
        for (int i = 0; i < 8; i++) {
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return pos.getY() + level.getBlockState(pos).getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y);
            }
            pos.move(0, -1, 0);
        }
        return getY();
    }

    boolean enemy(LivingEntity entity) {
        return entity != this && entity.isAlive() && canAttack(entity) && (entity instanceof Player || entity == getTarget());
    }

    /** Quem foge para longe do coração deixa de interessar. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return super.canAttack(target) && !(target instanceof StarGuardian)
                && (home == null || target.position().closerThan(home.getCenter(), LEASH + 6));
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return (entityData.get(AWAKE_IN) > 0 || attack() == RAGE) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    /** As peças se soltam devagar antes de sumir; só então o coração fica livre. */
    @Override
    protected void tickDeath() {
        deathTime++;
        setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            return;
        }
        if (deathTime % 5 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2.4, getZ(), 6, 0.8, 1.4, 0.8, 0.05);
        }
        if (deathTime >= DYING) {
            level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 2.4, getZ(), 4, 0.5, 1, 0.5, 0);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 2.4, getZ(), 120, 0.4, 1, 0.4, 0.5);
            playSound(ModSounds.STAR_COLLAPSE.get(), 2, 0.8F);
            remove(RemovalReason.KILLED);
            if (home != null) {
                onFallen.accept(level, home);
            }
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (player.distanceToSqr(this) <= BAR * BAR) {
            bar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bar.setName(getDisplayName());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) {
            tag.put("home", NbtUtils.writeBlockPos(home));
        }
        tag.putInt("awake_in", entityData.get(AWAKE_IN));
        tag.putBoolean("raged", raged());
        tag.putFloat("bulk", bulk);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = NbtUtils.readBlockPos(tag, "home").orElse(null);
        entityData.set(AWAKE_IN, tag.getInt("awake_in"));
        entityData.set(RAGED, tag.getBoolean("raged"));
        bulk = Math.max(1, tag.getFloat("bulk"));
        if (hasCustomName()) {
            bar.setName(getDisplayName());
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** No pacífico ele só não ataca; sumir deixaria o coração preso para sempre. */
    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean passenger) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    /** Os braços passam bastante da caixa dele. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.5, 1, 2.5);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BEACON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_BREAK;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.STAR_OUT.get();
    }
}

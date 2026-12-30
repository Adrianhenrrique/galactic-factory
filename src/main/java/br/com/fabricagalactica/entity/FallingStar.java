package br.com.fabricagalactica.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.registry.ModEntities;
import br.com.fabricagalactica.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Estrela que o Guardião puxa do céu: marca o chão, espera um pouco e cai. Não estraga nada. */
public class FallingStar extends Entity {
    /** Ticks parada no alto, com a marca no chão. */
    public static final int WAIT = 20;
    public static final float REACH = 2.1F;
    private static final double HIGH = 10;
    private static final double SPEED = 1.15;
    private static final EntityDataAccessor<Float> GROUND = SynchedEntityData.defineId(FallingStar.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Boolean> LANDED = SynchedEntityData.defineId(FallingStar.class, EntityDataSerializers.BOOLEAN);
    /** Ticks que o estouro fica na tela. */
    public static final int BURST = 12;

    private StarGuardian owner;
    private int landed;

    public FallingStar(EntityType<? extends FallingStar> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void drop(StarGuardian owner, Vec3 near) {
        Level level = owner.level();
        HitResult below = clip(owner, near.add(0, 1.5, 0), near.add(0, -7, 0));
        if (below.getType() == HitResult.Type.MISS) {
            return;
        }
        Vec3 ground = below.getLocation();
        HitResult above = clip(owner, ground.add(0, 0.5, 0), ground.add(0, HIGH, 0));
        FallingStar star = new FallingStar(ModEntities.FALLING_STAR.get(), level);
        star.owner = owner;
        star.entityData.set(GROUND, (float) ground.y);
        star.setPos(ground.x, Math.max(ground.y + 2, above.getLocation().y - 0.5), ground.z);
        level.addFreshEntity(star);
        star.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.6F + level.random.nextFloat() * 0.5F);
    }

    private static HitResult clip(Entity owner, Vec3 from, Vec3 to) {
        return owner.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(GROUND, 0F);
        builder.define(LANDED, false);
    }

    public float ground() {
        return entityData.get(GROUND);
    }

    /** De 0 a 1 durante o estouro; antes dele, -1. */
    public float burst(float partialTick) {
        return landed == 0 ? -1 : Math.min(1, (landed - 1 + partialTick) / BURST);
    }

    /** De 0 a 1 enquanto espera. */
    public float ready(float partialTick) {
        return Mth.clamp((tickCount + partialTick) / WAIT, 0, 1);
    }

    @Override
    public void tick() {
        super.tick();
        if (entityData.get(LANDED)) {
            landed++;
            if (landed > BURST && !level().isClientSide) {
                discard();
            }
            return;
        }
        if (tickCount <= WAIT) {
            return;
        }
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.END_ROD, getX(), getY() + 0.6, getZ(), random.nextGaussian() * 0.02, 0.04, random.nextGaussian() * 0.02);
            return;
        }
        double y = getY() - SPEED;
        if (y > ground()) {
            setPos(getX(), y, getZ());
            return;
        }
        land((ServerLevel) level());
    }

    private void land(ServerLevel level) {
        Vec3 at = new Vec3(getX(), ground(), getZ());
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(REACH, 2, REACH),
                entity -> owner != null && owner.enemy(entity) && entity.position().subtract(at).horizontalDistance() < REACH)) {
            victim.hurt(damageSources().indirectMagic(this, owner), Config.GUARDIAN_STAR.get().floatValue());
        }
        for (int i = 0; i < 20; i++) {
            double angle = i * Math.PI / 10;
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.2, at.z, 0, Math.cos(angle), 0.35, Math.sin(angle), 0.25);
        }
        playSound(ModSounds.METEOR_IMPACT.get(), 0.7F, 1.6F);
        setPos(at);
        entityData.set(LANDED, true);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}

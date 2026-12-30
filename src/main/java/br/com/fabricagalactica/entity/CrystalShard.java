package br.com.fabricagalactica.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Estilhaço que o Guardião atira: voa reto, some ao bater e não estraga nada. */
public class CrystalShard extends Projectile {
    private static final int LIFE = 60;

    public CrystalShard(EntityType<? extends CrystalShard> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    CrystalShard(LivingEntity owner, Vec3 from) {
        this(ModEntities.CRYSTAL_SHARD.get(), owner.level());
        setOwner(owner);
        setPos(from);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        Vec3 move = getDeltaMovement();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            hitTargetOrDeflectSelf(hit);
        }
        if (isRemoved()) {
            return;
        }
        checkInsideBlocks();
        updateRotation();
        setPos(position().add(move));
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.END_ROD, getX() - move.x * 0.5, getY() + 0.2 - move.y * 0.5, getZ() - move.z * 0.5, 0, 0, 0);
        } else if (tickCount > LIFE) {
            discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && !(target instanceof StarGuardian);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!level().isClientSide) {
            result.getEntity().hurt(damageSources().mobProjectile(this, getOwner() instanceof LivingEntity living ? living : null), Config.GUARDIAN_SHARD.get().floatValue());
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.ENCHANTED_HIT, getX(), getY() + 0.2, getZ(), 10, 0.15, 0.15, 0.15, 0.2);
            playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 1.3F);
            discard();
        }
    }
}

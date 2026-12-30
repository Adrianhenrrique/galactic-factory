package br.com.fabricagalactica.entity;

import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorPower;
import br.com.fabricagalactica.registry.ModEntities;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.tool.StarTool;
import br.com.fabricagalactica.tool.ToolFight;
import java.util.Comparator;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Flecha de luz do arco das constelações. Não se recolhe: some logo depois de acertar. */
public class LightArrow extends AbstractArrow {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(LightArrow.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SECOND = SynchedEntityData.defineId(LightArrow.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PIERCE = SynchedEntityData.defineId(LightArrow.class, EntityDataSerializers.INT);
    private static final int REST = 12;
    private static final int LIFE = 120;
    private static final double SEEK = 18;

    /** Uma das que caem na chuva: só acerta monstros, e não chama outra chuva. */
    private boolean drop;
    private boolean seeker;
    private boolean landed;

    public LightArrow(EntityType<? extends LightArrow> type, Level level) {
        super(type, level);
        pickup = Pickup.DISALLOWED;
    }

    public LightArrow(Level level, LivingEntity owner, ItemStack bow, boolean drop) {
        super(ModEntities.LIGHT_ARROW.get(), owner, level, new ItemStack(Items.ARROW), bow.copy());
        this.drop = drop;
        pickup = Pickup.DISALLOWED;
        seeker = !drop && StarTool.level(bow, ArmorModule.SEEKER) > 0;
        ArmorLook look = bow.getOrDefault(ModRegistry.LOOK.get(), ArmorLook.DEFAULT);
        entityData.set(COLOR, look.first());
        entityData.set(SECOND, look.second());
        entityData.set(PIERCE, drop ? 0 : StarTool.level(bow, ArmorModule.PIERCE));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLOR, ArmorLook.DEFAULT.first());
        builder.define(SECOND, ArmorLook.DEFAULT.second());
        builder.define(PIERCE, 0);
    }

    public int color() {
        return entityData.get(COLOR);
    }

    public int second() {
        return entityData.get(SECOND);
    }

    public boolean resting() {
        return inGround;
    }

    @Override
    public byte getPierceLevel() {
        return (byte) Math.max(super.getPierceLevel(), entityData.get(PIERCE));
    }

    @Override
    protected double getDefaultGravity() {
        return 0.02;
    }

    @Override
    protected float getWaterInertia() {
        return 0.95F;
    }

    @Override
    public void tick() {
        if (seeker && !level().isClientSide && !inGround && tickCount > 1 && tickCount < 60) {
            seek();
        }
        super.tick();
        if (!level().isClientSide && (inGroundTime > REST || tickCount > LIFE)) {
            discard();
        }
    }

    /** Curva para o monstro mais perto do rumo dela. */
    private void seek() {
        if (!(getOwner() instanceof ServerPlayer player)) {
            return;
        }
        Vec3 way = getDeltaMovement();
        double speed = way.length();
        if (speed < 0.1) {
            return;
        }
        Vec3 ahead = way.scale(1 / speed);
        level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SEEK), other -> ArmorPower.hostile(player, other)).stream()
                .filter(other -> aim(other).normalize().dot(ahead) > 0.55 && player.level() == level() && other.hasLineOfSight(this))
                .min(Comparator.comparingDouble(other -> aim(other).length() * (2 - aim(other).normalize().dot(ahead))))
                .ifPresent(target -> {
                    setDeltaMovement(ahead.lerp(aim(target).normalize(), 0.4).normalize().scale(speed));
                    hasImpulse = true;
                });
    }

    private Vec3 aim(Entity target) {
        return target.getBoundingBox().getCenter().subtract(position());
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && (!drop || !(getOwner() instanceof ServerPlayer player) || target instanceof LivingEntity living && ArmorPower.hostile(player, living));
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (drop) {
            // As da chuva chegam juntas: cada uma conta.
            hit.getEntity().invulnerableTime = 0;
        }
        super.onHitEntity(hit);
        land(hit.getEntity().position());
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        shakeTime = 0;
        land(hit.getLocation());
    }

    private void land(Vec3 at) {
        if (!landed && !drop && getOwner() instanceof ServerPlayer player && player.level() == level() && getWeaponItem() != null) {
            landed = true;
            ToolFight.landed(player, getWeaponItem(), at, color());
        }
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }
}

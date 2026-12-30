package br.com.fabricagalactica.fluid;

import br.com.fabricagalactica.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/** Plasma queima quem encosta. Nebulosa cura quem toma banho nela. */
public class CosmicLiquidBlock extends LiquidBlock {
    private final boolean hot;

    public CosmicLiquidBlock(FlowingFluid fluid, boolean hot, Properties properties) {
        super(fluid, properties);
        this.hot = hot;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || entity.getY() > pos.getY() + state.getFluidState().getHeight(level, pos)) {
            return;
        }
        if (hot) {
            if (!entity.fireImmune()) {
                entity.igniteForSeconds(8);
                entity.hurt(level.damageSources().lava(), 4);
            }
        } else if (entity instanceof LivingEntity living && level.getGameTime() % 20 == 0) {
            living.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 90, 1, true, false, true));
            if (living instanceof ServerPlayer player) {
                Quests.action(player, "nebula_bath");
            }
        }
    }
}

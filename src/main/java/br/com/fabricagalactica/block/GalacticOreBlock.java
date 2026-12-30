package br.com.fabricagalactica.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Minério do mod: brilha no escuro e solta faíscas pelos lados abertos. */
public class GalacticOreBlock extends DropExperienceBlock {
    private static final int SELDOM = 5;

    private final ParticleOptions spark;

    public GalacticOreBlock(ParticleOptions spark, int leastXp, int mostXp, Properties properties) {
        super(UniformInt.of(leastXp, mostXp), properties);
        this.spark = spark;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(SELDOM) != 0) {
            return;
        }
        Direction side = Direction.getRandom(random);
        BlockPos next = pos.relative(side);
        if (level.getBlockState(next).isSolidRender(level, next)) {
            return;
        }
        double x = pos.getX() + (side.getStepX() == 0 ? random.nextDouble() : 0.5 + side.getStepX() * 0.56);
        double y = pos.getY() + (side.getStepY() == 0 ? random.nextDouble() : 0.5 + side.getStepY() * 0.56);
        double z = pos.getZ() + (side.getStepZ() == 0 ? random.nextDouble() : 0.5 + side.getStepZ() * 0.56);
        level.addParticle(spark, x, y, z, side.getStepX() * 0.015, 0.01 + side.getStepY() * 0.01, side.getStepZ() * 0.015);
    }
}

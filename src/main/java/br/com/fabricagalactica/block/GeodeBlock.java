package br.com.fabricagalactica.block;

import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Meteorito raro com o miolo de cristal: nasce Cristal Estelar em qualquer lado livre dele. */
public class GeodeBlock extends MeteoriteBlock {
    /** Uma em cada tantas chances que o jogo dá. */
    private static final int SLOWNESS = 3;

    public GeodeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(SLOWNESS) == 0) {
            grow(level, pos, Direction.getRandom(random));
        }
    }

    /** Faz nascer ou crescer o cristal de um lado. Falso se não há mais o que crescer ali. */
    public static boolean grow(ServerLevel level, BlockPos geode, Direction side) {
        BlockPos pos = geode.relative(side);
        BlockState there = level.getBlockState(pos);
        BlockState next;
        if (there.isAir()) {
            next = ModRegistry.STAR_CRYSTAL_CLUSTER.get().defaultBlockState().setValue(CrystalClusterBlock.FACING, side);
        } else if (there.is(ModRegistry.STAR_CRYSTAL_CLUSTER.get()) && there.getValue(CrystalClusterBlock.FACING) == side && !CrystalClusterBlock.ripe(there)) {
            next = there.cycle(CrystalClusterBlock.AGE);
        } else {
            return false;
        }
        level.setBlockAndUpdate(pos, next);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6F, 0.8F + next.getValue(CrystalClusterBlock.AGE) * 0.2F);
        return true;
    }
}

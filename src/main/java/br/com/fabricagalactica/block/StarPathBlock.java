package br.com.fabricagalactica.block;

import br.com.fabricagalactica.armor.ArmorGifts;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** O chão de luz da Trilha Estelar. Aparece debaixo de quem corre e some sozinho. */
public class StarPathBlock extends HalfTransparentBlock {
    private static final MapCodec<StarPathBlock> CODEC = simpleCodec(StarPathBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 14, 0, 16, 16, 16);

    /** Posto por outro meio, também some. */
    private static final int LIFE = 200;
    private static int life = LIFE;

    public StarPathBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HalfTransparentBlock> codec() {
        return CODEC;
    }

    /** Põe um pedaço do caminho, que some em {@code ticks}. */
    public static void place(ServerLevel level, BlockPos pos, BlockState path, int ticks) {
        // O jogo só aceita uma espera por bloco: a certa tem que ser a primeira.
        life = ticks;
        level.setBlockAndUpdate(pos, path);
        life = LIFE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        level.scheduleTick(pos, this, life);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        for (Player player : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(0.3, 0, 0.3).move(0, 1, 0))) {
            if (ArmorGifts.holds(player)) {
                level.scheduleTick(pos, this, 20);
                return;
            }
        }
        level.removeBlock(pos, false);
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 2, 0.3, 0.05, 0.3, 0.02);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState other, Direction side) {
        return other.is(this) && side.getAxis().isHorizontal() || super.skipRendering(state, other, side);
    }
}

package br.com.fabricagalactica.block;

import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.sky.NightSky;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Flor Estelar: só cresce à noite, com o céu aberto. Madura, dá poeira com um clique e volta a brotar. */
public class StarBloomBlock extends BushBlock {
    public static final MapCodec<StarBloomBlock> CODEC = simpleCodec(StarBloomBlock::new);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final VoxelShape[] SHAPES = {box(5, 0, 5, 11, 4, 11), box(4, 0, 4, 12, 8, 12), box(3, 0, 3, 13, 13, 13), box(2, 0, 2, 14, 13, 14)};
    private static final int SLOWNESS = 3;

    public StarBloomBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AGE)];
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(net.minecraft.world.level.block.Blocks.FARMLAND);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModRegistry.STAR_SEED.get());
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < 3;
    }

    /** Se a luz das estrelas chega aqui agora. */
    public static boolean starlight(Level level, BlockPos pos) {
        return NightSky.isNight(level) && level.dimensionType().hasSkyLight() && level.canSeeSky(pos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(SLOWNESS) == 0 && starlight(level, pos)) {
            level.setBlock(pos, state.cycle(AGE), 2);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) < 3) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            boolean kept = false;
            for (ItemStack drop : getDrops(state, server, pos, null)) {
                // Uma semente fica no chão, para a planta continuar.
                if (!kept && drop.is(ModRegistry.STAR_SEED.get())) {
                    drop.shrink(1);
                    kept = true;
                }
                popResource(level, pos, drop);
            }
            level.setBlock(pos, state.setValue(AGE, 0), 2);
            level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.7F, 1.5F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

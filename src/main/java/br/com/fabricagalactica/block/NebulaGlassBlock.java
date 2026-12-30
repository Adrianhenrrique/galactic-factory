package br.com.fabricagalactica.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Vidro de Nebulosa. Na câmara montada, os nove vidros de cada face formam um painel só. */
public class NebulaGlassBlock extends TransparentBlock {
    public static final MapCodec<NebulaGlassBlock> CODEC = simpleCodec(NebulaGlassBlock::new);
    public static final int LOOSE = 0;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 9);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public NebulaGlassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CELL, LOOSE).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends TransparentBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CELL, FACING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return StarStructure.open(state, level, pos, player);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return StarStructure.feed(stack, state, level, pos, player, hand);
    }

    /** O vidro montado é fino e não tapa o vizinho: a face só some entre dois vidros soltos. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
        if (neighbor.is(this) && (state.getValue(CELL) != LOOSE || neighbor.getValue(CELL) != LOOSE)) {
            return false;
        }
        return super.skipRendering(state, neighbor, side);
    }

    /** {@code offset} vai do centro do cubo até o vidro; só um eixo pode estar na ponta (±2). */
    static BlockState shaped(BlockState state, BlockPos offset) {
        int dx = offset.getX();
        int dy = offset.getY();
        int dz = offset.getZ();
        if (dz == -2) {
            return shaped(state, Direction.NORTH, dx, dy);
        }
        if (dx == 2) {
            return shaped(state, Direction.EAST, dz, dy);
        }
        if (dz == 2) {
            return shaped(state, Direction.SOUTH, -dx, dy);
        }
        if (dx == -2) {
            return shaped(state, Direction.WEST, -dz, dy);
        }
        return dy == 2 ? shaped(state, Direction.UP, dx, dz) : shaped(state, Direction.DOWN, dx, -dz);
    }

    private static BlockState shaped(BlockState state, Direction face, int u, int v) {
        return state.setValue(FACING, face).setValue(CELL, (v + 1) * 3 + u + 2);
    }
}

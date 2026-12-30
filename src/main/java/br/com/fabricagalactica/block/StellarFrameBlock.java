package br.com.fabricagalactica.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Moldura Estelar. Solta é um bloco comum; na câmara montada, cada posição tem o seu modelo. */
public class StellarFrameBlock extends Block {
    public static final int LOOSE = 13;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 26);

    public StellarFrameBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CELL, LOOSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CELL);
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

    /** {@code offset} vai do centro do cubo até o bloco, de -2 a 2 em cada eixo. */
    static BlockState shaped(BlockState state, BlockPos offset) {
        // A divisão inteira dá o sinal: só as pontas (±2) contam.
        return state.setValue(CELL, (offset.getX() / 2 + 1) * 9 + (offset.getY() / 2 + 1) * 3 + offset.getZ() / 2 + 1);
    }
}

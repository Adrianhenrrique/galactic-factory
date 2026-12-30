package br.com.fabricagalactica.reactor;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Pedaço de anel. Com o reator pronto, alguns ganham uma braçadeira de ouro. */
public class ReactorRingBlock extends Block {
    public static final BooleanProperty GOLD = BooleanProperty.create("gold");

    public ReactorRingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(GOLD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GOLD);
    }
}

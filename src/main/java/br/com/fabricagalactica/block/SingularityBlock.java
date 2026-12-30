package br.com.fabricagalactica.block;

import br.com.fabricagalactica.block.entity.SingularityBlockEntity;
import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** O buraco negro preso no Observatório ou, menor e sobre uma base, a relíquia que ele entrega. */
public class SingularityBlock extends BaseEntityBlock {
    public static final MapCodec<SingularityBlock> CODEC = simpleCodec(properties -> new SingularityBlock(true, properties));
    private static final VoxelShape BASE = box(2, 0, 2, 14, 14, 14);
    private static final VoxelShape CORE = box(1, 1, 1, 15, 15, 15);
    private final boolean relic;

    public SingularityBlock(boolean relic, Properties properties) {
        super(properties);
        this.relic = relic;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    public boolean relic() {
        return relic;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return relic ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return relic ? BASE : CORE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SingularityBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? createTickerHelper(type, ModRegistry.SINGULARITY_BE.get(), (world, pos, there, be) -> be.clientTick()) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (relic) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof SingularityBlockEntity be) {
            be.touch(server);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

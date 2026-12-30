package br.com.fabricagalactica.block;

import br.com.fabricagalactica.block.entity.AntennaBlockEntity;
import br.com.fabricagalactica.block.entity.ArchiveBlockEntity;
import br.com.fabricagalactica.block.entity.EngraverBlockEntity;
import br.com.fabricagalactica.block.entity.LinkBlockEntity;
import br.com.fabricagalactica.block.entity.NetworkNodeBlockEntity;
import br.com.fabricagalactica.block.entity.PortBlockEntity;
import br.com.fabricagalactica.block.entity.TerminalBlockEntity;
import br.com.fabricagalactica.block.entity.WeaverBlockEntity;
import br.com.fabricagalactica.quest.Quests;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Os aparelhos da rede de armazenamento. Acesos quando a rede tem Arquivo e energia. */
public class DeviceBlock extends BaseEntityBlock {
    public enum Kind implements StringRepresentable {
        ARCHIVE("star_archive"),
        TERMINAL("star_terminal"),
        CRAFTING_TERMINAL("crafting_terminal"),
        ENGRAVER("pattern_engraver"),
        WEAVER("star_weaver"),
        LINK("storage_link"),
        ANTENNA("star_antenna"),
        IMPORTER("star_importer"),
        EXPORTER("star_exporter");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final MapCodec<DeviceBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Kind.CODEC.fieldOf("device").forGetter(DeviceBlock::kind), propertiesCodec()).apply(i, DeviceBlock::new));
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final Kind kind;

    public DeviceBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return switch (kind) {
            case ARCHIVE -> new ArchiveBlockEntity(pos, state);
            case TERMINAL, CRAFTING_TERMINAL -> new TerminalBlockEntity(pos, state);
            case ENGRAVER -> new EngraverBlockEntity(pos, state);
            case WEAVER -> new WeaverBlockEntity(pos, state);
            case LINK -> new LinkBlockEntity(pos, state);
            case ANTENNA -> new AntennaBlockEntity(pos, state);
            case IMPORTER, EXPORTER -> new PortBlockEntity(pos, state);
        };
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (lvl, pos, st, be) -> {
            if (be instanceof NetworkNodeBlockEntity node) {
                node.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof MenuProvider provider) {
            server.openMenu(provider, buf -> buf.writeBlockPos(pos).writeBoolean(kind == Kind.CRAFTING_TERMINAL));
            if (provider instanceof TerminalBlockEntity terminal && terminal.network().online()) {
                Quests.action(server, "network_online");
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof NetworkNodeBlockEntity node) {
            node.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return kind == Kind.ARCHIVE;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ArchiveBlockEntity archive ? archive.comparatorSignal() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}

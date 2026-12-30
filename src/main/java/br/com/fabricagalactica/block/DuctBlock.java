package br.com.fabricagalactica.block;

import br.com.fabricagalactica.block.entity.DuctBlockEntity;
import br.com.fabricagalactica.menu.DuctMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Duto de itens. Liga sozinho em baús e máquinas, e a chave escolhe o que cada ponta faz. */
public class DuctBlock extends Block implements EntityBlock {
    /** O que uma ponta faz com o bloco em que encosta. */
    public enum End implements StringRepresentable {
        /** Sem ligação. */
        NONE,
        /** Só entrega, na vez normal. É o que nasce, e também a emenda entre dois dutos. */
        NEUTRAL,
        /** Só entrega, e recebe antes das neutras. */
        INPUT,
        /** Puxa do bloco e manda para o resto da rede. */
        OUTPUT;

        private End next() {
            return this == OUTPUT ? NEUTRAL : values()[ordinal() + 1];
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Component label() {
            return Component.translatable("duct.fabrica_galactica." + getSerializedName()).withStyle(switch (this) {
                case INPUT -> ChatFormatting.AQUA;
                case OUTPUT -> ChatFormatting.LIGHT_PURPLE;
                default -> ChatFormatting.GOLD;
            });
        }
    }

    public static final MapCodec<DuctBlock> CODEC = simpleCodec(DuctBlock::new);
    public static final Map<Direction, EnumProperty<End>> ENDS = new EnumMap<>(Direction.class);

    static {
        for (Direction side : Direction.values()) {
            ENDS.put(side, EnumProperty.create(side.getSerializedName(), End.class));
        }
    }

    private static final double CORE = 4 / 16.0;
    private static final VoxelShape[] SHAPES = shapes();

    public DuctBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (EnumProperty<End> end : ENDS.values()) {
            state = state.setValue(end, End.NONE);
        }
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        ENDS.values().forEach(builder::add);
    }

    /** Uma forma para cada combinação de lados ligados. */
    private static VoxelShape[] shapes() {
        VoxelShape[] shapes = new VoxelShape[64];
        for (int mask = 0; mask < shapes.length; mask++) {
            VoxelShape shape = box(4, 4, 4, 12, 12, 12);
            for (Direction side : Direction.values()) {
                if ((mask & 1 << side.ordinal()) != 0) {
                    shape = Shapes.or(shape, box(
                            side.getStepX() < 0 ? 0 : side.getStepX() > 0 ? 12 : 4.5,
                            side.getStepY() < 0 ? 0 : side.getStepY() > 0 ? 12 : 4.5,
                            side.getStepZ() < 0 ? 0 : side.getStepZ() > 0 ? 12 : 4.5,
                            side.getStepX() > 0 ? 16 : side.getStepX() < 0 ? 4 : 11.5,
                            side.getStepY() > 0 ? 16 : side.getStepY() < 0 ? 4 : 11.5,
                            side.getStepZ() > 0 ? 16 : side.getStepZ() < 0 ? 4 : 11.5));
                }
            }
            shapes[mask] = shape.optimize();
        }
        return shapes;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction side : Direction.values()) {
            if (state.getValue(ENDS.get(side)) != End.NONE) {
                mask |= 1 << side.ordinal();
            }
        }
        return SHAPES[mask];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** Como fica uma ponta. Trocar o vizinho não apaga o que a chave escolheu. */
    private static End end(LevelAccessor level, BlockPos neighbor, Direction side, End current) {
        if (level.getBlockState(neighbor).getBlock() instanceof DuctBlock) {
            return End.NEUTRAL;
        }
        boolean connects = level instanceof Level world
                && world.getCapability(Capabilities.ItemHandler.BLOCK, neighbor, side.getOpposite()) != null;
        return !connects ? End.NONE : current == End.NONE ? End.NEUTRAL : current;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : Direction.values()) {
            state = state.setValue(ENDS.get(side), end(context.getLevel(), context.getClickedPos().relative(side), side, End.NONE));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighborState, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbor) {
        return state.setValue(ENDS.get(side), end(level, neighbor, side, state.getValue(ENDS.get(side))));
    }

    /** Se este lado encosta em um baú ou máquina, e não em outro duto. */
    private static boolean isTip(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        return state.getValue(ENDS.get(side)) != End.NONE && !(level.getBlockState(pos.relative(side)).getBlock() instanceof DuctBlock);
    }

    /** A ponta para onde o jogador aponta. Se o duto só tem uma, vale ela, mesmo mirando no meio. Nulo se não há. */
    public static Direction aimed(BlockGetter level, BlockPos pos, BlockState state, Vec3 hit, Direction face) {
        Vec3 offset = hit.subtract(Vec3.atCenterOf(pos));
        Direction side = face;
        double farthest = CORE + 0.01;
        for (Direction candidate : Direction.values()) {
            double out = offset.x * candidate.getStepX() + offset.y * candidate.getStepY() + offset.z * candidate.getStepZ();
            if (out > farthest) {
                farthest = out;
                side = candidate;
            }
        }
        if (isTip(level, pos, state, side)) {
            return side;
        }
        Direction only = null;
        for (Direction candidate : Direction.values()) {
            if (isTip(level, pos, state, candidate)) {
                if (only != null) {
                    return null;
                }
                only = candidate;
            }
        }
        return only;
    }

    /** Muda uma ponta ligada. Sem ligação não há o que mudar. */
    public static void setEnd(Level level, BlockPos pos, Direction side, End end) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DuctBlock && isTip(level, pos, state, side)) {
            level.setBlockAndUpdate(pos, state.setValue(ENDS.get(side), end));
        }
    }

    /** Com um bloco na mão, o clique constrói: dá para puxar o duto sem abrir o menu. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof BlockItem ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Abre o menu da ponta clicada. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DuctBlockEntity duct) {
            Direction side = aimed(level, pos, state, hit.getLocation(), hit.getDirection());
            if (side == null) {
                player.displayClientMessage(Component.translatable("message.fabrica_galactica.duct.no_end"), true);
            } else {
                player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new DuctMenu(id, inventory, duct, side),
                        Component.translatable("gui.fabrica_galactica.duct.title", level.getBlockState(pos.relative(side)).getBlock().getName())));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Clique da chave: neutra, entrada, saída e de volta. */
    public static void cycle(Level level, BlockPos pos, BlockState state, Vec3 hit, Direction face, Player player) {
        Direction side = aimed(level, pos, state, hit, face);
        if (side == null) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.duct.no_end"), true);
            return;
        }
        End next = state.getValue(ENDS.get(side)).next();
        setEnd(level, pos, side, next);
        player.displayClientMessage(describe(level, pos, side, next), true);
    }

    /** "Baú: SAÍDA, puxa daqui e manda para a rede". */
    public static Component describe(BlockGetter level, BlockPos pos, Direction side, End end) {
        return Component.translatable("message.fabrica_galactica.duct.end",
                level.getBlockState(pos.relative(side)).getBlock().getName(), end.label(),
                Component.translatable("duct.fabrica_galactica." + end.getSerializedName() + ".does"));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DuctBlockEntity(pos, state);
    }

    /** Só trabalha a cada tick o duto que puxa de alguém. */
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModRegistry.DUCT_BE.get()) {
            return null;
        }
        for (EnumProperty<End> end : ENDS.values()) {
            if (state.getValue(end) == End.OUTPUT) {
                return (BlockEntityTicker<T>) (BlockEntityTicker<DuctBlockEntity>) (lvl, pos, st, be) -> be.serverTick();
            }
        }
        return null;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof DuctBlockEntity be) {
            be.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(getDescriptionId() + ".desc2").withStyle(ChatFormatting.GRAY));
    }
}

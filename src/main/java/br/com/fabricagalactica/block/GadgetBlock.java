package br.com.fabricagalactica.block;

import br.com.fabricagalactica.block.entity.AcceleratorBlockEntity;
import br.com.fabricagalactica.block.entity.CondenserBlockEntity;
import br.com.fabricagalactica.block.entity.ElevatorBlockEntity;
import br.com.fabricagalactica.block.entity.GadgetBlockEntity;
import br.com.fabricagalactica.block.entity.GreenhouseBlockEntity;
import br.com.fabricagalactica.block.entity.PlasmaGeneratorBlockEntity;
import br.com.fabricagalactica.block.entity.TankBlockEntity;
import br.com.fabricagalactica.block.entity.TelescopeBlockEntity;
import br.com.fabricagalactica.block.entity.ZeroGravityBlockEntity;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** Aparelhos que não fazem receita: cada um tem a sua função, a sua tela e a sua animação. */
public class GadgetBlock extends BaseEntityBlock {
    public enum Kind implements StringRepresentable {
        TELESCOPE("telescope"),
        ACCELERATOR("crystal_accelerator"),
        GREENHOUSE("star_greenhouse"),
        ZERO_GRAVITY("zero_gravity"),
        ELEVATOR("orbital_elevator"),
        CONDENSER("cosmic_condenser"),
        PLASMA_GENERATOR("plasma_generator"),
        TANK("cosmic_tank", 64_000, 1_000),
        STELLAR_TANK("stellar_tank", 1_000_000, 4_000),
        ECLIPSE_TANK("eclipse_tank", 10_000_000, 16_000),
        GALACTIC_TANK("galactic_tank", 100_000_000, 64_000),
        SINGULARITY_TANK("singularity_tank", 1_000_000_000, 256_000),
        /** Só o Elevador coloca: não tem item. */
        DOCK("orbital_dock");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final String id;
        private final int capacity;
        private final int flow;

        Kind(String id) {
            this(id, 0, 0);
        }

        Kind(String id, int capacity, int flow) {
            this.id = id;
            this.capacity = capacity;
            this.flow = flow;
        }

        /** Quanto cabe em um tanque, em mB. Zero em tudo que não é tanque. */
        public int capacity() {
            return capacity;
        }

        /** Quanto um tanque entrega de cada vez para cada vizinho. */
        public int flow() {
            return flow;
        }

        public boolean tank() {
            return capacity > 0;
        }

        /** Os tanques, do menor para o maior. */
        public static List<Kind> tanks() {
            return Arrays.stream(values()).filter(Kind::tank).toList();
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final MapCodec<GadgetBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Kind.CODEC.fieldOf("gadget").forGetter(GadgetBlock::kind), propertiesCodec()).apply(i, GadgetBlock::new));
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final Kind kind;

    public GadgetBlock(Kind kind, Properties properties) {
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
            case TELESCOPE -> new TelescopeBlockEntity(pos, state);
            case ACCELERATOR -> new AcceleratorBlockEntity(pos, state);
            case GREENHOUSE -> new GreenhouseBlockEntity(pos, state);
            case ZERO_GRAVITY -> new ZeroGravityBlockEntity(pos, state);
            case CONDENSER -> new CondenserBlockEntity(pos, state);
            case PLASMA_GENERATOR -> new PlasmaGeneratorBlockEntity(pos, state);
            case TANK, STELLAR_TANK, ECLIPSE_TANK, GALACTIC_TANK, SINGULARITY_TANK -> new TankBlockEntity(pos, state);
            case ELEVATOR, DOCK -> new ElevatorBlockEntity(pos, state);
        };
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (lvl, pos, st, be) -> {
            if (be instanceof GadgetBlockEntity gadget) {
                gadget.serverTick();
            }
        };
    }

    /** Balde ou tanque portátil na mão: troca o líquido com o aparelho em vez de abrir a tela. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (FluidUtil.getFluidHandler(stack.copyWithCount(1)).isEmpty() || level.getCapability(Capabilities.FluidHandler.BLOCK, pos, hit.getDirection()) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection());
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof GadgetBlockEntity gadget) {
            if (kind == Kind.DOCK) {
                ((ElevatorBlockEntity) gadget).ride(server);
            } else {
                server.openMenu(gadget, pos);
                if (kind == Kind.TELESCOPE && state.getValue(LIT)) {
                    Quests.action(server, "telescope");
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof GadgetBlockEntity gadget) {
            gadget.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        SimpleFluidContent fluid = stack.get(ModRegistry.FLUID.get());
        if (fluid != null && !fluid.isEmpty()) {
            tooltip.add(Component.translatable("gui.fabrica_galactica.fluid", fluid.copy().getHoverName(), String.format("%,d", fluid.getAmount())).withStyle(ChatFormatting.AQUA));
        }
    }
}

package br.com.fabricagalactica.block;

import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.block.entity.StarFuel;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Câmara Estelar: cubo de 5x5x5 oco. Arestas de Moldura Estelar, faces de Vidro de Nebulosa ou moldura,
 * e o controlador no meio de uma das quatro faces laterais.
 */
public final class StarStructure {
    public enum Part { FRAME, WALL, AIR }

    private StarStructure() {}

    public static BlockPos center(BlockPos controller, Direction facing) {
        return controller.relative(facing.getOpposite(), 2);
    }

    /** Percorre as 124 posições, sem o próprio controlador. */
    public static void forEach(BlockPos controller, Direction facing, BiConsumer<BlockPos, Part> visitor) {
        BlockPos center = center(controller, facing);
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos pos = center.offset(x, y, z);
                    if (pos.equals(controller)) {
                        continue;
                    }
                    int outer = (Math.abs(x) == 2 ? 1 : 0) + (Math.abs(y) == 2 ? 1 : 0) + (Math.abs(z) == 2 ? 1 : 0);
                    visitor.accept(pos, outer >= 2 ? Part.FRAME : outer == 1 ? Part.WALL : Part.AIR);
                }
            }
        }
    }

    public static boolean matches(BlockState state, Part part) {
        return switch (part) {
            case FRAME -> state.is(ModRegistry.STELLAR_FRAME.get());
            case WALL -> state.is(ModRegistry.NEBULA_GLASS.get()) || state.is(ModRegistry.STELLAR_FRAME.get());
            case AIR -> state.isAir();
        };
    }

    /** Falta moldura, falta vidro, bloco errado no lugar. Nulo se parte da estrutura está em chunk descarregado. */
    public static int[] countWrong(Level level, BlockPos controller, Direction facing) {
        BlockPos center = center(controller, facing);
        // O cubo é menor que um chunk: os quatro cantos dizem tudo.
        if (!isLoaded(level, center.offset(-2, 0, -2)) || !isLoaded(level, center.offset(-2, 0, 2))
                || !isLoaded(level, center.offset(2, 0, -2)) || !isLoaded(level, center.offset(2, 0, 2))) {
            return null;
        }
        int[] wrong = new int[3];
        forEach(controller, facing, (pos, part) -> {
            BlockState state = level.getBlockState(pos);
            if (!matches(state, part)) {
                wrong[!state.isAir() ? 2 : part == Part.FRAME ? 0 : 1]++;
            }
        });
        return wrong;
    }

    /** Nunca carrega nem espera o chunk. */
    static boolean isLoaded(Level level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ())) != null;
    }

    /** Põe as partes desta câmara na aparência de montada ou de solta. Só mexe no que está diferente. */
    public static void settle(ServerLevel level, StarChamberBlockEntity chamber, Direction facing, boolean formed) {
        BlockPos center = center(chamber.getBlockPos(), facing);
        List<BlockPos> different = new ArrayList<>();
        forEach(chamber.getBlockPos(), facing, (pos, part) -> {
            if (part == Part.AIR) {
                return;
            }
            if (!isLoaded(level, pos)) {
                if (!formed) {
                    LooseParts.get(level).add(pos);
                }
                return;
            }
            BlockState state = level.getBlockState(pos);
            if (state != (formed ? shaped(state, pos.subtract(center)) : loose(state))) {
                different.add(pos);
            }
        });
        if (different.isEmpty()) {
            return;
        }
        List<StarChamberBlockEntity> chambers = formedAround(level, center, chamber);
        if (formed) {
            chambers.add(chamber);
        }
        different.forEach(pos -> settle(level, pos, chambers));
    }

    /** Acerta um bloco só, sem saber de qual câmara ele era. */
    static void settle(ServerLevel level, BlockPos pos) {
        settle(level, pos, formedAround(level, pos, null));
    }

    /** Bloco de duas câmaras: se a aparência já serve a uma delas, fica, senão as duas brigariam por ele. */
    private static void settle(ServerLevel level, BlockPos pos, List<StarChamberBlockEntity> chambers) {
        BlockState state = level.getBlockState(pos);
        BlockState wanted = loose(state);
        for (StarChamberBlockEntity chamber : chambers) {
            BlockState shaped = shaped(state, pos.subtract(center(chamber.getBlockPos(), chamber.facing())));
            if (shaped == state && state != loose(state)) {
                return;
            }
            if (wanted == loose(state)) {
                wanted = shaped;
            }
        }
        if (wanted != state) {
            boolean linked = isPart(state) != isPart(wanted);
            level.setBlock(pos, wanted, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (linked) {
                relink(level, pos, wanted);
            }
        }
    }

    /** Câmaras montadas, em chunks carregados, que podem ter um bloco em comum com o cubo deste centro. */
    private static List<StarChamberBlockEntity> formedAround(ServerLevel level, BlockPos center, StarChamberBlockEntity except) {
        List<StarChamberBlockEntity> found = new ArrayList<>();
        // 2 até a borda deste cubo, 2 até o centro do outro e 2 até o controlador dele.
        for (int x = SectionPos.blockToSectionCoord(center.getX() - 6); x <= SectionPos.blockToSectionCoord(center.getX() + 6); x++) {
            for (int z = SectionPos.blockToSectionCoord(center.getZ() - 6); z <= SectionPos.blockToSectionCoord(center.getZ() + 6); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof StarChamberBlockEntity chamber && chamber != except && chamber.isFormed() && !chamber.isRemoved()) {
                        found.add(chamber);
                    }
                }
            }
        }
        return found;
    }

    /** Bloco de cada posição, de -2 a 2 a partir do centro, com o controlador ao norte. Para o desenho do livro. */
    public static BlockState preview(int x, int y, int z, boolean formed) {
        int outer = (Math.abs(x) == 2 ? 1 : 0) + (Math.abs(y) == 2 ? 1 : 0) + (Math.abs(z) == 2 ? 1 : 0);
        if (outer == 0) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        if (x == 0 && y == 0 && z == -2) {
            return ModRegistry.STAR_CHAMBER.get().defaultBlockState().setValue(StarChamberBlock.FORMED, formed).setValue(StarChamberBlock.LIT, formed);
        }
        BlockState state = (outer >= 2 ? ModRegistry.STELLAR_FRAME.get() : ModRegistry.NEBULA_GLASS.get()).defaultBlockState();
        return formed ? shaped(state, new BlockPos(x, y, z)) : state;
    }

    private static BlockState loose(BlockState state) {
        return state.getBlock() instanceof StellarFrameBlock || state.getBlock() instanceof NebulaGlassBlock
                ? state.getBlock().defaultBlockState() : state;
    }

    /** A câmara montada da qual este bloco faz parte. Nulo se está solto, ou no cliente. */
    public static StarChamberBlockEntity chamberOf(Level level, BlockPos pos, BlockState state) {
        if (!isPart(state) || !(level instanceof ServerLevel server)) {
            return null;
        }
        for (StarChamberBlockEntity chamber : formedAround(server, pos, null)) {
            BlockPos offset = pos.subtract(center(chamber.getBlockPos(), chamber.facing()));
            if (!chamber.isReleased() && Math.abs(offset.getX()) <= 2 && Math.abs(offset.getY()) <= 2 && Math.abs(offset.getZ()) <= 2) {
                return chamber;
            }
        }
        return null;
    }

    /** Se este bloco está com a aparência de câmara montada. */
    public static boolean isPart(BlockState state) {
        return state != loose(state);
    }

    /** Clique em qualquer parte da câmara montada vale como clique no controlador. */
    static InteractionResult open(BlockState state, Level level, BlockPos pos, Player player) {
        if (!isPart(state)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            StarChamberBlockEntity chamber = chamberOf(level, pos, state);
            if (chamber == null) {
                return InteractionResult.PASS;
            }
            player.openMenu(chamber);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static ItemInteractionResult feed(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (!isPart(state) || StarFuel.mass(stack) == 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        StarChamberBlockEntity chamber = chamberOf(level, pos, state);
        if (chamber != null) {
            player.setItemInHand(hand, chamber.insertFuel(stack));
            player.displayClientMessage(chamber.describe(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Quem guardou a ligação com um bloco da casca precisa perguntar de novo. */
    public static void forgetLinks(ServerLevel level, BlockPos controller, Direction facing) {
        forEach(controller, facing, (pos, part) -> {
            if (part != Part.AIR) {
                level.invalidateCapabilities(pos);
            }
        });
    }

    /** O bloco passou a ser, ou deixou de ser, parte da máquina: avisa os canos e cabos encostados. */
    private static void relink(ServerLevel level, BlockPos pos, BlockState state) {
        level.invalidateCapabilities(pos);
        for (Direction side : Direction.values()) {
            BlockPos neighbor = pos.relative(side);
            if (!isLoaded(level, neighbor)) {
                continue;
            }
            BlockState current = level.getBlockState(neighbor);
            if (current.getBlock() instanceof CableBlock || current.getBlock() instanceof DuctBlock) {
                level.setBlockAndUpdate(neighbor, current.updateShape(side.getOpposite(), state, level, neighbor, pos));
            } else if (!(current.getBlock() instanceof StellarFrameBlock) && !(current.getBlock() instanceof NebulaGlassBlock)) {
                level.neighborChanged(neighbor, state.getBlock(), pos);
            }
        }
    }

    /** Aparência na câmara montada; solta se a posição não é da casca do cubo. */
    private static BlockState shaped(BlockState state, BlockPos offset) {
        int x = Math.abs(offset.getX());
        int y = Math.abs(offset.getY());
        int z = Math.abs(offset.getZ());
        int outer = (x == 2 ? 1 : 0) + (y == 2 ? 1 : 0) + (z == 2 ? 1 : 0);
        if (x <= 2 && y <= 2 && z <= 2 && outer > 0) {
            if (state.getBlock() instanceof StellarFrameBlock) {
                return StellarFrameBlock.shaped(state, offset);
            }
            if (state.getBlock() instanceof NebulaGlassBlock && outer == 1) {
                return NebulaGlassBlock.shaped(state, offset);
            }
        }
        return loose(state);
    }
}

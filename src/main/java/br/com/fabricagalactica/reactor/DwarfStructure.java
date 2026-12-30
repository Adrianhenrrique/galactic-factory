package br.com.fabricagalactica.reactor;

import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Reator de Estrela Anã: três anéis de raio 7 em volta de uma estrela, quatro pilares e o piso.
 * As medidas saem do centro da estrela. Só o controlador muda de lado: o resto é igual nos quatro.
 */
public final class DwarfStructure {
    public enum Part {
        RING, JOINT, PILLAR, PORT, PLATING, LAMP, CRYSTAL, AIR;

        /** Nulo para o espaço da estrela. */
        public Block block() {
            return switch (this) {
                case RING -> ModRegistry.REACTOR_RING.get();
                case JOINT -> ModRegistry.REACTOR_JOINT.get();
                case PILLAR -> ModRegistry.REACTOR_PILLAR.get();
                case PORT -> ModRegistry.REACTOR_PORT.get();
                case PLATING -> ModRegistry.REACTOR_PLATING.get();
                case LAMP -> ModRegistry.STAR_LAMP.get();
                case CRYSTAL -> ModRegistry.REACTOR_CRYSTAL.get();
                case AIR -> null;
            };
        }
    }

    public record Cell(BlockPos offset, Part part) {
        public boolean matches(BlockState state) {
            return part == Part.AIR ? state.isAir() || state.is(net.minecraft.world.level.block.Blocks.LIGHT) : state.is(part.block());
        }

        /** O bloco certo já virado para o lado certo. */
        public BlockState state() {
            BlockState state = part.block().defaultBlockState();
            return switch (part) {
                case CRYSTAL -> state.setValue(HorizontalDirectionalBlock.FACING, Direction.getNearest(offset.getX(), 0, offset.getZ()));
                case RING -> state.setValue(ReactorRingBlock.GOLD, gold(offset));
                default -> state;
            };
        }
    }

    public static final int RADIUS = 7;
    /** Do centro da estrela até o controlador. */
    public static final int AWAY = 6;
    public static final int DOWN = 6;
    public static final int LAYERS = 2 * RADIUS + 1;
    /** Espaço da estrela, que precisa ficar vazio. */
    private static final double CORE = 3.5;

    /** Tudo menos o controlador, de baixo para cima. */
    public static final List<Cell> CELLS = cells();
    /** As quatro portas, por onde entram e saem energia, combustível e líquido. */
    public static final List<BlockPos> PORTS = CELLS.stream().filter(cell -> cell.part() == Part.PORT).map(Cell::offset).toList();

    private DwarfStructure() {}

    private static List<Cell> cells() {
        List<Cell> all = new ArrayList<>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int y = -RADIUS; y <= RADIUS; y++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    Part part = partAt(x, y, z);
                    if (part != null) {
                        all.add(new Cell(new BlockPos(x, y, z), part));
                    }
                }
            }
        }
        all.sort(Comparator.<Cell>comparingInt(cell -> cell.offset().getY()).thenComparingInt(cell -> cell.offset().distManhattan(BlockPos.ZERO)));
        return List.copyOf(all);
    }

    private static Part partAt(int x, int y, int z) {
        int ax = Math.abs(x);
        int ay = Math.abs(y);
        int az = Math.abs(z);
        if (ax + ay + az == RADIUS && Math.max(ax, Math.max(ay, az)) == RADIUS || y == 0 && ax == 5 && az == 5) {
            return Part.JOINT;
        }
        if (y == 0 && ring(x, z) || z == 0 && ring(x, y) || x == 0 && ring(y, z)) {
            return Part.RING;
        }
        if (ax == 5 && az == 5 && y < 0 && y > -RADIUS) {
            return y == -6 ? Part.PORT : Part.PILLAR;
        }
        if (y == 6 && (ax == 6 && z == 0 || x == 0 && az == 6)) {
            return Part.CRYSTAL;
        }
        if (y == -RADIUS && Math.sqrt(x * x + z * z) <= 7.4) {
            return ax == 3 && az == 3 ? Part.LAMP : Part.PLATING;
        }
        return Math.sqrt(x * x + y * y + z * z) < CORE ? Part.AIR : null;
    }

    /** As braçadeiras ficam entre um traço de luz e outro. */
    private static boolean gold(BlockPos offset) {
        int x = Math.abs(offset.getX());
        int y = Math.abs(offset.getY());
        int z = Math.abs(offset.getZ());
        return x + y + z == 9 && Math.max(x, Math.max(y, z)) == 6;
    }

    public static boolean ring(int a, int b) {
        return Math.abs(Math.sqrt(a * a + b * b) - RADIUS) < 0.5;
    }

    public static BlockPos center(BlockPos controller, Direction facing) {
        return controller.relative(facing.getOpposite(), AWAY).above(DOWN);
    }

    public static BlockPos controller(BlockPos center, Direction facing) {
        return center.relative(facing, AWAY).below(DOWN);
    }

    /** Quantos faltam de cada parte e, no lugar do vazio, quantos blocos estão sobrando. Nulo se há parte em chunk descarregado. */
    public static int[] countWrong(Level level, BlockPos center) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                // Os nove pontos ficam a menos de um chunk um do outro.
                if (level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(center.getX() + x * RADIUS),
                        SectionPos.blockToSectionCoord(center.getZ() + z * RADIUS)) == null) {
                    return null;
                }
            }
        }
        int[] wrong = new int[Part.values().length];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (Cell cell : CELLS) {
            BlockState state = level.getBlockState(pos.setWithOffset(center, cell.offset()));
            if (!cell.matches(state)) {
                wrong[cell.part() != Part.AIR && !state.canBeReplaced() ? Part.AIR.ordinal() : cell.part().ordinal()]++;
            }
        }
        return wrong;
    }

    public static int count(Part part) {
        return (int) CELLS.stream().filter(cell -> cell.part() == part).count();
    }
}

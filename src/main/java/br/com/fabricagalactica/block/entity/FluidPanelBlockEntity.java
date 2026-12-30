package br.com.fabricagalactica.block.entity;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Aparelho com um tanque. Os três primeiros números da tela são o líquido e a quantidade. */
public abstract class FluidPanelBlockEntity extends PanelBlockEntity {
    private static final int SYNC = 5;
    /** Alturas diferentes que o desenho mostra. */
    private static final int LEVELS = 86;

    protected final FluidTank tank;
    private FluidStack shown = FluidStack.EMPTY;
    private int shownLevel = -1;

    protected FluidPanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int energy, int receive, int extract, int capacity, Predicate<FluidStack> accepts) {
        super(type, pos, state, energy, receive, extract);
        tank = new FluidTank(capacity, accepts) {
            @Override
            protected void onContentsChanged() {
                markUnsaved();
            }
        };
    }

    public FluidTank tank() {
        return tank;
    }

    /** Conta para o cliente o que há no tanque, só quando a diferença daria para ver. */
    protected void syncFluid() {
        if (level.getGameTime() % SYNC != 0) {
            return;
        }
        int now = (int) Math.ceilDiv((long) tank.getFluidAmount() * LEVELS, tank.getCapacity());
        if (now != shownLevel || !FluidStack.isSameFluidSameComponents(shown, tank.getFluid())) {
            shownLevel = now;
            shown = tank.getFluid().copy();
            sync();
        }
    }

    @Override
    public int value(int index) {
        return switch (index) {
            case 0 -> BuiltInRegistries.FLUID.getId(tank.getFluid().getFluid());
            case 1 -> tank.getFluidAmount() & 0xFFFF;
            case 2 -> tank.getFluidAmount() >>> 16;
            default -> 0;
        };
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
    }
}

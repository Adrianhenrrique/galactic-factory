package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.fluid.FluidFlow;
import br.com.fabricagalactica.menu.PanelMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Tanque de qualquer tamanho. Guarda um líquido, de qualquer mod, e leva junto quando é recolhido. */
public class TankBlockEntity extends FluidPanelBlockEntity {
    public static final int BUTTON_OUTPUT = 0;
    public static final int BUTTON_EMPTY = 1;

    private final FluidFlow.Neighbors neighbors = new FluidFlow.Neighbors();

    /** Entrega sozinho para o que está encostado. */
    private boolean output;

    public TankBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.TANK_BE.get(), pos, state, 0, 0, 0, kind(state).capacity(), stack -> true);
    }

    private static GadgetBlock.Kind kind(BlockState state) {
        return state.getBlock() instanceof GadgetBlock gadget && gadget.kind().tank() ? gadget.kind() : GadgetBlock.Kind.TANK;
    }

    @Override
    public void serverTick() {
        if (output && level.getGameTime() % 5 == 0) {
            neighbors.push((ServerLevel) level, worldPosition, tank, kind(getBlockState()).flow());
        }
        syncFluid();
    }

    @Override
    public int value(int index) {
        return index == 3 ? output ? 1 : 0 : super.value(index);
    }

    @Override
    public boolean press(ServerPlayer player, int button) {
        if (button == BUTTON_OUTPUT) {
            output = !output;
        } else if (button == BUTTON_EMPTY && !tank.isEmpty()) {
            tank.drain(tank.getCapacity(), FluidTank.FluidAction.EXECUTE);
        } else {
            return false;
        }
        setChanged();
        return true;
    }

    @Override
    protected MenuType<PanelMenu> menu() {
        return ModRegistry.TANK_MENU.get();
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        tank.setFluid(input.getOrDefault(ModRegistry.FLUID.get(), SimpleFluidContent.EMPTY).copy());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tank.isEmpty()) {
            components.set(ModRegistry.FLUID.get(), SimpleFluidContent.copyOf(tank.getFluid()));
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("tank");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("output", output);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        output = tag.getBoolean("output");
    }
}

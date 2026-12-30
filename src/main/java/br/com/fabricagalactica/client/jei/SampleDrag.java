package br.com.fabricagalactica.client.jei;

import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.menu.Samples;
import br.com.fabricagalactica.net.Packets;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Arrastar um item ou líquido da lista do JEI para uma casa de amostra. */
class SampleDrag<T extends AbstractContainerScreen<?>> implements IGhostIngredientHandler<T> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(T screen, ITypedIngredient<I> ingredient, boolean doStart) {
        ItemStack stack = ingredient.getIngredient() instanceof ItemStack item ? item.copy()
                : ingredient.getIngredient() instanceof FluidStack fluid && !fluid.isEmpty() ? LiquidItem.units(fluid, 1000) : ItemStack.EMPTY;
        List<Target<I>> targets = new ArrayList<>();
        if (stack.isEmpty() || !(screen.getMenu() instanceof Samples.Holder holder)) {
            return targets;
        }
        for (Slot slot : screen.getMenu().slots) {
            if (holder.isSample(slot.index)) {
                Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
                targets.add(new Target<>() {
                    @Override
                    public Rect2i getArea() {
                        return area;
                    }

                    @Override
                    public void accept(I dropped) {
                        PacketDistributor.sendToServer(new Packets.Sample(screen.getMenu().containerId, slot.index, stack));
                    }
                });
            }
        }
        return targets;
    }

    @Override
    public void onComplete() {}
}

package br.com.fabricagalactica.item;

import br.com.fabricagalactica.registry.ModRegistry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

/**
 * Líquido do jeito que a rede de armazenamento enxerga: um "item" por líquido, em que cada unidade vale 1 mB. Assim terminal, padrões,
 * pedidos e prioridades servem para os dois. O jogador só segura um destes se quebrarem um Arquivo com um pedido pela metade: aí a
 * quantidade toda vai nos dados de um só, e guardar no terminal ou despejar em um tanque devolve o líquido.
 */
public class LiquidItem extends Item {
    public LiquidItem(Properties properties) {
        super(properties);
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof LiquidItem;
    }

    /** {@code count} unidades de 1 mB. */
    public static ItemStack units(FluidStack fluid, long count) {
        ItemStack stack = pack(fluid.copyWithAmount(1));
        stack.setCount((int) Math.min(count, Integer.MAX_VALUE));
        return stack;
    }

    /** Tudo em um item só, que pode existir fora da rede. */
    public static ItemStack pack(FluidStack fluid) {
        if (fluid.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(ModRegistry.LIQUID.get());
        stack.set(ModRegistry.FLUID.get(), SimpleFluidContent.copyOf(fluid));
        return stack;
    }

    /** O líquido e a quantidade, venha como vier. */
    public static FluidStack fluid(ItemStack stack) {
        FluidStack fluid = stack.getOrDefault(ModRegistry.FLUID.get(), SimpleFluidContent.EMPTY).copy();
        return fluid.isEmpty() ? fluid : fluid.copyWithAmount((int) Math.min((long) fluid.getAmount() * stack.getCount(), Integer.MAX_VALUE));
    }

    @Override
    public Component getName(ItemStack stack) {
        FluidStack fluid = fluid(stack);
        return fluid.isEmpty() ? super.getName(stack) : fluid.getHoverName();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int amount = fluid(stack).getAmount();
        if (amount > 1) {
            tooltip.add(Component.literal(String.format("%,d mB", amount)).withStyle(ChatFormatting.AQUA));
        }
    }

    /** Só sai. Vazio, some. */
    public static class Handler extends FluidHandlerItemStack.Consumable {
        public Handler(ItemStack stack) {
            super(ModRegistry.FLUID, stack, Integer.MAX_VALUE);
        }

        @Override
        public boolean canFillFluidType(FluidStack fluid) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }
    }
}

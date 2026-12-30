package br.com.fabricagalactica.recipe;

import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** Receita comum em que o líquido dos tanques usados passa para o tanque novo. */
public class TankRecipe extends ShapedRecipe {
    public TankRecipe(ShapedRecipe base) {
        super(base.getGroup(), base.category(), base.pattern, base.getResultItem(RegistryAccess.EMPTY), base.showNotification());
    }

    /** O que há em todos os tanques juntos, ou nulo se são líquidos diferentes. */
    private static FluidStack inside(CraftingInput input) {
        FluidStack all = FluidStack.EMPTY;
        for (ItemStack stack : input.items()) {
            FluidStack fluid = stack.getOrDefault(ModRegistry.FLUID.get(), SimpleFluidContent.EMPTY).copy();
            if (fluid.isEmpty()) {
                continue;
            }
            if (all.isEmpty()) {
                all = fluid;
            } else if (FluidStack.isSameFluidSameComponents(all, fluid)) {
                all.grow(fluid.getAmount());
            } else {
                return null;
            }
        }
        return all;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return super.matches(input, level) && inside(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack made = super.assemble(input, registries);
        FluidStack fluid = inside(input);
        if (fluid != null && !fluid.isEmpty()) {
            made.set(ModRegistry.FLUID.get(), SimpleFluidContent.copyOf(fluid));
        }
        return made;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRegistry.TANK_SERIALIZER.get();
    }

    public static class Serializer implements RecipeSerializer<TankRecipe> {
        private static final MapCodec<TankRecipe> CODEC = ShapedRecipe.Serializer.CODEC.xmap(TankRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, TankRecipe> STREAM = ShapedRecipe.Serializer.STREAM_CODEC.map(TankRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<TankRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, TankRecipe> streamCodec() {
            return STREAM;
        }
    }
}

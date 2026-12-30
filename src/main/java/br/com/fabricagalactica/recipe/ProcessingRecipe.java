package br.com.fabricagalactica.recipe;

import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/**
 * Receita de qualquer máquina do mod. A posição do ingrediente na lista é o slot em que ele entra,
 * o que impede um cano de entupir a máquina com um ingrediente só.
 */
public record ProcessingRecipe(MachineType machine, List<SizedIngredient> ingredients, ItemStack result,
                               int time, int energyPerTick) implements Recipe<MachineInput> {

    public static Optional<RecipeHolder<ProcessingRecipe>> find(Level level, MachineInput input) {
        return level.getRecipeManager().getRecipeFor(ModRegistry.PROCESSING.get(), input, level);
    }

    public static boolean isValidInput(Level level, MachineType machine, int slot, ItemStack stack) {
        if (slot >= machine.inputs()) {
            return false;
        }
        for (RecipeHolder<ProcessingRecipe> holder : level.getRecipeManager().getAllRecipesFor(ModRegistry.PROCESSING.get())) {
            ProcessingRecipe recipe = holder.value();
            if (recipe.machine == machine && slot < recipe.ingredients.size()
                    && recipe.ingredients.get(slot).ingredient().test(stack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Regra para canos e funis: o item só entra se alguma receita aceitar ele junto com o que já está na máquina.
     * Sem isso, dois ingredientes de receitas diferentes poderiam travar o Montador.
     */
    public static boolean fitsWith(Level level, MachineInput input, int slot, ItemStack stack) {
        for (RecipeHolder<ProcessingRecipe> holder : level.getRecipeManager().getAllRecipesFor(ModRegistry.PROCESSING.get())) {
            if (holder.value().accepts(input, slot, stack)) {
                return true;
            }
        }
        return false;
    }

    private boolean accepts(MachineInput input, int slot, ItemStack stack) {
        if (input.machine() != machine || slot >= ingredients.size()) {
            return false;
        }
        for (int i = 0; i < input.size(); i++) {
            ItemStack present = i == slot ? stack : input.getItem(i);
            if (!present.isEmpty() && (i >= ingredients.size() || !ingredients.get(i).ingredient().test(present))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean matches(MachineInput input, Level level) {
        if (input.machine() != machine || ingredients.size() > input.size()) {
            return false;
        }
        for (int slot = 0; slot < ingredients.size(); slot++) {
            if (!ingredients.get(slot).test(input.getItem(slot))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(MachineInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    /** Fora do livro de receitas da bancada. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRegistry.MACHINE_SERIALIZERS.get(machine).get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRegistry.PROCESSING.get();
    }

    public static class Serializer implements RecipeSerializer<ProcessingRecipe> {
        public static final int DEFAULT_TIME = 100;
        public static final int DEFAULT_ENERGY = 30;

        private static final MapCodec<ProcessingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                MachineType.CODEC.fieldOf("machine").forGetter(ProcessingRecipe::machine),
                SizedIngredient.FLAT_CODEC.listOf(0, MachineType.MAX_INPUTS).fieldOf("ingredients").forGetter(ProcessingRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(ProcessingRecipe::result),
                ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(ProcessingRecipe::time),
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("energy_per_tick").forGetter(ProcessingRecipe::energyPerTick)
        ).apply(i, ProcessingRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, ProcessingRecipe> STREAM_CODEC = StreamCodec.composite(
                NeoForgeStreamCodecs.enumCodec(MachineType.class), ProcessingRecipe::machine,
                SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), ProcessingRecipe::ingredients,
                ItemStack.STREAM_CODEC, ProcessingRecipe::result,
                ByteBufCodecs.VAR_INT, ProcessingRecipe::time,
                ByteBufCodecs.VAR_INT, ProcessingRecipe::energyPerTick,
                ProcessingRecipe::new);

        private final MapCodec<ProcessingRecipe> codec;

        /** Tipo genérico, com a máquina escrita na receita. */
        public Serializer() {
            codec = CODEC;
        }

        /**
         * Tipo de uma máquina só, como "fabrica_galactica:meteor_crusher". Tempo e energia são opcionais, o que deixa
         * mais curto escrever receitas em datapack e no KubeJS.
         */
        public Serializer(MachineType machine) {
            codec = RecordCodecBuilder.mapCodec(i -> i.group(
                    SizedIngredient.FLAT_CODEC.listOf(0, machine.inputs()).optionalFieldOf("ingredients", List.of()).forGetter(ProcessingRecipe::ingredients),
                    ItemStack.STRICT_CODEC.fieldOf("result").forGetter(ProcessingRecipe::result),
                    ExtraCodecs.POSITIVE_INT.optionalFieldOf("time", DEFAULT_TIME).forGetter(ProcessingRecipe::time),
                    ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("energy_per_tick", DEFAULT_ENERGY).forGetter(ProcessingRecipe::energyPerTick)
            ).apply(i, (ingredients, result, time, energy) -> new ProcessingRecipe(machine, ingredients, result, time, energy)));
        }

        @Override
        public MapCodec<ProcessingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ProcessingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}

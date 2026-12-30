package br.com.fabricagalactica.storage;

import br.com.fabricagalactica.registry.ModRegistry;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * O que um Padrão Estelar ensina. {@code machine}: os ingredientes vão para uma máquina encostada no Tecelão, e os produtos
 * voltam dela; senão é uma receita de bancada, e {@code grid} tem as nove casas. {@code loose}: só o tipo do item importa, nos
 * ingredientes e nos produtos, seja qual for o encantamento, o gasto ou outro dado.
 */
public record PatternData(boolean machine, List<ItemStack> grid, List<ItemStack> outputs, boolean loose) {
    public static final int GRID = 9;
    public static final int OUTPUTS = 3;
    /** Uma volta com ingredientes de dados diferentes separa o que no desenho era uma pilha só. */
    static final int MOST_PARTS = 64;

    /** Pilhas do jogo param em 99, e uma receita pode pedir milhares de mB. */
    public static final Codec<ItemStack> STACK = Codec.either(ItemStack.OPTIONAL_CODEC, RecordCodecBuilder.<ItemStack>create(i -> i.group(
            ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(stack -> stack.copyWithCount(1)),
            ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(ItemStack::getCount)
    ).apply(i, ItemStack::copyWithCount))).xmap(Either::unwrap, stack -> stack.getCount() > Item.ABSOLUTE_MAX_STACK_SIZE ? Either.right(stack) : Either.left(stack));

    public static final Codec<PatternData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("machine").forGetter(PatternData::machine),
            STACK.listOf(0, MOST_PARTS).fieldOf("grid").forGetter(PatternData::grid),
            STACK.listOf(1, OUTPUTS).fieldOf("outputs").forGetter(PatternData::outputs),
            Codec.BOOL.optionalFieldOf("loose", false).forGetter(PatternData::loose)
    ).apply(i, PatternData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PatternData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PatternData::machine,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(GRID)), PatternData::grid,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(OUTPUTS)), PatternData::outputs,
            ByteBufCodecs.BOOL, PatternData::loose,
            PatternData::new);

    public PatternData(boolean machine, List<ItemStack> grid, List<ItemStack> outputs) {
        this(machine, grid, outputs, false);
    }

    /** Nulo se a pilha não for um padrão gravado. */
    public static PatternData of(ItemStack stack) {
        return stack.get(ModRegistry.PATTERN.get());
    }

    /** Ingredientes somados por tipo, para fazer uma vez. */
    public Object2LongMap<ItemKey> inputs() {
        return sum(grid);
    }

    public Object2LongMap<ItemKey> products() {
        return sum(outputs);
    }

    /** A mesma receita com outros ingredientes, por exemplo bétula no lugar de carvalho. */
    PatternData with(Map<ItemKey, ItemKey> swaps) {
        return new PatternData(machine, grid.stream().map(stack -> {
            ItemKey other = stack.isEmpty() ? null : swaps.get(ItemKey.of(stack));
            return other == null ? stack : other.toStack(stack.getCount());
        }).toList(), outputs, loose);
    }

    /** A mesma receita com estas pilhas no lugar dos ingredientes. */
    PatternData with(List<ItemStack> parts) {
        return new PatternData(machine, parts, outputs, loose);
    }

    /** Mesmo desenho e mesmo produto, seja qual for o ingrediente. */
    boolean similar(PatternData other) {
        if (machine && loose && other.machine && other.loose) {
            return ItemStack.listMatches(outputs, other.outputs) && kinds().equals(other.kinds());
        }
        if (machine || other.machine || loose != other.loose || grid.size() != other.grid.size() || !ItemStack.listMatches(outputs, other.outputs)) {
            return false;
        }
        for (int i = 0; i < grid.size(); i++) {
            if (grid.get(i).isEmpty() != other.grid.get(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Os ingredientes somados só pelo tipo do item. */
    private Object2LongMap<Object> kinds() {
        Object2LongOpenHashMap<Object> kinds = new Object2LongOpenHashMap<>();
        grid.stream().filter(stack -> !stack.isEmpty()).forEach(stack -> kinds.addTo(ItemKey.of(stack).kind(), stack.getCount()));
        return kinds;
    }

    static Object2LongMap<ItemKey> sum(List<ItemStack> stacks) {
        Object2LongOpenHashMap<ItemKey> items = new Object2LongOpenHashMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                items.addTo(ItemKey.of(stack), stack.getCount());
            }
        }
        return items;
    }

    public static RecipeHolder<CraftingRecipe> recipe(Level level, List<ItemStack> grid) {
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, grid), level).orElse(null);
    }

    /** Tudo o que uma volta devolve: produto e sobras, como baldes. Vazio se a receita não existe mais. */
    public List<ItemStack> craft(Level level) {
        return machine ? outputs : craft(level, recipe(level, grid));
    }

    /** Com a receita já achada, que é a parte demorada. */
    List<ItemStack> craft(Level level, RecipeHolder<CraftingRecipe> holder) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        ItemStack result = holder == null || !holder.value().matches(input, level) ? ItemStack.EMPTY : holder.value().assemble(input, level.registryAccess());
        if (result.isEmpty() || !(loose ? result.is(outputs.getFirst().getItem()) : ItemStack.isSameItemSameComponents(result, outputs.getFirst()))) {
            return List.of();
        }
        List<ItemStack> all = new ArrayList<>();
        all.add(result);
        for (ItemStack left : holder.value().getRemainingItems(input)) {
            if (!left.isEmpty()) {
                all.add(left.copy());
            }
        }
        return all;
    }

    // Pilhas não se comparam pelo conteúdo, e componentes precisam disso para empilhar e sincronizar.
    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PatternData data && data.machine == machine && data.loose == loose
                && ItemStack.listMatches(grid, data.grid) && ItemStack.listMatches(outputs, data.outputs);
    }

    @Override
    public int hashCode() {
        return (ItemStack.hashStackList(grid) * 31 + ItemStack.hashStackList(outputs)) * 31 + (machine ? 2 : 0) + (loose ? 1 : 0);
    }
}

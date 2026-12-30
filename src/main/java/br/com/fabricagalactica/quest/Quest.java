package br.com.fabricagalactica.quest;

import br.com.fabricagalactica.FabricaGalactica;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Uma missão, em data/(mod)/fabrica_galactica/quest. Um datapack ou o KubeJS pode mudar, tirar ou criar. O título e o texto vêm do
 * arquivo de idioma: quest.(mod).(nome) e quest.(mod).(nome).text.
 *
 * @param x coluna no mapa, de 0 a 10
 * @param y linha no mapa, de 0 a 10
 * @param requires missões que precisam estar prontas antes
 */
public record Quest(ResourceLocation chapter, Item icon, float x, float y, List<ResourceLocation> requires, List<Task> tasks, List<ItemStack> rewards, int xp) {
    public static final ResourceKey<Registry<Quest>> KEY = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "quest"));
    public static final Codec<Quest> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("chapter").forGetter(Quest::chapter),
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("icon").forGetter(Quest::icon),
            Codec.floatRange(0, 10).fieldOf("x").forGetter(Quest::x),
            Codec.floatRange(0, 10).fieldOf("y").forGetter(Quest::y),
            ResourceLocation.CODEC.listOf().optionalFieldOf("requires", List.of()).forGetter(Quest::requires),
            Task.CODEC.listOf(1, 6).fieldOf("tasks").forGetter(Quest::tasks),
            ItemStack.STRICT_CODEC.listOf().optionalFieldOf("rewards", List.of()).forGetter(Quest::rewards),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("xp", 0).forGetter(Quest::xp)).apply(i, Quest::new));

    /** Ter um item, ou fazer uma ação que o mod percebe sozinho. Um dos dois. */
    public record Task(Optional<Ingredient> item, Optional<String> action, int count) {
        public static final Codec<Task> CODEC = RecordCodecBuilder.<Task>create(i -> i.group(
                Ingredient.CODEC_NONEMPTY.optionalFieldOf("item").forGetter(Task::item),
                Codec.STRING.optionalFieldOf("action").forGetter(Task::action),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Task::count)).apply(i, Task::new))
                .validate(task -> task.item.isPresent() == task.action.isPresent()
                        ? com.mojang.serialization.DataResult.error(() -> "A quest task needs either \"item\" or \"action\"") : com.mojang.serialization.DataResult.success(task));

        public static String title(String action) {
            return "quest_action.fabrica_galactica." + action;
        }
    }

    public static String title(ResourceLocation id) {
        return id.toLanguageKey("quest");
    }
}

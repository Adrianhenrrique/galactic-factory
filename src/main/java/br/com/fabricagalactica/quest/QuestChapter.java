package br.com.fabricagalactica.quest;

import br.com.fabricagalactica.FabricaGalactica;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Uma constelação do mapa. Fica em data/(mod)/fabrica_galactica/quest_chapter. O nome vem do arquivo de idioma. */
public record QuestChapter(Item icon, int order) {
    public static final ResourceKey<Registry<QuestChapter>> KEY = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "quest_chapter"));
    public static final Codec<QuestChapter> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("icon").forGetter(QuestChapter::icon),
            Codec.INT.optionalFieldOf("order", 100).forGetter(QuestChapter::order)).apply(i, QuestChapter::new));

    public static String title(ResourceLocation id) {
        return id.toLanguageKey("quest_chapter");
    }
}

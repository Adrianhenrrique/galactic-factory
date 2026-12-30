package br.com.fabricagalactica.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** O que um jogador já fez. Vai salvo com ele e continua depois de morrer. */
public final class QuestProgress {
    private static final Codec<Set<ResourceLocation>> IDS = ResourceLocation.CODEC.listOf().xmap(HashSet::new, ArrayList::new);
    public static final Codec<QuestProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
            IDS.optionalFieldOf("done", Set.of()).forGetter(progress -> progress.done),
            IDS.optionalFieldOf("claimed", Set.of()).forGetter(progress -> progress.claimed),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("actions", Map.of()).forGetter(progress -> progress.actions),
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT.listOf()).optionalFieldOf("counts", Map.of()).forGetter(progress -> progress.counts))
            .apply(i, QuestProgress::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, QuestProgress> STREAM = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.collection(HashSet::new)), progress -> new HashSet<>(progress.done),
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.collection(HashSet::new)), progress -> new HashSet<>(progress.claimed),
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list())), progress -> new HashMap<>(progress.counts),
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), progress -> new HashMap<>(progress.actions),
            (done, claimed, counts, actions) -> new QuestProgress(done, claimed, actions, counts));

    final Set<ResourceLocation> done;
    final Set<ResourceLocation> claimed;
    /** Vezes que cada ação aconteceu, contadas mesmo antes de a missão abrir. */
    final Map<String, Integer> actions;
    /** Maior número já visto em cada tarefa das missões abertas: gastar o item não anda para trás. */
    final Map<ResourceLocation, List<Integer>> counts;

    public QuestProgress() {
        this(Set.of(), Set.of(), Map.of(), Map.of());
    }

    private QuestProgress(Set<ResourceLocation> done, Set<ResourceLocation> claimed, Map<String, Integer> actions, Map<ResourceLocation, List<Integer>> counts) {
        this.done = new HashSet<>(done);
        this.claimed = new HashSet<>(claimed);
        this.actions = new HashMap<>(actions);
        this.counts = new HashMap<>(counts);
    }

    /** No jogo de um jogador só, o servidor e a tela dividem a memória: a tela recebe uma cópia. */
    QuestProgress copy() {
        return new QuestProgress(done, claimed, actions, counts);
    }

    public boolean done(ResourceLocation quest) {
        return done.contains(quest);
    }

    public boolean claimed(ResourceLocation quest) {
        return claimed.contains(quest);
    }

    /** Pronta, com a recompensa esperando. */
    public boolean waiting(ResourceLocation quest) {
        return done.contains(quest) && !claimed.contains(quest);
    }

    public boolean open(Quest quest) {
        return done.containsAll(quest.requires());
    }

    public boolean did(String action) {
        return actions.containsKey(action);
    }

    public int count(ResourceLocation quest, int task) {
        List<Integer> seen = counts.get(quest);
        return seen == null || task >= seen.size() ? 0 : seen.get(task);
    }
}

package br.com.fabricagalactica.quest;

import br.com.fabricagalactica.FabricaGalactica;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Confere sozinho o que cada jogador já cumpriu e entrega as recompensas. Tudo decidido no servidor. */
public final class Quests {
    /** De quanto em quanto tempo olha o inventário de cada jogador. */
    private static final int CHECK = 20;
    private static final double NEAR = 24;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, FabricaGalactica.ID);
    public static final Supplier<AttachmentType<QuestProgress>> PROGRESS = ATTACHMENTS.register("quests",
            () -> AttachmentType.builder(() -> new QuestProgress()).serialize(QuestProgress.CODEC).copyOnDeath().build());

    /** O progresso do jogador desta tela. Só no cliente, preenchido pelo servidor. */
    public static QuestProgress mine = new QuestProgress();

    private Quests() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        modBus.addListener((DataPackRegistryEvent.NewRegistry event) -> {
            event.dataPackRegistry(QuestChapter.KEY, QuestChapter.CODEC, QuestChapter.CODEC);
            event.dataPackRegistry(Quest.KEY, Quest.CODEC, Quest.CODEC);
        });
    }

    public static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }

    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && (player.tickCount + player.getId()) % CHECK == 0) {
            check(player);
        }
    }

    /** Alguém fez algo que conta. Os nomes estão em quest_action.fabrica_galactica.* nos arquivos de idioma. */
    public static void action(ServerPlayer player, String action) {
        boolean first = player.getData(PROGRESS).actions.merge(action, 1, Integer::sum) == 1;
        check(player);
        // O Códice mostra algumas ações, como páginas lidas, mesmo sem a missão aberta.
        if (first && player.connection != null) {
            send(player);
        }
    }

    /** Já fez isso alguma vez? */
    public static boolean did(ServerPlayer player, String action) {
        return player.getData(PROGRESS).did(action);
    }

    /** O mesmo, para todos que estão vendo acontecer: um bloco não sabe quem o ligou. */
    public static void actionNear(ServerLevel level, BlockPos pos, String action) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.blockPosition().closerThan(pos, NEAR)) {
                action(player, action);
            }
        }
    }

    public static void check(ServerPlayer player) {
        // Jogador de mentira, de outro mod, não tem missões.
        if (player.connection == null || player instanceof net.neoforged.neoforge.common.util.FakePlayer) {
            return;
        }
        if (update(player)) {
            send(player);
        }
    }

    /** Verdadeiro se algo mudou. */
    public static boolean update(ServerPlayer player) {
        QuestProgress progress = player.getData(PROGRESS);
        Registry<Quest> quests = player.server.registryAccess().registryOrThrow(Quest.KEY);
        boolean changed = false;
        boolean again = true;
        // Terminar uma missão pode abrir outra que já estava cumprida.
        while (again) {
            again = false;
            for (var entry : quests.entrySet()) {
                ResourceLocation id = entry.getKey().location();
                Quest quest = entry.getValue();
                if (progress.done(id) || !progress.open(quest)) {
                    continue;
                }
                List<Integer> counts = new ArrayList<>();
                boolean ready = true;
                for (int i = 0; i < quest.tasks().size(); i++) {
                    Quest.Task task = quest.tasks().get(i);
                    int count = Math.min(task.count(), Math.max(progress.count(id, i), count(player, progress, task)));
                    counts.add(count);
                    ready &= count >= task.count();
                }
                if (ready) {
                    progress.done.add(id);
                    progress.counts.remove(id);
                    again = true;
                    changed = true;
                    if (player.connection != null) {
                        PacketDistributor.sendToPlayer(player, new QuestPackets.Finished(id));
                    }
                } else if (counts.stream().anyMatch(count -> count > 0) && !counts.equals(progress.counts.get(id))) {
                    progress.counts.put(id, counts);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static int count(ServerPlayer player, QuestProgress progress, Quest.Task task) {
        return task.action().isPresent() ? progress.actions.getOrDefault(task.action().get(), 0) : count(player, task.item().orElseThrow());
    }

    /** O que está no inventário ou, para quem já gastou ou colocou no chão, o que o jogo lembra que ele fez ou usou. */
    private static int count(ServerPlayer player, Ingredient ingredient) {
        int held = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && ingredient.test(stack)) {
                held += stack.getCount();
            }
        }
        int past = 0;
        for (ItemStack option : ingredient.getItems()) {
            Item item = option.getItem();
            past += Math.max(player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)), player.getStats().getValue(Stats.ITEM_USED.get(item)));
        }
        return Math.max(held, past);
    }

    /** Pega a recompensa. Uma vez só por missão. */
    public static boolean claim(ServerPlayer player, ResourceLocation id) {
        QuestProgress progress = player.getData(PROGRESS);
        Quest quest = player.server.registryAccess().registryOrThrow(Quest.KEY).get(id);
        if (quest == null || !progress.waiting(id)) {
            return false;
        }
        // Marca antes de entregar: nada que aconteça na entrega paga duas vezes.
        progress.claimed.add(id);
        QuestRewards.Prize prize = QuestRewards.of(id, quest);
        for (ItemStack reward : prize.items()) {
            // O arquivo de recompensas aceita mais do que cabe em uma pilha.
            for (int left = reward.getCount(); left > 0; left -= reward.getMaxStackSize()) {
                ItemHandlerHelper.giveItemToPlayer(player, reward.copyWithCount(Math.min(left, reward.getMaxStackSize())));
            }
        }
        player.giveExperiencePoints(prize.xp());
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4F, 1.5F);
        return true;
    }

    /** O pedido do botão: uma missão, ou nulo para todas as que esperam. */
    static void claimed(ServerPlayer player, ResourceLocation id) {
        QuestProgress progress = player.getData(PROGRESS);
        for (ResourceLocation quest : id == null ? List.copyOf(progress.done) : List.of(id)) {
            claim(player, quest);
        }
        send(player);
    }

    private static void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new QuestPackets.Sync(player.getData(PROGRESS).copy()));
    }

    public static ResourceKey<Quest> key(String name) {
        return ResourceKey.create(Quest.KEY, ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, name));
    }
}

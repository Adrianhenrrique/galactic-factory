package br.com.fabricagalactica.quest;

import br.com.fabricagalactica.FabricaGalactica;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Mensagens das missões. */
public final class QuestPackets {
    /** O cliente põe aqui o aviso no canto da tela. */
    public static Consumer<ResourceLocation> notice = id -> {};

    private QuestPackets() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, name));
    }

    public record Sync(QuestProgress progress) implements CustomPacketPayload {
        static final Type<Sync> TYPE = QuestPackets.type("quests");
        static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = QuestProgress.STREAM.map(Sync::new, Sync::progress);

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    /** As recompensas mudadas no arquivo do servidor. */
    public record Rewards(Map<ResourceLocation, QuestRewards.Prize> prizes) implements CustomPacketPayload {
        static final Type<Rewards> TYPE = QuestPackets.type("quest_rewards");
        static final StreamCodec<RegistryFriendlyByteBuf, Rewards> CODEC = ByteBufCodecs.<RegistryFriendlyByteBuf, ResourceLocation, QuestRewards.Prize, Map<ResourceLocation, QuestRewards.Prize>>map(
                HashMap::new, ResourceLocation.STREAM_CODEC, QuestRewards.Prize.CODEC).map(Rewards::new, Rewards::prizes);

        @Override
        public Type<Rewards> type() {
            return TYPE;
        }
    }

    public record Finished(ResourceLocation quest) implements CustomPacketPayload {
        static final Type<Finished> TYPE = QuestPackets.type("quest_finished");
        static final StreamCodec<RegistryFriendlyByteBuf, Finished> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Finished::quest, Finished::new);

        @Override
        public Type<Finished> type() {
            return TYPE;
        }
    }

    /** Vazio pede todas as recompensas que esperam. */
    public record Claim(Optional<ResourceLocation> quest) implements CustomPacketPayload {
        static final Type<Claim> TYPE = QuestPackets.type("quest_claim");
        static final StreamCodec<RegistryFriendlyByteBuf, Claim> CODEC = StreamCodec.composite(ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Claim::quest, Claim::new);

        @Override
        public Type<Claim> type() {
            return TYPE;
        }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Sync.TYPE, Sync.CODEC, (packet, context) -> Quests.mine = packet.progress);
        registrar.playToClient(Rewards.TYPE, Rewards.CODEC, (packet, context) -> QuestRewards.shown = packet.prizes);
        registrar.playToClient(Finished.TYPE, Finished.CODEC, (packet, context) -> notice.accept(packet.quest));
        registrar.playToServer(Claim.TYPE, Claim.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                Quests.claimed(player, packet.quest.orElse(null));
            }
        });
    }
}

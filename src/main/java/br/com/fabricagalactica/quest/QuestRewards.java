package br.com.fabricagalactica.quest;

import br.com.fabricagalactica.FabricaGalactica;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/**
 * As recompensas das missões em config/fabrica_galactica-quests.json. O arquivo nasce com todas as missões. A linha "default" diz o
 * que a missão dava quando foi escrita: enquanto o resto for igual a ela, ninguém mexeu, e vale o que vier do mod ou de um datapack.
 */
public final class QuestRewards {
    static final int MOST_ITEMS = 8;
    static final int MOST_COUNT = 2_304;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String HELP = "_help";

    /** O que uma missão dá. */
    public record Prize(List<ItemStack> items, int xp) {
        static final StreamCodec<RegistryFriendlyByteBuf, Prize> CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_ITEMS)), Prize::items, ByteBufCodecs.VAR_INT, Prize::xp, Prize::new);
    }

    /** Só as missões mudadas no arquivo. A primeira é do servidor; a segunda, a cópia que ele manda para a tela. */
    private static Map<ResourceLocation, Prize> changed = Map.of();
    static Map<ResourceLocation, Prize> shown = Map.of();

    private QuestRewards() {}

    static Prize of(ResourceLocation id, Quest quest) {
        return changed.getOrDefault(id, new Prize(quest.rewards(), quest.xp()));
    }

    /** Para o livro. */
    public static Prize shown(ResourceLocation id, Quest quest) {
        return shown.getOrDefault(id, new Prize(quest.rewards(), quest.xp()));
    }

    public static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(FabricaGalactica.ID + "-quests.json");
    }

    public static void starting(ServerStartingEvent event) {
        load(event.getServer(), file());
    }

    /** Alguém entrou, ou usaram o /reload. */
    public static void synced(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            load(event.getPlayerList().getServer(), file());
            event.getPlayerList().getPlayers().forEach(QuestRewards::send);
        } else {
            send(event.getPlayer());
        }
    }

    private static void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new QuestPackets.Rewards(changed));
    }

    /** Lê o que foi mudado e completa o arquivo com as missões que faltam. Um arquivo com erro nunca é regravado. */
    public static void load(MinecraftServer server, Path file) {
        changed = Map.of();
        DynamicOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        JsonObject old = new JsonObject();
        String before = "";
        try {
            if (Files.exists(file)) {
                before = Files.readString(file);
                old = GsonHelper.parse(before);
            }
        } catch (IOException | JsonParseException e) {
            LOGGER.error("Could not read {}: {}. Quests keep their original rewards and the file was left as it is", file, e.getMessage());
            return;
        }
        Registry<Quest> quests = server.registryAccess().registryOrThrow(Quest.KEY);
        Map<ResourceLocation, Prize> found = new HashMap<>();
        JsonObject all = new JsonObject();
        all.add(HELP, help());
        List<ResourceLocation> ids = new ArrayList<>(quests.keySet());
        ids.sort(Comparator.comparing((ResourceLocation id) -> quests.get(id).chapter()).thenComparing(Comparator.naturalOrder()));
        for (ResourceLocation id : ids) {
            Quest quest = quests.get(id);
            JsonObject original = write(ops, id, quest);
            JsonElement mine = old.get(id.toString());
            if (mine == null) {
                all.add(id.toString(), original);
                continue;
            }
            try {
                JsonObject edited = GsonHelper.convertToJsonObject(mine, id.toString());
                Prize prize = read(ops, edited);
                if (text(ops, prize).equals(GsonHelper.getAsString(edited, "default", ""))) {
                    all.add(id.toString(), original);
                    continue;
                }
                found.put(id, prize);
                all.add(id.toString(), edited);
            } catch (JsonParseException | IllegalStateException e) {
                LOGGER.error("Quest {} in {}: {}. It keeps its original reward", id, file.getFileName(), e.getMessage());
                all.add(id.toString(), mine);
            }
        }
        // De um datapack que não está neste mundo, mas pode estar em outro.
        old.entrySet().forEach(entry -> {
            if (!all.has(entry.getKey())) {
                all.add(entry.getKey(), entry.getValue());
            }
        });
        changed = Map.copyOf(found);
        String after = GSON.toJson(all) + "\n";
        if (!after.equals(before)) {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, after);
            } catch (IOException e) {
                LOGGER.error("Could not write {}", file, e);
            }
        }
    }

    private static JsonArray help() {
        JsonArray help = new JsonArray();
        help.add("Change \"rewards\" and \"xp\" of any quest. A reward is \"amount item\", like \"16 minecraft:diamond\". Items of any mod work.");
        help.add("Up to " + MOST_ITEMS + " rewards per quest, " + MOST_COUNT + " of each. Use [] for none.");
        help.add("Leave \"default\" alone: it shows the original reward. To undo, copy it back or delete the whole quest.");
        help.add("Use /reload or open the world again to apply.");
        help.add("Mude \"rewards\" (recompensas) e \"xp\" de qualquer missão. Uma recompensa é \"quantidade item\", como \"16 minecraft:diamond\". Vale item de qualquer mod.");
        help.add("Até " + MOST_ITEMS + " recompensas por missão, " + MOST_COUNT + " de cada. Use [] para nenhuma.");
        help.add("Não mexa em \"default\": ele mostra a recompensa original. Para desfazer, copie ele de volta ou apague a missão inteira.");
        help.add("Use /reload ou abra o mundo de novo para valer.");
        return help;
    }

    private static JsonObject write(DynamicOps<JsonElement> ops, ResourceLocation id, Quest quest) {
        JsonObject json = new JsonObject();
        json.addProperty("name", Component.translatable(Quest.title(id)).getString());
        JsonArray rewards = new JsonArray();
        quest.rewards().forEach(stack -> rewards.add(write(ops, stack)));
        json.add("rewards", rewards);
        json.addProperty("xp", quest.xp());
        json.addProperty("default", text(ops, new Prize(quest.rewards(), quest.xp())));
        return json;
    }

    /** "16 minecraft:diamond" ou, se o item tiver dados próprios, o objeto inteiro, como nos datapacks. */
    private static JsonElement write(DynamicOps<JsonElement> ops, ItemStack stack) {
        return stack.isComponentsPatchEmpty() ? new com.google.gson.JsonPrimitive(stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()))
                : ItemStack.STRICT_CODEC.encodeStart(ops, stack).getOrThrow(JsonParseException::new);
    }

    private static String text(DynamicOps<JsonElement> ops, Prize prize) {
        List<String> parts = new ArrayList<>();
        for (ItemStack stack : prize.items) {
            JsonElement json = write(ops, stack);
            parts.add(json.isJsonPrimitive() ? json.getAsString() : json.toString());
        }
        parts.add(prize.xp + " xp");
        return String.join(", ", parts);
    }

    private static Prize read(DynamicOps<JsonElement> ops, JsonObject json) {
        List<ItemStack> items = new ArrayList<>();
        for (JsonElement reward : GsonHelper.getAsJsonArray(json, "rewards", new JsonArray())) {
            items.add(reward.isJsonObject() ? ItemStack.STRICT_CODEC.parse(ops, reward).getOrThrow(JsonParseException::new)
                    : read(GsonHelper.convertToString(reward, "reward")));
        }
        int xp = GsonHelper.getAsInt(json, "xp", 0);
        if (items.size() > MOST_ITEMS || xp < 0) {
            throw new JsonParseException(xp < 0 ? "xp cannot be negative" : "more than " + MOST_ITEMS + " rewards");
        }
        return new Prize(List.copyOf(items), xp);
    }

    /** Sem número, é um só. */
    private static ItemStack read(String line) {
        String[] parts = line.trim().split("\\s+");
        ResourceLocation id = ResourceLocation.tryParse(parts[parts.length - 1]);
        int count;
        try {
            count = parts.length == 1 ? 1 : Integer.parseInt(parts[0]);
        } catch (NumberFormatException e) {
            count = 0;
        }
        if (parts.length > 2 || count < 1 || count > MOST_COUNT) {
            throw new JsonParseException("\"" + line + "\" should look like \"16 minecraft:diamond\", with 1 to " + MOST_COUNT);
        }
        var item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR) {
            throw new JsonParseException("there is no item called \"" + parts[parts.length - 1] + "\"");
        }
        return new ItemStack(item, count);
    }
}

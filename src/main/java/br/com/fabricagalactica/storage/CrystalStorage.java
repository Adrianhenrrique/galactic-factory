package br.com.fabricagalactica.storage;

import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * O conteúdo de todos os Cristais de Memória, salvo com o mundo. O item leva só um número de identificação: um cristal cheio
 * não pesa no inventário nem na conexão, e copiar o item no criativo não copia o que está dentro.
 */
public class CrystalStorage extends SavedData {
    private static final String NAME = "fabrica_galactica_crystals";
    private static final Factory<CrystalStorage> FACTORY = new Factory<>(CrystalStorage::new, CrystalStorage::load);

    public static final class Crystal {
        final Object2LongOpenHashMap<ItemKey> items;
        private final ListTag unknown;
        long used;

        private Crystal(Object2LongOpenHashMap<ItemKey> items, ListTag unknown) {
            this.items = items;
            this.unknown = unknown;
            items.object2LongEntrySet().forEach(entry -> used += entry.getKey().weight(entry.getLongValue()));
        }

        public long used() {
            return used;
        }

        /** Guarda, do jeito que está, o que não deu para ler: volta a ser item se o mod dele voltar. */
        void keep(ListTag lost) {
            unknown.addAll(lost);
        }
    }

    private final Map<UUID, Crystal> crystals = new HashMap<>();

    public static CrystalStorage get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public Crystal crystal(UUID id) {
        return crystals.computeIfAbsent(id, key -> new Crystal(new Object2LongOpenHashMap<>(), new ListTag()));
    }

    private static CrystalStorage load(CompoundTag tag, HolderLookup.Provider registries) {
        CrystalStorage storage = new CrystalStorage();
        for (Tag entry : tag.getList("crystals", Tag.TAG_COMPOUND)) {
            CompoundTag crystal = (CompoundTag) entry;
            ListTag unknown = crystal.getList("unknown", Tag.TAG_COMPOUND);
            ListTag stored = crystal.getList("items", Tag.TAG_COMPOUND);
            // Um mod que voltou devolve os itens dele.
            stored.addAll(unknown);
            unknown = new ListTag();
            storage.crystals.put(crystal.getUUID("id"), new Crystal(ItemKey.load(stored, registries, unknown), unknown));
        }
        return storage;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        crystals.forEach((id, crystal) -> {
            if (crystal.items.isEmpty() && crystal.unknown.isEmpty()) {
                return;
            }
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.put("items", ItemKey.save(crystal.items, registries));
            entry.put("unknown", crystal.unknown);
            list.add(entry);
        });
        tag.put("crystals", list);
        return tag;
    }
}

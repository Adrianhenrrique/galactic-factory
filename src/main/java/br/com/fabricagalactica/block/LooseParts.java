package br.com.fabricagalactica.block;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Partes de câmaras removidas que estavam em chunk descarregado. Voltam ao normal quando o chunk voltar. */
public class LooseParts extends SavedData {
    private static final String NAME = "fabrica_galactica_loose_parts";
    private static final Factory<LooseParts> FACTORY = new Factory<>(LooseParts::new, LooseParts::load);

    private final LongSet parts = new LongOpenHashSet();

    static LooseParts get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    private static LooseParts load(CompoundTag tag, HolderLookup.Provider registries) {
        LooseParts data = new LooseParts();
        for (long part : tag.getLongArray("parts")) {
            data.parts.add(part);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("parts", parts.toLongArray());
        return tag;
    }

    void add(BlockPos pos) {
        parts.add(pos.asLong());
        setDirty();
    }

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 10 != 0) {
            return;
        }
        LooseParts data = get(level);
        for (LongIterator it = data.parts.iterator(); it.hasNext(); ) {
            BlockPos pos = BlockPos.of(it.nextLong());
            if (StarStructure.isLoaded(level, pos)) {
                StarStructure.settle(level, pos);
                it.remove();
                data.setDirty();
            }
        }
    }
}

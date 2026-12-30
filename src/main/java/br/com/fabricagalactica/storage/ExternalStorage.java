package br.com.fabricagalactica.storage;

import br.com.fabricagalactica.block.entity.LinkBlockEntity;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Um baú, gaveta ou controlador de qualquer mod encostado em um Elo. Os itens continuam lá dentro: aqui só fica a contagem da última
 * olhada, conferida de novo antes de prometer alguma coisa. Mora no Elo, então continua valendo quando a rede é montada de novo.
 */
public class ExternalStorage {
    /** Um lugar que guarda. Um bloco com itens e líquido são dois. */
    record Spot(GlobalPos pos, boolean liquid) {}

    private static final int LEAST_INTERVAL = 10;
    private static final int MOST_INTERVAL = 100;
    /** Inventários até este tamanho são conferidos na hora; os maiores esperam alguns ticks entre uma olhada e outra. */
    private static final int SMALL = 256;
    /** De quantas em quantas olhadas confere também o que não aparece nos slots: se ainda deixa tirar, e se agora aceita o que recusava. */
    private static final int DEEP = 10;
    private static final int MOST_REFUSED = 64;

    final LinkBlockEntity link;
    final Direction side;
    /** Só a rede muda, para o índice dela acompanhar. */
    final Object2LongOpenHashMap<ItemKey> items = new Object2LongOpenHashMap<>();
    /** A posição na fila de prioridade da rede atual. */
    int rank;
    /** Onde os itens estavam na última olhada. */
    Spot at;
    /** O mesmo baú já é contado por outro Elo. */
    boolean taken;
    /** O que havia em cada slot na última olhada, para perceber mudança sem refazer a conta. */
    private ItemKey[] keys = {};
    private int[] counts = {};
    int slots;
    /** A rede mexeu aqui desde a última olhada, ou nunca houve uma. */
    private boolean dirty = true;
    private int looks;
    long seen = Long.MIN_VALUE / 2;
    /** O que não coube da última vez. Esquece quando algo muda lá dentro. */
    final Set<ItemKey> refused = new HashSet<>();

    public ExternalStorage(LinkBlockEntity link, Direction side) {
        this.link = link;
        this.side = side;
    }

    /** Guarda líquido, e não itens. */
    boolean liquid() {
        return false;
    }

    /** Onde os itens estão de verdade. As duas metades de um baú duplo são um lugar só. Nulo se não há nada para ler. */
    Spot place() {
        BlockPos pos = link.place(side);
        return pos == null ? null : new Spot(GlobalPos.of(link.getLevel().dimension(), pos), false);
    }

    LinkBlockEntity link() {
        return link;
    }

    int priority() {
        return link.priority();
    }

    LinkBlockEntity.Mode mode() {
        return link.mode();
    }

    /** Cada um na sua vez: centenas de baús olhados no mesmo tick dariam um tranco. */
    boolean due(long time) {
        return Math.floorMod(time + rank, Math.clamp(slots / 20, LEAST_INTERVAL, MOST_INTERVAL)) == 0;
    }

    boolean stale(long time) {
        return time - seen >= (slots <= SMALL ? 1 : LEAST_INTERVAL);
    }

    /** Já foi olhado neste papel, dono ou não do baú: a rede nova pode ficar com a conta que existe. */
    boolean known(boolean taken) {
        return seen >= 0 && this.taken == taken;
    }

    /** O que há agora, ou nulo se nada mudou. Só conta o que o dono deixa tirar. */
    Object2LongOpenHashMap<ItemKey> look(long time, boolean taken) {
        IItemHandler handler = taken ? null : link.handler(side);
        int size = handler == null ? 0 : handler.getSlots();
        boolean same = !dirty && this.taken == taken && size == slots && looks++ % DEEP != 0;
        for (int slot = 0; same && slot < size; slot++) {
            same = holds(slot, handler.getStackInSlot(slot));
        }
        seen = time;
        if (same) {
            return null;
        }
        this.taken = taken;
        dirty = false;
        refused.clear();
        if (size != keys.length) {
            keys = new ItemKey[size];
            counts = new int[size];
        }
        slots = size;
        Object2LongOpenHashMap<ItemKey> now = new Object2LongOpenHashMap<>();
        for (int slot = 0; slot < size; slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (!holds(slot, stack)) {
                counts[slot] = stack.getCount();
                keys[slot] = stack.isEmpty() ? null : keys[slot] != null && keys[slot].is(stack) ? keys[slot] : ItemKey.of(stack);
            }
            if (!stack.isEmpty() && !handler.extractItem(slot, 1, true).isEmpty()) {
                now.addTo(keys[slot], stack.getCount());
            }
        }
        link.count(side, handler == null ? -1 : now.size());
        return now;
    }

    private boolean holds(int slot, ItemStack stack) {
        return keys[slot] == null ? stack.isEmpty() : stack.getCount() == counts[slot] && keys[slot].is(stack);
    }

    /** Devolve quanto saiu mesmo. */
    long extract(ItemKey key, long count) {
        IItemHandler handler = link.handler(side);
        dirty = true;
        refused.clear();
        long left = count;
        for (int slot = 0; handler != null && slot < handler.getSlots() && left > 0; slot++) {
            while (left > 0 && key.is(handler.getStackInSlot(slot))) {
                ItemStack got = handler.extractItem(slot, (int) Math.min(left, Integer.MAX_VALUE), false);
                if (got.isEmpty()) {
                    break;
                }
                left -= got.getCount();
            }
        }
        return count - left;
    }

    long insert(ItemKey key, long count, boolean simulate) {
        IItemHandler handler = taken || at == null || count <= 0 || refused.contains(key) ? null : link.handler(side);
        if (handler == null) {
            return 0;
        }
        ItemStack stack = key.toStack(count);
        long moved = stack.getCount() - ItemHandlerHelper.insertItemStacked(handler, stack, simulate).getCount();
        if (moved <= 0) {
            if (refused.size() >= MOST_REFUSED) {
                refused.clear();
            }
            refused.add(key);
        } else if (!simulate) {
            dirty = true;
        }
        return moved;
    }
}

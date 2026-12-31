package br.com.fabricagalactica.storage;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Conta, sem mexer em nada, o que é preciso para fabricar um pedido: o que sai do estoque, quantas voltas de cada padrão e o que falta. */
public class CraftPlan {
    public static final long MAX_AMOUNT = 1_000_000;

    /** O maior pedido: um milhão, de itens ou de baldes. */
    public static long most(ItemKey goal) {
        return goal.liquid() ? MAX_AMOUNT * 1000 : MAX_AMOUNT;
    }

    /** Freio para cadeias enormes de padrões. */
    private static final int MAX_STEPS = 20_000;
    /** Um padrão dentro do outro, até aqui: mais fundo que isso estouraria a pilha do Java. */
    private static final int DEEPEST = 512;
    /** Milissegundos para uma conta que um jogador pediu e para uma que a rede faz sozinha. O servidor inteiro espera por elas. */
    private static final int PATIENCE = 250;
    private static final int QUIET_PATIENCE = 40;
    /** Combinações diferentes de ingredientes em uma etapa que ignora os dados. O que passar disso fica para o próximo pedido. */
    private static final int MOST_SHARES = 256;

    private final StorageNetwork network;
    private final ItemKey goal;
    private final long amount;
    /** Itens que não servem de material parecido. */
    private final Set<ItemKey> spared;
    private final Set<PatternData> open = new HashSet<>();
    private Object2LongOpenHashMap<ItemKey> used = new Object2LongOpenHashMap<>();
    /** Sobra do que já foi contado, por exemplo 4 tábuas quando se queriam 2. */
    private Object2LongOpenHashMap<ItemKey> spare = new Object2LongOpenHashMap<>();
    private Object2LongOpenHashMap<ItemKey> made = new Object2LongOpenHashMap<>();
    private Object2LongOpenHashMap<ItemKey> missing = new Object2LongOpenHashMap<>();
    private Map<PatternData, Long> tasks = new LinkedHashMap<>();
    /** Voltas que as ferramentas já separadas ainda aguentam: um martelo serve para mais de uma etapa. */
    private Object2LongOpenHashMap<Item> wear = new Object2LongOpenHashMap<>();
    private final long deadline;
    private int steps;
    private boolean gaveUp;

    private CraftPlan(StorageNetwork network, ItemKey goal, long amount, Set<ItemKey> spared, long deadline) {
        this.network = network;
        this.goal = goal;
        this.amount = amount;
        this.spared = spared;
        this.deadline = deadline;
    }

    private static long in(int milliseconds) {
        return System.nanoTime() + milliseconds * 1_000_000L;
    }

    public static CraftPlan of(StorageNetwork network, ItemKey goal, long amount) {
        return of(network, goal, amount, Set.of(), in(PATIENCE));
    }

    /** Para repor o estoque mínimo: o pedido inteiro, ou o tanto que der, sem gastar no lugar de outro um item que também é mantido. */
    static CraftPlan restock(StorageNetwork network, ItemKey goal, long amount, int patience) {
        Set<ItemKey> kept = network.quotas().keySet();
        CraftPlan whole = of(network, goal, amount, kept, in(QUIET_PATIENCE));
        return whole.possible() || whole.gaveUp ? whole : most(network, goal, amount, patience, kept);
    }

    private static CraftPlan of(StorageNetwork network, ItemKey goal, long amount, Set<ItemKey> spared, long deadline) {
        CraftPlan plan = new CraftPlan(network, goal, Math.clamp(amount, 1, most(goal)), spared, deadline);
        // Um pedido é para fazer mais, então o que já está guardado do próprio item não conta.
        plan.make(goal, plan.amount);
        return plan;
    }

    /**
     * O maior pedido que dá para atender agora, até {@code limit}. Se nem um der, a conta de um, com o que falta.
     * {@code patience}: milissegundos para procurar; passando disso, fica o maior que já achou.
     */
    public static CraftPlan most(StorageNetwork network, ItemKey goal, long limit, int patience) {
        return most(network, goal, limit, patience, Set.of());
    }

    private static CraftPlan most(StorageNetwork network, ItemKey goal, long limit, int patience, Set<ItemKey> spared) {
        CraftPlan best = of(network, goal, 1, spared, in(PATIENCE));
        if (!best.possible()) {
            return best;
        }
        long deadline = in(patience);
        long low = 1;
        long high = Math.clamp(limit, 1, most(goal)) + 1;
        boolean found = false;
        // Dobra até não dar mais, depois vai fechando no meio.
        while (low + 1 < high && System.nanoTime() < deadline) {
            CraftPlan plan = of(network, goal, found ? low + (high - low) / 2 : Math.min(low * 2, high - 1), spared, deadline);
            if (plan.possible()) {
                best = plan;
                low = plan.amount;
            } else if (plan.gaveUp) {
                break;
            } else {
                high = plan.amount;
                found = true;
            }
        }
        return best;
    }

    private void need(ItemKey key, long count) {
        count -= take(spare, key, Math.min(count, spare.getLong(key)));
        long stored = Math.min(count, network.count(key) - used.getLong(key));
        if (stored > 0) {
            used.addTo(key, stored);
            count -= stored;
        }
        if (count > 0) {
            make(key, count);
        }
    }

    private static long take(Object2LongOpenHashMap<ItemKey> from, ItemKey key, long count) {
        if (count > 0 && from.addTo(key, -count) == count) {
            from.removeLong(key);
        }
        return count;
    }

    private void make(ItemKey key, long count) {
        List<PatternData> options = network.patterns().getOrDefault(key, List.of()).stream().filter(pattern -> !open.contains(pattern)).toList();
        gaveUp |= !options.isEmpty() && (++steps > MAX_STEPS || open.size() >= DEEPEST || System.nanoTime() > deadline);
        if (options.isEmpty() || gaveUp) {
            missing.addTo(key, count);
            return;
        }
        if (options.size() == 1) {
            follow(options.getFirst(), key, count);
            return;
        }
        // Mais de um jeito de fazer: fica o primeiro que não precisa de nada que falta.
        var used0 = used.clone();
        var spare0 = spare.clone();
        var made0 = made.clone();
        var missing0 = missing.clone();
        var wear0 = wear.clone();
        Map<PatternData, Long> tasks0 = new LinkedHashMap<>(tasks);
        for (PatternData option : options) {
            follow(option, key, count);
            if (missing.equals(missing0)) {
                return;
            }
            used = used0.clone();
            spare = spare0.clone();
            made = made0.clone();
            missing = missing0.clone();
            wear = wear0.clone();
            tasks = new LinkedHashMap<>(tasks0);
            if (gaveUp) {
                break;
            }
        }
        follow(options.getFirst(), key, count);
    }

    private void follow(PatternData pattern, ItemKey key, long count) {
        Object2LongMap<ItemKey> products = pattern.products();
        long times = Math.ceilDiv(count, products.getLong(key));
        open.add(pattern);
        List<StorageNetwork.Wear> tools = network.wears(pattern);
        for (Share share : !tools.isEmpty() ? List.of(new Share(pattern, times)) : pattern.loose() ? any(pattern, times) : shares(pattern, times)) {
            for (Object2LongMap.Entry<ItemKey> input : share.pattern.inputs().object2LongEntrySet()) {
                StorageNetwork.Wear tool = tools.stream().filter(wear -> wear.tool().equals(input.getKey())).findFirst().orElse(null);
                if (tool != null) {
                    tool(tool, share.times);
                } else {
                    need(input.getKey(), input.getLongValue() * share.times);
                }
            }
            tasks.merge(share.pattern, share.times, Long::sum);
        }
        open.remove(pattern);
        made.addTo(key, count);
        for (Object2LongMap.Entry<ItemKey> product : products.object2LongEntrySet()) {
            long rest = product.getLongValue() * times - (product.getKey().equals(key) ? count : 0);
            if (rest > 0) {
                spare.addTo(product.getKey(), rest);
            }
        }
    }

    /** Separa ferramentas até aguentarem as voltas: primeiro as mais gastas que existem, depois novas. */
    private void tool(StorageNetwork.Wear worn, long times) {
        Item item = worn.tool().stack().getItem();
        long left = times * worn.step() - wear.getLong(item);
        for (ItemKey key : left <= 0 ? List.<ItemKey>of() : network.tools(worn)) {
            long each = worn.uses(key.stack()) * worn.step();
            long some = Math.min(Math.ceilDiv(left, each), key.equals(worn.tool()) || !spared.contains(key) ? free(key) : 0);
            if (some > 0) {
                need(key, some);
                left -= some * each;
            }
            if (left <= 0) {
                break;
            }
        }
        if (left > 0) {
            long each = worn.uses(worn.tool().stack()) * worn.step();
            long some = Math.ceilDiv(left, each);
            need(worn.tool(), some);
            left -= some * each;
        }
        wear.put(item, -left);
    }

    /** Uma versão guardada de um ingrediente, e quanto ainda há dela para distribuir. */
    private static final class Pile {
        private final ItemKey key;
        private long left;

        private Pile(ItemKey key, long left) {
            this.key = key;
            this.left = left;
        }
    }

    /** As voltas de um padrão que ignora os dados, cada uma com as versões que existem na rede. */
    private List<Share> any(PatternData pattern, long times) {
        Map<Object, List<Pile>> piles = new HashMap<>();
        for (ItemStack stack : pattern.grid()) {
            if (!stack.isEmpty()) {
                piles.computeIfAbsent(ItemKey.of(stack).kind(), item -> {
                    List<Pile> found = new ArrayList<>();
                    ItemKey drawn = ItemKey.of(stack);
                    for (ItemKey key : network.kin(drawn)) {
                        if (found.size() >= 2 * MOST_SHARES) {
                            break;
                        }
                        // Na bancada, os dados de um ingrediente podem estragar a receita.
                        if (free(key) > 0 && (key.equals(drawn) || !spared.contains(key) && (pattern.machine() || !network.craft(pattern.with(Map.of(drawn, key))).isEmpty()))) {
                            found.add(new Pile(key, free(key)));
                        }
                    }
                    return found;
                });
            }
        }
        List<Share> shares = new ArrayList<>();
        long at = 0;
        while (at < times && shares.size() < MOST_SHARES) {
            List<ItemStack> parts = new ArrayList<>();
            Map<Pile, Long> taken = new HashMap<>();
            boolean enough = true;
            for (ItemStack stack : pattern.grid()) {
                if (stack.isEmpty()) {
                    parts.add(ItemStack.EMPTY);
                    continue;
                }
                int count = stack.getCount();
                for (Pile pile : piles.get(ItemKey.of(stack).kind())) {
                    int some = (int) Math.min(count, pile.left);
                    if (some > 0) {
                        parts.add(pile.key.toStack(some));
                        taken.merge(pile, (long) some, Long::sum);
                        pile.left -= some;
                        count -= some;
                    }
                }
                enough &= count == 0;
            }
            // Acabou: daqui em diante só fabricando o que está desenhado.
            if (!enough || parts.size() > PatternData.MOST_PARTS) {
                break;
            }
            PatternData variant = pattern.with(List.copyOf(parts));
            if (!pattern.machine() && network.craft(variant).isEmpty()) {
                break;
            }
            // Quantas voltas iguais a esta dão.
            long same = times - at;
            for (Map.Entry<Pile, Long> entry : taken.entrySet()) {
                same = Math.min(same, 1 + entry.getKey().left / entry.getValue());
            }
            for (Map.Entry<Pile, Long> entry : taken.entrySet()) {
                entry.getKey().left -= entry.getValue() * (same - 1);
            }
            piles.values().forEach(list -> list.removeIf(pile -> pile.left <= 0));
            shares.add(new Share(variant, same));
            at += same;
        }
        if (at < times) {
            shares.add(new Share(pattern, times - at));
        }
        return shares;
    }

    /** Parte das voltas de um padrão, com o material que ela vai usar. */
    private record Share(PatternData pattern, long times) {}

    private record Part(ItemKey key, long until) {}

    private long free(ItemKey key) {
        return spare.getLong(key) + network.count(key) - used.getLong(key);
    }

    /** Divide as voltas entre os materiais que a receita aceita: primeiro o desenhado, depois os parecidos que existem na rede. */
    private List<Share> shares(PatternData pattern, long times) {
        List<Share> whole = List.of(new Share(pattern, times));
        Object2LongMap<ItemKey> inputs = pattern.inputs();
        if (pattern.machine() || inputs.object2LongEntrySet().stream().allMatch(input -> free(input.getKey()) >= input.getLongValue() * times)) {
            return whole;
        }
        Object2LongOpenHashMap<ItemKey> claimed = new Object2LongOpenHashMap<>();
        Map<ItemKey, List<Part>> choices = new LinkedHashMap<>();
        for (Object2LongMap.Entry<ItemKey> input : inputs.object2LongEntrySet()) {
            ItemKey key = input.getKey();
            long each = input.getLongValue();
            List<ItemKey> others = free(key) >= each * times ? List.of() : network.substitutes(pattern, key).stream().filter(option -> !spared.contains(option)).toList();
            if (others.isEmpty()) {
                claimed.addTo(key, each * times);
                continue;
            }
            List<ItemKey> options = new ArrayList<>(others);
            options.sort(Comparator.comparingLong((ItemKey option) -> -free(option)));
            options.addFirst(key);
            List<Part> parts = new ArrayList<>();
            long at = 0;
            for (ItemKey option : options) {
                long some = Math.min(times - at, Math.max(0, free(option) - claimed.getLong(option)) / each);
                if (some > 0) {
                    at += some;
                    parts.add(new Part(option, at));
                    claimed.addTo(option, some * each);
                }
            }
            if (at < times) {
                // O resto vai com o que der para fabricar.
                parts.add(new Part(options.stream().filter(this::craftable).findFirst().orElse(key), times));
            }
            choices.put(key, parts);
        }
        List<Share> shares = new ArrayList<>();
        for (long at = 0; at < times; ) {
            long end = times;
            Map<ItemKey, ItemKey> swaps = new HashMap<>();
            for (Map.Entry<ItemKey, List<Part>> choice : choices.entrySet()) {
                for (Part part : choice.getValue()) {
                    if (part.until > at) {
                        end = Math.min(end, part.until);
                        if (!part.key.equals(choice.getKey())) {
                            swaps.put(choice.getKey(), part.key);
                        }
                        break;
                    }
                }
            }
            PatternData variant = swaps.isEmpty() ? pattern : pattern.with(swaps);
            if (variant != pattern && network.craft(variant).isEmpty()) {
                return whole;
            }
            shares.add(new Share(variant, end - at));
            at = end;
        }
        return shares;
    }

    private boolean craftable(ItemKey key) {
        return network.patterns().getOrDefault(key, List.of()).stream().anyMatch(pattern -> !open.contains(pattern));
    }

    public ItemKey goal() {
        return goal;
    }

    public long amount() {
        return amount;
    }

    /** Desistiu no meio, por tamanho ou por tempo: o que falta aqui não quer dizer nada. */
    boolean gaveUp() {
        return gaveUp;
    }

    public boolean possible() {
        return missing.isEmpty() && !tasks.isEmpty();
    }

    public Object2LongMap<ItemKey> used() {
        return used;
    }

    public Object2LongMap<ItemKey> made() {
        return made;
    }

    public Object2LongMap<ItemKey> missing() {
        return missing;
    }

    public int steps() {
        return tasks.size();
    }

    Map<PatternData, Long> tasks() {
        return tasks;
    }
}

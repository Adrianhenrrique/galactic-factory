package br.com.fabricagalactica.storage;

import br.com.fabricagalactica.block.entity.WeaverBlockEntity;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Uma fabricação em andamento. Os ingredientes saem do estoque no começo e ficam reservados aqui, então duas fabricações nunca disputam
 * o mesmo item, e cancelar devolve o que sobrou.
 */
public class CraftJob {
    /** Voltas de bancada por trabalho de um Tecelão. */
    private static final int BATCH = 32;
    /** Voltas entregues por vez em cada máquina. */
    private static final int FEED = 8;
    private static final int CRAFT_COST = 40;

    private final int id;
    private final ItemKey goal;
    private final long amount;
    private long delivered;
    private final Object2LongOpenHashMap<ItemKey> buffer;
    private final Object2LongOpenHashMap<ItemKey> expected;
    private final Map<PatternData, Long> tasks;
    /** As voltas pedidas de cada padrão, na ordem em que uma etapa alimenta a outra. */
    private final Map<PatternData, Long> totals;
    /** Quem pediu, para avisar quando acabar. Nulo se foi a própria rede. */
    private final UUID owner;
    private boolean cancelled;
    private int level;
    private int age;
    /** As contas de cada padrão, feitas uma vez só. */
    private final Map<PatternData, Object2LongMap<ItemKey>> inputs = new IdentityHashMap<>();
    /** O que sai de um padrão que ignora os dados: pode voltar com qualquer encantamento, gasto ou outro dado. */
    private Set<Item> any;
    /** O que não deu para ler do disco, para não perder. */
    private final ListTag lost = new ListTag();

    private CraftJob(int id, ItemKey goal, long amount, Object2LongOpenHashMap<ItemKey> buffer, Object2LongOpenHashMap<ItemKey> expected, Map<PatternData, Long> tasks,
            Map<PatternData, Long> totals, UUID owner) {
        this.id = id;
        this.goal = goal;
        this.amount = amount;
        this.buffer = buffer;
        this.expected = expected;
        this.tasks = tasks;
        this.totals = totals;
        this.owner = owner;
    }

    /** Reserva os ingredientes. Nulo se o estoque mudou desde a conta. */
    public static CraftJob start(int id, StorageNetwork network, CraftPlan plan, UUID owner) {
        if (!plan.possible()) {
            return null;
        }
        for (Object2LongMap.Entry<ItemKey> entry : plan.used().object2LongEntrySet()) {
            if (network.extract(entry.getKey(), entry.getLongValue(), true) < entry.getLongValue()) {
                return null;
            }
        }
        Object2LongOpenHashMap<ItemKey> buffer = new Object2LongOpenHashMap<>();
        for (Object2LongMap.Entry<ItemKey> entry : plan.used().object2LongEntrySet()) {
            long got = network.extract(entry.getKey(), entry.getLongValue(), false);
            buffer.addTo(entry.getKey(), got);
            if (got < entry.getLongValue()) {
                // Um baú ligado à rede entregou menos do que mostrava: devolve tudo e deixa para a próxima conta.
                buffer.forEach((key, count) -> network.store(key, count, false));
                return null;
            }
        }
        return new CraftJob(id, plan.goal(), plan.amount(), buffer, new Object2LongOpenHashMap<>(), new LinkedHashMap<>(plan.tasks()),
                new LinkedHashMap<>(plan.tasks()), owner);
    }

    public int id() {
        return id;
    }

    public ItemKey goal() {
        return goal;
    }

    public long amount() {
        return amount;
    }

    /** A urgência: -1 baixa, 0 normal, 1 alta. */
    public int level() {
        return level;
    }

    public void setLevel(int level) {
        this.level = Math.clamp(level, -1, 1);
    }

    /** A rede pediu sozinha, para manter o estoque. */
    public boolean automatic() {
        return owner == null;
    }

    public long delivered() {
        return Math.min(delivered, amount);
    }

    /** Quem deve saber que acabou, ou nulo se foi a própria rede ou se cancelaram. */
    public UUID owner() {
        return cancelled ? null : owner;
    }

    /** O que uma etapa está fazendo. */
    public enum State { DONE, WORKING, WAITING, BUSY, NO_MAKER }

    public record Step(ItemStack product, long done, long total, State state) {}

    private Object2LongMap<ItemKey> inputs(PatternData pattern) {
        return inputs.computeIfAbsent(pattern, PatternData::inputs);
    }

    private boolean any(ItemKey key) {
        if (any == null) {
            any = new HashSet<>();
            totals.keySet().stream().filter(PatternData::loose).forEach(pattern -> pattern.outputs().forEach(output -> any.add(output.getItem())));
        }
        return any.contains(key.stack().getItem());
    }

    private long inside(PatternData pattern) {
        ItemStack product = pattern.outputs().getFirst();
        return Math.ceilDiv(expected.getLong(ItemKey.of(product)), product.getCount());
    }

    public List<Step> steps(StorageNetwork network) {
        List<Step> steps = new ArrayList<>();
        totals.forEach((pattern, total) -> {
            long left = tasks.getOrDefault(pattern, 0L);
            long inside = Math.min(total - left, inside(pattern));
            State state = left <= 0 && inside <= 0 ? State.DONE : inside > 0 ? State.WORKING : network.makers(pattern).isEmpty() ? State.NO_MAKER
                    : !startable(network, pattern) ? State.WAITING : State.BUSY;
            ItemStack product = pattern.outputs().getFirst();
            steps.add(new Step(product, (total - left - inside) * product.getCount(), total * product.getCount(), state));
        });
        return steps;
    }

    /** De 0 a 1000. */
    public int progress() {
        long all = 0;
        long done = 0;
        for (Map.Entry<PatternData, Long> task : totals.entrySet()) {
            long left = tasks.getOrDefault(task.getKey(), 0L);
            all += task.getValue();
            done += task.getValue() - left - Math.min(task.getValue() - left, inside(task.getKey()));
        }
        return all == 0 ? 0 : (int) (1000 * done / all);
    }

    /** Segundos até acabar, no ritmo de até agora, ou -1 se ainda não dá para saber. */
    public int eta() {
        int progress = progress();
        return progress < 10 ? -1 : (int) Math.min(359_999, (long) age * (1000 - progress) / progress / 20);
    }

    /** Distribui o que dá para fazer agora. Verdadeiro quando acabou e tudo voltou para o estoque. */
    public boolean tick(StorageNetwork network) {
        age++;
        Iterator<Map.Entry<PatternData, Long>> iterator = tasks.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<PatternData, Long> task = iterator.next();
            PatternData pattern = task.getKey();
            long left = task.getValue();
            for (WeaverBlockEntity weaver : network.makers(pattern)) {
                if (left <= 0) {
                    break;
                }
                left -= pattern.machine() ? feed(weaver, pattern, left) : craft(network, weaver, pattern, left);
            }
            if (left <= 0) {
                iterator.remove();
            } else {
                task.setValue(left);
            }
        }
        if (!tasks.isEmpty() || !expected.isEmpty()) {
            return false;
        }
        return giveBack(network);
    }

    /** Quantas voltas o que está reservado aguenta. */
    private long ready(Object2LongMap<ItemKey> inputs, long limit) {
        for (Object2LongMap.Entry<ItemKey> input : inputs.object2LongEntrySet()) {
            limit = Math.min(limit, buffer.getLong(input.getKey()) / input.getLongValue());
        }
        return limit;
    }

    private boolean startable(StorageNetwork network, PatternData pattern) {
        List<StorageNetwork.Wear> tools = network.wears(pattern);
        return tools.isEmpty() ? ready(inputs(pattern), 1) == 1 || adapt(pattern) != null
                : ready(materials(pattern, tools), 1) == 1 && tools.stream().allMatch(tool -> buffer.keySet().stream().anyMatch(key -> tool.suits(key.stack())));
    }

    /** Uma etapa anterior devolveu o item com outros dados: a mesma receita, com o que veio. Nulo se falta algo. */
    private PatternData adapt(PatternData pattern) {
        Map<ItemKey, ItemKey> swaps = new HashMap<>();
        for (Object2LongMap.Entry<ItemKey> input : inputs(pattern).object2LongEntrySet()) {
            ItemKey key = input.getKey();
            if (buffer.getLong(key) >= input.getLongValue()) {
                continue;
            }
            ItemKey other = !any(key) ? null : buffer.object2LongEntrySet().stream().filter(entry -> entry.getLongValue() >= input.getLongValue()
                    && entry.getKey().stack().is(key.stack().getItem())).map(Map.Entry::getKey).findFirst().orElse(null);
            if (other == null) {
                return null;
            }
            swaps.put(key, other);
        }
        return pattern.with(swaps);
    }

    private void spend(Object2LongMap<ItemKey> inputs, List<ItemStack> outputs, long times) {
        for (Object2LongMap.Entry<ItemKey> input : inputs.object2LongEntrySet()) {
            take(buffer, input.getKey(), input.getLongValue() * times);
        }
        for (ItemStack output : outputs) {
            expected.addTo(ItemKey.of(output), output.getCount() * times);
        }
    }

    private long craft(StorageNetwork network, WeaverBlockEntity weaver, PatternData pattern, long left) {
        if (!weaver.idle()) {
            return 0;
        }
        List<StorageNetwork.Wear> tools = network.wears(pattern);
        if (!tools.isEmpty()) {
            return craftWith(tools, network, weaver, pattern, left);
        }
        long times = ready(inputs(pattern), Math.min(left, BATCH));
        PatternData now = times > 0 ? pattern : adapt(pattern);
        times = now == null ? 0 : Math.max(1, times);
        List<ItemStack> outputs = times <= 0 ? List.of() : network.craft(now);
        if (outputs.isEmpty() || !network.drain(times * CRAFT_COST)) {
            return 0;
        }
        spend(now.inputs(), outputs, times);
        weaver.weave(outputs, (int) times);
        return times;
    }

    /** Os ingredientes sem as ferramentas. */
    private Object2LongMap<ItemKey> materials(PatternData pattern, List<StorageNetwork.Wear> tools) {
        Object2LongOpenHashMap<ItemKey> materials = new Object2LongOpenHashMap<>(inputs(pattern));
        tools.forEach(tool -> materials.removeLong(tool.tool()));
        return materials;
    }

    /** Um lote com ferramentas que gastam: a mesma passa de uma volta para a outra, e no fim volta com o gasto que tiver. */
    private long craftWith(List<StorageNetwork.Wear> tools, StorageNetwork network, WeaverBlockEntity weaver, PatternData pattern, long left) {
        Object2LongMap<ItemKey> materials = materials(pattern, tools);
        long times = ready(materials, Math.min(left, BATCH));
        RecipeHolder<CraftingRecipe> recipe = times <= 0 ? null : PatternData.recipe(network.level(), pattern.grid());
        Object2LongOpenHashMap<ItemKey> made = new Object2LongOpenHashMap<>();
        Map<ItemKey, ItemKey> hand = new HashMap<>();
        long done = 0;
        while (recipe != null && done < times) {
            for (StorageNetwork.Wear tool : tools) {
                if (!hand.containsKey(tool.tool())) {
                    ItemKey found = grab(network, tool);
                    if (found != null) {
                        hand.put(tool.tool(), found);
                    }
                }
            }
            if (hand.size() < tools.size()) {
                break;
            }
            List<ItemStack> outputs = pattern.with(hand).craft(network.level(), recipe);
            if (outputs.isEmpty() || !network.drain(CRAFT_COST)) {
                break;
            }
            hand.clear();
            for (int i = 0; i < outputs.size(); i++) {
                ItemKey key = ItemKey.of(outputs.get(i));
                StorageNetwork.Wear tool = i == 0 ? null : tools.stream().filter(wear -> wear.suits(key.stack()) && !hand.containsKey(wear.tool())).findFirst().orElse(null);
                if (tool != null) {
                    hand.put(tool.tool(), key);
                } else {
                    made.addTo(key, outputs.get(i).getCount());
                }
            }
            done++;
        }
        if (done == 0) {
            hand.values().forEach(key -> buffer.addTo(key, 1));
            return 0;
        }
        hand.values().forEach(key -> made.addTo(key, 1));
        for (Object2LongMap.Entry<ItemKey> material : materials.object2LongEntrySet()) {
            take(buffer, material.getKey(), material.getLongValue() * done);
        }
        made.forEach(expected::addTo);
        weaver.weave(made.object2LongEntrySet().stream().map(entry -> entry.getKey().toStack(entry.getLongValue())).toList(), 1);
        return done;
    }

    /** Tira uma ferramenta do que está reservado, a mais gasta. Se gastaram mais do que a conta previa, busca outra no estoque. */
    private ItemKey grab(StorageNetwork network, StorageNetwork.Wear tool) {
        ItemKey found = buffer.keySet().stream().filter(key -> tool.suits(key.stack())).max(Comparator.comparingInt(key -> key.stack().getDamageValue())).orElse(null);
        if (found != null) {
            take(buffer, found, 1);
            return found;
        }
        if (expected.keySet().stream().anyMatch(key -> tool.suits(key.stack()))) {
            return null;
        }
        return network.tools(tool).stream().filter(key -> network.extract(key, 1, false) == 1).findFirst().orElse(null);
    }

    private long feed(WeaverBlockEntity weaver, PatternData pattern, long left) {
        long times = 0;
        while (times < Math.min(left, FEED)) {
            PatternData now = ready(inputs(pattern), 1) == 1 ? pattern : adapt(pattern);
            if (now == null || !weaver.push(now)) {
                break;
            }
            spend(now == pattern ? inputs(pattern) : now.inputs(), pattern.outputs(), 1);
            times++;
        }
        return times;
    }

    /** Fica com o que estava esperando. Devolve quanto aceitou. */
    long claim(StorageNetwork network, ItemKey key, long count, boolean simulate) {
        long wanted = Math.min(count, expected.getLong(key));
        if (!simulate) {
            take(expected, key, wanted);
        }
        if (wanted < count && any(key)) {
            // Veio com outros dados, e quem fez disse que não importa.
            for (ItemKey other : List.copyOf(expected.keySet())) {
                long some = other.equals(key) || !other.stack().is(key.stack().getItem()) ? 0 : Math.min(count - wanted, expected.getLong(other));
                wanted += some;
                if (!simulate) {
                    take(expected, other, some);
                }
            }
        }
        if (wanted <= 0 || simulate) {
            return wanted;
        }
        long kept = wanted;
        boolean loose = any(key);
        if (loose ? key.stack().is(goal.stack().getItem()) : key.equals(goal)) {
            delivered += wanted;
            // O pedido vai saindo pronto, a não ser que ainda sirva de ingrediente.
            if (tasks.keySet().stream().noneMatch(pattern -> loose ? pattern.grid().stream().anyMatch(stack -> stack.is(key.stack().getItem())) : inputs(pattern).containsKey(key))) {
                kept -= network.insert(key, wanted, false);
            }
        }
        if (kept > 0) {
            buffer.addTo(key, kept);
        }
        return wanted;
    }

    public void cancel() {
        cancelled = true;
        tasks.clear();
        expected.clear();
    }

    public boolean giveBack(StorageNetwork network) {
        for (ItemKey key : List.copyOf(buffer.keySet())) {
            take(buffer, key, network.store(key, buffer.getLong(key), false));
        }
        if (network.keep(lost)) {
            lost.clear();
        }
        return buffer.isEmpty();
    }

    /** O que ainda está reservado, para soltar no chão se o Arquivo for quebrado. */
    public Object2LongMap<ItemKey> buffer() {
        return buffer;
    }

    private static void take(Object2LongOpenHashMap<ItemKey> from, ItemKey key, long count) {
        if (count > 0 && from.addTo(key, -count) == count) {
            from.removeLong(key);
        }
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        CompoundTag tag = new CompoundTag();
        tag.putInt("id", id);
        ItemKey.CODEC.encodeStart(ops, goal).result().ifPresent(item -> tag.put("goal", item));
        tag.putLong("amount", amount);
        tag.putLong("delivered", delivered);
        ListTag reserved = ItemKey.save(buffer, registries);
        reserved.addAll(lost);
        tag.put("buffer", reserved);
        tag.put("expected", ItemKey.save(expected, registries));
        ListTag list = new ListTag();
        totals.forEach((pattern, total) -> PatternData.CODEC.encodeStart(ops, pattern).result().ifPresent(data -> {
            CompoundTag task = new CompoundTag();
            task.put("pattern", data);
            task.putLong("times", tasks.getOrDefault(pattern, 0L));
            task.putLong("total", total);
            list.add(task);
        }));
        tag.putInt("age", age);
        tag.putInt("level", level);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.put("tasks", list);
        return tag;
    }

    /** Nulo se o item pedido não existe mais. */
    public static CraftJob load(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ItemKey goal = ItemKey.CODEC.parse(ops, tag.get("goal")).result().orElse(null);
        if (goal == null) {
            return null;
        }
        Map<PatternData, Long> tasks = new LinkedHashMap<>();
        Map<PatternData, Long> totals = new LinkedHashMap<>();
        for (Tag entry : tag.getList("tasks", Tag.TAG_COMPOUND)) {
            CompoundTag task = (CompoundTag) entry;
            PatternData.CODEC.parse(ops, task.get("pattern")).result().ifPresent(pattern -> {
                long times = task.getLong("times");
                if (times > 0) {
                    tasks.put(pattern, times);
                }
                // Pedidos de versões antigas não sabiam o total.
                totals.put(pattern, Math.max(times, task.getLong("total")));
            });
        }
        ListTag lost = new ListTag();
        CraftJob job = new CraftJob(tag.getInt("id"), goal, tag.getLong("amount"),
                ItemKey.load(tag.getList("buffer", Tag.TAG_COMPOUND), registries, lost),
                ItemKey.load(tag.getList("expected", Tag.TAG_COMPOUND), registries, new ListTag()), tasks, totals, tag.hasUUID("owner") ? tag.getUUID("owner") : null);
        job.lost.addAll(lost);
        job.age = tag.getInt("age");
        job.setLevel(tag.getInt("level"));
        job.delivered = tag.getLong("delivered");
        return job;
    }
}

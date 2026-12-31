package br.com.fabricagalactica.storage;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.block.entity.AntennaBlockEntity;
import br.com.fabricagalactica.block.entity.ArchiveBlockEntity;
import br.com.fabricagalactica.block.entity.LinkBlockEntity;
import br.com.fabricagalactica.block.entity.NetworkNodeBlockEntity;
import br.com.fabricagalactica.block.entity.WeaverBlockEntity;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.item.MemoryCrystalItem;
import br.com.fabricagalactica.registry.ModRegistry;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongMaps;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Os blocos ligados por Cabo de Dados, ou encostados uns nos outros, e a soma do que os cristais deles guardam. Como nas outras redes
 * do mod, qualquer mudança descarta esta e a próxima é montada do zero.
 */
public class StorageNetwork {
    /** FE por tick: cada Arquivo e cada outro aparelho. Os cabos são de graça. */
    private static final int ARCHIVE_COST = 20;
    private static final int DEVICE_COST = 2;
    private static final int MOST_SUBSTITUTES = 48;
    private static final int MOST_QUOTAS = 64;
    /** Receitas lembradas. Padrões que ignoram os dados têm uma por combinação. */
    private static final int MOST_CRAFTED = 4096;
    /** Ticks entre as conferidas do estoque mínimo. */
    private static final int RESTOCK = 20;
    /** Ticks até tentar de novo um estoque mínimo que é complicado demais para calcular. */
    private static final int NAP = 1200;

    /** Do maior para o menor. Empate: sempre a mesma ordem, seja qual for o bloco que montou a rede. */
    private static final Comparator<NetworkNodeBlockEntity> ORDER = Comparator.comparingInt((NetworkNodeBlockEntity node) -> -node.priority())
            .thenComparing(node -> node.getLevel().dimension().location()).thenComparing(NetworkNodeBlockEntity::getBlockPos);

    private static final Comparator<ExternalStorage> BY_RANK = Comparator.comparingInt(storage -> storage.rank);

    private record Cell(CrystalStorage.Crystal crystal, long capacity, int priority) {
        /** Quanto ainda cabe disto. O balde de líquido que está pela metade completa de graça. */
        private long room(ItemKey key) {
            long free = Math.max(0, capacity - crystal.used);
            return key.liquid() ? free * 1000 + Math.floorMod(-crystal.items.getLong(key), 1000) : free;
        }

        private void shift(ItemKey key, long count) {
            long before = crystal.items.getLong(key);
            long now = before + count;
            if (now <= 0) {
                crystal.items.removeLong(key);
            } else {
                crystal.items.put(key, now);
            }
            crystal.used += key.weight(now) - key.weight(before);
        }
    }

    private final ServerLevel level;
    private final CrystalStorage storage;
    private final List<NetworkNodeBlockEntity> nodes = new ArrayList<>();
    private final List<ArchiveBlockEntity> archives = new ArrayList<>();
    private final List<WeaverBlockEntity> weavers = new ArrayList<>();
    private final List<Cell> cells = new ArrayList<>();
    private final List<ExternalStorage> outside = new ArrayList<>();
    /** De quem é cada baú: dois Elos encostados no mesmo contam uma vez só. */
    private final Map<ExternalStorage.Spot, ExternalStorage> owners = new HashMap<>();
    /** Em que baús cada item está, na ordem da fila. */
    private final Map<ItemKey, List<ExternalStorage>> holders = new HashMap<>();
    /** As prioridades de quem guarda, sem repetir, da maior para a menor. */
    private int[] levels = {};
    private final Object2LongOpenHashMap<ItemKey> totals = new Object2LongOpenHashMap<>();
    /** As versões guardadas de cada item, com encantamentos, gastos ou outros dados diferentes. */
    private final Map<Object, Set<ItemKey>> kinds = new HashMap<>();
    private final Map<ItemKey, List<PatternData>> patterns = new LinkedHashMap<>();
    private final Map<PatternData, List<WeaverBlockEntity>> makers = new LinkedHashMap<>();
    /** Quem faz as versões de um padrão com material parecido. */
    private final Map<PatternData, List<WeaverBlockEntity>> variants = new HashMap<>();
    private final Map<PatternData, Map<ItemKey, List<ItemKey>>> substitutes = new HashMap<>();
    private final Map<PatternData, List<ItemStack>> crafted = new HashMap<>();
    private final Map<PatternData, List<Wear>> wears = new HashMap<>();
    private RecipeManager recipes;
    private List<ItemKey> keys;
    private List<ItemKey> liquids;
    private long used;
    private long capacity;
    private int devices;
    private int antennas;
    private int version;
    private int turn;
    private final Map<ItemKey, Long> naps = new HashMap<>();
    private boolean online;
    private boolean valid = true;

    private StorageNetwork(ServerLevel level) {
        this.level = level;
        this.storage = CrystalStorage.get(level.getServer());
    }

    public static void build(ServerLevel level, NetworkNodeBlockEntity start) {
        StorageNetwork network = new StorageNetwork(level);
        Set<NetworkNodeBlockEntity> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Queue<NetworkNodeBlockEntity> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            NetworkNodeBlockEntity node = queue.remove();
            node.join(network);
            network.nodes.add(node);
            if (node instanceof ArchiveBlockEntity archive) {
                network.archives.add(archive);
            } else if (node.isDevice()) {
                network.devices++;
                if (node instanceof WeaverBlockEntity weaver) {
                    network.weavers.add(weaver);
                } else if (node instanceof LinkBlockEntity link) {
                    network.outside.addAll(link.storages());
                } else if (node instanceof AntennaBlockEntity antenna) {
                    network.antennas++;
                    // A outra metade do par pode estar em outra dimensão.
                    for (AntennaBlockEntity other : antenna.partners()) {
                        if (seen.add(other)) {
                            queue.add(other);
                        }
                    }
                }
            }
            for (Direction side : Direction.values()) {
                BlockPos neighbor = node.getBlockPos().relative(side);
                if (node.getLevel().isLoaded(neighbor) && node.getLevel().getBlockEntity(neighbor) instanceof NetworkNodeBlockEntity other && !other.isRemoved() && seen.add(other)) {
                    queue.add(other);
                }
            }
        }
        // Sempre o mesmo na frente, seja qual for o bloco que montou a rede.
        network.archives.sort(Comparator.comparing((ArchiveBlockEntity archive) -> archive.getLevel().dimension().location()).thenComparing(ArchiveBlockEntity::getBlockPos));
        network.reorder();
        // Ligada até o primeiro tick dizer o contrário, para a tela não piscar quando alguém põe um cabo.
        network.online = network.archives.stream().anyMatch(archive -> archive.energy().getEnergyStored() > 0);
        network.light();
    }

    /** Alguém mudou de prioridade, ou a rede acabou de ser montada. */
    public void reorder() {
        outside.sort(Comparator.comparing(ExternalStorage::link, ORDER));
        weavers.sort(ORDER);
        // Quando dois Elos dividem um baú, ele é do primeiro da fila, que pode ter mudado.
        owners.clear();
        for (int i = 0; i < outside.size(); i++) {
            ExternalStorage storage = outside.get(i);
            storage.rank = i;
            storage.at = storage.place();
            if (storage.at != null) {
                owners.putIfAbsent(storage.at, storage);
            }
        }
        recount();
        for (ExternalStorage storage : outside) {
            if (!storage.known(taken(storage)) || storage.at == null && !storage.items.isEmpty()) {
                look(storage);
            }
        }
        refreshPatterns();
    }

    public boolean isValid() {
        return valid;
    }

    public void invalidate() {
        valid = false;
    }

    /** Muda sempre que o conteúdo, os padrões ou o estado mudam. */
    public int version() {
        return version;
    }

    public boolean online() {
        return online;
    }

    /** Tem uma Antena: responde a Controles Estelares. */
    public boolean wireless() {
        return antennas > 0;
    }

    /** Os chunks com blocos desta rede em uma dimensão, os mais perto de {@code center} primeiro, até o limite. */
    public LongSet chunks(ServerLevel where, BlockPos center, int most) {
        LongSet all = new LongOpenHashSet();
        for (NetworkNodeBlockEntity node : nodes) {
            if (node.getLevel() != where) {
                continue;
            }
            all.add(ChunkPos.asLong(node.getBlockPos()));
            if (node.isDevice()) {
                // Os baús e máquinas encostados também precisam estar acordados.
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    all.add(ChunkPos.asLong(node.getBlockPos().relative(side)));
                }
            }
        }
        if (all.size() <= most) {
            return all;
        }
        ChunkPos middle = new ChunkPos(center);
        return new LongOpenHashSet(all.longStream().boxed().sorted(Comparator.comparingInt(chunk -> middle.distanceSquared(new ChunkPos(chunk)))).limit(most)
                .mapToLong(Long::longValue).toArray());
    }

    public boolean hasArchive() {
        return !archives.isEmpty();
    }

    public long used() {
        return used;
    }

    public long capacity() {
        return capacity;
    }

    public int devices() {
        return devices + archives.size();
    }

    /** Cuida da energia da rede. */
    public ArchiveBlockEntity lead() {
        return archives.isEmpty() ? null : archives.getFirst();
    }

    public Object2LongMap<ItemKey> contents() {
        return Object2LongMaps.unmodifiable(totals);
    }

    public Map<ItemKey, List<PatternData>> patterns() {
        return patterns;
    }

    public List<WeaverBlockEntity> makers(PatternData pattern) {
        List<WeaverBlockEntity> known = makers.get(pattern);
        return known != null || pattern.machine() && !pattern.loose() ? known == null ? List.of() : known : variants.computeIfAbsent(pattern, key -> {
            Set<WeaverBlockEntity> found = new LinkedHashSet<>();
            makers.forEach((other, weavers) -> {
                if (other.similar(key)) {
                    found.addAll(weavers);
                }
            });
            return found.stream().sorted(ORDER).toList();
        });
    }

    /** Uma ferramenta que a receita devolve gasta, e quanto gasta por volta. */
    record Wear(ItemKey tool, int step) {
        boolean suits(ItemStack stack) {
            return stack.is(tool.stack().getItem());
        }

        /** Quantas voltas aguenta. */
        long uses(ItemStack stack) {
            return Math.max(1, (stack.getMaxDamage() - stack.getDamageValue()) / step);
        }
    }

    /** As ferramentas deste padrão de bancada: a mesma serve para muitas voltas. */
    List<Wear> wears(PatternData pattern) {
        return pattern.machine() ? List.of() : wears.computeIfAbsent(pattern, any -> {
            List<Wear> found = new ArrayList<>();
            List<ItemStack> made = craft(pattern);
            for (Object2LongMap.Entry<ItemKey> input : pattern.inputs().object2LongEntrySet()) {
                ItemStack tool = input.getKey().stack();
                if (input.getLongValue() != 1 || !tool.isDamageableItem()) {
                    continue;
                }
                made.stream().skip(1).filter(left -> left.is(tool.getItem()) && left.getDamageValue() > tool.getDamageValue()).findFirst()
                        .filter(left -> !pattern.with(Map.of(input.getKey(), ItemKey.of(left))).craft(level).isEmpty())
                        .ifPresent(left -> found.add(new Wear(input.getKey(), left.getDamageValue() - tool.getDamageValue())));
            }
            return List.copyOf(found);
        });
    }

    /** As ferramentas guardadas que servem, a mais gasta primeiro. As encantadas e as com nome ficam para o dono. */
    List<ItemKey> tools(Wear wear) {
        return kin(wear.tool).stream().filter(key -> key.equals(wear.tool) || !key.stack().isEnchanted())
                .sorted(Comparator.comparingInt(key -> -key.stack().getDamageValue())).toList();
    }

    /** O próprio item e as outras versões dele que a rede pode gastar no lugar: as mais simples primeiro. */
    List<ItemKey> kin(ItemKey key) {
        List<ItemKey> all = new ArrayList<>();
        all.add(key);
        kinds.getOrDefault(key.kind(), Set.of()).stream().filter(other -> !other.equals(key) && !other.precious())
                .sorted(Comparator.comparingInt(other -> other.stack().getComponentsPatch().size())).forEach(all::add);
        return all;
    }

    /** Quanto há de um item para o estoque mínimo. Se quem faz ignora os dados, qualquer versão conta: senão faria para sempre. */
    public long stock(ItemKey key) {
        return patterns.getOrDefault(key, List.of()).stream().noneMatch(PatternData::loose) ? count(key)
                : kinds.getOrDefault(key.kind(), Set.of()).stream().mapToLong(this::count).sum();
    }

    /** Guarda o que uma fabricação não conseguiu ler do disco. */
    boolean keep(ListTag lost) {
        if (lost.isEmpty()) {
            return true;
        }
        if (cells.isEmpty()) {
            return false;
        }
        cells.getFirst().crystal.keep(lost);
        storage.setDirty();
        return true;
    }

    /** O que uma volta deste padrão devolve. A receita é procurada uma vez só. */
    List<ItemStack> craft(PatternData pattern) {
        if (crafted.size() > MOST_CRAFTED) {
            crafted.clear();
        }
        return crafted.computeIfAbsent(pattern, key -> key.craft(level));
    }

    /** O que a receita de bancada aceita no lugar deste ingrediente, sem mudar o produto. */
    List<ItemKey> substitutes(PatternData pattern, ItemKey key) {
        if (pattern.machine()) {
            return List.of();
        }
        return substitutes.computeIfAbsent(pattern, any -> new HashMap<>()).computeIfAbsent(key, any -> {
            RecipeHolder<CraftingRecipe> recipe = PatternData.recipe(level, pattern.grid());
            if (recipe == null) {
                return List.of();
            }
            Set<ItemKey> options = new LinkedHashSet<>();
            for (Ingredient ingredient : recipe.value().getIngredients()) {
                if (ingredient.test(key.stack())) {
                    for (ItemStack option : ingredient.getItems()) {
                        options.add(ItemKey.of(option));
                    }
                }
            }
            options.remove(key);
            return options.stream().limit(MOST_SUBSTITUTES).filter(option -> !pattern.with(Map.of(key, option)).craft(level).isEmpty()).toList();
        });
    }

    /** O que ensinar uma receita pode dar. */
    public enum Lesson { LEARNED, KNOWN, NO_WEAVER, NO_MACHINE, NO_BLANK }

    /** Grava a receita em um Tecelão com lugar. Receita de máquina só vale em um que esteja encostado em quem aceite os ingredientes. */
    public Lesson teach(PatternData pattern, BooleanSupplier spendBlank) {
        if (makers.containsKey(pattern) || pattern.products().keySet().stream().allMatch(product -> patterns.getOrDefault(product, List.of()).stream()
                .anyMatch(known -> known.inputs().equals(pattern.inputs()) && known.products().equals(pattern.products())))) {
            return Lesson.KNOWN;
        }
        Lesson why = Lesson.NO_WEAVER;
        for (WeaverBlockEntity weaver : weavers) {
            int slot = weaver.freeSlot();
            if (slot < 0) {
                continue;
            }
            if (pattern.machine() && !weaver.serves(pattern)) {
                why = Lesson.NO_MACHINE;
                continue;
            }
            if (!spendBlank.getAsBoolean()) {
                return Lesson.NO_BLANK;
            }
            ItemStack stack = new ItemStack(ModRegistry.STAR_PATTERN.get());
            stack.set(ModRegistry.PATTERN.get(), pattern);
            weaver.patternSlots().setStackInSlot(slot, stack);
            return Lesson.LEARNED;
        }
        return why;
    }

    /** Quanto a rede deve manter de cada item. */
    public Map<ItemKey, Long> quotas() {
        Map<ItemKey, Long> all = new LinkedHashMap<>();
        archives.forEach(archive -> archive.quotas().forEach((key, amount) -> all.merge(key, amount, Math::max)));
        return all;
    }

    /** A urgência de um item do estoque mínimo: -1 baixa, 0 normal, 1 alta. */
    public int quotaLevel(ItemKey key) {
        return archives.stream().filter(archive -> archive.quotas().containsKey(key)).mapToInt(archive -> archive.quotaLevel(key)).max().orElse(0);
    }

    public void setQuotaLevel(ItemKey key, int level) {
        archives.stream().filter(archive -> archive.quotas().containsKey(key)).forEach(archive -> archive.setQuotaLevel(key, level));
        // O que já está sendo feito para repor muda junto.
        jobs().stream().filter(job -> job.owner() == null && job.goal().equals(key)).forEach(job -> job.setLevel(level));
        version++;
    }

    /** Zero deixa de manter. */
    public void setQuota(ItemKey key, long amount) {
        int level = quotaLevel(key);
        naps.remove(key);
        archives.forEach(archive -> archive.setQuota(key, 0));
        if (amount > 0 && lead() != null && quotas().size() < MOST_QUOTAS) {
            lead().setQuota(key, Math.min(amount, CraftPlan.most(key)));
            lead().setQuotaLevel(key, level);
        }
        version++;
    }

    /** O que já está a caminho, somando os pedidos. */
    public long coming(ItemKey key) {
        return jobs().stream().filter(job -> job.goal().equals(key)).mapToLong(job -> job.amount() - job.delivered()).sum();
    }

    /** Quanto falta de um item para o combinado, se der para pedir agora. */
    private long lacking(ItemKey key, long amount) {
        return patterns.containsKey(key) && coming(key) <= 0 ? amount - stock(key) : 0;
    }

    /**
     * Pede o que falta de um item, ou o tanto que der. Os mais urgentes vêm antes; se o material de um não chega, tenta o próximo. No
     * mesmo grau eles revezam.
     */
    private void restock() {
        List<Map.Entry<ItemKey, Long>> all = new ArrayList<>(quotas().entrySet());
        if (all.isEmpty() || lead() == null) {
            return;
        }
        Collections.rotate(all, -Math.floorMod(turn++, all.size()));
        all.sort(Comparator.comparingInt(quota -> -quotaLevel(quota.getKey())));
        long deadline = System.nanoTime() + 5_000_000L;
        for (Map.Entry<ItemKey, Long> quota : all) {
            ItemKey key = quota.getKey();
            long wanted = lacking(key, quota.getValue());
            if (wanted <= 0 || naps.getOrDefault(key, 0L) > level.getGameTime()) {
                continue;
            }
            CraftPlan plan = CraftPlan.restock(this, key, wanted, 10);
            if (plan.gaveUp()) {
                naps.put(key, level.getGameTime() + NAP);
            } else {
                naps.remove(key);
            }
            if (plan.possible() && lead().start(plan, null) || System.nanoTime() > deadline) {
                return;
            }
        }
    }

    public List<CraftJob> jobs() {
        List<CraftJob> jobs = new ArrayList<>();
        archives.forEach(archive -> jobs.addAll(archive.jobs()));
        // No mesmo grau, o que um jogador pediu passa na frente do que a rede pediu sozinha. Empate: quem chegou antes.
        jobs.sort(Comparator.comparingInt((CraftJob job) -> -job.level()).thenComparing(CraftJob::automatic));
        return jobs;
    }

    /** Dá a vez a cada fabricação, a mais urgente primeiro. */
    private void work() {
        for (CraftJob job : jobs()) {
            if (job.tick(this)) {
                archives.forEach(archive -> archive.finish(job));
            }
        }
    }

    /** Uma vez por tick, chamada pelo primeiro Arquivo. */
    public void tick() {
        boolean powered = drain(archives.size() * ARCHIVE_COST + devices * DEVICE_COST + (long) antennas * Config.ANTENNA_ENERGY.get());
        if (powered != online) {
            online = powered;
            version++;
            light();
        }
        for (ExternalStorage storage : outside) {
            if (storage.due(level.getGameTime())) {
                look(storage);
            }
        }
        if (online && level.getGameTime() % RESTOCK == 0) {
            restock();
        }
        if (recipes != level.getRecipeManager()) {
            // Usaram o /reload.
            recipes = level.getRecipeManager();
            crafted.clear();
            wears.clear();
            substitutes.clear();
        }
        if (online) {
            work();
        }
    }

    /** Tira energia dos Arquivos, ou nada se não houver toda. */
    public boolean drain(long amount) {
        long stored = 0;
        for (ArchiveBlockEntity archive : archives) {
            stored += archive.energy().getEnergyStored();
        }
        if (stored < amount) {
            return false;
        }
        for (ArchiveBlockEntity archive : archives) {
            int taken = (int) Math.min(amount, archive.energy().getEnergyStored());
            archive.energy().add(-taken);
            amount -= taken;
        }
        return true;
    }

    private void light() {
        for (NetworkNodeBlockEntity node : nodes) {
            node.setLit(online);
        }
    }

    /** Refaz a soma. Só quando um cristal entra ou sai. */
    public void recount() {
        cells.clear();
        totals.clear();
        keys = null;
        used = 0;
        capacity = 0;
        Set<UUID> seen = new HashSet<>();
        for (ArchiveBlockEntity archive : archives) {
            for (int slot = 0; slot < archive.crystals().getSlots(); slot++) {
                ItemStack stack = archive.crystals().getStackInSlot(slot);
                if (!(stack.getItem() instanceof MemoryCrystalItem item)) {
                    continue;
                }
                UUID id = MemoryCrystalItem.id(stack);
                // Duas cópias do mesmo cristal guardam uma coisa só.
                if (!seen.add(id)) {
                    continue;
                }
                CrystalStorage.Crystal crystal = storage.crystal(id);
                cells.add(new Cell(crystal, item.capacity(), archive.priority()));
                capacity += item.capacity();
                used += crystal.used;
                crystal.items.object2LongEntrySet().fastForEach(entry -> totals.addTo(entry.getKey(), entry.getLongValue()));
            }
        }
        holders.clear();
        // Na ordem da fila, então cada lista já nasce arrumada.
        for (ExternalStorage storage : outside) {
            storage.items.object2LongEntrySet().fastForEach(entry -> {
                totals.addTo(entry.getKey(), entry.getLongValue());
                holders.computeIfAbsent(entry.getKey(), key -> new ArrayList<>(2)).add(storage);
            });
        }
        kinds.clear();
        totals.keySet().forEach(key -> kinds.computeIfAbsent(key.kind(), any -> new HashSet<>(2)).add(key));
        cells.sort(Comparator.comparingInt(cell -> -cell.priority));
        levels = IntStream.concat(cells.stream().mapToInt(Cell::priority), outside.stream().mapToInt(ExternalStorage::priority))
                .distinct().boxed().sorted(Comparator.reverseOrder()).mapToInt(Integer::intValue).toArray();
        version++;
    }

    private boolean taken(ExternalStorage storage) {
        return storage.at != null && owners.get(storage.at) != storage;
    }

    /** Olha de novo um inventário de fora e acerta a soma. */
    private void look(ExternalStorage storage) {
        ExternalStorage.Spot place = storage.place();
        if (!Objects.equals(place, storage.at)) {
            // O próximo Elo encostado nele assume na vez dele.
            owners.remove(storage.at, storage);
            storage.at = place;
        }
        ExternalStorage before = place == null ? storage : owners.get(place);
        if (before == null || before.rank > storage.rank) {
            owners.put(place, storage);
            if (before != null) {
                look(before);
            }
        }
        Object2LongOpenHashMap<ItemKey> now = storage.look(level.getGameTime(), taken(storage));
        if (now == null || now.equals(storage.items)) {
            return;
        }
        for (ItemKey key : List.copyOf(storage.items.keySet())) {
            if (!now.containsKey(key)) {
                shift(storage, key, -storage.items.getLong(key));
            }
        }
        now.object2LongEntrySet().fastForEach(entry -> shift(storage, entry.getKey(), entry.getLongValue() - storage.items.getLong(entry.getKey())));
    }

    /** Muda a conta de um item em um inventário de fora, no índice e na soma. */
    private void shift(ExternalStorage storage, ItemKey key, long count) {
        if (count == 0) {
            return;
        }
        long before = storage.items.addTo(key, count);
        if (before == 0) {
            List<ExternalStorage> list = holders.computeIfAbsent(key, any -> new ArrayList<>(2));
            int place = Collections.binarySearch(list, storage, BY_RANK);
            if (place < 0) {
                list.add(-place - 1, storage);
            }
        } else if (before + count <= 0) {
            storage.items.removeLong(key);
            List<ExternalStorage> list = holders.get(key);
            if (list != null && list.remove(storage) && list.isEmpty()) {
                holders.remove(key);
            }
        }
        add(key, count);
        version++;
    }

    /** Os baús que têm o item. Uma cópia, porque quem percorre costuma mudar a conta. */
    private List<ExternalStorage> holding(ItemKey key) {
        List<ExternalStorage> list = holders.get(key);
        return list == null ? List.of() : List.copyOf(list);
    }

    /** Confere na hora os inventários de fora que dizem ter o item. */
    private void check(ItemKey key) {
        for (ExternalStorage storage : holding(key)) {
            if (storage.stale(level.getGameTime())) {
                look(storage);
            }
        }
    }

    private void add(ItemKey key, long count) {
        long before = totals.addTo(key, count);
        if (before + count <= 0) {
            totals.removeLong(key);
            keys = null;
            Set<ItemKey> kind = kinds.get(key.kind());
            if (kind != null && kind.remove(key) && kind.isEmpty()) {
                kinds.remove(key.kind());
            }
        } else if (before == 0) {
            keys = null;
            kinds.computeIfAbsent(key.kind(), any -> new HashSet<>(2)).add(key);
        }
    }

    public void refreshPatterns() {
        patterns.clear();
        makers.clear();
        variants.clear();
        substitutes.clear();
        crafted.clear();
        wears.clear();
        naps.clear();
        for (WeaverBlockEntity weaver : weavers) {
            for (PatternData pattern : weaver.patterns()) {
                List<WeaverBlockEntity> list = makers.computeIfAbsent(pattern, key -> new ArrayList<>());
                if (list.isEmpty()) {
                    for (ItemKey product : pattern.products().keySet()) {
                        patterns.computeIfAbsent(product, key -> new ArrayList<>()).add(pattern);
                    }
                }
                if (!list.contains(weaver)) {
                    list.add(weaver);
                }
            }
        }
        version++;
    }

    public long count(ItemKey key) {
        return totals.getLong(key);
    }

    /** Lista estável dos tipos, para canos que leem slot por slot. */
    public List<ItemKey> keys() {
        if (keys == null) {
            Map<Boolean, List<ItemKey>> all = totals.keySet().stream().collect(Collectors.partitioningBy(ItemKey::liquid));
            keys = List.copyOf(all.get(false));
            liquids = List.copyOf(all.get(true));
        }
        return keys;
    }

    /** O mesmo, dos líquidos. */
    public List<ItemKey> liquids() {
        keys();
        return liquids;
    }

    /** Guarda direto nos cristais. Devolve quanto entrou. */
    public long insert(ItemKey key, long count, boolean simulate) {
        return online ? store(key, count, simulate) : 0;
    }

    /**
     * Como {@link #insert}, mesmo sem energia: usado para devolver o que uma fabricação tinha reservado. Começa por quem tem a maior
     * prioridade. No mesmo número, vai para o baú que já tem o item, depois para os Elos marcados para receber tudo, depois para os
     * cristais, e por fim para onde couber.
     */
    public long store(ItemKey key, long count, boolean simulate) {
        long left = Math.max(0, count);
        List<ExternalStorage> known = holding(key);
        for (int level : levels) {
            left -= storeOutside(known, key, left, simulate, level, storage -> storage.mode() != LinkBlockEntity.Mode.READ);
            left -= storeOutside(outside, key, left, simulate, level, storage -> storage.mode() == LinkBlockEntity.Mode.FIRST && !storage.items.containsKey(key));
            left -= storeInside(key, left, simulate, level);
            left -= storeOutside(outside, key, left, simulate, level, storage -> storage.mode() == LinkBlockEntity.Mode.MIXED && !storage.items.containsKey(key));
            if (left <= 0) {
                break;
            }
        }
        return Math.max(0, count) - left;
    }

    private long storeOutside(List<ExternalStorage> among, ItemKey key, long count, boolean simulate, int level, Predicate<ExternalStorage> where) {
        long left = count;
        for (ExternalStorage storage : count <= 0 ? List.<ExternalStorage>of() : among) {
            if (left <= 0) {
                break;
            }
            if (storage.at == null || storage.liquid() != key.liquid() || storage.priority() != level || !where.test(storage)) {
                continue;
            }
            long moved = storage.insert(key, left, simulate);
            left -= moved;
            if (moved > 0 && !simulate) {
                shift(storage, key, moved);
            }
        }
        return count - left;
    }

    private long storeInside(ItemKey key, long count, boolean simulate, int level) {
        long free = 0;
        for (Cell cell : cells) {
            free += cell.priority == level ? cell.room(key) : 0;
        }
        // Um item que o mod dele não sabe salvar sumiria quando o mundo fechasse: melhor recusar.
        long left = key.storable(this.level.registryAccess()) ? Math.clamp(count, 0, free) : 0;
        if (simulate || left == 0) {
            return left;
        }
        long wanted = left;
        // Primeiro onde o item já está, para cada tipo ficar em poucos cristais.
        for (int turn = 0; turn < 2 && left > 0; turn++) {
            for (Cell cell : cells) {
                long room = cell.room(key);
                if (left <= 0) {
                    break;
                }
                if (cell.priority != level || room <= 0 || turn == 0 != cell.crystal.items.containsKey(key)) {
                    continue;
                }
                long moved = Math.min(left, room);
                cell.shift(key, moved);
                left -= moved;
            }
        }
        long moved = wanted - left;
        if (moved > 0) {
            add(key, moved);
            changed();
        }
        return moved;
    }

    /** Tira de quem tem a menor prioridade, para a maior ficar cheia. No mesmo número, dos cristais antes dos baús. Devolve quanto saiu. */
    public long extract(ItemKey key, long count, boolean simulate) {
        if (!online || count <= 0) {
            return 0;
        }
        check(key);
        long wanted = Math.min(count, totals.getLong(key));
        if (simulate || wanted <= 0) {
            return Math.max(0, wanted);
        }
        long left = wanted;
        for (int i = levels.length - 1; i >= 0 && left > 0; i--) {
            left -= takeInside(key, left, levels[i]);
            left -= takeOutside(key, left, levels[i]);
        }
        return wanted - left;
    }

    private long takeInside(ItemKey key, long count, int level) {
        long left = count;
        for (Cell cell : cells) {
            long there = cell.priority == level ? cell.crystal.items.getLong(key) : 0;
            long taken = Math.min(there, left);
            if (taken <= 0) {
                continue;
            }
            cell.shift(key, -taken);
            left -= taken;
            if (left == 0) {
                break;
            }
        }
        long inside = count - left;
        if (inside > 0) {
            add(key, -inside);
            changed();
        }
        return inside;
    }

    private long takeOutside(ItemKey key, long count, int level) {
        long left = count;
        for (ExternalStorage storage : count <= 0 ? List.<ExternalStorage>of() : holding(key)) {
            if (left <= 0) {
                break;
            }
            long there = storage.priority() == level ? storage.items.getLong(key) : 0;
            if (there <= 0) {
                continue;
            }
            long moved = storage.extract(key, Math.min(left, there));
            left -= moved;
            // O que ele dizia ter e não deu deixa de contar até a próxima olhada.
            shift(storage, key, -(moved < Math.min(left + moved, there) ? there : moved));
        }
        return count - left;
    }

    private void changed() {
        used = cells.stream().mapToLong(cell -> cell.crystal.used).sum();
        version++;
        storage.setDirty();
    }

    /** Porta de entrada de tudo o que vem de fora: atende primeiro as fabricações que esperam o item. Devolve o que não coube. */
    public ItemStack receive(ItemStack stack, boolean simulate) {
        if (!online || stack.isEmpty()) {
            return stack;
        }
        if (LiquidItem.is(stack)) {
            FluidStack fluid = LiquidItem.fluid(stack);
            long taken = fluid.isEmpty() ? 0 : receive(ItemKey.of(fluid), fluid.getAmount(), simulate);
            return taken == 0 ? stack : LiquidItem.pack(fluid.copyWithAmount((int) (fluid.getAmount() - taken)));
        }
        long taken = receive(ItemKey.of(stack), stack.getCount(), simulate);
        return taken == 0 ? stack : stack.copyWithCount((int) (stack.getCount() - taken));
    }

    /** O mesmo, para itens ou mB de líquido. Devolve quanto entrou. */
    public long receive(ItemKey key, long count, boolean simulate) {
        if (!online || count <= 0) {
            return 0;
        }
        long left = count;
        for (CraftJob job : jobs()) {
            left -= job.claim(this, key, left, simulate);
        }
        return count - left + insert(key, left, simulate);
    }

    public ServerLevel level() {
        return level;
    }
}

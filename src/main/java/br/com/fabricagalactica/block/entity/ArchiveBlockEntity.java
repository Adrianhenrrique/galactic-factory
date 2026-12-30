package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.item.MemoryCrystalItem;
import br.com.fabricagalactica.menu.ArchiveMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.CraftJob;
import br.com.fabricagalactica.storage.CraftPlan;
import br.com.fabricagalactica.storage.CrystalStorage;
import br.com.fabricagalactica.storage.ItemKey;
import br.com.fabricagalactica.storage.StorageNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** O centro da rede: guarda os cristais, a energia e as fabricações em andamento. Vários na mesma rede somam. */
public class ArchiveBlockEntity extends NetworkNodeBlockEntity implements MenuProvider {
    public static final int CRYSTALS = 8;
    private static final int CAPACITY = 200_000;
    private static final int MAX_RECEIVE = 20_000;
    private static final int LABEL_INTERVAL = 20;

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, MAX_RECEIVE, 0, this::markUnsaved);
    private final ItemStackHandler crystals = new ItemStackHandler(CRYSTALS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (level != null && !level.isClientSide && current() != null) {
                current().recount();
            }
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof MemoryCrystalItem;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    private final IItemHandler items = new NetworkHandler(this, true);
    private final IFluidHandler liquids = new NetworkFluids(this::anyNetwork, true, null);
    private final List<CraftJob> jobs = new ArrayList<>();
    private final Map<ItemKey, Long> quotas = new LinkedHashMap<>();
    /** Só os itens do estoque mínimo com urgência diferente da normal. */
    private final Map<ItemKey, Integer> levels = new HashMap<>();
    private int nextJob = 1;
    private int labelVersion = -1;

    public ArchiveBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ARCHIVE_BE.get(), pos, state);
    }

    public EnergyBuffer energy() {
        return energy;
    }

    public ItemStackHandler crystals() {
        return crystals;
    }

    /** O que canos e dutos enxergam: a rede inteira. */
    public IFluidHandler liquids() {
        return liquids;
    }

    public IItemHandler items() {
        return items;
    }

    public List<CraftJob> jobs() {
        return jobs;
    }

    /** Quanto manter de cada item, combinado neste Arquivo. */
    public Map<ItemKey, Long> quotas() {
        return quotas;
    }

    public void setQuota(ItemKey key, long amount) {
        if (amount > 0) {
            quotas.put(key, amount);
        } else {
            quotas.remove(key);
            levels.remove(key);
        }
        setChanged();
    }

    public int quotaLevel(ItemKey key) {
        return levels.getOrDefault(key, 0);
    }

    public void setQuotaLevel(ItemKey key, int level) {
        if (level == 0) {
            levels.remove(key);
        } else {
            levels.put(key, Math.clamp(level, -1, 1));
        }
        setChanged();
    }

    /** Conta para quem pediu, se ele estiver no jogo. */
    private void tell(CraftJob job) {
        ServerPlayer player = job.owner() == null ? null : level.getServer().getPlayerList().getPlayer(job.owner());
        if (player != null) {
            player.displayClientMessage(Component.translatable(job.goal().liquid() ? "message.fabrica_galactica.craft_done.liquid" : "message.fabrica_galactica.craft_done", String.format("%,d", job.amount()), job.goal().stack().getHoverName()).withStyle(ChatFormatting.AQUA), true);
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.4F);
        }
    }

    private void markUnsaved() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    /** Começa a fabricar. Falso se faltou algo desde a conta. */
    public boolean start(CraftPlan plan) {
        return start(plan, null);
    }

    /** {@code owner} é avisado quando acabar. */
    public boolean start(CraftPlan plan, UUID owner) {
        CraftJob job = CraftJob.start(nextJob, network(), plan, owner);
        if (job == null) {
            return false;
        }
        nextJob++;
        job.setLevel(owner == null ? network().quotaLevel(plan.goal()) : 0);
        jobs.add(job);
        setChanged();
        return true;
    }

    /** Acabou e tudo voltou para o estoque. */
    public void finish(CraftJob job) {
        if (jobs.remove(job)) {
            setChanged();
            tell(job);
        }
    }

    public void cancel(int id) {
        jobs.stream().filter(job -> job.id() == id).forEach(CraftJob::cancel);
        setChanged();
    }

    @Override
    public void serverTick() {
        StorageNetwork network = network();
        if (network.lead() == this) {
            network.tick();
        }
        if (network.online() && !jobs.isEmpty()) {
            setChanged();
        }
        if ((level.getGameTime() + worldPosition.asLong()) % LABEL_INTERVAL == 0 && labelVersion != network.version()) {
            labelVersion = network.version();
            label();
        }
    }

    /** Escreve em cada cristal quanto ele guarda, para o item mostrar fora do Arquivo. */
    private void label() {
        CrystalStorage storage = CrystalStorage.get(level.getServer());
        for (int slot = 0; slot < CRYSTALS; slot++) {
            ItemStack stack = crystals.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                stack.set(ModRegistry.STORED.get(), storage.crystal(MemoryCrystalItem.id(stack)).used());
            }
        }
    }

    @Override
    public void dropContents() {
        // Primeiro as reservas voltam para os cristais, que ainda estão aqui.
        StorageNetwork network = network();
        for (CraftJob job : jobs) {
            job.cancel();
            if (!job.giveBack(network)) {
                job.buffer().object2LongEntrySet().forEach(entry -> drop(entry.getKey(), entry.getLongValue()));
            }
        }
        jobs.clear();
        label();
        for (int slot = 0; slot < CRYSTALS; slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), crystals.getStackInSlot(slot));
        }
    }

    private void drop(ItemKey key, long count) {
        if (key.liquid()) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), LiquidItem.pack(key.fluid(count)));
            return;
        }
        int size = key.stack().getMaxStackSize();
        for (; count > 0; count -= size) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), key.toStack(Math.min(count, size)));
        }
    }

    public int comparatorSignal() {
        StorageNetwork network = network();
        return network.used() == 0 || network.capacity() == 0 ? 0 : 1 + (int) (14 * network.used() / network.capacity());
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        label();
        return new ArchiveMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("crystals", crystals.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("next_job", nextJob);
        ListTag list = new ListTag();
        jobs.forEach(job -> list.add(job.save(registries)));
        tag.put("jobs", list);
        ListTag kept = new ListTag();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        quotas.forEach((key, amount) -> ItemKey.CODEC.encodeStart(ops, key).result().ifPresent(item -> {
            CompoundTag quota = new CompoundTag();
            quota.put("item", item);
            quota.putLong("amount", amount);
            quota.putInt("level", quotaLevel(key));
            kept.add(quota);
        }));
        tag.put("quotas", kept);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        crystals.deserializeNBT(registries, tag.getCompound("crystals"));
        energy.set(tag.getInt("energy"));
        nextJob = Math.max(1, tag.getInt("next_job"));
        quotas.clear();
        levels.clear();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (Tag entry : tag.getList("quotas", Tag.TAG_COMPOUND)) {
            CompoundTag quota = (CompoundTag) entry;
            ItemKey.CODEC.parse(ops, quota.get("item")).result().ifPresent(key -> {
                quotas.put(key, quota.getLong("amount"));
                setQuotaLevel(key, quota.getInt("level"));
            });
        }
        jobs.clear();
        for (Tag entry : tag.getList("jobs", Tag.TAG_COMPOUND)) {
            CraftJob job = CraftJob.load((CompoundTag) entry, registries);
            if (job != null) {
                jobs.add(job);
            }
        }
    }
}

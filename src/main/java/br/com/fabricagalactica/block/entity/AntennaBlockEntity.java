package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.item.EntangledStarItem;
import br.com.fabricagalactica.menu.AntennaMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Antena Estelar. Com metade de um par de Estrelas Entrelaçadas, a rede dela e a da outra metade são uma só, a qualquer distância. Ela
 * também segura carregados os chunks da própria rede, senão ninguém responderia de longe.
 */
public class AntennaBlockEntity extends NetworkNodeBlockEntity implements MenuProvider {
    public static final TicketController TICKETS = new TicketController(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "antenna"));
    /** Sem estrela: só atende o controle. */
    public static final int EMPTY = 0;
    /** Com a estrela, mas a outra metade não está em nenhuma antena carregada. */
    public static final int WAITING = 1;
    public static final int LINKED = 2;
    private static final int HOLD_INTERVAL = 40;
    private static final int LOOK_INTERVAL = 5;
    /** As antenas carregadas de cada par. Só no servidor. */
    private static final Map<UUID, Set<AntennaBlockEntity>> LOADED = new HashMap<>();

    private final ItemStackHandler star = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (level != null && !level.isClientSide) {
                listen();
            }
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return EntangledStarItem.pair(stack) != null;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    /** O par em que esta antena está registrada agora. */
    private UUID pair;
    private int look;
    /** Os chunks que ela está segurando. O jogo guarda os pedidos dele, e aqui fica o que soltar depois. */
    private final LongSet held = new LongOpenHashSet();

    public AntennaBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ANTENNA_BE.get(), pos, state);
    }

    public static void reset() {
        LOADED.clear();
    }

    public ItemStackHandler star() {
        return star;
    }

    public int held() {
        return held.size();
    }

    /** As outras antenas do mesmo par que estão carregadas. */
    public List<AntennaBlockEntity> partners() {
        List<AntennaBlockEntity> found = new ArrayList<>();
        for (AntennaBlockEntity other : pair == null ? Set.<AntennaBlockEntity>of() : LOADED.getOrDefault(pair, Set.of())) {
            if (other != this && !other.isRemoved()) {
                found.add(other);
            }
        }
        return found;
    }

    /** Entra na lista do par que está no encaixe, e sai da anterior. As redes dos dois lados são refeitas. */
    private void listen() {
        UUID now = isRemoved() ? null : EntangledStarItem.pair(star.getStackInSlot(0));
        if (now == null ? pair == null : now.equals(pair)) {
            return;
        }
        forget();
        pair = now;
        if (pair != null) {
            LOADED.computeIfAbsent(pair, key -> new LinkedHashSet<>()).add(this);
            partners().forEach(NetworkNodeBlockEntity::invalidateNetwork);
        }
        invalidateNetwork();
    }

    private void forget() {
        if (pair == null) {
            return;
        }
        partners().forEach(NetworkNodeBlockEntity::invalidateNetwork);
        Set<AntennaBlockEntity> all = LOADED.get(pair);
        if (all != null) {
            all.remove(this);
            if (all.isEmpty()) {
                LOADED.remove(pair);
            }
        }
        pair = null;
    }

    /** O que o cliente desenha: {@link #EMPTY}, {@link #WAITING} ou {@link #LINKED}. */
    public int look() {
        return look;
    }

    private void refreshLook() {
        int now = pair == null ? EMPTY : partners().isEmpty() ? WAITING : LINKED;
        if (now != look) {
            look = now;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void serverTick() {
        super.serverTick();
        if ((level.getGameTime() + worldPosition.asLong()) % LOOK_INTERVAL == 0) {
            refreshLook();
        }
        if ((level.getGameTime() + worldPosition.asLong()) % HOLD_INTERVAL == 0) {
            hold();
        }
    }

    private void hold() {
        ServerLevel server = (ServerLevel) level;
        LongSet wanted = Config.ANTENNA_LOADS.get() ? network().chunks(server, worldPosition, Config.ANTENNA_CHUNKS.get()) : LongSet.of();
        for (long chunk : wanted.toLongArray()) {
            if (held.add(chunk)) {
                force(server, chunk, true);
            }
        }
        // Com o mundo abrindo aos poucos, a rede ainda pode estar pela metade: só solta quando tudo o que segura já carregou.
        for (long chunk : held) {
            if (Config.ANTENNA_LOADS.get() && !server.hasChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk))) {
                return;
            }
        }
        for (long chunk : held.toLongArray()) {
            if (!wanted.contains(chunk)) {
                held.remove(chunk);
                force(server, chunk, false);
            }
        }
        setChanged();
    }

    private void force(ServerLevel server, long chunk, boolean add) {
        TICKETS.forceChunk(server, worldPosition, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), add, true);
    }

    @Override
    public void dropContents() {
        for (long chunk : held) {
            force((ServerLevel) level, chunk, false);
        }
        held.clear();
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), star.getStackInSlot(0));
        star.setStackInSlot(0, ItemStack.EMPTY);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!level.isClientSide) {
            listen();
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) {
            forget();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (!level.isClientSide) {
            forget();
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new AntennaMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("star", star.serializeNBT(registries));
        tag.putLongArray("held", held.toLongArray());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("look", look);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        look = tag.getInt("look");
        star.deserializeNBT(registries, tag.getCompound("star"));
        held.clear();
        for (long chunk : tag.getLongArray("held")) {
            held.add(chunk);
        }
    }
}

package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.StorageNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Qualquer bloco da rede de armazenamento. Sozinha, esta classe é o Cabo de Dados: não faz nada além de ligar os outros. */
public class NetworkNodeBlockEntity extends BlockEntity {
    /** De quanto em quanto tempo um aparelho confere se ainda está em uma rede. */
    private static final int CHECK = 10;

    /** Vai de menos a mais isto. */
    public static final int MOST_PRIORITY = 99;

    private StorageNetwork network;
    private int priority;

    public NetworkNodeBlockEntity(BlockPos pos, BlockState state) {
        this(ModRegistry.DATA_CABLE_BE.get(), pos, state);
    }

    protected NetworkNodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public boolean isDevice() {
        return getBlockState().getBlock() instanceof DeviceBlock;
    }

    /** A rede atual, montada na primeira vez que alguém precisa dela depois de uma mudança. Só no servidor. */
    public StorageNetwork network() {
        if (network == null || !network.isValid()) {
            StorageNetwork.build((ServerLevel) level, this);
        }
        return network;
    }

    /** Para quem pergunta de fora: nulo no cliente e depois de quebrado. */
    StorageNetwork anyNetwork() {
        return level == null || level.isClientSide || isRemoved() ? null : network();
    }

    /** A rede, se já houver uma montada e boa. */
    protected StorageNetwork current() {
        return network != null && network.isValid() ? network : null;
    }

    /** Quem tem número maior guarda e fabrica primeiro. Só conta em Arquivos, Elos e Tecelões. */
    public int priority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = Math.clamp(priority, -MOST_PRIORITY, MOST_PRIORITY);
        setChanged();
        if (current() != null) {
            current().reorder();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (priority != 0) {
            tag.putInt("priority", priority);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        priority = Math.clamp(tag.getInt("priority"), -MOST_PRIORITY, MOST_PRIORITY);
    }

    public void join(StorageNetwork network) {
        this.network = network;
    }

    public void setLit(boolean lit) {
        BlockState state = getBlockState();
        if (state.hasProperty(DeviceBlock.LIT) && state.getValue(DeviceBlock.LIT) != lit && !isRemoved()) {
            level.setBlock(worldPosition, state.setValue(DeviceBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    public void serverTick() {
        if ((level.getGameTime() + worldPosition.asLong()) % CHECK == 0) {
            network();
        }
    }

    /** O que cai no chão quando o bloco é quebrado. */
    public void dropContents() {}

    /** A rede em que está não vale mais: a próxima é montada quando alguém precisar. */
    void invalidateNetwork() {
        if (network != null) {
            network.invalidate();
        }
    }

    private void invalidateNetworks() {
        if (network != null) {
            network.invalidate();
        }
        if (level == null || level.isClientSide) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos neighbor = worldPosition.relative(side);
            if (level.isLoaded(neighbor) && level.getBlockEntity(neighbor) instanceof NetworkNodeBlockEntity node && node.network != null) {
                node.network.invalidate();
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        invalidateNetworks();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (network != null) {
            network.invalidate();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (network != null) {
            network.invalidate();
        }
    }
}

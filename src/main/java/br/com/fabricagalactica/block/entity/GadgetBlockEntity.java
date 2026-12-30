package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.GadgetBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** O que os aparelhos têm em comum. */
public abstract class GadgetBlockEntity extends BlockEntity implements MenuProvider {
    protected GadgetBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract void serverTick();

    /** O que cai quando o bloco é quebrado. */
    public void dropContents() {}

    protected void setLit(boolean lit) {
        if (getBlockState().getValue(GadgetBlock.LIT) != lit) {
            level.setBlock(worldPosition, getBlockState().setValue(GadgetBlock.LIT, lit), 3);
        }
    }

    protected void markUnsaved() {
        if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    /** O que o cliente precisa saber para desenhar. */
    protected void shared(CompoundTag tag) {}

    /** Grava e manda {@link #shared} para quem está vendo. */
    protected void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        shared(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }
}

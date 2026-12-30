package br.com.fabricagalactica.compat.jade;

import br.com.fabricagalactica.block.entity.CableBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

/** Roda no servidor e manda ao cliente o que a caixa do Jade precisa. */
enum CableData implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof CableBlockEntity be) {
            data.putInt("cables", be.network().cables());
            data.putInt("flow", be.network().flow());
        }
    }

    @Override
    public ResourceLocation getUid() {
        return JadeIntegration.id("cable");
    }
}

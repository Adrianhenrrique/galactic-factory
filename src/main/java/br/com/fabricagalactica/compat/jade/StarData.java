package br.com.fabricagalactica.compat.jade;

import br.com.fabricagalactica.block.StarStructure;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

/** Roda no servidor e manda ao cliente o que a caixa do Jade precisa. */
enum StarData implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        // Olhar para qualquer parte da câmara montada mostra a estrela.
        StarChamberBlockEntity chamber = accessor.getBlockEntity() instanceof StarChamberBlockEntity be ? be
                : StarStructure.chamberOf(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState());
        if (chamber != null) {
            chamber.writeStatus(data);
        }
    }

    @Override
    public ResourceLocation getUid() {
        return JadeIntegration.id("star");
    }
}

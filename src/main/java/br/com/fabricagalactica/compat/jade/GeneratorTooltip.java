package br.com.fabricagalactica.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

enum GeneratorTooltip implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data.contains("rate")) {
            tooltip.add(Component.translatable("jade.fabrica_galactica.generating", data.getInt("rate")));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return JadeIntegration.id("generator");
    }
}

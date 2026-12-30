package br.com.fabricagalactica.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

enum CableTooltip implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data.contains("cables")) {
            tooltip.add(Component.translatable("jade.fabrica_galactica.cable", data.getInt("cables"), data.getInt("flow")));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return JadeIntegration.id("cable");
    }
}

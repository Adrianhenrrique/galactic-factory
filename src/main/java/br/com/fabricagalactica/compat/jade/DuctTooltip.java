package br.com.fabricagalactica.compat.jade;

import br.com.fabricagalactica.block.DuctBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

enum DuctTooltip implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data.contains("ducts")) {
            tooltip.add(Component.translatable("jade.fabrica_galactica.duct", data.getInt("ducts")));
        }
        Direction side = DuctBlock.aimed(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState(),
                accessor.getHitResult().getLocation(), accessor.getSide());
        if (side != null) {
            tooltip.add(DuctBlock.describe(accessor.getLevel(), accessor.getPosition(), side, accessor.getBlockState().getValue(DuctBlock.ENDS.get(side))));
            tooltip.add(Component.translatable("jade.fabrica_galactica.duct.wrench").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return JadeIntegration.id("duct");
    }
}

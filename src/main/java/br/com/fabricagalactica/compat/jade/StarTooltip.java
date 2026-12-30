package br.com.fabricagalactica.compat.jade;

import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

enum StarTooltip implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains("stage")) {
            return;
        }
        if (!data.getBoolean("formed")) {
            tooltip.add(Component.translatable("message.fabrica_galactica.star.unformed", data.getInt("wrong"))
                    .withStyle(ChatFormatting.GOLD));
            missing(tooltip, ModRegistry.STELLAR_FRAME.toStack(), data.getInt("frames"));
            missing(tooltip, ModRegistry.NEBULA_GLASS.toStack(), data.getInt("glass"));
            if (data.getInt("misplaced") > 0) {
                tooltip.add(Component.translatable("jade.fabrica_galactica.misplaced", data.getInt("misplaced")).withStyle(ChatFormatting.RED));
            }
            return;
        }
        StarStage stage = StarStage.values()[data.getInt("stage")];
        int mass = data.getInt("mass");
        tooltip.add(StarChamberBlockEntity.stageName(stage).copy().withStyle(ChatFormatting.AQUA));
        IElementHelper elements = IElementHelper.get();
        tooltip.add(elements.progress(Math.min(1, mass / StarStage.COLLAPSE_MASS),
                Component.translatable("jade.fabrica_galactica.mass", mass, (int) StarStage.COLLAPSE_MASS),
                elements.progressStyle().color(0xFFCF9130, 0xFF8A5519).textColor(-1), BoxStyle.getNestedBox(), true));
        tooltip.add(Component.translatable("jade.fabrica_galactica.generating", data.getInt("power")));
    }

    private static void missing(ITooltip tooltip, ItemStack stack, int count) {
        if (count > 0) {
            tooltip.add(IElementHelper.get().smallItem(stack));
            tooltip.append(Component.translatable("jade.fabrica_galactica.missing", count, stack.getHoverName()));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return JadeIntegration.id("star");
    }
}

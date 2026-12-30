package br.com.fabricagalactica.compat.jade;

import br.com.fabricagalactica.block.MachineBlock;
import br.com.fabricagalactica.block.MachineTier;
import br.com.fabricagalactica.block.Side;
import br.com.fabricagalactica.block.SideConfig;
import br.com.fabricagalactica.block.SideMode;
import br.com.fabricagalactica.block.entity.MachineBlockEntity;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

enum MachineTooltip implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains("status")) {
            return;
        }
        MachineBlockEntity.Status status = MachineBlockEntity.Status.values()[data.getInt("status")];
        tooltip.add(Component.translatable("gui.fabrica_galactica.status." + status.name().toLowerCase(Locale.ROOT))
                .withStyle(switch (status) {
                    case RUNNING -> ChatFormatting.AQUA;
                    case IDLE -> ChatFormatting.GRAY;
                    default -> ChatFormatting.GOLD;
                }));
        MachineTier tier = accessor.getBlockState().getValue(MachineBlock.TIER);
        if (tier != MachineTier.BASIC) {
            tooltip.add(tier.summary());
        }
        if (data.contains("product")) {
            tooltip.add(Component.translatable("jade.fabrica_galactica.making",
                    Component.translatable(data.getString("product"))));
            float progress = (float) data.getInt("progress") / data.getInt("duration");
            int secondsLeft = Mth.ceil((data.getInt("duration") - data.getInt("progress")) / 20F);
            IElementHelper elements = IElementHelper.get();
            tooltip.add(elements.progress(progress,
                    Component.translatable("jade.fabrica_galactica.progress", (int) (progress * 100), secondsLeft),
                    elements.progressStyle().color(0xFF14808F, 0xFF0F4152).textColor(-1), BoxStyle.getNestedBox(), true));
            tooltip.add(Component.translatable("jade.fabrica_galactica.use", data.getInt("cost")).withStyle(ChatFormatting.GRAY));
        }
        for (Side side : Side.values()) {
            if (SideConfig.mode(data.getInt("sides"), side) == SideMode.OUTPUT) {
                BlockState target = accessor.getLevel().getBlockState(
                        accessor.getPosition().relative(side.direction(accessor.getBlockState().getValue(MachineBlock.FACING))));
                if (!target.isAir()) {
                    tooltip.add(Component.translatable("jade.fabrica_galactica.output", target.getBlock().getName()).withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    @Override
    public ResourceLocation getUid() {
        return JadeIntegration.id("machine");
    }
}

package br.com.fabricagalactica.compat.jade;

import br.com.fabricagalactica.reactor.DwarfReactorBlockEntity;
import br.com.fabricagalactica.reactor.DwarfStructure.Part;
import br.com.fabricagalactica.reactor.ReactorPortBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

/** Reator de Estrela Anã, visto pelo controlador ou por uma porta. */
enum ReactorTooltip implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        DwarfReactorBlockEntity reactor = accessor.getBlockEntity() instanceof DwarfReactorBlockEntity be ? be
                : accessor.getBlockEntity() instanceof ReactorPortBlockEntity port ? port.reactor() : null;
        if (reactor != null) {
            reactor.writeStatus(data);
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains("missing")) {
            return;
        }
        IElementHelper elements = IElementHelper.get();
        if (!data.getBoolean("formed")) {
            int[] missing = data.getIntArray("missing");
            for (Part part : Part.values()) {
                int count = part.ordinal() < missing.length ? missing[part.ordinal()] : 0;
                if (count > 0 && part == Part.AIR) {
                    tooltip.add(Component.translatable("jade.fabrica_galactica.misplaced", count).withStyle(ChatFormatting.RED));
                } else if (count > 0) {
                    ItemStack stack = new ItemStack(part.block());
                    tooltip.add(elements.smallItem(stack));
                    tooltip.append(Component.translatable("jade.fabrica_galactica.missing", count, stack.getHoverName()));
                }
            }
            return;
        }
        float heat = data.getFloat("heat");
        boolean danger = heat >= DwarfReactorBlockEntity.DANGER;
        tooltip.add(elements.progress(heat / 100, Component.translatable("jade.fabrica_galactica.heat", (int) heat),
                elements.progressStyle().color(danger ? 0xFFE0301C : 0xFFCF9130, danger ? 0xFF7A140C : 0xFF8A5519).textColor(-1), BoxStyle.getNestedBox(), true));
        if (data.getFloat("stability") < 99) {
            tooltip.add(Component.translatable("jade.fabrica_galactica.stability", (int) data.getFloat("stability")).withStyle(ChatFormatting.RED));
        }
        tooltip.add(Component.translatable("jade.fabrica_galactica.fuel_mass", String.format("%,d", data.getInt("mass"))));
        tooltip.add(data.getBoolean("lit") ? Component.translatable("jade.fabrica_galactica.generating", String.format("%,d", data.getInt("output")))
                : Component.translatable("gui.fabrica_galactica.dwarf.state.off").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public ResourceLocation getUid() {
        return JadeIntegration.id("reactor");
    }
}

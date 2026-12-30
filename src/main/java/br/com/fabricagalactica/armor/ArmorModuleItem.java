package br.com.fabricagalactica.armor;

import br.com.fabricagalactica.item.TooltipItem;
import br.com.fabricagalactica.tool.ToolKind;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class ArmorModuleItem extends TooltipItem {
    private final ArmorModule module;

    public ArmorModuleItem(ArmorModule module, Properties properties) {
        super(properties);
        this.module = module;
    }

    public ArmorModule module() {
        return module;
    }

    public static ArmorModule of(ItemStack stack) {
        return stack.getItem() instanceof ArmorModuleItem item ? item.module : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        Component where;
        if (module.pieces().size() == ArmorItem.Type.values().length - 1) {
            where = Component.translatable("item.fabrica_galactica.module.any");
        } else {
            MutableComponent names = Component.empty();
            for (ArmorItem.Type piece : module.pieces()) {
                name(names, piece.getName());
            }
            for (ToolKind tool : module.tools()) {
                name(names, tool.getSerializedName());
            }
            where = names;
        }
        tooltip.add(Component.translatable("item.fabrica_galactica.module.fits", where).withStyle(ChatFormatting.AQUA));
    }

    private static void name(MutableComponent names, String piece) {
        names.append(names.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable("item.fabrica_galactica.module." + piece));
    }
}

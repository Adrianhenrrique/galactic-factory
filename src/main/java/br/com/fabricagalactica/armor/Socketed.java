package br.com.fabricagalactica.armor;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Um item com uma constelação gravada: as estrelas dela recebem módulos, e ele funciona com energia. */
public interface Socketed {
    int BAR = 0x4FE3E6;

    ArmorSign sign();

    static int bar(ItemStack stack) {
        return Math.min(13, Math.round(13F * ArmorSuit.energy(stack) / ArmorSuit.capacity(stack)));
    }

    default void describe(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.sign", sign().title()).withStyle(style -> style.withColor(sign().color())));
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.energy", String.format("%,d", ArmorSuit.energy(stack)),
                String.format("%,d", ArmorSuit.capacity(stack))).withStyle(ChatFormatting.GRAY));
        List<Installed> modules = ArmorSuit.modules(stack);
        for (Installed each : modules) {
            Component name = each.module().title();
            tooltip.add(Component.literal("✦ ").append(each.level() == 0 ? Component.translatable("item.fabrica_galactica.module.off", name)
                    : each.module().levels() > 1 ? Component.translatable("item.fabrica_galactica.module.level", name, each.level()) : name)
                    .withStyle(style -> style.withColor(each.level() == 0 ? 0x807A9C : each.module().color())));
        }
        if (modules.size() < sign().sockets()) {
            tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.empty", sign().sockets() - modules.size()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}

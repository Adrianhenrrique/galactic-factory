package br.com.fabricagalactica.tool;

import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.armor.ConstellationArmorItem;
import br.com.fabricagalactica.armor.Socketed;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Uma ferramenta das constelações. Não gasta: sem energia os módulos param e ela vira uma ferramenta comum. */
public interface StarTool extends Socketed {
    ToolKind kind();

    static boolean is(ItemStack stack, ToolKind kind) {
        return stack.getItem() instanceof StarTool tool && tool.kind() == kind;
    }

    /** A que está na mão, primeiro na principal, ou vazio. */
    static ItemStack held(LivingEntity entity) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (entity.getItemInHand(hand).getItem() instanceof StarTool) {
                return entity.getItemInHand(hand);
            }
        }
        return ItemStack.EMPTY;
    }

    static boolean powered(ItemStack stack) {
        return ArmorSuit.energy(stack) > 0;
    }

    /** Força do módulo agora: zero se ele não está, está desligado ou falta energia. */
    static int level(ItemStack stack, ArmorModule module) {
        return powered(stack) ? ArmorSuit.level(stack, module) : 0;
    }

    /** O encantamento que os módulos dão, sem gravar nada no item. */
    static int gift(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        if (enchantment == Enchantments.FORTUNE) {
            return level(stack, ArmorModule.MIDAS) == 1 ? 3 : 0;
        }
        if (enchantment == Enchantments.SILK_TOUCH) {
            return level(stack, ArmorModule.MIDAS) == 2 ? 1 : 0;
        }
        return enchantment == Enchantments.LOOTING ? level(stack, ArmorModule.HARVEST) : 0;
    }

    static int gift(ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.unwrapKey().map(key -> gift(stack, key)).orElse(0);
    }

    static ItemEnchantments gifts(ItemStack stack, ItemEnchantments own, HolderLookup.RegistryLookup<Enchantment> lookup) {
        ItemEnchantments.Mutable all = null;
        for (ResourceKey<Enchantment> key : List.of(Enchantments.FORTUNE, Enchantments.SILK_TOUCH, Enchantments.LOOTING)) {
            int level = gift(stack, key);
            if (level > 0) {
                all = all == null ? new ItemEnchantments.Mutable(own) : all;
                ItemEnchantments.Mutable into = all;
                lookup.get(key).ifPresent(holder -> into.upgrade(holder, level));
            }
        }
        return all == null ? own : all.toImmutable();
    }

    default void tooltip(ItemStack stack, List<Component> tooltip) {
        describe(stack, tooltip);
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_tool.key", ConstellationArmorItem.key).withStyle(ChatFormatting.DARK_AQUA));
    }

    /** Gastar energia não é trocar de item: a mão não abaixa. */
    static boolean swapped(ItemStack before, ItemStack now, boolean slot) {
        return slot || !before.is(now.getItem());
    }
}

package br.com.fabricagalactica.armor;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Peça da Armadura das Constelações. Não gasta: o que ela usa é energia. */
public class ConstellationArmorItem extends ArmorItem {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/entity/constellation_armor.png");
    private static final int BAR = 0x4FE3E6;
    /** O nome da tecla, que só o cliente sabe. */
    public static Component key = Component.empty();
    public static Component power = Component.empty();

    private final ArmorSign sign;

    public ConstellationArmorItem(Holder<ArmorMaterial> material, Type type, ArmorSign sign, Properties properties) {
        super(material, type, properties);
        this.sign = sign;
    }

    public ArmorSign sign() {
        return sign;
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        return TEXTURE;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.min(13, Math.round(13F * ArmorSuit.energy(stack) / ArmorSuit.capacity(stack)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.sign", sign.title()).withStyle(style -> style.withColor(sign.color())));
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.energy", String.format("%,d", ArmorSuit.energy(stack)),
                String.format("%,d", ArmorSuit.capacity(stack))).withStyle(ChatFormatting.GRAY));
        List<Installed> modules = ArmorSuit.modules(stack);
        for (Installed each : modules) {
            Component name = each.module().title();
            tooltip.add(Component.literal("✦ ").append(each.level() == 0 ? Component.translatable("item.fabrica_galactica.module.off", name)
                    : each.module().levels() > 1 ? Component.translatable("item.fabrica_galactica.module.level", name, each.level()) : name)
                    .withStyle(style -> style.withColor(each.level() == 0 ? 0x807A9C : each.module().color())));
        }
        if (modules.size() < sign.sockets()) {
            tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.empty", sign.sockets() - modules.size()).withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.power", power).withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.key", key).withStyle(ChatFormatting.DARK_AQUA));
    }
}

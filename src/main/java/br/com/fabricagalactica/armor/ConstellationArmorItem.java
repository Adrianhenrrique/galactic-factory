package br.com.fabricagalactica.armor;

import br.com.fabricagalactica.FabricaGalactica;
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
public class ConstellationArmorItem extends ArmorItem implements Socketed {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/entity/constellation_armor.png");
    /** O nome da tecla, que só o cliente sabe. */
    public static Component key = Component.empty();
    public static Component power = Component.empty();

    private final ArmorSign sign;

    public ConstellationArmorItem(Holder<ArmorMaterial> material, Type type, ArmorSign sign, Properties properties) {
        super(material, type, properties);
        this.sign = sign;
    }

    @Override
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
        return Socketed.bar(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        describe(stack, tooltip);
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.power", power).withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("item.fabrica_galactica.constellation_armor.key", key).withStyle(ChatFormatting.DARK_AQUA));
    }
}

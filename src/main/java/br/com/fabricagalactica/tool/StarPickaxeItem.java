package br.com.fabricagalactica.tool;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorSign;
import br.com.fabricagalactica.armor.Socketed;
import br.com.fabricagalactica.registry.ModSounds;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/** Picareta e pá em uma só. Agachado, o botão direito troca Fortuna por Toque Suave. */
public class StarPickaxeItem extends Item implements StarTool {
    public static final TagKey<Block> MINES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "mineable/constellation_pickaxe"));

    public StarPickaxeItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ability == ItemAbilities.PICKAXE_DIG || ability == ItemAbilities.SHOVEL_DIG;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !Tools.has(stack, ArmorModule.MIDAS)) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer server) {
            int next = Tools.next(stack, ArmorModule.MIDAS);
            server.displayClientMessage(Component.translatable("message.fabrica_galactica.midas." + next), true);
            server.playNotifySound(ModSounds.MODULE_SWITCH.get(), SoundSource.PLAYERS, 0.6F, next == 1 ? 1.2F : 0.9F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public ToolKind kind() {
        return ToolKind.PICKAXE;
    }

    @Override
    public ArmorSign sign() {
        return ArmorSign.CHISEL;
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
        tooltip(stack, tooltip);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue() {
        return 20;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack now, boolean slot) {
        return StarTool.swapped(before, now, slot);
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack before, ItemStack now) {
        return StarTool.swapped(before, now, false);
    }

    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        return Math.max(super.getEnchantmentLevel(stack, enchantment), StarTool.gift(stack, enchantment));
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        return StarTool.gifts(stack, super.getAllEnchantments(stack, lookup), lookup);
    }
}

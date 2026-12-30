package br.com.fabricagalactica.item;

import br.com.fabricagalactica.registry.ModRegistry;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Estrela Entrelaçada. Duas na mesma mão viram um par, e cada par liga duas antenas. */
public class EntangledStarItem extends TooltipItem {
    public EntangledStarItem(Properties properties) {
        super(properties);
    }

    /** De que par é esta estrela, ou nulo. */
    public static UUID pair(ItemStack stack) {
        return stack.getItem() instanceof EntangledStarItem ? stack.get(ModRegistry.PAIR.get()) : null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean ready = pair(stack) == null && stack.getCount() >= 2;
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.entangled." + (ready ? "joined" : pair(stack) != null ? "already" : "need_two")), true);
            if (ready) {
                ItemStack two = stack.split(2);
                two.set(ModRegistry.PAIR.get(), UUID.randomUUID());
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.3F);
                if (stack.isEmpty()) {
                    return InteractionResultHolder.success(two);
                }
                player.getInventory().placeItemBackInInventory(two);
            }
        }
        return ready ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide) : InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return pair(stack) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        UUID pair = pair(stack);
        if (pair == null) {
            super.appendHoverText(stack, context, tooltip, flag);
        } else {
            tooltip.add(Component.translatable(getDescriptionId() + ".pair", pair.toString().substring(0, 4).toUpperCase(Locale.ROOT)).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }
}

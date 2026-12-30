package br.com.fabricagalactica.item;

import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Página perdida do diário do Observatório. Lida, entra no Códice; não gasta, para mostrar aos amigos. */
public class LostPageItem extends Item {
    public static final int PAGES = 5;
    /** O cliente põe aqui a tela do livro, como no Códice. */
    public static IntConsumer opener = page -> {};

    public LostPageItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(int page) {
        ItemStack stack = new ItemStack(ModRegistry.LOST_PAGE.get());
        stack.set(ModRegistry.PAGE.get(), page);
        return stack;
    }

    private static int page(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(ModRegistry.PAGE.get(), 1), 1, PAGES);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            opener.accept(page(stack));
        } else if (player instanceof ServerPlayer server && !Quests.did(server, "read_page_" + page(stack))) {
            Quests.action(server, "read_page_" + page(stack));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.fabrica_galactica.lost_page.number", page(stack), PAGES).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("item.fabrica_galactica.lost_page.desc").withStyle(ChatFormatting.GRAY));
    }
}

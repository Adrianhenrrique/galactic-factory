package br.com.fabricagalactica.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Códice Galáctico: abre o guia do mod. */
public class GuideBookItem extends TooltipItem {
    /** O cliente põe aqui a tela do livro. No servidor fica vazio, e nenhuma classe de tela é carregada. */
    public static Runnable opener = () -> {};

    public GuideBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            opener.run();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}

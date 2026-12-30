package br.com.fabricagalactica.tool;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorSign;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.armor.Socketed;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Com energia atira luz, sem gastar flecha. Sem energia, usa flechas como um arco comum. */
public class StarBowItem extends BowItem implements StarTool {
    public StarBowItem(Properties properties) {
        super(properties);
    }

    /** De 0 a 1, contando o Módulo de Pulso. */
    public static float draw(ItemStack stack, float ticks) {
        float t = ticks * (1 + 0.4F * StarTool.level(stack, ArmorModule.PULSE)) / MAX_DRAW_DURATION;
        return Math.min(1, (t * t + t * 2) / 3);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (ArmorSuit.energy(stack) < Config.TOOL_ARROW_COST.get() || !StarTool.powered(stack)) {
            return super.use(level, player, hand);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int left) {
        if (!StarTool.powered(stack) || ArmorSuit.energy(stack) < Config.TOOL_ARROW_COST.get()) {
            super.releaseUsing(stack, level, entity, left);
            return;
        }
        float power = draw(stack, getUseDuration(stack, entity) - left);
        if (power >= 0.1F && entity instanceof ServerPlayer player) {
            ToolFight.shoot(player, stack, power);
        }
    }

    /** A conta da energia chega no meio da mira: o arco continua o mesmo. */
    @Override
    public boolean canContinueUsing(ItemStack before, ItemStack now) {
        return before.is(now.getItem());
    }

    @Override
    public ToolKind kind() {
        return ToolKind.BOW;
    }

    @Override
    public ArmorSign sign() {
        return ArmorSign.ARCHER;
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
}

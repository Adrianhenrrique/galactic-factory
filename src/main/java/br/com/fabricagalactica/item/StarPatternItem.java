package br.com.fabricagalactica.item;

import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.PatternData;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Padrão gravado. O nome já diz o que ele faz. Agachado, o botão direito apaga. */
public class StarPatternItem extends Item {
    public StarPatternItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        PatternData pattern = PatternData.of(stack);
        return pattern == null ? super.getName(stack)
                : Component.translatable("item.fabrica_galactica.star_pattern.named", pattern.outputs().getFirst().getHoverName());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return player.isShiftKeyDown() ? InteractionResultHolder.sidedSuccess(new ItemStack(ModRegistry.BLANK_PATTERN.get(), stack.getCount()), level.isClientSide)
                : InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PatternData pattern = PatternData.of(stack);
        if (pattern == null) {
            tooltip.add(Component.translatable("item.fabrica_galactica.star_pattern.desc").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable(pattern.machine() ? "item.fabrica_galactica.star_pattern.machine" : "item.fabrica_galactica.star_pattern.bench").withStyle(ChatFormatting.LIGHT_PURPLE));
        pattern.inputs().object2LongEntrySet().forEach(input -> tooltip.add(line("- ", input.getLongValue(), input.getKey().stack()).withStyle(ChatFormatting.GRAY)));
        pattern.products().object2LongEntrySet().forEach(output -> tooltip.add(line("= ", output.getLongValue(), output.getKey().stack()).withStyle(ChatFormatting.AQUA)));
        if (pattern.loose()) {
            tooltip.add(Component.translatable("item.fabrica_galactica.star_pattern.loose").withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable("item.fabrica_galactica.star_pattern.erase").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static net.minecraft.network.chat.MutableComponent line(String mark, long count, ItemStack stack) {
        return Component.literal(mark + (LiquidItem.is(stack) ? String.format("%,d mB ", count) : count + "x ")).append(stack.getHoverName());
    }
}

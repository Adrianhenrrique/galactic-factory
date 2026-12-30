package br.com.fabricagalactica.item;

import br.com.fabricagalactica.registry.ModSounds;
import br.com.fabricagalactica.sky.MeteorShower;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** Chama um meteorito do céu até o bloco clicado. */
public class MeteorCallerItem extends TooltipItem {
    private static final int HEIGHT = 48;
    public static final int COOLDOWN = 200;

    public MeteorCallerItem(Properties properties) {
        super(properties);
    }

    /** O que impede a queda neste ponto, ou nulo se dá. A mira do cliente mostra o mesmo antes do clique. */
    public static Component problem(Level level, BlockPos target) {
        if (!level.getBlockState(target).isAir()) {
            return Component.translatable("message.fabrica_galactica.meteor.blocked");
        }
        return level.canSeeSky(target) && level.getBlockState(start(level, target)).isAir() ? null
                : Component.translatable("message.fabrica_galactica.meteor.sky");
    }

    private static BlockPos start(Level level, BlockPos target) {
        return target.atY(Math.min(target.getY() + HEIGHT, level.getMaxBuildHeight() - 1));
    }

    /** Clique no ar: explica em vez de não fazer nada. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.meteor.aim"), true);
        }
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        for (int step = 1; step <= 3; step++) {
            tooltip.add(Component.literal(step + ". ").withStyle(ChatFormatting.GOLD)
                    .append(Component.translatable(getDescriptionId() + ".step" + step).withStyle(ChatFormatting.GRAY)));
        }
        tooltip.add(Component.translatable(getDescriptionId() + ".loot").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable(getDescriptionId() + ".left", stack.getMaxDamage() - stack.getDamageValue()).withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos target = context.getClickedPos().relative(context.getClickedFace());
        if (player == null || !player.mayUseItemAt(target, context.getClickedFace(), context.getItemInHand())) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Component problem = problem(level, target);
        if (problem != null) {
            player.displayClientMessage(problem, true);
            return InteractionResult.FAIL;
        }
        // Vale como colocar um bloco, para não cair em terreno protegido.
        if (EventHooks.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, target), context.getClickedFace())) {
            return InteractionResult.FAIL;
        }
        FallingBlockEntity.fall(level, start(level, target), MeteorShower.rock(level.random));
        level.playSound(null, target, ModSounds.METEOR_CALL.get(), SoundSource.PLAYERS, 1, 1);
        player.displayClientMessage(Component.translatable("message.fabrica_galactica.meteor.coming"), true);
        player.getCooldowns().addCooldown(this, COOLDOWN);
        context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
        return InteractionResult.CONSUME;
    }
}

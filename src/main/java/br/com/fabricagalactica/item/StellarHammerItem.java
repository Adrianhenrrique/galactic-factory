package br.com.fabricagalactica.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Quebra 3x3 na direção em que o jogador olha. Agachado, quebra um bloco só. */
public class StellarHammerItem extends PickaxeItem {
    /** Quebrar os vizinhos chama mineBlock de novo; a marca impede a reação em cadeia. */
    private static boolean breaking;

    public StellarHammerItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        boolean result = super.mineBlock(stack, level, state, pos, miner);
        if (breaking || level.isClientSide || !(miner instanceof ServerPlayer player) || player.isShiftKeyDown()
                || !isCorrectToolForDrops(stack, state)) {
            return result;
        }
        float hardness = state.getDestroySpeed(level, pos);
        Direction.Axis axis = Math.abs(player.getXRot()) > 50 ? Direction.Axis.Y : player.getDirection().getAxis();
        breaking = true;
        try {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    BlockPos target = switch (axis) {
                        case X -> pos.offset(0, a, b);
                        case Y -> pos.offset(a, 0, b);
                        case Z -> pos.offset(a, b, 0);
                    };
                    if (target.equals(pos) || stack.isEmpty()) {
                        continue;
                    }
                    BlockState other = level.getBlockState(target);
                    float otherHardness = other.getDestroySpeed(level, target);
                    // Pelo caminho normal do jogador, para respeitar terrenos protegidos e encantamentos.
                    if (otherHardness >= 0 && otherHardness <= hardness + 3 && isCorrectToolForDrops(stack, other)) {
                        player.gameMode.destroyBlock(target);
                    }
                }
            }
        } finally {
            breaking = false;
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}

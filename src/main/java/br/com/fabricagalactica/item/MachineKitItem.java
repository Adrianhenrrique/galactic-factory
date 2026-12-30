package br.com.fabricagalactica.item;

import br.com.fabricagalactica.block.MachineBlock;
import br.com.fabricagalactica.block.MachineTier;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Clique em uma máquina colocada sobe o nível dela. Itens, energia, cartões e lados ficam como estavam. */
public class MachineKitItem extends TooltipItem {
    private final MachineTier tier;

    public MachineKitItem(MachineTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    /** Vem antes do bloco, senão o clique abriria a tela da máquina. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (player == null || !(state.getBlock() instanceof MachineBlock) || !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
            return InteractionResult.PASS;
        }
        MachineTier current = state.getValue(MachineBlock.TIER);
        if (current.ordinal() != tier.ordinal() - 1) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(current.compareTo(tier) >= 0
                        ? "message.fabrica_galactica.kit.done" : "message.fabrica_galactica.kit.first").withStyle(ChatFormatting.GOLD), true);
            }
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server) {
            server.setBlockAndUpdate(pos, state.setValue(MachineBlock.TIER, tier));
            stack.consume(1, player);
            if (player instanceof ServerPlayer owner) {
                Quests.action(owner, "upgrade_" + tier.getSerializedName());
            }
            server.playSound(null, pos, ModSounds.MACHINE_UPGRADE.get(), SoundSource.BLOCKS, 0.8F, tier == MachineTier.GALACTIC ? 0.9F : 1.1F);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 24, 0.45, 0.4, 0.45, 0.15);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

package br.com.fabricagalactica.item;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.DuctBlock;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Clique gira a máquina ou troca a ponta do duto; agachado, recolhe o bloco na hora. Só mexe em blocos deste mod. */
public class StellarWrenchItem extends TooltipItem {
    public StellarWrenchItem(Properties properties) {
        super(properties);
    }

    /** Vem antes do bloco, senão o clique abriria a tela da máquina. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return wrench(stack, context);
    }

    /** Chave de outro mod faz o mesmo que a nossa nos blocos deste mod. */
    public static void otherWrench(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || stack.getItem() instanceof StellarWrenchItem) {
            return;
        }
        InteractionResult result = wrench(stack, new UseOnContext(event.getEntity(), event.getHand(), event.getHitVec()));
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    private static InteractionResult wrench(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (player == null || !BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(FabricaGalactica.ID)
                || !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            // Avisa como se fosse uma quebra, para proteção de terreno poder barrar.
            if (player instanceof ServerPlayer server && CommonHooks.fireBlockBreak(level, server.gameMode.getGameModeForPlayer(), server, pos, state).isCanceled()) {
                return InteractionResult.FAIL;
            }
            if (player.isShiftKeyDown() && state.is(ModRegistry.METEORITE.get())) {
                // Inteiro, para ir ao Triturador. A picareta quebraria em minérios.
                level.destroyBlock(pos, false, player);
                if (!player.hasInfiniteMaterials()) {
                    Block.popResource(level, pos, new ItemStack(ModRegistry.METEORITE.get()));
                }
            } else if (player.isShiftKeyDown()) {
                level.destroyBlock(pos, !player.hasInfiniteMaterials(), player);
            } else if (state.getBlock() instanceof DuctBlock) {
                DuctBlock.cycle(level, pos, state, context.getClickLocation(), context.getClickedFace(), player);
            } else {
                BlockState rotated = state.rotate(level, pos, Rotation.CLOCKWISE_90);
                if (rotated == state) {
                    return InteractionResult.PASS;
                }
                level.setBlockAndUpdate(pos, rotated);
            }
            level.playSound(null, pos, ModSounds.WRENCH.get(), SoundSource.BLOCKS, 0.7F, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

package br.com.fabricagalactica.item;

import br.com.fabricagalactica.FabricaGalactica;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Picareta que sente minério do mod: com o botão direito, um rastro de luz vai até o mais próximo. */
public class EclipsePickaxeItem extends PickaxeItem {
    public static final TagKey<Block> SENSED = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "eclipse_senses"));
    private static final int REACH = 16;
    private static final int COOLDOWN = 60;

    public EclipsePickaxeItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            player.getCooldowns().addCooldown(this, COOLDOWN);
            player.displayClientMessage(sense(server, (ServerPlayer) player), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** O minério mais próximo, ou nulo. */
    public static BlockPos nearest(Level level, BlockPos from) {
        // Vai de dentro para fora, então o primeiro é o mais próximo.
        return BlockPos.findClosestMatch(from, REACH, REACH, pos -> level.isLoaded(pos) && level.getBlockState(pos).is(SENSED)).orElse(null);
    }

    private static Component sense(ServerLevel level, ServerPlayer player) {
        BlockPos found = nearest(level, player.blockPosition());
        if (found == null) {
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8F, 0.6F);
            return Component.translatable("message.fabrica_galactica.eclipse_pickaxe.none", REACH);
        }
        Vec3 from = player.getEyePosition().add(0, -0.3, 0);
        Vec3 way = found.getCenter().subtract(from);
        double distance = way.length();
        for (double at = 1; at < distance; at += 0.4) {
            Vec3 point = from.add(way.scale(at / distance));
            level.sendParticles(player, ParticleTypes.END_ROD, true, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 0.8F);
        return Component.translatable("message.fabrica_galactica.eclipse_pickaxe.found", level.getBlockState(found).getBlock().getName(), (int) Math.ceil(distance));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}

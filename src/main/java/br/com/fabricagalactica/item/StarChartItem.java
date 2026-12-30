package br.com.fabricagalactica.item;

import br.com.fabricagalactica.sky.Observatory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Carta Estelar: no End, um rastro de luz aponta para o Observatório mais próximo. */
public class StarChartItem extends TooltipItem {
    private static final int COOLDOWN = 60;
    private static final int REACH = 50;
    private static final int ARRIVED = 48;

    public StarChartItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            player.getCooldowns().addCooldown(this, COOLDOWN);
            player.displayClientMessage(point(server, player), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static Component point(ServerLevel level, Player player) {
        if (level.dimension() != Level.END) {
            return Component.translatable("message.fabrica_galactica.star_chart.wrong_place");
        }
        BlockPos target = level.findNearestMapStructure(Observatory.STRUCTURES, player.blockPosition(), REACH, false);
        if (target == null) {
            return Component.translatable("message.fabrica_galactica.star_chart.none");
        }
        double dx = target.getX() + 0.5 - player.getX();
        double dz = target.getZ() + 0.5 - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < ARRIVED) {
            return Component.translatable("message.fabrica_galactica.star_chart.here");
        }
        Vec3 way = new Vec3(dx / distance, 0.12, dz / distance);
        Vec3 from = player.getEyePosition().add(0, -0.3, 0);
        for (int i = 2; i < 28; i++) {
            Vec3 at = from.add(way.scale(i * 0.5));
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.4F);
        // 0 é o sul e cresce para o oeste, como no jogo.
        int side = Mth.floor(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)) + 22.5) / 45) & 7;
        return Component.translatable("message.fabrica_galactica.star_chart.found", (int) distance, Component.translatable("direction.fabrica_galactica." + side));
    }
}

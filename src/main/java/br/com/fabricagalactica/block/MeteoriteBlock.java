package br.com.fabricagalactica.block;

import br.com.fabricagalactica.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockState;

/** Meteorito do Convocador. Só o que ele chama cai: colocado na mão, fica parado. */
public class MeteoriteBlock extends Block implements Fallable {
    public MeteoriteBlock(Properties properties) {
        super(properties);
    }

    /** Clarão e estrondo na queda, sem quebrar nada em volta. */
    @Override
    public void onLand(Level level, BlockPos pos, BlockState state, BlockState replaced, FallingBlockEntity entity) {
        if (level instanceof ServerLevel server) {
            double x = pos.getX() + 0.5;
            double z = pos.getZ() + 0.5;
            server.playSound(null, pos, ModSounds.METEOR_IMPACT.get(), SoundSource.BLOCKS, 3, 1);
            server.sendParticles(ParticleTypes.EXPLOSION, x, pos.getY() + 0.5, z, 4, 0.8, 0.3, 0.8, 0);
            server.sendParticles(ParticleTypes.LAVA, x, pos.getY() + 1, z, 30, 0.6, 0.2, 0.6, 0);
            server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, pos.getY() + 1, z, 12, 0.5, 0.2, 0.5, 0.02);
        }
    }
}

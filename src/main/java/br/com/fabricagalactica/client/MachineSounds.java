package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.GeneratorTier;
import br.com.fabricagalactica.block.MachineBlock;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.block.StarChamberBlock;
import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.StarStructure;
import br.com.fabricagalactica.block.entity.GeneratorBlockEntity;
import br.com.fabricagalactica.block.entity.MachineBlockEntity;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.reactor.DwarfReactorBlockEntity;
import br.com.fabricagalactica.registry.ModSounds;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Sons das máquinas. Toca um contínuo por tipo, na máquina ligada mais perto: cem Trituradores juntos soam como um,
 * e não estouram o limite de canais do jogo.
 */
final class MachineSounds {
    private static final int SCAN_INTERVAL = 5;
    private static final double RANGE = 16;

    /** A fonte mais perto de cada som. */
    private record Source(BlockEntity be, Vec3 at, double distance) {}

    private static final Map<SoundEvent, Source> NEAREST = new HashMap<>();
    private static final Map<SoundEvent, Loop> LOOPS = new HashMap<>();
    /** Máquinas por perto e se estavam ligadas, para notar quando mudam. */
    private static final Map<BlockPos, Boolean> LIT = new HashMap<>();
    private static final Set<BlockPos> SEEN = new HashSet<>();
    private static ClientLevel level;
    private static int quiet;

    private MachineSounds() {}

    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level) {
            level = minecraft.level;
            NEAREST.clear();
            LOOPS.clear();
            LIT.clear();
        }
        if (level == null || minecraft.player == null || minecraft.isPaused()) {
            return;
        }
        quiet = Math.max(0, quiet - 1);
        float volume = ClientConfig.MACHINE_VOLUME.get() / 100F;
        if (level.getGameTime() % SCAN_INTERVAL == 0) {
            scan(minecraft, volume);
        }
        for (Map.Entry<SoundEvent, Source> entry : NEAREST.entrySet()) {
            Loop loop = LOOPS.get(entry.getKey());
            if (volume > 0 && (loop == null || loop.isStopped())) {
                loop = new Loop(entry.getKey(), entry.getValue().at);
                LOOPS.put(entry.getKey(), loop);
                minecraft.getSoundManager().play(loop);
            }
            if (entry.getValue().be instanceof MachineBlockEntity machine && !machine.isRemoved()) {
                beats(minecraft, machine, entry.getValue().at, volume);
            }
        }
        LOOPS.values().removeIf(AbstractTickableSoundInstance::isStopped);
    }

    /** Batidas que têm de cair junto com o movimento. */
    private static void beats(Minecraft minecraft, MachineBlockEntity machine, Vec3 at, float volume) {
        float power = machine.animation().power(1);
        if (machine.machine() == MachineType.GRAVITY_PRESS && power > 0.3F) {
            // A cabeça chega embaixo em 0,8 do ciclo de 30 ticks, como em GravityPressFx.
            if (Math.floor(machine.animation().clock(1) / 30 + 0.2) != Math.floor(machine.animation().clock(0) / 30 + 0.2)) {
                shot(minecraft, ModSounds.PRESS_SLAM.get(), at, 0.55F * power * volume, 0.95F + level.random.nextFloat() * 0.1F);
            }
        } else if (machine.machine() == MachineType.STAR_COLLECTOR && machine.animation().power(0) < 0.5F && power >= 0.5F) {
            shot(minecraft, ModSounds.COLLECTOR_SHOT.get(), at, 0.6F * volume, 1);
        }
    }

    private static void scan(Minecraft minecraft, float volume) {
        NEAREST.clear();
        SEEN.clear();
        Vec3 ear = minecraft.gameRenderer.getMainCamera().getPosition();
        int chunkX = Mth.floor(ear.x) >> 4;
        int chunkZ = Mth.floor(ear.z) >> 4;
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x, z, false);
                if (chunk != null) {
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        hear(minecraft, be, ear, volume);
                    }
                }
            }
        }
        LIT.keySet().retainAll(SEEN);
    }

    private static void hear(Minecraft minecraft, BlockEntity be, Vec3 ear, float volume) {
        BlockPos pos = be.getBlockPos();
        if (be instanceof MachineBlockEntity machine) {
            Vec3 at = Vec3.atCenterOf(pos);
            if (at.distanceToSqr(ear) > RANGE * RANGE) {
                return;
            }
            boolean lit = be.getBlockState().getValue(MachineBlock.LIT);
            SEEN.add(pos);
            Boolean before = LIT.put(pos, lit);
            // Uma linha inteira que liga junta faz um som só.
            if (before != null && before != lit && quiet == 0) {
                quiet = 8;
                shot(minecraft, (lit ? ModSounds.MACHINE_START : ModSounds.MACHINE_STOP).get(), at, 0.45F * volume, 1);
            }
            if (lit) {
                offer(ModSounds.MACHINES.get(machine.machine()).get(), be, at, ear);
            }
        } else if (be instanceof GeneratorBlockEntity generator && generator.tier() == GeneratorTier.GALACTIC_REACTOR) {
            offer(ModSounds.REACTOR.get(), be, Vec3.atCenterOf(pos), ear);
        } else if (be instanceof DwarfReactorBlockEntity reactor && reactor.isLit()) {
            offer(ModSounds.DWARF_STAR.get(), be, Vec3.atCenterOf(reactor.center()), ear);
        } else if (be instanceof StarChamberBlockEntity chamber && be.getBlockState().getValue(StarChamberBlock.LIT)) {
            Vec3 at = Vec3.atCenterOf(StarStructure.center(pos, be.getBlockState().getValue(StarChamberBlock.FACING)));
            offer((chamber.stage() == StarStage.BLACK_HOLE ? ModSounds.BLACK_HOLE : ModSounds.STAR).get(), be, at, ear);
        }
    }

    private static void offer(SoundEvent sound, BlockEntity be, Vec3 at, Vec3 ear) {
        double distance = at.distanceToSqr(ear);
        Source best = NEAREST.get(sound);
        if (distance < RANGE * RANGE && (best == null || distance < best.distance)) {
            NEAREST.put(sound, new Source(be, at, distance));
        }
    }

    private static void shot(Minecraft minecraft, SoundEvent sound, Vec3 at, float volume, float pitch) {
        if (volume > 0) {
            minecraft.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.BLOCKS, volume, pitch,
                    SoundInstance.createUnseededRandom(), at.x, at.y, at.z));
        }
    }

    /** Acompanha a fonte mais perto, desliza de uma para outra e some aos poucos quando não há nenhuma. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private final SoundEvent sound;

        Loop(SoundEvent sound, Vec3 at) {
            super(sound, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.sound = sound;
            looping = true;
            delay = 0;
            volume = 0;
            x = at.x;
            y = at.y;
            z = at.z;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Source source = NEAREST.get(sound);
            float wanted = 0;
            if (source != null) {
                float power = source.be instanceof MachineBlockEntity machine ? machine.animation().power(1) : 1;
                wanted = 0.5F * power * ClientConfig.MACHINE_VOLUME.get() / 100F;
                // As máquinas chegam ao tom aos poucos, como a animação.
                pitch = 0.75F + 0.25F * power;
                x += (source.at.x - x) * 0.25;
                y += (source.at.y - y) * 0.25;
                z += (source.at.z - z) * 0.25;
            }
            volume += (wanted - volume) * 0.15F;
            if (wanted == 0 && volume < 0.005F) {
                stop();
            }
        }
    }
}

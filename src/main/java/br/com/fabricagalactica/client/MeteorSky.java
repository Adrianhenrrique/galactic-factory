package br.com.fabricagalactica.client;

import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.sky.MeteorShower;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/** Riscos no céu durante a chuva, e o rastro de fogo dos meteoritos que caem de verdade. */
final class MeteorSky {
    private static final int STREAKS = 34;
    private static final float DISTANCE = 90;
    private static final int LIFE = 18;
    private static final int[] COLORS = {Neon.WHITE, Neon.CYAN, Neon.GOLD, Neon.MAGENTA, Neon.CYAN};
    private static final Random RANDOM = new Random();

    private MeteorSky() {}

    static void render(RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || !MeteorShower.visible || level == null || !level.effects().hasGround()) {
            return;
        }
        float dark = level.getStarBrightness(event.getPartialTick().getGameTimeDeltaPartialTick(false)) * 2 * (1 - level.getRainLevel(1));
        if (dark <= 0.05F) {
            return;
        }
        double time = level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack pose = new PoseStack();
        // A luz guardada para o fim do quadro gira junto com a do resto do mundo.
        if (!ShaderLight.overlay()) {
            pose.mulPose(event.getModelViewMatrix());
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        // O desenho do céu pode deixar uma cor ligada.
        RenderSystem.setShaderColor(1, 1, 1, 1);
        VertexConsumer out = Neon.light(buffers);
        for (int i = 0; i < STREAKS; i++) {
            int period = 36 + i * 4;
            double at = (time + i * 17) % period;
            if (at < LIFE) {
                streak(pose, out, i * 7919L + (long) ((time + i * 17) / period) * 104729L, (float) (at / LIFE), dark);
            }
        }
        buffers.endBatch();
    }

    private static void streak(PoseStack pose, VertexConsumer out, long seed, float age, float dark) {
        RANDOM.setSeed(seed);
        RANDOM.nextInt();
        double turn = RANDOM.nextDouble() * Math.PI * 2;
        double height = Math.toRadians(28 + RANDOM.nextDouble() * 50);
        Vector3f from = new Vector3f((float) (Math.cos(turn) * Math.cos(height)), (float) Math.sin(height), (float) (Math.sin(turn) * Math.cos(height)));
        // Todos descem mais ou menos para o mesmo lado, como em uma chuva de verdade.
        Vector3f way = new Vector3f(0.7F, -0.55F, 0.45F).add((RANDOM.nextFloat() - 0.5F) * 0.3F, 0, (RANDOM.nextFloat() - 0.5F) * 0.3F);
        float length = 0.18F + RANDOM.nextFloat() * 0.22F;
        float reach = 0.35F + RANDOM.nextFloat() * 0.3F;
        Vector3f head = new Vector3f(from).fma(reach * age, way).normalize(DISTANCE);
        Vector3f tail = new Vector3f(from).fma(reach * age - length * Math.min(1, age * 2.5F), way).normalize(DISTANCE);
        Vector3f side = new Vector3f(head).cross(tail);
        if (side.lengthSquared() < 1.0E-4F) {
            return;
        }
        float alpha = dark * Math.min(1, (1 - age) / 0.25F);
        int color = COLORS[RANDOM.nextInt(COLORS.length)];
        band(pose, out, head, tail, side, 1.5F, color, alpha * 0.6F);
        band(pose, out, head, tail, side, 0.8F, color, alpha);
        band(pose, out, head, tail, side, 0.35F, Neon.WHITE, alpha);
    }

    private static void band(PoseStack pose, VertexConsumer out, Vector3f head, Vector3f tail, Vector3f side, float width, int color, float alpha) {
        side.normalize(width);
        Neon.quad(pose, out, color,
                head.x - side.x, head.y - side.y, head.z - side.z, alpha, head.x + side.x, head.y + side.y, head.z + side.z, alpha,
                tail.x + side.x * 0.2F, tail.y + side.y * 0.2F, tail.z + side.z * 0.2F, 0, tail.x - side.x * 0.2F, tail.y - side.y * 0.2F, tail.z - side.z * 0.2F, 0);
    }

    static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || Minecraft.getInstance().isPaused()) {
            return;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof FallingBlockEntity falling) {
                BlockState state = falling.getBlockState();
                boolean geode = state.is(ModRegistry.STAR_GEODE.get());
                if (geode || state.is(ModRegistry.METEORITE.get())) {
                    trail(level, falling, geode);
                }
            }
        }
    }

    private static void trail(ClientLevel level, FallingBlockEntity falling, boolean geode) {
        RandomSource random = level.random;
        for (int i = 0; i < 4; i++) {
            double x = falling.getX() + random.nextGaussian() * 0.25;
            double y = falling.getY() + 0.8 + random.nextDouble() * 1.4;
            double z = falling.getZ() + random.nextGaussian() * 0.25;
            level.addParticle(geode && i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.FLAME, true, x, y, z, 0, 0.12, 0);
        }
        level.addParticle(ParticleTypes.LARGE_SMOKE, true, falling.getX(), falling.getY() + 1.6, falling.getZ(), 0, 0.05, 0);
    }
}

package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.armor.ArmorPower;
import br.com.fabricagalactica.client.ClientConfig;
import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.net.Packets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** O rastro do dash e a explosão de estrelas. Ficam no mundo, então quem usa também vê em primeira pessoa. */
public final class ArmorFlashes {
    private static final int DASH_LIFE = 20;
    private static final int BURST_LIFE = 30;
    private static final int RAYS = 14;
    /** Quantos pontos do caminho o rastro lembra. */
    private static final int TRAIL = 9;

    private static final class Flash {
        private final int entity;
        private final boolean burst;
        private final Vec3 start;
        private final List<Vec3> path = new ArrayList<>();
        private int age;

        Flash(Packets.ArmorFlash packet) {
            entity = packet.entity();
            burst = packet.burst();
            start = packet.at();
            path.add(start);
        }

        int life() {
            return burst ? BURST_LIFE : DASH_LIFE;
        }
    }

    private static final List<Flash> FLASHES = new ArrayList<>();
    private static ClientLevel where;

    private ArmorFlashes() {}

    public static void add(Packets.ArmorFlash packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !ClientConfig.ARMOR_EFFECTS.get()) {
            return;
        }
        FLASHES.add(new Flash(packet));
        RandomSource random = level.random;
        for (int i = 0; i < (packet.burst() ? 60 : 14); i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(packet.burst() ? 0.45 + random.nextDouble() * 0.35 : 0.08);
            level.addParticle(ParticleTypes.END_ROD, packet.at().x, packet.at().y + 0.9, packet.at().z, way.x, way.y, way.z);
        }
    }

    /** De 0 a 1: quanto a armadura ainda brilha depois de usar um poder. */
    static float surge(Entity entity) {
        float most = 0;
        for (Flash flash : FLASHES) {
            if (flash.entity == entity.getId()) {
                most = Math.max(most, 1 - (float) flash.age / flash.life());
            }
        }
        return most;
    }

    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != where) {
            FLASHES.clear();
            where = level;
        }
        if (level == null || Minecraft.getInstance().isPaused()) {
            return;
        }
        for (Flash flash : FLASHES) {
            flash.age++;
            Entity entity = level.getEntity(flash.entity);
            if (!flash.burst && entity != null && flash.path.size() < TRAIL) {
                flash.path.add(entity.position());
            }
        }
        FLASHES.removeIf(flash -> flash.age >= flash.life());
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || FLASHES.isEmpty()) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer out = Glow.light(buffers);
        PoseStack pose = event.getPoseStack();
        for (Flash flash : FLASHES) {
            float life = Math.min(1, (flash.age + partial) / flash.life());
            pose.pushPose();
            pose.translate(flash.start.x - camera.x, flash.start.y - camera.y, flash.start.z - camera.z);
            if (flash.burst) {
                burst(pose, out, life, flash);
            } else {
                dash(pose, out, life, flash, camera.subtract(flash.start));
            }
            pose.popPose();
        }
        buffers.endBatch();
    }

    /** Uma constelação que fica no ar por onde ele passou. */
    private static void dash(PoseStack pose, VertexConsumer out, float life, Flash flash, Vec3 eye) {
        float alpha = Math.min(1, (1 - life) * 1.5F);
        Glow.look(pose);
        Vec3 last = flash.path.getLast().subtract(flash.start);
        double flat = last.horizontalDistance();
        // Para o lado de quem corre: as três faixas não ficam uma atrás da outra.
        float sx = flat < 1.0E-3 ? 1 : (float) (-last.z / flat);
        float sz = flat < 1.0E-3 ? 0 : (float) (last.x / flat);
        float[] before = null;
        float glowBefore = 0;
        for (int i = 0; i < flash.path.size(); i++) {
            Vec3 at = flash.path.get(i).subtract(flash.start);
            if (i > 0 && at.distanceToSqr(flash.path.get(i - 1).subtract(flash.start)) < 1.0E-3) {
                continue;
            }
            // O começo do rastro some primeiro.
            // Perto da câmera também some: sem isso a faixa enche a tela quando ela passa por cima do rastro.
            float glow = alpha * Mth.clamp(1.4F - life * 2 + (float) i / TRAIL, 0, 1) * Mth.clamp(((float) at.add(0, 1, 0).distanceTo(eye) - 1.8F) / 2, 0, 1);
            for (int line = 0; line < 3 && i > 0; line++) {
                Vec3 from = flash.path.get(i - 1).subtract(flash.start);
                float side = (line - 1) * 0.55F;
                float high = line == 1 ? 1 : 0.55F;
                int color = line == 0 ? Glow.CYAN : line == 1 ? Glow.WHITE : Glow.MAGENTA;
                float width = line == 1 ? 0.12F : 0.09F;
                Glow.line(pose, out, color, (float) from.x + sx * side, (float) from.y + high, (float) from.z + sz * side, width, glowBefore,
                        (float) at.x + sx * side, (float) at.y + high, (float) at.z + sz * side, width, glow);
            }
            float side = (i % 2 == 0 ? 1 : -1) * (0.75F + 0.35F * Math.abs(Glow.noise(flash.entity + i * 7)));
            float high = 0.9F + 0.8F * Glow.noise(flash.entity * 3 + i * 11);
            float[] star = {(float) at.x + sx * side, (float) at.y + high, (float) at.z + sz * side};
            int color = i % 2 == 0 ? Glow.MAGENTA : Glow.CYAN;
            if (before != null) {
                Glow.line(pose, out, Glow.VIOLET, before[0], before[1], before[2], 0.045F, glowBefore * 0.8F, star[0], star[1], star[2], 0.045F, glow * 0.8F);
            }
            Glow.spark(pose, out, star[0], star[1], star[2], 0.09F, Glow.WHITE, glow);
            pose.pushPose();
            pose.translate(star[0], star[1], star[2]);
            Glow.ball(pose, out, 0.4F, color, glow * 0.8F);
            pose.popPose();
            before = star;
            glowBefore = glow;
        }
        if (life < 0.5F) {
            pose.pushPose();
            pose.translate(0, 0.95, 0);
            Glow.rim(pose, out, life * 2.4F, life * 2.4F + 0.25F, Glow.CYAN, (0.5F - life) * 1.4F, 0);
            pose.popPose();
        }
    }

    private static void burst(PoseStack pose, VertexConsumer out, float life, Flash flash) {
        float reach = (float) ArmorPower.REACH;
        // Abre rápido e freia na borda.
        float open = 1 - (1 - life) * (1 - life) * (1 - life);
        float alpha = Math.min(1, (1 - life) * 1.8F);
        float spin = life * 2.2F + flash.entity;
        pose.pushPose();
        pose.translate(0, 0.06, 0);
        Glow.seal(pose, out, reach * Math.min(1, open * 1.1F) * 0.62F, alpha * 0.8F, spin, Glow.CYAN, Glow.MAGENTA, Glow.VIOLET);
        Glow.ring(pose, out, reach * open, 0.55F, Glow.CYAN, alpha, spin * 3, 0.2F);
        Glow.wall(pose, out, reach * open, 1.6F * (1 - life), Glow.VIOLET, alpha * 0.45F);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, 0.95, 0);
        Glow.ball(pose, out, 2.4F * (1 - life), Glow.WHITE, (1 - life) * (1 - life));
        Glow.rim(pose, out, reach * open * 0.82F, reach * open, Glow.MAGENTA, 0, alpha * 0.35F);
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(spin + i * Mth.HALF_PI));
            pose.mulPose(Axis.XP.rotation(1.15F));
            Glow.ring(pose, out, reach * open * 0.9F, 0.3F, i == 0 ? Glow.MAGENTA : Glow.VIOLET, alpha * 0.8F, -spin * 4, 0.5F);
            pose.popPose();
        }
        Glow.look(pose);
        for (int i = 0; i < RAYS; i++) {
            float turn = Mth.TWO_PI * i / RAYS + flash.entity;
            float high = -0.15F + 0.75F * Math.abs(Glow.noise(flash.entity * 13 + i * 5));
            float flat = Mth.sqrt(1 - high * high);
            float x = Mth.cos(turn) * flat;
            float z = Mth.sin(turn) * flat;
            float far = reach * open * (0.75F + 0.25F * Math.abs(Glow.noise(i * 3 + 1)));
            float near = far * Math.min(0.85F, life * 1.4F);
            int color = i % 3 == 0 ? Glow.MAGENTA : i % 3 == 1 ? Glow.CYAN : Glow.VIOLET;
            Glow.line(pose, out, color, x * near, high * near, z * near, 0.02F, 0, x * far, high * far, z * far, 0.13F, alpha * 0.9F);
            Glow.spark(pose, out, x * far, high * far, z * far, 0.12F, Glow.WHITE, alpha);
            pose.pushPose();
            pose.translate(x * far, high * far, z * far);
            Glow.ball(pose, out, 0.55F, color, alpha * 0.9F);
            pose.popPose();
            // As pontas se ligam: vira uma constelação aberta.
            float b = Mth.TWO_PI * (i + 1) / RAYS + flash.entity;
            float highB = -0.15F + 0.75F * Math.abs(Glow.noise(flash.entity * 13 + (i + 1) % RAYS * 5));
            float flatB = Mth.sqrt(1 - highB * highB);
            float farB = reach * open * (0.75F + 0.25F * Math.abs(Glow.noise((i + 1) % RAYS * 3 + 1)));
            Glow.line(pose, out, color, x * far, high * far, z * far, 0.05F, alpha * 0.5F, Mth.cos(b) * flatB * farB, highB * farB, Mth.sin(b) * flatB * farB, 0.05F, alpha * 0.5F);
        }
        pose.popPose();
    }
}

package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorPower;
import br.com.fabricagalactica.armor.ArmorSky;
import br.com.fabricagalactica.client.ClientConfig;
import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.net.Packets.ArmorFlash.Kind;
import br.com.fabricagalactica.tool.ToolFight;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** O rastro do dash e a explosão de estrelas. Ficam no mundo, então quem usa também vê em primeira pessoa. */
public final class ArmorFlashes {
    private static final int DASH_LIFE = 20;
    private static final int BURST_LIFE = 30;
    private static final int RAYS = 14;
    private static final double SIGHT = 64 * 64;
    /** Quantos pontos do caminho o rastro lembra. */
    private static final int TRAIL = 9;

    private static int life(Kind kind) {
        return switch (kind) {
            case DASH -> DASH_LIFE;
            case BURST -> BURST_LIFE;
            case STAR -> 6;
            case CATCH -> 20;
            case REWIND -> 44;
            case BOND -> 12;
            case PLUNGE -> 60;
            case SLAM -> 22;
            case AWAKE -> 70;
            case SLASH, FIRE_SLASH -> 16;
            case BLINK -> 16;
            case SIPHON -> 14;
            case RAIN -> 34;
            case WELL -> ToolFight.WELL_TICKS;
        };
    }

    private static final class Flash {
        private final int entity;
        private final Kind kind;
        private final Vec3 to;
        private final ArmorLook look;
        private final Vec3 start;
        private final List<Vec3> path = new ArrayList<>();
        private int age;

        Flash(Packets.ArmorFlash packet) {
            entity = packet.entity();
            kind = packet.kind();
            to = packet.to();
            Entity who = Minecraft.getInstance().level.getEntity(entity);
            look = who instanceof LivingEntity living ? ArmorLook.of(living) : ArmorLook.DEFAULT;
            start = kind == Kind.STAR && who != null ? ArmorSatellites.star(who, (int) packet.at().x, (int) packet.at().y, 0, 0) : packet.at();
            path.add(start);
        }

        int life() {
            // A onda dura o que a do servidor anda, e mais um pouco para apagar.
            return slash() ? (int) Math.round(to.length() / ToolFight.WAVE_SPEED) + 3 : ArmorFlashes.life(kind);
        }

        boolean slash() {
            return kind == Kind.SLASH || kind == Kind.FIRE_SLASH;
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
        // Uma saraivada acende um disco só.
        if (packet.kind() == Kind.CATCH && FLASHES.stream().anyMatch(flash -> flash.kind == Kind.CATCH && flash.entity == packet.entity() && flash.age < 9)) {
            return;
        }
        FLASHES.add(new Flash(packet));
        RandomSource random = level.random;
        if (packet.kind() == Kind.STAR || packet.kind() == Kind.CATCH || packet.kind() == Kind.PLUNGE || packet.kind() == Kind.BOND || packet.kind().ordinal() > Kind.AWAKE.ordinal()) {
            return;
        }
        boolean wide = packet.kind() != Kind.DASH;
        for (int i = 0; i < (packet.kind() == Kind.SLAM ? 24 : wide ? 60 : 14); i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(wide ? 0.45 + random.nextDouble() * 0.35 : 0.08);
            level.addParticle(ParticleTypes.END_ROD, packet.at().x, packet.at().y + 0.9, packet.at().z, way.x, way.y, way.z);
        }
    }

    /** De 0 a 1: quanto a armadura ainda brilha depois de usar um poder. */
    static float surge(Entity entity) {
        float most = 0;
        for (Flash flash : FLASHES) {
            if (flash.entity == entity.getId() && flash.kind != Kind.STAR && flash.kind != Kind.BOND && flash.kind != Kind.PLUNGE && flash.kind.ordinal() <= Kind.AWAKE.ordinal()) {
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
            if (flash.kind == Kind.PLUNGE && entity != null && entity.onGround()) {
                flash.age = flash.life();
            }
            if (flash.kind == Kind.DASH && entity != null && flash.path.size() < TRAIL) {
                flash.path.add(entity.position());
            }
        }
        FLASHES.removeIf(flash -> flash.age >= flash.life());
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        List<AbstractClientPlayer> orbits = new ArrayList<>();
        if (where != null && ClientConfig.ARMOR_EFFECTS.get()) {
            for (AbstractClientPlayer player : where.players()) {
                if (!player.isInvisible() && !player.isSpectator() && player.distanceToSqr(event.getCamera().getPosition()) < SIGHT && ArmorSatellites.any(player)) {
                    orbits.add(player);
                }
            }
        }
        if (FLASHES.isEmpty() && orbits.isEmpty()) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer out = Glow.light(buffers);
        PoseStack pose = event.getPoseStack();
        for (AbstractClientPlayer player : orbits) {
            pose.pushPose();
            ArmorSatellites.render(player, pose, out, camera, partial);
            pose.popPose();
        }
        for (Flash flash : FLASHES) {
            ArmorGlow.colors(flash.look);
            float life = Math.min(1, (flash.age + partial) / flash.life());
            pose.pushPose();
            pose.translate(flash.start.x - camera.x, flash.start.y - camera.y, flash.start.z - camera.z);
            Entity who = where == null ? null : where.getEntity(flash.entity);
            switch (flash.kind) {
                case BURST -> burst(pose, out, life, flash);
                case DASH -> dash(pose, out, life, flash, camera.subtract(flash.start));
                case STAR -> shot(pose, out, life, flash.to.subtract(flash.start));
                case CATCH -> horizon(pose, out, life, who == null ? Vec3.ZERO : who.getPosition(partial).subtract(flash.start), flash.age + partial);
                case REWIND -> rewind(pose, out, life, flash);
                case SLASH, FIRE_SLASH -> ToolFlashes.slash(pose, out, flash.age + partial, flash.life(), flash.to, flash.kind == Kind.FIRE_SLASH, flash.entity);
                case BLINK -> ToolFlashes.blink(pose, out, life, flash.to.subtract(flash.start), flash.age + partial);
                case SIPHON -> ToolFlashes.siphon(pose, out, life, who == null ? Vec3.ZERO : who.getPosition(partial).add(0, 1, 0).subtract(flash.start), flash.entity + (int) (flash.start.x * 31));
                case RAIN -> ToolFlashes.rain(pose, out, life, flash.age + partial);
                case WELL -> ToolFlashes.well(pose, out, life, flash.age + partial);
                case BOND -> guard(pose, out, life);
                case PLUNGE -> plunge(pose, out, who == null ? Vec3.ZERO : who.getPosition(partial).subtract(flash.start), flash.age + partial);
                case SLAM -> slam(pose, out, life, (float) flash.to.x, flash.entity);
                case AWAKE -> awake(pose, out, life, who == null ? Vec3.ZERO : who.getPosition(partial).subtract(flash.start), ArmorSky.values()[Math.clamp((int) flash.to.x, 0, ArmorSky.values().length - 1)], flash.age + partial);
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
                int color = line == 0 ? ArmorGlow.color(0) : line == 1 ? Glow.WHITE : ArmorGlow.color(1);
                float width = line == 1 ? 0.12F : 0.09F;
                Glow.line(pose, out, color, (float) from.x + sx * side, (float) from.y + high, (float) from.z + sz * side, width, glowBefore,
                        (float) at.x + sx * side, (float) at.y + high, (float) at.z + sz * side, width, glow);
            }
            float side = (i % 2 == 0 ? 1 : -1) * (0.75F + 0.35F * Math.abs(Glow.noise(flash.entity + i * 7)));
            float high = 0.9F + 0.8F * Glow.noise(flash.entity * 3 + i * 11);
            float[] star = {(float) at.x + sx * side, (float) at.y + high, (float) at.z + sz * side};
            int color = i % 2 == 0 ? ArmorGlow.color(1) : ArmorGlow.color(0);
            if (before != null) {
                Glow.line(pose, out, ArmorGlow.color(2), before[0], before[1], before[2], 0.045F, glowBefore * 0.8F, star[0], star[1], star[2], 0.045F, glow * 0.8F);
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
            Glow.rim(pose, out, life * 2.4F, life * 2.4F + 0.25F, ArmorGlow.color(0), (0.5F - life) * 1.4F, 0);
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
        Glow.seal(pose, out, reach * Math.min(1, open * 1.1F) * 0.62F, alpha * 0.8F, spin, ArmorGlow.color(0), ArmorGlow.color(1), ArmorGlow.color(2));
        Glow.ring(pose, out, reach * open, 0.55F, ArmorGlow.color(0), alpha, spin * 3, 0.2F);
        Glow.wall(pose, out, reach * open, 1.6F * (1 - life), ArmorGlow.color(2), alpha * 0.45F);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, 0.95, 0);
        Glow.ball(pose, out, 2.4F * (1 - life), Glow.WHITE, (1 - life) * (1 - life));
        Glow.rim(pose, out, reach * open * 0.82F, reach * open, ArmorGlow.color(1), 0, alpha * 0.35F);
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(spin + i * Mth.HALF_PI));
            pose.mulPose(Axis.XP.rotation(1.15F));
            Glow.ring(pose, out, reach * open * 0.9F, 0.3F, i == 0 ? ArmorGlow.color(1) : ArmorGlow.color(2), alpha * 0.8F, -spin * 4, 0.5F);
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
            int color = i % 3 == 0 ? ArmorGlow.color(1) : i % 3 == 1 ? ArmorGlow.color(0) : ArmorGlow.color(2);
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

    /** Da estrela em órbita até o alvo, e o estouro lá. */
    private static void shot(PoseStack pose, VertexConsumer out, float life, Vec3 to) {
        int color = ArmorModule.ORBIT.color();
        Glow.look(pose);
        float tip = Math.min(1, life * 2.2F);
        float tail = Mth.clamp(life * 2.2F - 0.55F, 0, 1);
        float alpha = Math.min(1, (1 - life) * 2);
        ArmorSatellites.line(pose, out, color, to.scale(tail), 0.02F, 0, to.scale(tip), 0.16F, alpha);
        ArmorSatellites.line(pose, out, Glow.WHITE, to.scale(tail), 0.01F, 0, to.scale(tip), 0.05F, alpha);
        if (life > 0.4F) {
            pose.pushPose();
            pose.translate(to.x, to.y, to.z);
            Glow.ball(pose, out, 0.3F + life * 0.5F, color, (1 - life) * 1.4F);
            Glow.rim(pose, out, life * 0.7F, life * 0.7F + 0.12F, ArmorGlow.color(1), (1 - life) * 1.4F, 0);
            pose.popPose();
        }
    }

    /** Um disco de acreção em volta de quem apanhou o tiro. */
    private static void horizon(PoseStack pose, VertexConsumer out, float life, Vec3 at, float time) {
        float alpha = Mth.clamp(Math.min(life * 6, (1 - life) * 3), 0, 1);
        pose.pushPose();
        pose.translate(at.x, at.y + 1.1, at.z);
        pose.mulPose(Axis.ZP.rotation(0.18F));
        Glow.disk(pose, out, 1.25F, 1.75F, ArmorModule.HORIZON.color(), 0, alpha * 0.55F);
        Glow.disk(pose, out, 1.75F, 2.15F, ArmorGlow.color(1), alpha * 0.55F, 0);
        for (int i = 0; i < 3; i++) {
            Glow.ring(pose, out, 1.45F + i * 0.25F, 0.05F, i == 1 ? Glow.WHITE : ArmorGlow.color(i), alpha * 0.9F, -time * (0.55F - i * 0.1F), 0.75F);
        }
        pose.popPose();
        pose.pushPose();
        pose.translate(at.x, at.y + 1.1, at.z);
        Glow.rim(pose, out, 1.0F, 1.25F, ArmorModule.HORIZON.color(), 0, alpha * 0.6F);
        Glow.rim(pose, out, 1.25F, 1.31F, Glow.WHITE, alpha * 0.8F, 0);
        pose.popPose();
    }

    /** O relógio volta: anéis que fecham onde ele caiu, e que abrem onde ele renasce. */
    private static void rewind(PoseStack pose, VertexConsumer out, float life, Flash flash) {
        Vec3 to = flash.to.subtract(flash.start);
        int color = ArmorModule.REWIND.color();
        float early = Mth.clamp(life * 2.5F, 0, 1);
        float late = Mth.clamp((life - 0.12F) / 0.88F, 0, 1);
        if (early < 1) {
            clock(pose, out, 2.6F * (1 - early) + 0.2F, 1 - early, -life * 26, color);
        }
        if (to.lengthSqr() > 1 && to.lengthSqr() < 96 * 96) {
            Glow.look(pose);
            Vec3 before = new Vec3(0, 1, 0);
            for (int i = 1; i <= 16; i++) {
                float t = i / 16F;
                Vec3 at = to.scale(t).add(Math.sin(t * 9 + life * 8) * 0.25 * (1 - t), 1 + Math.sin(t * Math.PI) * 0.8, Math.cos(t * 9 + life * 8) * 0.25 * (1 - t));
                float light = Mth.clamp(1.6F - life * 2.4F + t * 0.6F, 0, 1);
                ArmorSatellites.line(pose, out, color, before, 0.12F, light * 0.7F, at, 0.12F, light * 0.7F);
                ArmorSatellites.line(pose, out, Glow.WHITE, before, 0.03F, light, at, 0.03F, light);
                before = at;
            }
        }
        pose.pushPose();
        pose.translate(to.x, to.y, to.z);
        float open = 1 - (1 - late) * (1 - late) * (1 - late);
        clock(pose, out, 0.6F + 2.4F * open, 1 - late, -life * 18, color);
        Glow.wall(pose, out, 0.6F + 1.2F * open, 2.6F * (1 - late), color, (1 - late) * 0.6F);
        pose.pushPose();
        pose.translate(0, 1, 0);
        Glow.ball(pose, out, 2 * (1 - late), Glow.WHITE, (1 - late) * (1 - late));
        pose.popPose();
        pose.popPose();
    }

    private static void clock(PoseStack pose, VertexConsumer out, float radius, float alpha, float turn, int color) {
        pose.pushPose();
        pose.translate(0, 0.08, 0);
        Glow.ring(pose, out, radius, 0.1F, color, alpha, turn, 0.2F);
        Glow.ring(pose, out, radius * 0.72F, 0.05F, ArmorGlow.color(0), alpha * 0.8F, -turn, 0.5F);
        Glow.disk(pose, out, 0, radius, color, alpha * 0.10F, alpha * 0.24F);
        Glow.look(pose);
        for (int i = 0; i < 12; i++) {
            float a = Mth.TWO_PI * i / 12;
            float in = radius * (i % 3 == 0 ? 0.78F : 0.88F);
            Glow.line(pose, out, Glow.WHITE, Mth.cos(a) * in, 0, Mth.sin(a) * in, 0.05F, alpha, Mth.cos(a) * radius * 0.97F, 0, Mth.sin(a) * radius * 0.97F, 0.05F, alpha);
        }
        // Os ponteiros correm para trás.
        Glow.line(pose, out, color, 0, 0, 0, 0.09F, alpha, Mth.cos(turn) * radius * 0.7F, 0, Mth.sin(turn) * radius * 0.7F, 0.03F, alpha);
        Glow.line(pose, out, Glow.WHITE, 0, 0, 0, 0.09F, alpha, Mth.cos(turn / 6) * radius * 0.45F, 0, Mth.sin(turn / 6) * radius * 0.45F, 0.05F, alpha);
        pose.popPose();
    }

    private static void guard(PoseStack pose, VertexConsumer out, float life) {
        float alpha = 1 - life;
        Glow.rim(pose, out, 0.6F + life * 0.3F, 0.95F + life * 0.3F, ArmorModule.BOND.color(), 0, alpha * 0.7F);
        Glow.rim(pose, out, 0.95F + life * 0.3F, 1.0F + life * 0.3F, Glow.WHITE, alpha, 0);
    }

    /** Em queda, a ponta de um cometa debaixo dos pés. */
    private static void plunge(PoseStack pose, VertexConsumer out, Vec3 at, float time) {
        int hot = ArmorModule.METEOR.color();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        Glow.look(pose);
        for (int i = 0; i < 12; i++) {
            float a = Mth.TWO_PI * i / 12 + time * 0.3F;
            float wave = 0.85F + 0.15F * Mth.sin(time * 1.7F + i * 2);
            Glow.line(pose, out, i % 3 == 0 ? ArmorGlow.color(1) : hot, 0, -0.55F, 0, 0.16F, 0.9F, Mth.cos(a) * 0.85F, 2.6F * wave, Mth.sin(a) * 0.85F, 0.02F, 0);
        }
        pose.translate(0, -0.35, 0);
        Glow.ball(pose, out, 0.9F, hot, 0.9F);
        Glow.ball(pose, out, 0.4F, Glow.WHITE, 0.9F);
        pose.popPose();
    }

    /** O chão responde: ondas de choque e lascas de luz. */
    private static void slam(PoseStack pose, VertexConsumer out, float life, float reach, int seed) {
        int hot = ArmorModule.METEOR.color();
        float open = 1 - (1 - life) * (1 - life) * (1 - life);
        float alpha = Math.min(1, (1 - life) * 1.7F);
        pose.pushPose();
        pose.translate(0, 0.07, 0);
        Glow.ring(pose, out, reach * open, 0.6F, hot, alpha, seed, 0.2F);
        Glow.ring(pose, out, reach * open * 0.7F, 0.3F, ArmorGlow.color(1), alpha * 0.8F, -seed, 0.3F);
        Glow.disk(pose, out, 0, reach * open, hot, alpha * 0.45F, alpha * 0.05F);
        Glow.wall(pose, out, reach * open, 1.5F * (1 - life), hot, alpha * 0.6F);
        Glow.look(pose);
        for (int i = 0; i < 16; i++) {
            float a = Mth.TWO_PI * (i + 0.4F * Glow.noise(seed + i)) / 16;
            float far = reach * (0.55F + 0.45F * Math.abs(Glow.noise(seed * 3 + i * 7)));
            // Rachaduras de luz no chão, e lascas que saltam.
            float bend = a + 0.18F * Glow.noise(seed + i * 5);
            Glow.line(pose, out, hot, Mth.cos(a) * 0.3F, 0, Mth.sin(a) * 0.3F, 0.14F, alpha, Mth.cos(bend) * far * 0.5F, 0, Mth.sin(bend) * far * 0.5F, 0.09F, alpha);
            Glow.line(pose, out, hot, Mth.cos(bend) * far * 0.5F, 0, Mth.sin(bend) * far * 0.5F, 0.09F, alpha, Mth.cos(a) * far, 0, Mth.sin(a) * far, 0.01F, 0);
            float high = 2.4F * life * (1.1F - life) * (0.6F + 0.4F * Math.abs(Glow.noise(i * 11 + seed)));
            Glow.spark(pose, out, Mth.cos(a) * far * open, high, Mth.sin(a) * far * open, 0.08F * (1 - life * 0.6F), i % 2 == 0 ? Glow.WHITE : hot, alpha);
        }
        pose.popPose();
    }

    /** A constelação que acordou sobe, grande, atrás de quem a completou, virada para a câmera. */
    private static void awake(PoseStack pose, VertexConsumer out, float life, Vec3 at, ArmorSky sky, float time) {
        float in = Mth.clamp(life * 6, 0, 1);
        float alpha = in * Math.min(1, (1 - life) * 2.5F);
        float ease = 1 - (1 - in) * (1 - in);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.pushPose();
        pose.translate(0, 0.06, 0);
        Glow.seal(pose, out, 1.9F * ease, alpha * 0.9F, time * 0.03F, sky.color(), Glow.WHITE, sky.color());
        Glow.ring(pose, out, 0.4F + life * 7, 0.4F, sky.color(), Math.max(0, 1 - life * 3), 0, 0.2F);
        pose.popPose();
        pose.translate(0, 3.65 + life * 0.4, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-Minecraft.getInstance().gameRenderer.getMainCamera().getYRot() + 180));
        pose.scale(-1, -1, 1);
        Glow.look(pose);
        ArmorGlow.figure(pose, out, sky, time, 2.6F * ease, alpha, 2);
        pose.popPose();
    }
}

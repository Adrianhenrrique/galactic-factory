package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.client.ClientConfig;
import br.com.fabricagalactica.client.Glow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** As fitas de luz que ficam no ar: das pontas das asas no voo, e dos pés na corrida. */
final class ArmorTrail {
    private static final int LENGTH = 16;
    /** Blocos por tick. Mais devagar que isto não deixa rastro. */
    private static final double SLOW = 0.24;
    private static final double SIGHT = 64 * 64;

    /** Os dois lados do corpo em um tick, ou nulo se ele estava devagar. */
    private record Step(Vec3 left, Vec3 right, boolean wings) {}

    private static final Map<Integer, ArrayDeque<Step>> TRAILS = new HashMap<>();
    private static ClientLevel where;

    private ArmorTrail() {}

    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != where) {
            TRAILS.clear();
            where = level;
        }
        if (level == null || minecraft.isPaused()) {
            return;
        }
        for (Iterator<ArrayDeque<Step>> all = TRAILS.values().iterator(); all.hasNext();) {
            ArrayDeque<Step> steps = all.next();
            steps.pollLast();
            if (steps.isEmpty()) {
                all.remove();
            }
        }
        if (!ClientConfig.ARMOR_EFFECTS.get()) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        for (Player player : level.players()) {
            if (player.distanceToSqr(camera) > SIGHT || player.isInvisible() || !ArmorSuit.powered(player)) {
                continue;
            }
            double speed = Math.sqrt(player.distanceToSqr(player.xo, player.yo, player.zo));
            // Um salto maior que isto é teleporte.
            if (speed < SLOW || speed > 8) {
                continue;
            }
            boolean wings = !player.onGround() && ArmorSuit.level(ArmorSuit.worn(player, EquipmentSlot.CHEST), ArmorModule.FLIGHT) > 0;
            if (!wings && ArmorSuit.worn(player, EquipmentSlot.FEET).isEmpty()) {
                continue;
            }
            ArrayDeque<Step> steps = TRAILS.computeIfAbsent(player.getId(), id -> new ArrayDeque<>());
            // A idade de cada ponto é a posição dele na fila: o fim da fila sai um por tick, aqui entram dois na frente até encher.
            steps.addFirst(step(player, player.position(), wings));
            while (steps.size() > LENGTH) {
                steps.pollLast();
            }
            if (steps.size() < LENGTH) {
                steps.addLast(steps.getLast());
            }
            if (ClientConfig.ARMOR_DETAIL.get() == 2 && player.tickCount % 2 == 0) {
                Step step = steps.getFirst();
                Vec3 at = player.getRandom().nextBoolean() ? step.left : step.right;
                level.addParticle(ParticleTypes.END_ROD, at.x, at.y, at.z, 0, -0.02, 0);
            }
        }
    }

    private static Step step(Player player, Vec3 at, boolean wings) {
        float turn = player.yBodyRot * Mth.DEG_TO_RAD;
        double wide = wings ? 1.75 : 0.16;
        double high = wings ? 1.55 : 0.12;
        double back = wings ? 0.55 : 0.1;
        Vec3 middle = at.add(Mth.sin(turn) * back, high, -Mth.cos(turn) * back);
        return new Step(middle.add(Mth.cos(turn) * wide, 0, Mth.sin(turn) * wide), middle.add(-Mth.cos(turn) * wide, 0, -Mth.sin(turn) * wide), wings);
    }

    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        ArmorGlow.crowd = 0;
        if (TRAILS.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer out = Glow.light(buffers);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        Glow.look(pose);
        TRAILS.forEach((id, steps) -> {
            Step last = null;
            // A ponta acompanha o corpo entre um tick e outro.
            ArmorGlow.colors(where.getEntity(id) instanceof Player wearer ? ArmorLook.of(wearer) : ArmorLook.DEFAULT);
            if (where.getEntity(id) instanceof Player player && player.distanceToSqr(player.xo, player.yo, player.zo) > 1.0E-3) {
                last = step(player, player.getPosition(partial), steps.getFirst().wings);
            }
            int age = 0;
            for (Step step : steps) {
                if (last != null && last.wings == step.wings) {
                    // Nasce fino na ponta da asa.
                    float from = age == 1 && steps.size() > 2 ? 0.45F : Math.max(0, 1 - (age - 1 + partial) / LENGTH);
                    float to = Math.max(0, 1 - (age + partial) / LENGTH);
                    ribbon(pose, out, ArmorGlow.color(0), last.left, step.left, camera, from, to);
                    ribbon(pose, out, ArmorGlow.color(1), last.right, step.right, camera, from, to);
                }
                last = step;
                age++;
            }
        });
        pose.popPose();
        buffers.endBatch();
    }

    private static void ribbon(PoseStack pose, VertexConsumer out, int color, Vec3 a, Vec3 b, Vec3 camera, float from, float to) {
        // Colado na câmera ele encheria a tela.
        float near = Mth.clamp(((float) Math.sqrt(a.distanceToSqr(camera)) - 0.8F) / 1.5F, 0, 1);
        if (near <= 0) {
            return;
        }
        float x0 = (float) (a.x - camera.x);
        float y0 = (float) (a.y - camera.y);
        float z0 = (float) (a.z - camera.z);
        float x1 = (float) (b.x - camera.x);
        float y1 = (float) (b.y - camera.y);
        float z1 = (float) (b.z - camera.z);
        Glow.line(pose, out, color, x0, y0, z0, 0.16F * from, from * from * 0.4F * near, x1, y1, z1, 0.16F * to, to * to * 0.4F * near);
        Glow.line(pose, out, Glow.WHITE, x0, y0, z0, 0.035F * from, from * 0.9F * near, x1, y1, z1, 0.035F * to, to * 0.9F * near);
    }
}

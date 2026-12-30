package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.armor.ArmorGifts;
import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.client.Glow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** O que gira em volta de quem veste, mas mora no mundo: as estrelas do Módulo de Órbita e os fios do Elo. */
final class ArmorSatellites {
    private static final double RADIUS = 1.15;

    private ArmorSatellites() {}

    /** Onde está a estrela {@code index} de {@code count}. O tiro dela sai deste ponto. */
    static Vec3 star(Entity player, int index, int count, float partial, double back) {
        double time = (player.tickCount + partial - back) * 0.085;
        double angle = time + Math.PI * 2 * index / Math.max(1, count);
        return player.getPosition(partial).add(Math.cos(angle) * RADIUS, player.getBbHeight() + 0.28 + 0.14 * Math.sin(time * 1.3 + index * 2), Math.sin(angle) * RADIUS);
    }

    static boolean any(Player player) {
        return ArmorSuit.powered(player) && (ArmorSuit.level(player, ArmorModule.ORBIT) > 0 || ArmorSuit.level(player, ArmorModule.BOND) > 0);
    }

    static void render(Player player, PoseStack pose, VertexConsumer out, Vec3 camera, float partial) {
        ArmorGlow.colors(ArmorLook.of(player));
        int count = ArmorSuit.level(player, ArmorModule.ORBIT);
        Glow.look(pose);
        for (int i = 0; i < count; i++) {
            Vec3 at = star(player, i, count, partial, 0).subtract(camera);
            int color = i == 0 ? ArmorModule.ORBIT.color() : ArmorGlow.color(i - 1);
            Vec3 before = at;
            for (int step = 1; step <= 6; step++) {
                Vec3 next = star(player, i, count, partial, step * 1.6).subtract(camera);
                float from = 1 - (step - 1) / 6F;
                float to = 1 - step / 6F;
                line(pose, out, color, before, 0.05F * from, 0.7F * from, next, 0.05F * to, 0.7F * to);
                before = next;
            }
            Glow.spark(pose, out, (float) at.x, (float) at.y, (float) at.z, 0.055F, Glow.WHITE, 1);
            Glow.flare(pose, out, (float) at.x, (float) at.y, (float) at.z, 0.26F, (player.tickCount + partial) * 0.05F, color, 0.95F);
        }
        if (ArmorSuit.level(player, ArmorModule.BOND) > 0) {
            Vec3 heart = player.getPosition(partial).add(0, player.getBbHeight() * 0.6, 0).subtract(camera);
            for (LivingEntity other : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(ArmorGifts.BOND_REACH), other -> ArmorGifts.bonded(player, other))) {
                // Entre dois jogadores com o Elo, um fio só.
                if (!(other instanceof Player friend) || friend.getId() > player.getId() || ArmorSuit.level(friend, ArmorModule.BOND) == 0) {
                    bond(pose, out, heart, other.getPosition(partial).add(0, other.getBbHeight() * 0.6, 0).subtract(camera), player.tickCount + partial);
                }
            }
        }
    }

    /** Um fio que balança, com faíscas correndo por ele. */
    private static void bond(PoseStack pose, VertexConsumer out, Vec3 from, Vec3 to, float time) {
        int joints = 14;
        Vec3 before = from;
        for (int i = 1; i <= joints; i++) {
            float t = (float) i / joints;
            double sag = Math.sin(t * Math.PI);
            Vec3 at = from.lerp(to, t).add(0, sag * (0.25 + 0.1 * Math.sin(time * 0.1 + t * 7)), 0);
            float run = Mth.frac(time * 0.03F - t);
            float light = 0.35F + 0.5F * run * run;
            line(pose, out, ArmorModule.BOND.color(), before, 0.05F, light * 0.5F, at, 0.05F, light * 0.5F);
            line(pose, out, Glow.WHITE, before, 0.012F, light, at, 0.012F, light);
            before = at;
        }
        Glow.flare(pose, out, (float) to.x, (float) to.y, (float) to.z, 0.22F, time * 0.03F, ArmorModule.BOND.color(), 0.8F);
    }

    static void line(PoseStack pose, VertexConsumer out, int color, Vec3 a, float w0, float a0, Vec3 b, float w1, float a1) {
        Glow.line(pose, out, color, (float) a.x, (float) a.y, (float) a.z, w0, a0, (float) b.x, (float) b.y, (float) b.z, w1, a1);
    }
}

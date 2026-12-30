package br.com.fabricagalactica.client;

import br.com.fabricagalactica.item.MeteorCallerItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** Com o Convocador na mão: um alvo mostra onde o meteorito cai, e uma linha embaixo da mira diz se dá e o que fazer. */
final class MeteorAim {
    private static final int GOOD = 0x6FF2E0;
    private static final int BAD = 0xFF5A5A;
    private static final int BEAM = 24;

    private MeteorAim() {}

    private static ItemStack held(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof MeteorCallerItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** O alvo no chão, com um feixe para cima: o caminho por onde ele desce. */
    static void highlight(RenderHighlightEvent.Block event) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStack stack = minecraft.player == null ? ItemStack.EMPTY : held(minecraft.player);
        // Recarregando, o alvo some: só aparece quando o clique vale.
        if (stack.isEmpty() || minecraft.player.getCooldowns().isOnCooldown(stack.getItem())) {
            return;
        }
        BlockHitResult hit = event.getTarget();
        BlockPos target = hit.getBlockPos().relative(hit.getDirection());
        boolean good = MeteorCallerItem.problem(minecraft.level, target) == null;
        int color = good ? GOOD : BAD;
        float time = (minecraft.level.getGameTime() % 7200) + event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        VertexConsumer out = Fx.light(event.getMultiBufferSource());
        pose.pushPose();
        pose.translate(target.getX() + 0.5 - camera.x, target.getY() + 0.02 - camera.y, target.getZ() + 0.5 - camera.z);
        // Anel que fecha no ponto da queda.
        float closing = 1 - Mth.frac(time / 25);
        Fx.ring(pose, out, 0.46F + 0.9F * closing, 0.06F, color, 0.9F * (1 - closing));
        Fx.ring(pose, out, 0.46F, 0.08F, color, 0.8F);
        if (good) {
            Fx.prism(pose.last().pose(), out, 0.05F, 0.05F, 0, BEAM, color, 0.45F, 0);
        }
        pose.popPose();
    }

    static void label(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        ItemStack stack = held(player);
        if (stack.isEmpty()) {
            return;
        }
        float left = player.getCooldowns().getCooldownPercent(stack.getItem(), 0);
        Component text;
        int color = GOOD;
        if (left > 0) {
            text = Component.translatable("message.fabrica_galactica.meteor.wait", Mth.ceil(left * MeteorCallerItem.COOLDOWN / 20));
            color = 0xF0BD4E;
        } else if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            Component problem = MeteorCallerItem.problem(minecraft.level, hit.getBlockPos().relative(hit.getDirection()));
            text = problem == null ? Component.translatable("message.fabrica_galactica.meteor.ready") : problem;
            color = problem == null ? GOOD : BAD;
        } else {
            text = Component.translatable("message.fabrica_galactica.meteor.aim");
            color = 0xF0BD4E;
        }
        int width = minecraft.font.width(text) + 10;
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() / 2 + 14;
        graphics.fill(x - 1, y - 1, x + width + 1, y + 14, 0xFF000000 | color);
        graphics.fill(x, y, x + width, y + 13, 0xF0140F2B);
        graphics.drawString(minecraft.font, text, x + 5, y + 3, 0xFF000000 | color);
    }
}

package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.tool.ToolDig;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** Mostra antes de quebrar tudo o que a picareta vai levar junto. */
final class ToolOutline {
    /** O mesmo bloco mirado dá a mesma resposta por alguns ticks: um veio grande não é procurado a cada quadro. */
    private static final int KEEP = 4;
    private static BlockPos last;
    private static long until;
    private static List<BlockPos> blocks = List.of();

    private ToolOutline() {}

    static void render(RenderHighlightEvent.Block event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        BlockPos at = event.getTarget().getBlockPos();
        long now = player.level().getGameTime();
        if (!at.equals(last) || now >= until || now < until - KEEP) {
            last = at.immutable();
            until = now + KEEP;
            blocks = ToolDig.together(player, stack, at);
        }
        if (blocks.isEmpty()) {
            return;
        }
        int color = stack.getOrDefault(ModRegistry.LOOK.get(), ArmorLook.DEFAULT).first();
        float r = (color >> 16 & 255) / 255F;
        float g = (color >> 8 & 255) / 255F;
        float b = (color & 255) / 255F;
        Vec3 camera = event.getCamera().getPosition();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        for (BlockPos each : blocks) {
            LevelRenderer.renderLineBox(event.getPoseStack(), lines, new AABB(each).inflate(0.002).move(-camera.x, -camera.y, -camera.z), r, g, b, 0.55F);
        }
    }
}

package br.com.fabricagalactica.client.armor;

import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.client.ClientConfig;
import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.tool.StarBowItem;
import br.com.fabricagalactica.tool.StarTool;
import br.com.fabricagalactica.tool.ToolKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** As ferramentas em 3D, com o material da armadura. O arco dobra, e a corda e a flecha dele são de luz. */
final class ToolRenderer extends BlockEntityWithoutLevelRenderer {
    /** Quem está sendo desenhado agora. O item não sabe em que mão está. */
    static LivingEntity holder;

    private static final Map<ToolKind, ModelPart> MODELS = new EnumMap<>(ToolKind.class);
    /** Graus que cada braço do arco dobra com a corda no fim. */
    private static final float BEND = 15;

    private static ToolRenderer instance;

    private ToolRenderer(Minecraft minecraft) {
        super(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels());
    }

    static ToolRenderer get() {
        if (instance == null) {
            instance = new ToolRenderer(Minecraft.getInstance());
        }
        return instance;
    }

    private static float draw(ItemStack stack, ItemDisplayContext context, float partial) {
        LivingEntity who = context.firstPerson() ? Minecraft.getInstance().player : holder;
        if (context == ItemDisplayContext.GUI || context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED || who == null || !who.isUsingItem()
                || who.getUseItem() != stack && !(who.getUseItem().is(stack.getItem()) && who.getItemInHand(who.getUsedItemHand()) == stack)) {
            return 0;
        }
        return StarBowItem.draw(stack, who.getTicksUsingItem() + partial);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof StarTool tool)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        float partial = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        ToolKind kind = tool.kind();
        ModelPart model = MODELS.computeIfAbsent(kind, ToolCubes::create);
        ArmorLook look = stack.getOrDefault(ModRegistry.LOOK.get(), ArmorLook.DEFAULT);
        boolean powered = StarTool.powered(stack);
        boolean gui = context == ItemDisplayContext.GUI;
        // Dentro de um pacote as telas ainda aceitam o shader próprio.
        boolean plain = gui ? !ArmorShine.ready() : ArmorShine.plain();
        float draw = kind == ToolKind.BOW ? draw(stack, context, partial) : 0;
        if (kind == ToolKind.BOW) {
            bend(model, draw);
        }
        pose.pushPose();
        // No plano do desenho de um item comum: o cabo embaixo à esquerda, a ponta em cima à direita.
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
        float size = kind == ToolKind.BOW ? 0.70F : 0.66F;
        pose.scale(size, size, size);
        pose.translate(0, (kind == ToolKind.PICKAXE ? -1.5F : kind == ToolKind.SWORD ? -3.5F : 0) / 16, 0);
        // O modelo do jogo tem o y para baixo.
        pose.mulPose(Axis.XP.rotationDegrees(180));
        int state = ArmorShine.state(plain, powered, draw * 0.6F, true);
        if (plain) {
            // O pacote só sabe iluminar uma textura comum. A luz vai por cima.
            model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ArmorShine.TOOLS.base())), light, OverlayTexture.NO_OVERLAY);
            model.render(pose, buffers.getBuffer(ArmorShine.TOOLS.type(true, look)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ArmorShine.tint(state, look));
        } else {
            model.render(pose, buffers.getBuffer(ArmorShine.TOOLS.type(false, look)), light, ArmorShine.paint(look), state);
            if (stack.hasFoil()) {
                model.render(pose, buffers.getBuffer(ArmorShine.FOIL), light, OverlayTexture.NO_OVERLAY);
            }
        }
        if (powered && (kind == ToolKind.BOW || !gui && ClientConfig.ARMOR_EFFECTS.get())) {
            ArmorGlow.colors(look);
            VertexConsumer out = gui ? Glow.light(buffers, ArmorShine.LIGHTS) : Glow.light(buffers);
            float time = Glow.still() || minecraft.level == null ? 0 : (minecraft.level.getGameTime() % 24_000) + partial;
            switch (kind) {
                case PICKAXE -> pickaxe(pose, out, time);
                case SWORD -> sword(pose, out, time);
                case BOW -> bow(model, pose, out, time, draw, gui);
            }
        }
        pose.popPose();
    }

    private static void bend(ModelPart model, float draw) {
        ModelPart body = model.getChild("body");
        for (int side = -1; side <= 1; side += 2) {
            ModelPart first = body.getChild(side < 0 ? "low1" : "top1");
            ModelPart second = first.getChild(side < 0 ? "low2" : "top2");
            first.resetPose();
            second.resetPose();
            first.zRot += side * draw * BEND * 0.6F * Mth.DEG_TO_RAD;
            second.zRot += side * draw * BEND * Mth.DEG_TO_RAD;
        }
    }

    // Medidas em blocos do modelo, com o y para baixo.

    private static void gem(PoseStack pose, VertexConsumer out, float x, float y, float size, int color, float time, int seed) {
        float breath = 0.5F + 0.5F * Mth.sin(time * 0.13F + seed * 1.7F);
        Glow.dot(pose, out, x / 16, y / 16, 0, size, color, 0.30F + 0.18F * breath);
        float flash = Mth.sin(time * 0.05F + seed * 2.4F);
        flash = flash > 0 ? flash * flash * flash * flash * flash * flash : 0;
        Glow.flare(pose, out, x / 16, y / 16, 0, 0.06F + size * 0.9F * flash, 0.3F, color, 0.25F + 0.7F * flash);
    }

    private static void pickaxe(PoseStack pose, VertexConsumer out, float time) {
        int one = ArmorGlow.color(0);
        int two = ArmorGlow.color(1);
        gem(pose, out, 0, -15.5F, 0.24F, one, time, 0);
        gem(pose, out, 0, 13, 0.18F, two, time, 1);
        for (int side = -1; side <= 1; side += 2) {
            gem(pose, out, side * 14, -4.5F, 0.30F, one, time, 2 + side);
        }
        Glow.dot(pose, out, 0, -10.4F / 16, 0, 0.34F, ArmorGlow.color(2), 0.28F + 0.08F * Mth.sin(time * 0.1F));
    }

    private static void sword(PoseStack pose, VertexConsumer out, float time) {
        int one = ArmorGlow.color(0);
        int two = ArmorGlow.color(1);
        gem(pose, out, 0, -19, 0.22F, one, time, 0);
        gem(pose, out, 0, 11.6F, 0.16F, two, time, 1);
        for (int side = -1; side <= 1; side += 2) {
            gem(pose, out, side * 7, -3.8F, 0.18F, two, time, 3 + side);
        }
        // A luz que corre pela lâmina.
        Glow.look(pose);
        for (int i = 0; i < 3; i++) {
            float at = Mth.frac(time * 0.022F + i / 3F);
            float y = -(2.5F + 16 * at) / 16;
            float light = Mth.sin(at * Mth.PI) * 0.8F;
            for (int side = -1; side <= 1; side += 2) {
                Glow.line(pose, out, one, side * 2.2F / 16, y + 0.16F, 0, 0.004F, 0, side * 2.2F / 16, y, 0, 0.045F, light);
            }
        }
    }

    private static Vector3f tip(ModelPart model, boolean top) {
        PoseStack walk = new PoseStack();
        ModelPart part = model.getChild("body");
        part.translateAndRotate(walk);
        for (int i = 1; i <= 4; i++) {
            part = part.getChild((top ? "top" : "low") + i);
            part.translateAndRotate(walk);
        }
        return walk.last().pose().transformPosition(new Vector3f(0.8F / 16, (top ? -0.6F : 0.6F) / 16, 0));
    }

    private static void bow(ModelPart model, PoseStack pose, VertexConsumer out, float time, float draw, boolean gui) {
        int one = ArmorGlow.color(0);
        int two = ArmorGlow.color(1);
        Vector3f top = tip(model, true);
        Vector3f low = tip(model, false);
        float x = (top.x + low.x) / 2 + draw * 7.5F / 16;
        float hum = draw > 0 ? 0.004F * Mth.sin(time * 3) * draw : 0;
        Glow.look(pose);
        for (int layer = 0; layer < 2; layer++) {
            int color = layer == 0 ? one : Glow.WHITE;
            float width = layer == 0 ? 0.035F : 0.011F;
            float alpha = layer == 0 ? 0.7F : 0.95F;
            Glow.line(pose, out, color, top.x, top.y, top.z, width, alpha, x, hum, 0, width, alpha);
            Glow.line(pose, out, color, x, hum, 0, width, alpha, low.x, low.y, low.z, width, alpha);
        }
        if (draw > 0) {
            // A flecha nasce na corda e cresce para a frente.
            float head = x - (0.35F + 0.75F * Math.min(1, draw * 1.6F));
            Glow.line(pose, out, two, x, hum, 0, 0.05F, 0.5F * draw, head, 0, 0, 0.06F, 0.9F);
            Glow.line(pose, out, Glow.WHITE, x, hum, 0, 0.015F, 0.9F, head, 0, 0, 0.022F, 1);
            for (int side = -1; side <= 1; side += 2) {
                Glow.line(pose, out, two, head - 0.05F, 0, 0, 0.03F, 1, head + 0.14F, side * 0.09F, 0, 0.008F, 0.4F);
                Glow.line(pose, out, one, x, hum, 0, 0.02F, 0.9F, x + 0.10F, side * 0.07F, 0, 0.006F, 0);
            }
            Glow.dot(pose, out, head, 0, 0, 0.16F + 0.14F * draw, two, 0.6F * draw);
            Glow.flare(pose, out, head - 0.04F, 0, 0, 0.12F + 0.34F * draw * draw, time * 0.06F, two, 0.9F);
            for (int i = 0; i < 6 && draw > 0.3F; i++) {
                // Poeira que vem de longe para a ponta.
                float life = Mth.frac(time * 0.06F + i * 0.618F);
                float turn = i * 2.4F + life * 3;
                float far = 0.55F * (1 - life);
                Glow.spark(pose, out, head + Mth.cos(turn) * far * 0.5F, Mth.sin(turn) * far, Mth.cos(turn * 1.3F) * far, 0.012F, Glow.WHITE, life * draw);
            }
        }
        if (!gui && ClientConfig.ARMOR_EFFECTS.get()) {
            gem(pose, out, top.x * 16, top.y * 16 - 3, 0.18F, one, time, 0);
            gem(pose, out, low.x * 16, low.y * 16 + 3, 0.18F, one, time, 3);
            gem(pose, out, -3, 0, 0.18F, two, time, 5);
        }
    }
}

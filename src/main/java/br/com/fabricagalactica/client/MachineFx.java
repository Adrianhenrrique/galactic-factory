package br.com.fabricagalactica.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Movimento e luz de uma máquina ou de um gerador. O centro do bloco é a origem em X e Z, com a frente virada para o norte e y = 0 no chão. */
interface MachineFx {
    /** Peças móveis: "" é block/part/{máquina}, "chip" é block/part/{máquina}_chip. */
    List<String> parts();

    void render(Frame f);

    /** O raio do Coletor passa muito do bloco: ele diz aqui que quer ser desenhado mesmo fora da tela. */
    default boolean far() {
        return false;
    }

    /** suffix: "_on" na máquina ligada, mais o nível se não for a básica; vazio na básica desligada e nos geradores. */
    static ModelResourceLocation id(String name, String part, String suffix) {
        return IDS.computeIfAbsent(name, key -> new HashMap<>()).computeIfAbsent(part, key -> new HashMap<>())
                .computeIfAbsent(suffix, key -> Fx.part(name + (part.isEmpty() ? "" : "_" + part) + suffix));
    }

    /** Nome, peça e sufixo, em três níveis para não montar texto a cada quadro. */
    Map<String, Map<String, Map<String, ModelResourceLocation>>> IDS = new HashMap<>();

    /** Tudo o que muda a cada quadro. Só vale durante o desenho. */
    record Frame(BlockEntity be, String name, String suffix, float power, double clock, float partialTick, int detail,
                 PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        /** Desenha uma peça com a origem do modelo (canto do bloco) no ponto atual. */
        void part(String part) {
            Fx.renderPart(id(name, part, suffix), pose, buffers, light, overlay);
        }

        /** Desenha uma peça que gira em volta do eixo do bloco: a origem atual vira o centro. */
        void centered(String part) {
            pose.pushPose();
            pose.translate(-0.5F, 0, -0.5F);
            part(part);
            pose.popPose();
        }

        VertexConsumer glow() {
            return Neon.light(buffers);
        }

        /** Ângulo sem perder precisão quando o relógio cresce. */
        float turn(double speed) {
            return (float) (clock * speed % (Math.PI * 2));
        }

        float sin(double speed, double offset) {
            return (float) Math.sin(clock * speed + offset);
        }
    }
}

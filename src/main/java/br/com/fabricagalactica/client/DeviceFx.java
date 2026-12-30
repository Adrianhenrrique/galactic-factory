package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.entity.AntennaBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/** Movimento e luz dos aparelhos da rede. */
final class DeviceFx {
    private static final float PX = Fx.PX;

    private DeviceFx() {}

    /** O cristal-mestre gira dentro do Arquivo e puxa pontos de luz. */
    static final class Archive implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("");
        }

        @Override
        public void render(Frame f) {
            PoseStack pose = f.pose();
            boolean on = f.power() > 0;
            pose.pushPose();
            pose.translate(0, on ? f.sin(0.08, 0) * 0.35F * PX : 0, 0);
            pose.mulPose(new Quaternionf().rotationY(on ? f.turn(3 * Mth.DEG_TO_RAD) : 20 * Mth.DEG_TO_RAD));
            f.part("");
            pose.popPose();
            if (!on || f.detail() <= 0) {
                return;
            }
            VertexConsumer out = f.glow();
            Neon.column(pose, out, 2.6F * PX, 3.4F * PX, 6.1F * PX, 17 * PX, Neon.CYAN, 0.2F, 0);
            pose.pushPose();
            pose.translate(0, 10.8F * PX, 0);
            Neon.orb(pose, out, 0.5F, Neon.CYAN, 0.45F + 0.08F * f.sin(0.1, 0));
            Neon.ring(pose, out, 5.1F * PX, 0.9F * PX, Neon.VIOLET, 0.95F, f.turn(0.09), 0.6F, f.detail());
            pose.mulPose(new Quaternionf().rotationX(24 * Mth.DEG_TO_RAD).rotateZ(14 * Mth.DEG_TO_RAD));
            Neon.ring(pose, out, 4.3F * PX, 0.7F * PX, Neon.MAGENTA, 0.8F, -f.turn(0.12), 0.7F, f.detail());
            pose.popPose();
            for (int i = 0; f.detail() == 2 && i < 6; i++) {
                float up = (float) ((f.clock() * 0.015 + i / 6.0) % 1);
                float a = i * 2.4F + f.turn(0.05);
                float q = 5.6F * (1 - up) + 0.8F;
                Neon.spark(pose, out, Mth.cos(a) * q * PX, (6.4F + 5.6F * up) * PX, Mth.sin(a) * q * PX, 0.24F * PX,
                        i % 2 == 0 ? Neon.CYAN : Neon.WHITE, Mth.sin(up * Mth.PI));
            }
        }
    }

    /** Uma linha de varredura desce pela tela e itens de luz saem dela. */
    static final class Terminal implements MachineFx {
        private final int main;
        private final int accent;

        Terminal(int main, int accent) {
            this.main = main;
            this.accent = accent;
        }

        @Override
        public List<String> parts() {
            return List.of();
        }

        @Override
        public void render(Frame f) {
            if (f.power() <= 0 || f.detail() <= 0) {
                return;
            }
            PoseStack pose = f.pose();
            VertexConsumer out = f.glow();
            pose.pushPose();
            pose.translate(0, 0, -5.9F * PX);
            Neon.halo(pose, out, -6 * PX, 3 * PX, 6 * PX, 13 * PX, 1.6F * PX, main, 0.16F);
            float y = 13 - (float) (f.clock() * 0.12 % 10);
            pose.translate(0, 0, -0.05F * PX);
            Neon.halo(pose, out, -6 * PX, (y - 0.15F) * PX, 6 * PX, (y + 0.15F) * PX, 0.9F * PX, main, 0.4F);
            pose.translate(0, 0, -1.3F * PX);
            for (int way = -1; way <= 1; way += 2) {
                Neon.halo(pose, out, (way * 6.6F - 0.3F) * PX, 2.6F * PX, (way * 6.6F + 0.3F) * PX, 13.4F * PX, 1.2F * PX, main, 0.4F);
            }
            pose.popPose();
            for (int i = 0; f.detail() == 2 && i < 4; i++) {
                float go = (float) ((f.clock() * 0.012 + i / 4.0) % 1);
                Neon.spark(pose, out, (-4.5F + 3 * i) * PX, (5 + i * 5 % 7) * PX, (-6 - 3.4F * go) * PX, 0.34F * PX * (1 - go * 0.5F),
                        i % 2 == 0 ? main : accent, Mth.sin(go * Mth.PI));
            }
        }
    }

    /** A ponte corre em um eixo, o cabeçote no outro, e o laser risca a constelação. */
    static final class Engraver implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("", "head");
        }

        @Override
        public void render(Frame f) {
            PoseStack pose = f.pose();
            boolean on = f.power() > 0;
            float x = on ? 3.1F * f.sin(0.09, 0.6) : 0;
            float z = on ? 3.1F * f.sin(0.135, 0) : 0;
            pose.pushPose();
            pose.translate(0, 0, z * PX);
            f.centered("");
            pose.translate(x * PX, 0, 0);
            f.centered("head");
            if (on && f.detail() > 0) {
                VertexConsumer out = f.glow();
                Neon.column(pose, out, 0.14F * PX, 0.14F * PX, 9.5F * PX, 11.7F * PX, Neon.WHITE, 0.95F, 0.95F);
                Neon.column(pose, out, 0.35F * PX, 0.35F * PX, 9.5F * PX, 11.7F * PX, Neon.MAGENTA, 0.45F, 0.45F);
                pose.pushPose();
                pose.translate(0, 9.7F * PX, 0);
                Neon.orb(pose, out, 0.16F, Neon.WHITE, 0.9F);
                Neon.orb(pose, out, 0.38F, Neon.MAGENTA, 0.6F);
                pose.popPose();
                for (int i = 0; f.detail() == 2 && i < 6; i++) {
                    float go = (float) ((f.clock() * 0.06 + i / 6.0) % 1);
                    float a = i * 2.4F;
                    Neon.spark(pose, out, Mth.cos(a) * 2.6F * go * PX, (9.6F + 2.4F * go - 2.6F * go * go) * PX, Mth.sin(a) * 2.6F * go * PX, 0.16F * PX,
                            i % 2 == 0 ? Neon.WHITE : Neon.GOLD, 1 - go);
                }
            }
            pose.popPose();
            if (on && f.detail() > 0) {
                Neon.chassis(pose, f.glow(), 9, Neon.MAGENTA, Neon.CYAN, Neon.VIOLET, 1);
            }
        }
    }

    /** O anel gira em volta da estrela, e ondas sobem para o céu quando há com quem falar. */
    static final class Antenna implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("", "star");
        }

        @Override
        public void render(Frame f) {
            PoseStack pose = f.pose();
            boolean on = f.power() > 0;
            pose.pushPose();
            if (on) {
                pose.translate(0, 11.9F * PX, 0);
                pose.mulPose(new Quaternionf().rotationY(f.turn(0.05)).rotateX(0.16F));
                pose.translate(0, -11.9F * PX, 0);
            }
            f.part("");
            pose.popPose();
            int look = f.be() instanceof AntennaBlockEntity antenna ? antenna.look() : AntennaBlockEntity.EMPTY;
            boolean linked = look == AntennaBlockEntity.LINKED;
            if (look != AntennaBlockEntity.EMPTY) {
                pose.pushPose();
                if (on) {
                    pose.translate(0, f.sin(0.08, 0) * 0.4F * PX, 0);
                    pose.mulPose(new Quaternionf().rotationY(-f.turn(linked ? 0.07 : 0.02)));
                }
                f.part("star");
                pose.popPose();
            }
            if (!on || f.detail() <= 0) {
                return;
            }
            VertexConsumer out = f.glow();
            Neon.chassis(pose, out, 5, Neon.VIOLET, linked ? Neon.MAGENTA : Neon.CYAN, Neon.VIOLET, 1);
            if (linked) {
                Neon.column(pose, out, 1.1F * PX, 0.4F * PX, 14 * PX, 30 * PX, Neon.MAGENTA, 0.35F, 0);
                pose.pushPose();
                pose.translate(0, 11.2F * PX, 0);
                Neon.orb(pose, out, 0.6F, Neon.MAGENTA, 0.4F + 0.1F * f.sin(0.1, 0));
                pose.popPose();
            }
            for (int i = 0; i < 3; i++) {
                float up = (float) ((f.clock() * 0.016 + i / 3.0) % 1);
                pose.pushPose();
                pose.translate(0, (13 + 13 * up) * PX, 0);
                Neon.ring(pose, out, (2.5F + 7 * up) * PX, 0.7F * PX, i % 2 == 0 || !linked ? Neon.CYAN : Neon.MAGENTA, 0.9F * Mth.sin(up * Mth.PI), f.turn(0.08), 1, f.detail());
                pose.popPose();
            }
        }
    }

    /** Dois anéis cruzados correm em volta do Elo. */
    static final class Link implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of();
        }

        @Override
        public void render(Frame f) {
            if (f.power() <= 0 || f.detail() <= 0) {
                return;
            }
            PoseStack pose = f.pose();
            VertexConsumer out = f.glow();
            pose.pushPose();
            pose.translate(0, 8 * PX, 0);
            Neon.orb(pose, out, 0.85F, Neon.VIOLET, 0.16F + 0.05F * f.sin(0.09, 0));
            if (f.detail() < 2) {
                // Uma parede de Elos: os anéis só de perto.
                pose.popPose();
                return;
            }
            pose.mulPose(new Quaternionf().rotationX(20 * Mth.DEG_TO_RAD));
            Neon.ring(pose, out, 11 * PX, 0.8F * PX, Neon.CYAN, 0.8F, f.turn(0.07), 0.6F, f.detail());
            pose.mulPose(new Quaternionf().rotationX(-40 * Mth.DEG_TO_RAD));
            Neon.ring(pose, out, 11 * PX, 0.8F * PX, Neon.GOLD, 0.7F, -f.turn(0.07), 0.6F, f.detail());
            pose.popPose();
        }
    }

    /** Setas de luz correm pelos seis lados: para dentro no Importador, para fora no Exportador. */
    static final class Port implements MachineFx {
        private final boolean in;

        Port(boolean in) {
            this.in = in;
        }

        @Override
        public List<String> parts() {
            return List.of();
        }

        @Override
        public void render(Frame f) {
            if (f.power() <= 0 || f.detail() <= 0) {
                return;
            }
            PoseStack pose = f.pose();
            VertexConsumer out = f.glow();
            int color = in ? Neon.CYAN : Neon.MAGENTA;
            pose.pushPose();
            pose.translate(0, 8 * PX, 0);
            Neon.orb(pose, out, 0.8F, color, 0.16F + 0.05F * f.sin(0.09, 0));
            for (int side = 0; f.detail() == 2 && side < 6; side++) {
                pose.pushPose();
                pose.mulPose(side < 4 ? new Quaternionf().rotationY(side * Mth.HALF_PI) : new Quaternionf().rotationX(side == 4 ? Mth.HALF_PI : -Mth.HALF_PI));
                for (int i = 0; i < 2; i++) {
                    float go = (float) ((f.clock() * 0.025 + i / 2.0) % 1);
                    float z = -(8.3F + 4.5F * (in ? 1 - go : go)) * PX;
                    float size = (2.6F - (in ? 1.2F * go : 1.2F * (1 - go))) * PX;
                    float alpha = 0.75F * Mth.sin(go * Mth.PI);
                    float w = 0.35F * PX;
                    // Um quadrado de luz que encolhe para dentro ou abre para fora.
                    for (int k = 0; k < 4; k++) {
                        pose.pushPose();
                        pose.mulPose(new Quaternionf().rotationZ(k * Mth.HALF_PI));
                        Neon.quad(pose, out, color, -size, size - w, z, alpha, size, size - w, z, alpha, size, size, z, alpha, -size, size, z, alpha);
                        pose.popPose();
                    }
                }
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /** Quatro carretéis mandam fios de luz para a estrela que gira no meio. */
    static final class Weaver implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("");
        }

        @Override
        public void render(Frame f) {
            PoseStack pose = f.pose();
            boolean on = f.power() > 0;
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationY(on ? f.turn(4 * Mth.DEG_TO_RAD) : 0));
            f.part("");
            pose.popPose();
            if (!on || f.detail() <= 0) {
                return;
            }
            VertexConsumer out = f.glow();
            Neon.chassis(pose, out, 9, Neon.VIOLET, Neon.MAGENTA, Neon.VIOLET, 1);
            for (int i = 0; i < 4; i++) {
                pose.pushPose();
                pose.mulPose(new Quaternionf().rotationY((45 + 90 * i) * Mth.DEG_TO_RAD));
                float pulse = 0.35F + 0.65F * Mth.square(Math.max(0, f.sin(0.2, -i * Math.PI / 2)));
                thread(pose, out, 0.12F, Neon.WHITE, 0.9F * pulse);
                thread(pose, out, 0.55F, i % 2 == 0 ? Neon.MAGENTA : Neon.CYAN, 0.45F * pulse);
                pose.popPose();
            }
            pose.pushPose();
            pose.translate(0, 12.8F * PX, 0);
            Neon.orb(pose, out, 0.55F, Neon.GOLD, 0.5F);
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationX(18 * Mth.DEG_TO_RAD));
            Neon.ring(pose, out, 6 * PX, 0.8F * PX, Neon.CYAN, 0.9F, f.turn(0.1), 0.65F, f.detail());
            pose.popPose();
            pose.mulPose(new Quaternionf().rotationZ(-22 * Mth.DEG_TO_RAD));
            Neon.ring(pose, out, 6.8F * PX, 0.7F * PX, Neon.MAGENTA, 0.8F, -f.turn(0.08), 0.7F, f.detail());
            pose.popPose();
        }

        private static void thread(PoseStack pose, VertexConsumer out, float w, int color, float alpha) {
            float near = 2.2F * PX;
            float far = 8.6F * PX;
            Neon.quad(pose, out, color, 0, (12.8F - w) * PX, near, alpha, 0, (15 - w) * PX, far, alpha, 0, (15 + w) * PX, far, alpha, 0, (12.8F + w) * PX, near, alpha);
            Neon.quad(pose, out, color, -w * PX, 12.8F * PX, near, alpha, -w * PX, 15 * PX, far, alpha, w * PX, 15 * PX, far, alpha, w * PX, 12.8F * PX, near, alpha);
        }
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.entity.ElevatorBlockEntity;
import br.com.fabricagalactica.block.entity.GreenhouseBlockEntity;
import br.com.fabricagalactica.block.entity.TankBlockEntity;
import br.com.fabricagalactica.block.entity.ZeroGravityBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Quaternionf;

/** Movimento e luz dos aparelhos. */
final class GadgetFx {
    private static final float PX = Fx.PX;

    private GadgetFx() {}

    /** O tubo varre o céu à noite. */
    static final class Telescope implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("", "tube");
        }

        @Override
        public void render(Frame f) {
            PoseStack pose = f.pose();
            boolean on = f.power() > 0;
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationY(on ? 0.9F * f.sin(0.012, 0) : 0));
            f.part("");
            pose.translate(0, 13.6F * PX, 0);
            pose.mulPose(new Quaternionf().rotationX((on ? 38 + 12 * f.sin(0.017, 0) : 25) * Mth.DEG_TO_RAD));
            f.part("tube");
            if (on && f.detail() > 0) {
                pose.translate(0, 0, -9.9F * PX);
                Neon.orb(pose, f.glow(), 0.2F, Neon.CYAN, 0.6F);
            }
            pose.popPose();
            if (on && f.detail() > 0) {
                Neon.chassis(pose, f.glow(), 7, Neon.CYAN, Neon.VIOLET, Neon.VIOLET, 1);
            }
        }
    }

    /** O cristal gira e dois anéis apertam o tempo em volta dele. */
    static final class Accelerator implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("");
        }

        @Override
        public void render(Frame f) {
            PoseStack pose = f.pose();
            boolean on = f.power() > 0;
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationY(on ? f.turn(3 * Mth.DEG_TO_RAD) : 20 * Mth.DEG_TO_RAD));
            f.part("");
            pose.popPose();
            if (!on || f.detail() <= 0) {
                return;
            }
            VertexConsumer out = f.glow();
            Neon.chassis(pose, out, 8, Neon.CYAN, Neon.MAGENTA, Neon.VIOLET, 1);
            pose.pushPose();
            pose.translate(0, 12.8F * PX, 0);
            Neon.orb(pose, out, 0.4F, Neon.CYAN, 0.45F + 0.1F * f.sin(0.15, 0));
            Neon.ring(pose, out, 5 * PX, 0.7F * PX, Neon.MAGENTA, 0.9F, f.turn(0.16), 0.6F, f.detail());
            pose.translate(0, (1 + 2 * f.sin(0.06, 0)) * PX, 0);
            Neon.ring(pose, out, 4 * PX, 0.6F * PX, Neon.CYAN, 0.8F, -f.turn(0.2), 0.6F, f.detail());
            pose.popPose();
        }
    }

    /** A planta no tamanho em que está, com a luz das estrelas caindo nela. */
    static final class Greenhouse implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("p0", "p1", "p2", "p3");
        }

        @Override
        public void render(Frame f) {
            int stage = f.be() instanceof GreenhouseBlockEntity greenhouse ? greenhouse.stage() : -1;
            if (stage >= 0) {
                f.part("p" + Math.min(3, stage));
            }
            if (f.power() <= 0 || f.detail() <= 0) {
                return;
            }
            PoseStack pose = f.pose();
            VertexConsumer out = f.glow();
            Neon.chassis(pose, out, 6, Neon.MAGENTA, Neon.CYAN, Neon.VIOLET, 1);
            Neon.column(pose, out, 4.6F * PX, 1.6F * PX, 7 * PX, 14 * PX, Neon.MAGENTA, 0.05F, 0.28F + 0.06F * f.sin(0.07, 0));
            for (int i = 0; f.detail() == 2 && i < 6; i++) {
                float down = (float) ((f.clock() * 0.012 + i / 6.0) % 1);
                float a = i * 2.4F + f.turn(0.02);
                float q = 1.4F + 3.2F * down;
                Neon.spark(pose, out, Mth.cos(a) * q * PX, (13.6F - 6.4F * down) * PX, Mth.sin(a) * q * PX, 0.2F * PX,
                        i % 2 == 0 ? Neon.WHITE : Neon.CYAN, Mth.sin(down * Mth.PI));
            }
        }
    }

    /** O peso flutua entre as garras, e um aro no chão mostra até onde vai o campo. */
    static final class Zero implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("");
        }

        @Override
        public void render(Frame f) {
            PoseStack pose = f.pose();
            boolean on = f.power() > 0;
            float y = (on ? 1.4F + f.sin(0.08, 0) : -1.2F) * PX;
            pose.pushPose();
            pose.translate(0, y, 0);
            pose.mulPose(new Quaternionf().rotationY(on ? f.turn(2 * Mth.DEG_TO_RAD) : 0));
            f.part("");
            pose.popPose();
            if (!on) {
                return;
            }
            VertexConsumer out = f.glow();
            int radius = f.be() instanceof ZeroGravityBlockEntity field ? field.radius() : 0;
            pose.pushPose();
            pose.translate(0, 0.5F, 0);
            // O campo é grande: de longe continua aparecendo, com menos pontos.
            Neon.ring(pose, out, radius, 0.12F, Neon.VIOLET, 0.55F, f.turn(0.01), 0.35F, Math.max(0, f.detail()));
            int skip = f.detail() == 2 ? 1 : f.detail() == 1 ? 2 : 4;
            for (int i = 0; i < 28; i += skip) {
                // Pontos sobem dentro da esfera, cada um no seu lugar.
                float up = (float) ((f.clock() * 0.004 + i * 0.618) % 1);
                float a = i * 2.4F;
                float q = radius * Mth.sqrt((i + 0.5F) / 28) * 0.95F;
                float half = Mth.sqrt(radius * radius - q * q);
                Neon.spark(pose, out, Mth.cos(a) * q, (up * 2 - 1) * half, Mth.sin(a) * q, 0.05F, i % 2 == 0 ? Neon.CYAN : Neon.MAGENTA, 0.8F * Mth.sin(up * Mth.PI));
            }
            pose.popPose();
            if (f.detail() <= 0) {
                return;
            }
            Neon.chassis(pose, out, 7, Neon.VIOLET, Neon.MAGENTA, Neon.CYAN, 1);
            pose.pushPose();
            pose.translate(0, 11.4F * PX + y, 0);
            Neon.orb(pose, out, 0.5F, Neon.VIOLET, 0.45F);
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationX(20 * Mth.DEG_TO_RAD));
            Neon.ring(pose, out, 6 * PX, 0.8F * PX, Neon.CYAN, 0.9F, f.turn(0.1), 0.6F, f.detail());
            pose.popPose();
            pose.mulPose(new Quaternionf().rotationZ(-24 * Mth.DEG_TO_RAD));
            Neon.ring(pose, out, 6.8F * PX, 0.7F * PX, Neon.MAGENTA, 0.8F, -f.turn(0.08), 0.6F, f.detail());
            pose.popPose();
        }
    }

    /** O feixe vai da base até a plataforma, com anéis de luz subindo. */
    static final class Elevator implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of();
        }

        @Override
        public void render(Frame f) {
            int rise = f.be() instanceof ElevatorBlockEntity elevator ? elevator.rise() : 0;
            if (rise <= 0) {
                return;
            }
            PoseStack pose = f.pose();
            VertexConsumer out = f.glow();
            float breath = 0.26F + 0.05F * f.sin(0.08, 0);
            Neon.column(pose, out, 5 * PX, 5 * PX, 13 * PX, rise, Neon.CYAN, breath, breath);
            Neon.column(pose, out, 1.6F * PX, 1.6F * PX, 13 * PX, rise, Neon.WHITE, 0.4F, 0.4F);
            if (f.detail() <= 0) {
                return;
            }
            Neon.chassis(pose, out, 12, Neon.CYAN, Neon.MAGENTA, Neon.VIOLET, 1);
            for (int i = 0; i < 4; i++) {
                float up = (float) ((f.clock() * 0.02 + i / 4.0) % 1);
                pose.pushPose();
                pose.translate(0, 0.9F + up * 6, 0);
                Neon.ring(pose, out, (6.5F - 1.5F * up) * PX, 0.8F * PX, i % 2 == 0 ? Neon.CYAN : Neon.MAGENTA, 0.9F * (1 - up), f.turn(0.1), 0.4F, f.detail());
                pose.popPose();
            }
        }
    }

    /** Anéis descem para dentro da doca. */
    static final class Dock implements MachineFx {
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
            for (int i = 0; i < 3; i++) {
                float down = (float) ((f.clock() * 0.02 + i / 3.0) % 1);
                pose.pushPose();
                pose.translate(0, 1.05F + (1 - down) * 1.4F, 0);
                Neon.ring(pose, f.glow(), 5.5F * PX, 0.7F * PX, i % 2 == 0 ? Neon.CYAN : Neon.MAGENTA, 0.8F * Mth.sin(down * Mth.PI), f.turn(0.1), 0.4F, f.detail());
                pose.popPose();
            }
        }
    }

    /** O líquido de qualquer mod, no nível em que está. */
    record Tank(GadgetBlock.Kind kind) implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of();
        }

        @Override
        public void render(Frame f) {
            if (f.be() instanceof TankBlockEntity tank && !tank.tank().isEmpty()) {
                FluidStack fluid = tank.tank().getFluid();
                float level = fluid.getAmount() / (float) tank.tank().getCapacity();
                FluidDraw.box(f.pose(), f.buffers(), fluid, 5.8F, 2.6F, 2.7F + 10.7F * level, f.light());
            }
            if (f.detail() <= 0) {
                return;
            }
            switch (kind) {
                case ECLIPSE_TANK -> crown(f, Neon.GOLD, Neon.ORANGE, 1);
                case GALACTIC_TANK -> crown(f, Neon.MAGENTA, Neon.CYAN, 2);
                case SINGULARITY_TANK -> {
                    crown(f, Neon.WHITE, Neon.VIOLET, 3);
                    PoseStack pose = f.pose();
                    pose.pushPose();
                    pose.translate(0, 19.5F * PX, 0);
                    Neon.orb(pose, f.glow(), (2.4F + 0.3F * Mth.sin(f.turn(0.1))) * PX, Neon.VIOLET, 0.9F);
                    Neon.orb(pose, f.glow(), 1.1F * PX, Neon.WHITE, 1);
                    pose.popPose();
                }
                default -> { }
            }
        }

        /** Anéis de luz deitados em cima da tampa, um mais alto que o outro. */
        private static void crown(Frame f, int first, int second, int rings) {
            PoseStack pose = f.pose();
            for (int i = 0; i < rings; i++) {
                pose.pushPose();
                pose.translate(0, (17.2F + i * 1.1F) * PX, 0);
                Neon.ring(pose, f.glow(), (5.6F - i * 1.2F) * PX, 0.8F * PX, i % 2 == 0 ? first : second, 0.9F, f.turn(i % 2 == 0 ? 0.08 : -0.12), 0.6F, f.detail());
                pose.popPose();
            }
        }
    }

    /** A serpentina brilha e o que cai no funil vira pontos de luz. */
    static final class Condenser implements MachineFx {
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
            Neon.chassis(pose, out, 7, Neon.MAGENTA, Neon.CYAN, Neon.VIOLET, 1);
            pose.pushPose();
            pose.translate(0, 10 * PX, 0);
            Neon.ring(pose, out, 5.4F * PX, 0.8F * PX, Neon.MAGENTA, 0.9F, f.turn(0.12), 0.6F, f.detail());
            Neon.orb(pose, out, 0.4F, Neon.MAGENTA, 0.4F);
            pose.popPose();
            for (int i = 0; f.detail() == 2 && i < 6; i++) {
                float in = (float) ((f.clock() * 0.03 + i / 6.0) % 1);
                float a = i * 2.4F + f.turn(0.1);
                float q = 5 - 4 * in;
                Neon.spark(pose, out, Mth.cos(a) * q * PX, (19 - 4 * in) * PX, Mth.sin(a) * q * PX, 0.25F * PX,
                        i % 2 == 0 ? Neon.WHITE : Neon.CYAN, Mth.sin(in * Mth.PI));
            }
        }
    }

    /** A turbina gira em cima do plasma. */
    static final class PlasmaGenerator implements MachineFx {
        @Override
        public List<String> parts() {
            return List.of("");
        }

        @Override
        public void render(Frame f) {
            PoseStack pose = f.pose();
            boolean on = f.power() > 0;
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotationY(on ? f.turn(14 * Mth.DEG_TO_RAD) : 15 * Mth.DEG_TO_RAD));
            f.part("");
            pose.popPose();
            if (!on || f.detail() <= 0) {
                return;
            }
            VertexConsumer out = f.glow();
            Neon.chassis(pose, out, 8, Neon.ORANGE, Neon.MAGENTA, Neon.GOLD, 1);
            pose.pushPose();
            pose.translate(0, 10.8F * PX, 0);
            Neon.orb(pose, out, 0.5F, Neon.ORANGE, 0.5F + 0.12F * f.sin(0.4, 0));
            pose.translate(0, 3.9F * PX, 0);
            Neon.ring(pose, out, 6.2F * PX, 0.7F * PX, Neon.GOLD, 0.9F, -f.turn(0.25), 0.4F, f.detail());
            pose.popPose();
        }
    }
}

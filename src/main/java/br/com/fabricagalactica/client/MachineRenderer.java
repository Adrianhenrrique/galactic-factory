package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.MachineBlock;
import br.com.fabricagalactica.block.MachineTier;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.block.entity.MachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Entrega cada máquina à sua classe de movimento e luz. */
public class MachineRenderer implements BlockEntityRenderer<MachineBlockEntity> {
    static final Map<MachineType, MachineFx> FX = new EnumMap<>(Map.of(
            MachineType.STAR_COLLECTOR, new StarCollectorFx(),
            MachineType.METEOR_CRUSHER, new MeteorCrusherFx(),
            MachineType.PLASMA_FURNACE, new PlasmaFurnaceFx(),
            MachineType.GRAVITY_PRESS, new GravityPressFx(),
            MachineType.ORBITAL_ASSEMBLER, new OrbitalAssemblerFx(),
            MachineType.SINGULARITY_FORGE, new SingularityForgeFx()));

    public MachineRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(MachineBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        MachineType machine = be.machine();
        boolean lit = be.getBlockState().getValue(MachineBlock.LIT);
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(MachineBlock.FACING).toYRot()));
        MachineTier tier = be.tier();
        MachineFx.Frame frame = new MachineFx.Frame(be, machine.getSerializedName(), tier.modelSuffix(lit), be.animation().power(partialTick),
                be.animation().clock(partialTick), partialTick, Neon.detail(be.getBlockPos()), pose, buffers, light, overlay);
        Neon.tier = tier;
        FX.get(machine).render(frame);
        Neon.tier = MachineTier.BASIC;
        TierFx.render(frame, tier, be.flash(partialTick));
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(MachineBlockEntity be) {
        return FX.get(be.machine()).far();
    }

    @Override
    public AABB getRenderBoundingBox(MachineBlockEntity be) {
        return FX.get(be.machine()).far() ? AABB.INFINITE : new AABB(be.getBlockPos()).inflate(1);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}

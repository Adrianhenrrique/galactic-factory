package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.entity.NetworkNodeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Entrega cada aparelho da rede de armazenamento ao seu desenho. */
public class DeviceRenderer<T extends NetworkNodeBlockEntity> implements BlockEntityRenderer<T> {
    static final Map<DeviceBlock.Kind, MachineFx> FX = new EnumMap<>(Map.of(
            DeviceBlock.Kind.ARCHIVE, new DeviceFx.Archive(),
            DeviceBlock.Kind.TERMINAL, new DeviceFx.Terminal(Neon.CYAN, Neon.MAGENTA),
            DeviceBlock.Kind.CRAFTING_TERMINAL, new DeviceFx.Terminal(Neon.GOLD, Neon.CYAN),
            DeviceBlock.Kind.ENGRAVER, new DeviceFx.Engraver(),
            DeviceBlock.Kind.WEAVER, new DeviceFx.Weaver(),
            DeviceBlock.Kind.LINK, new DeviceFx.Link(),
            DeviceBlock.Kind.ANTENNA, new DeviceFx.Antenna(),
            DeviceBlock.Kind.IMPORTER, new DeviceFx.Port(true),
            DeviceBlock.Kind.EXPORTER, new DeviceFx.Port(false)));

    public DeviceRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (be.getLevel() == null || !(state.getBlock() instanceof DeviceBlock device)) {
            return;
        }
        boolean lit = state.getValue(DeviceBlock.LIT);
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(DeviceBlock.FACING).toYRot()));
        // O relógio volta a zero a cada 72000 ticks, uma hora de jogo.
        FX.get(device.kind()).render(new MachineFx.Frame(be, device.kind().getSerializedName(), lit ? "_on" : "", lit ? 1 : 0,
                be.getLevel().getGameTime() % 72_000 + partialTick, partialTick, Neon.detail(be.getBlockPos()), pose, buffers, light, overlay));
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(T be) {
        return new AABB(be.getBlockPos()).inflate(0.5);
    }
}

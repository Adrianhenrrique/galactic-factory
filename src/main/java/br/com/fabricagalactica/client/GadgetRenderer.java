package br.com.fabricagalactica.client;

import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.entity.ElevatorBlockEntity;
import br.com.fabricagalactica.block.entity.GadgetBlockEntity;
import br.com.fabricagalactica.block.entity.ZeroGravityBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Entrega cada aparelho ao seu desenho. */
public class GadgetRenderer<T extends GadgetBlockEntity> implements BlockEntityRenderer<T> {
    private static final int BEAM_DISTANCE = 192;
    static final Map<GadgetBlock.Kind, MachineFx> FX = new EnumMap<>(Map.of(
            GadgetBlock.Kind.TELESCOPE, new GadgetFx.Telescope(),
            GadgetBlock.Kind.ACCELERATOR, new GadgetFx.Accelerator(),
            GadgetBlock.Kind.GREENHOUSE, new GadgetFx.Greenhouse(),
            GadgetBlock.Kind.ZERO_GRAVITY, new GadgetFx.Zero(),
            GadgetBlock.Kind.ELEVATOR, new GadgetFx.Elevator(),
            GadgetBlock.Kind.DOCK, new GadgetFx.Dock(),
            GadgetBlock.Kind.CONDENSER, new GadgetFx.Condenser(),
            GadgetBlock.Kind.PLASMA_GENERATOR, new GadgetFx.PlasmaGenerator()));

    static {
        GadgetBlock.Kind.tanks().forEach(kind -> FX.put(kind, new GadgetFx.Tank(kind)));
    }

    public GadgetRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (be.getLevel() == null || !(state.getBlock() instanceof GadgetBlock gadget)) {
            return;
        }
        boolean lit = state.getValue(GadgetBlock.LIT);
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(GadgetBlock.FACING).toYRot()));
        FX.get(gadget.kind()).render(new MachineFx.Frame(be, gadget.kind().getSerializedName(), lit ? "_on" : "", lit ? 1 : 0,
                be.getLevel().getGameTime() % 72_000 + partialTick, partialTick, Neon.detail(be.getBlockPos()), pose, buffers, light, overlay));
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(T be) {
        AABB box = new AABB(be.getBlockPos()).inflate(1);
        return switch (be) {
            case ElevatorBlockEntity elevator -> box.expandTowards(0, elevator.rise(), 0);
            case ZeroGravityBlockEntity field -> box.inflate(field.radius());
            default -> box;
        };
    }

    /** O feixe do Elevador se vê de longe. */
    @Override
    public boolean shouldRender(T be, Vec3 camera) {
        return be instanceof ElevatorBlockEntity elevator && elevator.rise() > 0
                ? camera.multiply(1, 0, 1).closerThan(Vec3.atCenterOf(be.getBlockPos()).multiply(1, 0, 1), BEAM_DISTANCE)
                : BlockEntityRenderer.super.shouldRender(be, camera);
    }

    @Override
    public boolean shouldRenderOffScreen(T be) {
        return be instanceof ElevatorBlockEntity elevator && elevator.rise() > 0;
    }
}

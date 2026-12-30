package br.com.fabricagalactica.client.guardian;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.entity.StarGuardian;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

class GuardianRenderer extends MobRenderer<StarGuardian, GuardianModel> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "star_guardian"), "main");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/entity/star_guardian.png");
    /** O mesmo jeito dos olhos do Enderman, que os shaders já conhecem. */
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/entity/star_guardian_glow.png"));

    GuardianRenderer(EntityRendererProvider.Context context) {
        super(context, new GuardianModel(context.bakeLayer(LAYER)), 0.9F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, StarGuardian guardian, float walk, float walkSpeed, float partialTick,
                               float age, float headYaw, float headPitch) {
                if (!guardian.isInvisible()) {
                    GuardianAura.body(guardian, getParentModel(), getParentModel().dying, age, partialTick, pose, Glow.light(buffers));
                }
            }
        });
    }

    /** Quanto do clarão do último golpe levado ainda aparece. */
    private float flash;

    /** Sem o vermelho do jogo, que apagaria as cores dele: um golpe acende, e a queda é feita de luz. */
    @Override
    public void render(StarGuardian guardian, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        int hurt = guardian.hurtTime;
        int death = guardian.deathTime;
        model.dying = death > 0 ? Math.min(1, (death + partialTick) / StarGuardian.DYING) : 0;
        flash = hurt > 0 ? Mth.clamp((hurt - partialTick) / 10, 0, 1) * 0.3F : 0;
        guardian.hurtTime = 0;
        guardian.deathTime = 0;
        super.render(guardian, yaw, partialTick, pose, buffers, light);
        guardian.hurtTime = hurt;
        guardian.deathTime = death;
        GuardianAura.world(guardian, model.dying, guardian.tickCount + partialTick, partialTick, pose, Glow.light(buffers));
    }

    @Override
    protected float getWhiteOverlayProgress(StarGuardian guardian, float partialTick) {
        return Math.max(flash, model.dying * 0.35F);
    }

    /** O raio e os círculos passam bem do corpo. */
    @Override
    public boolean shouldRender(StarGuardian guardian, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(guardian.getBoundingBox().inflate(guardian.attack() == StarGuardian.BEAM ? 26 : 8));
    }

    @Override
    public ResourceLocation getTextureLocation(StarGuardian guardian) {
        return TEXTURE;
    }

    /** Não tomba ao morrer: as peças se soltam. */
    @Override
    protected float getFlipDegrees(StarGuardian guardian) {
        return 0;
    }

    /** O ouro dele se ilumina com os próprios cristais. */
    @Override
    protected int getBlockLightLevel(StarGuardian guardian, BlockPos pos) {
        return Math.max(11, super.getBlockLightLevel(guardian, pos));
    }
}

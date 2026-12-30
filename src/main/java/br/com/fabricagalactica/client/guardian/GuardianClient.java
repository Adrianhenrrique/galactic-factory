package br.com.fabricagalactica.client.guardian;

import br.com.fabricagalactica.client.Glow;
import br.com.fabricagalactica.entity.StarGuardian;
import br.com.fabricagalactica.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class GuardianClient {
    private static final double NEAR = 22;
    /** Quanto a tela treme agora, de 0 a 1. */
    private static float shake;
    private static float shakeBefore;

    private GuardianClient() {}

    public static void register(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(GuardianRenderer.LAYER, GuardianCubes::create);
            event.registerLayerDefinition(ShardRenderer.LAYER, ShardRenderer::create);
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(ModEntities.STAR_GUARDIAN.get(), GuardianRenderer::new);
            event.registerEntityRenderer(ModEntities.CRYSTAL_SHARD.get(), ShardRenderer::new);
            event.registerEntityRenderer(ModEntities.FALLING_STAR.get(), StarRenderer::new);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick());
        NeoForge.EVENT_BUS.addListener(GuardianClient::camera);
    }

    private static void tick() {
        shakeBefore = shake;
        shake *= 0.82F;
        Minecraft game = Minecraft.getInstance();
        if (game.level == null || game.player == null || game.isPaused()) {
            return;
        }
        for (Entity entity : game.level.entitiesForRendering()) {
            if (entity instanceof StarGuardian guardian && guardian.closerThan(game.player, NEAR)) {
                float near = 1 - (float) (guardian.distanceTo(game.player) / NEAR);
                shake = Math.max(shake, near * strength(guardian, (int) guardian.attackAge(0)));
            }
        }
    }

    private static float strength(StarGuardian guardian, int time) {
        if (guardian.deathTime == StarGuardian.DYING - 2) {
            return 1;
        }
        return switch (guardian.attack()) {
            case StarGuardian.PUNCH_LEFT, StarGuardian.PUNCH_RIGHT -> time == StarGuardian.PUNCH_HIT ? 0.35F : 0;
            case StarGuardian.PULSE -> time == StarGuardian.PULSE_HIT ? 1 : 0;
            case StarGuardian.BEAM -> time >= StarGuardian.BEAM_FIRE && time < StarGuardian.BEAM_END ? 0.3F : 0;
            case StarGuardian.RAGE -> time == StarGuardian.RAGE_BURST ? 1 : 0;
            default -> 0;
        };
    }

    /** Segue a opção de efeitos de distorção do jogo. */
    private static void camera(ViewportEvent.ComputeCameraAngles event) {
        float now = Mth.lerp((float) event.getPartialTick(), shakeBefore, shake) * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (now < 0.01F || Glow.still()) {
            return;
        }
        double time = (System.nanoTime() / 1_000_000) % 100_000 / 1000.0;
        event.setPitch(event.getPitch() + now * 1.3F * (float) Math.sin(time * 71));
        event.setYaw(event.getYaw() + now * 1.1F * (float) Math.sin(time * 83 + 1));
        event.setRoll(event.getRoll() + now * 1.6F * (float) Math.sin(time * 59 + 2));
    }
}

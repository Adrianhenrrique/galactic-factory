package br.com.fabricagalactica.client;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ParticleGroup;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Grão de luz em pixel art que sai do item na mão. Nunca é transparente: some trocando de desenho, até virar um ponto. */
final class PixelParticle extends TextureSheetParticle {
    enum Flow { CRUMBLE, RISE, GLINT, SPREAD, BLINK, PULSE, ORBIT, SUCK, STREAK, DRIFT, METEOR }

    private static SpriteSet sprites;
    private static ParticleGroup group = new ParticleGroup(0);

    private final ParticleGroup counted;

    private final Supplier<Vec3> anchor;
    private final Flow flow;
    private final float turn;
    private final float scale;
    private final boolean strong;
    private final Vec3 side;
    private final Vec3 up;

    private PixelParticle(ClientLevel level, Supplier<Vec3> anchor, Vec3 start, Flow flow, int color, boolean strong, float turn, float scale) {
        super(level, start.x, start.y, start.z);
        this.anchor = anchor;
        counted = group();
        this.flow = flow;
        this.turn = turn * Mth.TWO_PI;
        this.scale = scale;
        this.strong = strong;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        side = new Vec3(camera.getLeftVector()).scale(-1);
        up = new Vec3(camera.getUpVector());
        rCol = (color >> 16 & 255) / 255F;
        gCol = (color >> 8 & 255) / 255F;
        bCol = (color & 255) / 255F;
        hasPhysics = false;
        friction = 1;
        quadSize = (strong ? 0.022F : 0.016F) * scale;
        lifetime = switch (flow) {
            case GLINT, BLINK -> 9;
            case STREAK, PULSE, SPREAD -> 11;
            case SUCK, METEOR -> 14;
            default -> 24;
        };
        Vec3 first = path(0);
        setPos(first.x, first.y, first.z);
        xo = x;
        yo = y;
        zo = z;
        setSpriteFromAge(sprites);
    }

    /** Quem conta os grãos vivos e respeita o limite é o próprio jogo. */
    private static ParticleGroup group() {
        int limit = ClientConfig.MAX_PARTICLES.get();
        if (group.getLimit() != limit) {
            group = new ParticleGroup(limit);
        }
        return group;
    }

    @Override
    public Optional<ParticleGroup> getParticleGroup() {
        return Optional.of(counted);
    }

    static PixelParticle create(ClientLevel level, Supplier<Vec3> anchor, Flow flow, int color, boolean strong, float turn, float scale) {
        return sprites == null ? null : new PixelParticle(level, anchor, anchor.get(), flow, color, strong, turn, scale);
    }

    /** O jogo entrega os desenhos aqui ao carregar. Pelo comando /particle sai um grão que sobe. */
    static ParticleProvider<SimpleParticleType> provider(SpriteSet set) {
        sprites = set;
        return (type, level, x, y, z, dx, dy, dz) -> new PixelParticle(level, () -> new Vec3(x, y, z), new Vec3(x, y, z), Flow.RISE, 0xA45DF2, true, level.random.nextFloat(), 3);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        Vec3 next = path(age / (float) lifetime);
        setPos(next.x, next.y, next.z);
        setSpriteFromAge(sprites);
    }

    /** O grão acompanha a mão: a posição é sempre contada a partir do item. */
    private Vec3 path(float life) {
        float reach = strong ? 0.34F : 0.2F;
        double cos = Mth.cos(turn);
        double sin = Mth.sin(turn);
        double across;
        double high;
        switch (flow) {
            case CRUMBLE -> {
                across = cos * reach * (0.5 + life * 0.6);
                high = sin * 0.08 + (strong ? 0.25 * life : 0) - 0.42 * life * life;
            }
            case RISE -> {
                across = cos * reach * 0.6 + Mth.sin(life * 7 + turn) * 0.03;
                high = sin * 0.05 + reach * 1.7 * life;
            }
            case GLINT -> {
                across = cos * reach * (strong ? 0.5 + life : 0.7);
                high = sin * reach * (strong ? 0.5 + life : 0.7);
            }
            case SPREAD -> {
                across = cos * reach * (0.3 + life);
                high = sin * reach * (0.3 + life);
            }
            // Anda em degraus, como corrente em trilha de circuito.
            case BLINK -> {
                float step = Mth.floor(life * 4) / 4F;
                across = Math.signum(cos) * reach * (Math.abs(cos) > 0.7 ? 0.4 + step : 0.5);
                high = Math.signum(sin) * reach * (Math.abs(cos) > 0.7 ? 0.5 : 0.4 + step);
            }
            case PULSE -> {
                across = cos * reach * (strong ? 0.2 + 1.3 * life : 0.6 + 0.5 * life);
                high = sin * reach * (strong ? 0.2 + 1.3 * life : 0.6 + 0.5 * life);
            }
            case ORBIT -> {
                float angle = turn + life * 7;
                across = Mth.cos(angle) * reach * (strong ? 0.7 + life * 0.6 : 0.95);
                high = Mth.sin(angle) * reach * 0.4 + Mth.cos(angle) * 0.06;
            }
            case SUCK -> {
                float angle = turn + life * life * 5;
                float radius = reach * 1.5F * (1 - life * life);
                across = Mth.cos(angle) * radius;
                high = Mth.sin(angle) * radius;
            }
            case STREAK -> {
                across = (life - 0.5) * reach * 3 * Math.signum(cos);
                high = sin * reach * 0.8;
            }
            case DRIFT -> {
                across = cos * reach * 0.7 + Mth.sin(life * 8 + turn) * 0.06;
                high = 0.12 - 0.36 * life + (strong ? 0.12 : 0);
            }
            case METEOR -> {
                across = reach * (1.2 - life * 2) + cos * 0.12;
                high = reach * (1.5 - life * 2.4) + sin * 0.06;
            }
            default -> throw new IllegalStateException();
        }
        return anchor.get().add(side.scale(across * scale)).add(up.scale(high * scale));
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}

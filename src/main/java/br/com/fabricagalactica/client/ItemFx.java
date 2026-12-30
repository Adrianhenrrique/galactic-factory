package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.registry.ModFluids;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Os quatro estados visuais dos itens: parado, mouse em cima, equipado e em uso. A arte de cada estado é um modelo em
 * models/item/fx, e o jogo escolhe pelo número devolvido em {@link #state}. Aqui também nascem as partículas da mão.
 */
public final class ItemFx {
    // Os mesmos números estão nos "overrides" dos modelos.
    private static final float IDLE = 0;
    private static final float HOVER = 0.11F;
    private static final float EQUIPPED = 0.21F;
    private static final float USE = 0.31F;
    private static final float USE_STEP = 0.05F;
    private static final float STILL = 0.95F;

    private static final int USE_FRAMES = 6;
    private static final int USE_TICKS = USE_FRAMES * 2;
    /** Além daqui a partícula de outro jogador nem aparece direito. */
    private static final double VIEW_DISTANCE = 24;

    /** Jogador tantos blocos atrás da câmera não solta partículas. */
    private static final double BEHIND = 3;

    /** Movimento, cores, um grão a cada tantos ticks, e quantos saem ao usar. */
    private record Style(PixelParticle.Flow flow, int every, int burst, int... colors) {}

    private static final Map<Item, Style> STYLES = new IdentityHashMap<>();

    private static int ticks;
    /** Item embaixo do mouse no último quadro. */
    private static ItemStack hovered = ItemStack.EMPTY;
    private static boolean hoveredKind;
    private static InteractionHand usedHand = InteractionHand.MAIN_HAND;
    private static Item usedItem;
    private static int usedAt = -USE_TICKS;

    private ItemFx() {}

    static void register() {
        style(ModRegistry.RAW_STARDUST, PixelParticle.Flow.CRUMBLE, 9, 10, 0x71608B, 0x9A88B0, 0x4FE3E6);
        style(ModRegistry.STARDUST, PixelParticle.Flow.RISE, 4, 14, 0xA45DF2, 0xCF98FF, 0xF26FDC);
        style(ModRegistry.STELLAR_INGOT, PixelParticle.Flow.GLINT, 8, 8, 0xA4FBF2, 0x4FE3E6);
        style(ModRegistry.STELLAR_PLATE, PixelParticle.Flow.SPREAD, 10, 10, 0x4FE3E6, 0xF0BD4E);
        style(ModRegistry.NEBULA_CIRCUIT, PixelParticle.Flow.BLINK, 7, 12, 0xF26FDC, 0x4FE3E6);
        style(ModRegistry.STELLAR_CORE, PixelParticle.Flow.PULSE, 20, 18, 0x4FE3E6, 0xF0FFFB);
        style(ModRegistry.GALACTIC_CORE, PixelParticle.Flow.ORBIT, 8, 14, 0xF0BD4E, 0xF26FDC, 0x4FE3E6);
        style(ModRegistry.DARK_MATTER, PixelParticle.Flow.SUCK, 4, 18, 0xA45DF2, 0xF26FDC, 0x7D3BD0);
        style(ModRegistry.COSMIC_ALLOY, PixelParticle.Flow.GLINT, 7, 12, 0xF26FDC, 0xCF98FF);
        style(ModRegistry.SPEED_UPGRADE, PixelParticle.Flow.STREAK, 6, 14, 0x4FE3E6, 0xF0FFFB);
        style(ModRegistry.EFFICIENCY_UPGRADE, PixelParticle.Flow.DRIFT, 11, 9, 0xFFE08A, 0xCF9130);
        style(ModRegistry.MEMORY_CRYSTAL_1, PixelParticle.Flow.RISE, 8, 12, 0x4FE3E6, 0xA4FBF2);
        style(ModRegistry.MEMORY_CRYSTAL_2, PixelParticle.Flow.RISE, 7, 14, 0xA45DF2, 0xCF98FF);
        style(ModRegistry.MEMORY_CRYSTAL_3, PixelParticle.Flow.RISE, 6, 16, 0xF26FDC, 0xFFABEE);
        style(ModRegistry.ENTANGLED_STAR, PixelParticle.Flow.ORBIT, 6, 18, 0x4FE3E6, 0xF26FDC, 0xF0BD4E);
        style(ModRegistry.STAR_CONTROLLER, PixelParticle.Flow.PULSE, 14, 12, 0xF26FDC, 0x4FE3E6, 0xF0BD4E);
        style(ModRegistry.BLANK_PATTERN, PixelParticle.Flow.GLINT, 12, 8, 0x7D3BD0, 0xCF98FF);
        style(ModRegistry.STAR_PATTERN, PixelParticle.Flow.BLINK, 8, 12, 0x4FE3E6, 0xF26FDC, 0xF0BD4E);
        style(ModRegistry.STAR_CRYSTAL, PixelParticle.Flow.RISE, 8, 12, 0x4FE3E6, 0xFFABEE);
        style(ModRegistry.SOLAR_EMBER, PixelParticle.Flow.RISE, 6, 14, 0xFFAB24, 0xFFD566, 0xF0700F);
        style(ModRegistry.VOID_SHARD, PixelParticle.Flow.SUCK, 6, 14, 0xA45DF2, 0xF26FDC, 0x7D3BD0);
        style(ModRegistry.ECLIPSE_INGOT, PixelParticle.Flow.ORBIT, 8, 14, 0xFFAB24, 0xA45DF2);
        style(ModRegistry.ECLIPSE_PICKAXE, PixelParticle.Flow.SPREAD, 10, 14, 0xFFAB24, 0xA45DF2, 0xFFD566);
        style(ModRegistry.ECLIPSE_SWORD, PixelParticle.Flow.STREAK, 9, 16, 0xFFAB24, 0xF26FDC, 0xFFD566);
        style(ModRegistry.STAR_SEED, PixelParticle.Flow.DRIFT, 10, 12, 0xF26FDC, 0xF0BD4E);
        style(ModFluids.PLASMA.bucket, PixelParticle.Flow.RISE, 7, 12, 0xFFAB24, 0xFFD566);
        style(ModFluids.NEBULA.bucket, PixelParticle.Flow.DRIFT, 8, 14, 0xF26FDC, 0x4FE3E6);
        style(ModRegistry.STELLAR_KIT, PixelParticle.Flow.RISE, 6, 16, 0x4FE3E6, 0xA4FBF2, 0xF0BD4E);
        style(ModRegistry.GALACTIC_KIT, PixelParticle.Flow.ORBIT, 6, 18, 0xF26FDC, 0xF0BD4E, 0x4FE3E6);
        style(ModRegistry.STELLAR_WRENCH, PixelParticle.Flow.ORBIT, 11, 10, 0x4FE3E6, 0xF26FDC, 0xFFE08A);
        style(ModRegistry.STELLAR_HAMMER, PixelParticle.Flow.SPREAD, 9, 16, 0xF26FDC, 0xFFABEE, 0x4FE3E6);
        style(ModRegistry.METEOR_CALLER, PixelParticle.Flow.METEOR, 12, 14, 0xFFE08A, 0xF26FDC, 0xF0BD4E);
        style(ModRegistry.GRAVITY_MAGNET, PixelParticle.Flow.SUCK, 6, 14, 0x4FE3E6, 0xF26FDC);
        style(ModRegistry.GUIDE_BOOK, PixelParticle.Flow.RISE, 9, 12, 0xFFE08A, 0xF26FDC, 0x4FE3E6);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "fx");
        STYLES.keySet().forEach(item -> {
            ItemSprites.Usage usage = ItemSprites.usage(BuiltInRegistries.ITEM.getKey(item).getPath());
            ItemProperties.register(item, id, (stack, level, holder, seed) -> {
                float state = state(stack, holder);
                // O jogo pergunta sempre que vai desenhar o item. Na versão parada não há o que animar.
                if (state != STILL) {
                    usage.seen();
                }
                return state;
            });
        });
    }

    private static void style(ItemLike item, PixelParticle.Flow flow, int every, int burst, int... colors) {
        STYLES.put(item.asItem(), new Style(flow, every, burst, colors));
    }

    private static float state(ItemStack stack, LivingEntity holder) {
        if (ClientConfig.REDUCE_MOTION.get()) {
            return STILL;
        }
        // Compara o próprio objeto: dois itens iguais em slots diferentes não reagem juntos.
        boolean main = holder != null && holder.getMainHandItem() == stack;
        boolean equipped = main || holder != null && holder.getOffhandItem() == stack;
        if (equipped) {
            int frame = useFrame(holder, stack, main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            if (frame >= 0) {
                return USE + frame * USE_STEP;
            }
        }
        if (stack == hovered || hoveredKind && ItemStack.isSameItem(stack, hovered)) {
            return HOVER;
        }
        return equipped ? EQUIPPED : IDLE;
    }

    /** Quadro da ativação, ou -1. O próprio jogador começa no clique; dos outros só se vê o braço. */
    private static int useFrame(LivingEntity holder, ItemStack stack, InteractionHand hand) {
        if (holder == Minecraft.getInstance().player) {
            int elapsed = ticks - usedAt;
            return elapsed < USE_TICKS && hand == usedHand && stack.is(usedItem) ? elapsed / 2 : -1;
        }
        return holder.swinging && holder.swingingArm == hand ? Math.min(USE_FRAMES - 1, Math.max(0, holder.swingTime)) : -1;
    }

    /** Telas sem slots, como o livro, avisam aqui o que está embaixo do mouse. */
    public static void hover(ItemStack stack) {
        hovered = stack;
        hoveredKind = true;
    }

    static void screenDrawn(ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen) {
            Slot slot = screen.getSlotUnderMouse();
            hovered = slot == null ? ItemStack.EMPTY : slot.getItem();
            hoveredKind = false;
        }
    }

    static void clicked(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack() || event.isUseItem()) {
            use(event.isAttack() ? InteractionHand.MAIN_HAND : event.getHand());
        }
    }

    private static void use(InteractionHand hand) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStack stack = minecraft.player.getItemInHand(hand);
        Style style = STYLES.get(stack.getItem());
        // Botão segurado: espera a ativação terminar antes de repetir.
        if (style == null || ticks - usedAt < USE_TICKS) {
            return;
        }
        usedAt = ticks;
        usedHand = hand;
        usedItem = stack.getItem();
        burst(minecraft, minecraft.player, hand, style);
    }

    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen == null || minecraft.level == null) {
            hovered = ItemStack.EMPTY;
        }
        if (minecraft.level == null || minecraft.isPaused()) {
            return;
        }
        ticks++;
        // Minerando sem soltar o botão, a ferramenta continua reagindo.
        if (minecraft.player != null && minecraft.player.swinging) {
            use(minecraft.player.swingingArm);
        }
        int limit = limit(minecraft);
        if (limit == 0) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        Vec3 look = new Vec3(minecraft.gameRenderer.getMainCamera().getLookVector());
        for (AbstractClientPlayer player : minecraft.level.players()) {
            if (player.isInvisible() || player.isSpectator() || player.distanceToSqr(camera) > VIEW_DISTANCE * VIEW_DISTANCE
                    || player != minecraft.player && player.getEyePosition().subtract(camera).dot(look) < -BEHIND) {
                continue;
            }
            for (InteractionHand hand : InteractionHand.values()) {
                Style style = STYLES.get(player.getItemInHand(hand).getItem());
                if (style != null && (ticks + player.getId() * 3) % (style.every() * limit) == 0) {
                    spawn(minecraft, player, hand, style, false, 0);
                }
                if (style != null && player != minecraft.player && player.swinging && player.swingTime == 1 && player.swingingArm == hand) {
                    burst(minecraft, player, hand, style);
                }
            }
        }
    }

    /** 0 desliga, 1 tudo, 2 metade. Segue a opção de partículas do jogo e a de menos movimento. */
    private static int limit(Minecraft minecraft) {
        ParticleStatus status = minecraft.options.particles().get();
        return ClientConfig.REDUCE_MOTION.get() || status == ParticleStatus.MINIMAL ? 0 : status == ParticleStatus.DECREASED ? 2 : 1;
    }

    private static void burst(Minecraft minecraft, AbstractClientPlayer player, InteractionHand hand, Style style) {
        int limit = limit(minecraft);
        for (int i = 0; limit > 0 && i < style.burst() / limit; i++) {
            spawn(minecraft, player, hand, style, true, i / (float) style.burst() * limit);
        }
    }

    private static void spawn(Minecraft minecraft, AbstractClientPlayer player, InteractionHand hand, Style style, boolean strong, float turn) {
        RandomSource random = minecraft.level.random;
        int color = style.colors()[random.nextInt(style.colors().length)];
        PixelParticle particle = PixelParticle.create(minecraft.level, () -> anchor(player, hand), style.flow(), color, strong,
                strong ? turn : random.nextFloat(), firstPerson(player) ? 1.3F : 1.9F);
        if (particle != null) {
            minecraft.particleEngine.add(particle);
        }
    }

    private static boolean firstPerson(AbstractClientPlayer player) {
        Minecraft minecraft = Minecraft.getInstance();
        return player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
    }

    /** Onde o item está no mundo: perto da câmera em primeira pessoa, na mão do boneco nos outros casos. */
    private static Vec3 anchor(AbstractClientPlayer player, InteractionHand hand) {
        boolean right = player.getMainArm() == HumanoidArm.RIGHT == (hand == InteractionHand.MAIN_HAND);
        double side = right ? 1 : -1;
        if (firstPerson(player)) {
            Vec3 look = player.getViewVector(1);
            Vec3 up = player.getUpVector(1);
            return player.getEyePosition().add(look.scale(0.85)).add(look.cross(up).scale(0.73 * side)).add(up.scale(-0.19));
        }
        Vec3 front = Vec3.directionFromRotation(0, player.yBodyRot);
        return player.position().add(front.scale(0.5)).add(new Vec3(-front.z, 0, front.x).scale(0.38 * side))
                .add(0, player.getBbHeight() * 0.52, 0);
    }
}

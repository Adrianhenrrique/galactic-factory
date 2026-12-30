package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.Util;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteTicker;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;

/**
 * Texturas do mod cuja animação descansa enquanto o item ou o bloco não aparece em lugar nenhum. O jogo manda para a placa de vídeo
 * o quadro novo de toda textura animada, vista ou não. As camadas de um item andam e param juntas, para nunca perderem o compasso.
 * Entra pelo atlas em assets/minecraft/atlases/blocks.json.
 */
final class ItemSprites implements SpriteSource {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "item_animation");
    private static final MapCodec<ItemSprites> CODEC = MapCodec.unit(new ItemSprites());
    static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);

    private static final String FOLDER = "textures/item";
    private static final String BLOCKS = "textures/block";
    /** Folga bem maior que um quadro, para a animação não engasgar com o jogo lento. */
    private static final long LINGER = 1_000;

    private static final Map<String, Usage> USAGES = new ConcurrentHashMap<>();

    /** Quando um item foi desenhado pela última vez. */
    static final class Usage {
        private volatile long seen = -LINGER;
        private int turn;
        private boolean awake;

        void seen() {
            seen = Util.getMillis();
        }

        /** A primeira camada de cada volta decide por todas as outras. */
        private boolean awake(int turn) {
            if (turn != this.turn) {
                this.turn = turn;
                awake = !ClientConfig.SPEC.isLoaded() || !ClientConfig.PAUSE_HIDDEN.get() || Util.getMillis() - seen < LINGER;
            }
            return awake;
        }
    }

    static Usage usage(String item) {
        return USAGES.computeIfAbsent(item, name -> new Usage());
    }

    @Override
    public void run(ResourceManager resources, Output output) {
        resources.listResources(FOLDER, file -> file.getNamespace().equals(FabricaGalactica.ID) && file.getPath().endsWith(".png")).forEach((file, resource) -> {
            ResourceLocation id = TEXTURE_ID_CONVERTER.fileToId(file);
            Usage usage = usage(item(id.getPath()));
            output.add(id, loader -> loader.loadSprite(id, resource, (name, size, image, metadata) -> new Resting(name, size, image, metadata, usage)));
        });
        resources.listResources(BLOCKS, file -> file.getNamespace().equals(FabricaGalactica.ID) && file.getPath().endsWith(".png")).forEach((file, resource) -> {
            if (!animated(resource)) {
                return;
            }
            ResourceLocation id = TEXTURE_ID_CONVERTER.fileToId(file);
            Usage usage = BlockSprites.usage(id.getPath().substring(id.getPath().lastIndexOf('/') + 1));
            output.add(id, loader -> loader.loadSprite(id, resource, (name, size, image, metadata) -> new Resting(name, size, image, metadata, usage)));
        });
    }

    private static boolean animated(Resource resource) {
        try {
            return resource.metadata().getSection(AnimationMetadataSection.SERIALIZER).isPresent();
        } catch (IOException e) {
            return false;
        }
    }

    /** "item/stardust" e "item/fx/stardust_hover" são do mesmo item. */
    private static String item(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        return path.contains("/fx/") ? name.substring(0, name.lastIndexOf('_')) : name;
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }

    private static final class Resting extends SpriteContents {
        private final Usage usage;

        Resting(ResourceLocation name, FrameSize size, NativeImage image, ResourceMetadata metadata, Usage usage) {
            super(name, size, image, metadata);
            this.usage = usage;
        }

        @Override
        public SpriteTicker createTicker() {
            SpriteTicker ticker = super.createTicker();
            if (ticker == null) {
                return null;
            }
            // Atlas novo: todas as camadas recomeçam a contagem.
            usage.turn = 0;
            return new SpriteTicker() {
                private int turn;

                @Override
                public void tickAndUpload(int x, int y) {
                    if (usage.awake(++turn)) {
                        ticker.tickAndUpload(x, y);
                    }
                }

                @Override
                public void close() {
                    ticker.close();
                }
            };
        }
    }
}

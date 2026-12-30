package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.registry.ModFluids;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Diz quais texturas animadas de bloco podem descansar: as de blocos que não estão por perto nem na mão. A procura olha a lista de
 * tipos de cada pedaço do mundo, que o jogo já tem pronta, e não bloco por bloco.
 */
final class BlockSprites {
    /** Chunks para cada lado do jogador. */
    private static final int RADIUS = 5;
    private static final int SIDE = RADIUS * 2 + 1;
    /** Uma volta inteira a cada tantos ticks, bem menos que a folga de {@link ItemSprites}. */
    private static final int ROUND = 10;

    /** Texturas que não começam com o nome do bloco delas. */
    private static final Map<String, String> OWNERS = Map.of(
            "meteor_on", "meteorite",
            "star_surface", "star_chamber",
            "chamber_violet", "star_chamber",
            "cosmic_fluids_plasma_still", "liquid_plasma",
            "cosmic_fluids_plasma_flow", "liquid_plasma",
            "cosmic_fluids_nebula_still", "liquid_nebula",
            "cosmic_fluids_nebula_flow", "liquid_nebula");

    private static final Map<String, ItemSprites.Usage> USAGES = new HashMap<>();
    /** De texturas usadas por vários blocos, como os filetes. */
    private static final ItemSprites.Usage SHARED = new ItemSprites.Usage();
    /** Preenchido na primeira volta: os registros já estão prontos. */
    private static Map<Block, ItemSprites.Usage> blocks = Map.of();
    private static int turn;

    private BlockSprites() {}

    /** A quem pertence uma textura: ao bloco do começo do nome ou, se servir a vários, a qualquer bloco do mod. */
    static ItemSprites.Usage usage(String texture) {
        String owner = OWNERS.get(texture);
        for (Block block : owner == null ? BuiltInRegistries.BLOCK : List.<Block>of()) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (id.getNamespace().equals(FabricaGalactica.ID) && texture.startsWith(id.getPath() + "_") && (owner == null || id.getPath().length() > owner.length())) {
                owner = id.getPath();
            }
        }
        return owner == null ? SHARED : of(owner);
    }

    private static ItemSprites.Usage of(String owner) {
        synchronized (USAGES) {
            return USAGES.computeIfAbsent(owner, name -> new ItemSprites.Usage());
        }
    }

    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        // Em uma tela o bloco pode aparecer como item, no inventário, no JEI ou no livro.
        if (level == null || minecraft.player == null || minecraft.screen != null) {
            everything();
            return;
        }
        if (blocks.isEmpty()) {
            Map<Block, ItemSprites.Usage> found = new IdentityHashMap<>();
            BuiltInRegistries.BLOCK.entrySet().stream().filter(entry -> entry.getKey().location().getNamespace().equals(FabricaGalactica.ID))
                    .forEach(entry -> found.put(entry.getValue(), of(entry.getKey().location().getPath())));
            blocks = found;
        }
        Inventory inventory = minecraft.player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            held(inventory.getItem(slot));
        }
        held(minecraft.player.getOffhandItem());
        int cx = minecraft.player.chunkPosition().x - RADIUS;
        int cz = minecraft.player.chunkPosition().z - RADIUS;
        for (int i = turn; i < SIDE * SIDE; i += ROUND) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx + i % SIDE, cz + i / SIDE);
            if (chunk == null) {
                continue;
            }
            for (LevelChunkSection section : chunk.getSections()) {
                // Sempre responde "não", para passar por todos os tipos. Só um pedaço com centenas deles responde "sim" sem perguntar.
                if (!section.hasOnlyAir() && section.maybeHas(BlockSprites::look)) {
                    everything();
                }
            }
        }
        turn = (turn + 1) % ROUND;
    }

    private static void held(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem item) {
            look(item.getBlock().defaultBlockState());
        }
    }

    private static boolean look(BlockState state) {
        ItemSprites.Usage usage = blocks.get(state.getBlock());
        if (usage != null) {
            usage.seen();
            SHARED.seen();
            // O que está dentro do tanque ou da câmara é desenhado com a textura de outro bloco.
            if (state.getBlock() instanceof GadgetBlock gadget && gadget.kind().tank()) {
                blocks.get(ModFluids.PLASMA.block.get()).seen();
                blocks.get(ModFluids.NEBULA.block.get()).seen();
            } else if (state.is(ModRegistry.STELLAR_FRAME.get())) {
                blocks.get(ModRegistry.STAR_CHAMBER.get()).seen();
            }
        }
        return false;
    }

    private static void everything() {
        SHARED.seen();
        synchronized (USAGES) {
            USAGES.values().forEach(ItemSprites.Usage::seen);
        }
    }
}

package br.com.fabricagalactica.item;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Pergunta aos mods de terreno se o jogador pode pegar um item do chão.
 * Todos são opcionais, por isso a conversa é por reflexão. Se um deles mudar por dentro, ele deixa de ser consultado e o aviso vai para o log.
 */
final class Claims {
    private interface Rule {
        boolean allows(ServerPlayer player, ItemEntity item) throws ReflectiveOperationException;
    }

    private static Rule ftb = load("ftbchunks", FtbChunks::new);
    private static Rule openParties = load("openpartiesandclaims", OpenParties::new);

    private Claims() {}

    static boolean mayTake(ServerPlayer player, ItemEntity item) {
        if (ftb == null && openParties == null) {
            return true;
        }
        // O que o próprio jogador largou continua sendo dele.
        if (item.getOwner() == player) {
            return true;
        }
        if (ftb != null) {
            try {
                if (!ftb.allows(player, item)) {
                    return false;
                }
            } catch (ReflectiveOperationException | LinkageError e) {
                ftb = null;
                warn("ftbchunks", e);
            }
        }
        if (openParties != null) {
            try {
                return openParties.allows(player, item);
            } catch (ReflectiveOperationException | LinkageError e) {
                openParties = null;
                warn("openpartiesandclaims", e);
            }
        }
        return true;
    }

    private interface Loader {
        Rule load() throws ReflectiveOperationException;
    }

    private static Rule load(String mod, Loader loader) {
        if (!ModList.get().isLoaded(mod)) {
            return null;
        }
        try {
            return loader.load();
        } catch (ReflectiveOperationException | LinkageError e) {
            warn(mod, e);
            return null;
        }
    }

    private static void warn(String mod, Throwable error) {
        LogUtils.getLogger().warn("Could not ask {} about claimed land; the Gravity Magnet will ignore its claims", mod, error);
    }

    /** Vale a permissão de mexer em blocos do terreno. A pergunta pronta do FTB avisa o jogador no chat, e aqui ela se repetiria sem parar. */
    private static final class FtbChunks implements Rule {
        private static final String API = "dev.ftb.mods.ftbchunks.api.";

        private final Object api;
        private final Method isLoaded;
        private final Method manager;
        private final Method bypass;
        private final Method chunkAt;
        private final Method teamData;
        private final Method canUse;
        private final Object property;
        private final Constructor<?> position;

        FtbChunks() throws ReflectiveOperationException {
            api = Class.forName(API + "FTBChunksAPI").getMethod("api").invoke(null);
            Class<?> apiType = Class.forName(API + "FTBChunksAPI$API");
            isLoaded = apiType.getMethod("isManagerLoaded");
            manager = apiType.getMethod("getManager");
            Class<?> positionType = Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
            position = positionType.getConstructor(Level.class, BlockPos.class);
            Class<?> managerType = Class.forName(API + "ClaimedChunkManager");
            bypass = managerType.getMethod("getBypassProtection", UUID.class);
            chunkAt = managerType.getMethod("getChunk", positionType);
            teamData = Class.forName(API + "ClaimedChunk").getMethod("getTeamData");
            property = Class.forName(API + "FTBChunksProperties").getField("BLOCK_INTERACT_MODE").get(null);
            canUse = Class.forName(API + "ChunkTeamData").getMethod("canPlayerUse", ServerPlayer.class,
                    Class.forName("dev.ftb.mods.ftbteams.api.property.PrivacyProperty"));
        }

        @Override
        public boolean allows(ServerPlayer player, ItemEntity item) throws ReflectiveOperationException {
            if (!(boolean) isLoaded.invoke(api)) {
                return true;
            }
            Object claims = manager.invoke(api);
            Object chunk = chunkAt.invoke(claims, position.newInstance(item.level(), item.blockPosition()));
            return chunk == null || (boolean) canUse.invoke(teamData.invoke(chunk), player, property) || (boolean) bypass.invoke(claims, player.getUUID());
        }
    }

    /** Aqui qualquer um pode catar itens por padrão, então o ímã só puxa onde o jogador também poderia quebrar blocos. */
    private static final class OpenParties implements Rule {
        private final Method get;
        private final Method protection;
        private final Method pickup;
        private final Method block;

        OpenParties() throws ReflectiveOperationException {
            Class<?> type = Class.forName("xaero.pac.common.server.api.OpenPACServerAPI");
            get = type.getMethod("get", MinecraftServer.class);
            protection = type.getMethod("getChunkProtection");
            Class<?> rules = Class.forName("xaero.pac.common.server.claims.protection.api.IChunkProtectionAPI");
            pickup = rules.getMethod("onItemPickup", Entity.class, ItemEntity.class);
            block = rules.getMethod("onBlockInteraction", Entity.class, InteractionHand.class, ItemStack.class, ServerLevel.class, BlockPos.class,
                    Direction.class, boolean.class, boolean.class);
        }

        @Override
        public boolean allows(ServerPlayer player, ItemEntity item) throws ReflectiveOperationException {
            Object rules = protection.invoke(get.invoke(null, player.server));
            return !(boolean) pickup.invoke(rules, player, item)
                    && !(boolean) block.invoke(rules, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, player.serverLevel(), item.blockPosition(),
                            Direction.UP, true, false);
        }
    }
}

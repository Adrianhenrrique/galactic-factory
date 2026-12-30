package br.com.fabricagalactica.sky;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Noites de chuva de meteoros: o céu risca e caem meteoritos e, às vezes, Geodos Estelares perto dos jogadores. */
public final class MeteorShower {
    private static final int START = 13_500;
    private static final int END = 18_500;
    private static final int NEAR = 14;
    private static final int FAR = 52;
    private static final int HEIGHT = 60;
    /** Só cai em chão da natureza, para nunca enfeitar o telhado de ninguém. */
    private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "meteor_ground"));

    /** Só no cliente: o servidor avisou que está chovendo no mundo em que o jogador está. */
    public static boolean visible;

    private static boolean active;
    /** Chuva chamada por comando: até quando vai, no tempo do mundo. */
    private static long forcedUntil;

    private MeteorShower() {}

    public static boolean active() {
        return active;
    }

    /** O mundo fechou: o próximo começa do zero. */
    public static void reset() {
        active = false;
        forcedUntil = 0;
    }

    public static void start(ServerLevel level, int ticks) {
        forcedUntil = level.getGameTime() + ticks;
    }

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        long time = level.getGameTime();
        if (time % 20 == 0) {
            int hour = NightSky.hour(level);
            boolean now = time < forcedUntil || hour >= START && hour < END && NightSky.showerOn(level, NightSky.night(level));
            if (now != active) {
                active = now;
                announce(level);
            }
        }
        if (!active) {
            return;
        }
        int interval = Config.SHOWER_INTERVAL.get();
        for (ServerPlayer player : level.players()) {
            // Cada jogador na sua vez, para os meteoritos não virem todos no mesmo instante.
            if (!player.isSpectator() && Math.floorMod(time + player.getId() * 37L, (long) interval) == 0) {
                drop(level, player.blockPosition(), level.random);
                Quests.action(player, "meteor_shower");
            }
        }
    }

    private static void announce(ServerLevel level) {
        PacketDistributor.sendToPlayersInDimension(level, new Packets.Shower(active));
        for (ServerPlayer player : level.players()) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.shower." + (active ? "start" : "end"))
                    .withStyle(active ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY), false);
            if (active) {
                player.playNotifySound(ModSounds.METEOR_CALL.get(), SoundSource.AMBIENT, 1, 0.7F);
            }
        }
    }

    /** Quem entra ou muda de dimensão no meio da chuva também vê. */
    public static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        sync(event.getEntity());
    }

    public static void travelled(PlayerEvent.PlayerChangedDimensionEvent event) {
        sync(event.getEntity());
    }

    private static void sync(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer server) {
            PacketDistributor.sendToPlayer(server, new Packets.Shower(active && server.level().dimension() == Level.OVERWORLD));
        }
    }

    /** Tenta alguns lugares em volta e derruba um meteorito no primeiro que servir. */
    public static boolean drop(ServerLevel level, BlockPos center, RandomSource random) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double distance = NEAR + random.nextDouble() * (FAR - NEAR);
            BlockPos column = center.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
            if (!level.isLoaded(column)) {
                continue;
            }
            BlockPos target = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
            BlockState ground = level.getBlockState(target.below());
            if (!ground.is(GROUND) || !level.getBlockState(target).canBeReplaced() || !level.getFluidState(target).isEmpty()) {
                continue;
            }
            BlockPos start = target.atY(Math.min(target.getY() + HEIGHT, level.getMaxBuildHeight() - 1));
            if (!level.getBlockState(start).isAir()) {
                continue;
            }
            FallingBlockEntity.fall(level, start, rock(random));
            return true;
        }
        return false;
    }

    /** Meteorito comum ou, com sorte, um Geodo Estelar. */
    public static BlockState rock(RandomSource random) {
        return (random.nextDouble() < Config.GEODE_CHANCE.get() ? ModRegistry.STAR_GEODE.get() : ModRegistry.METEORITE.get()).defaultBlockState();
    }

    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("galacticfactory").requires(source -> source.hasPermission(2))
                .then(Commands.literal("meteorshower")
                        .executes(context -> command(context.getSource(), 180))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(0, 3600))
                                .executes(context -> command(context.getSource(), IntegerArgumentType.getInteger(context, "seconds"))))));
    }

    private static int command(CommandSourceStack source, int seconds) {
        start(source.getServer().overworld(), seconds * 20);
        source.sendSuccess(() -> Component.translatable("message.fabrica_galactica.shower.command", seconds), true);
        return 1;
    }
}

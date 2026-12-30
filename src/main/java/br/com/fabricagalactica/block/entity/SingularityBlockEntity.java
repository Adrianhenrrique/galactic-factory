package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.PedestalBlock;
import br.com.fabricagalactica.block.SingularityBlock;
import br.com.fabricagalactica.entity.StarGuardian;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Com todos os pedestais em volta acesos, chama o Guardião. Vencido ele, acorda e dá o prêmio uma vez a cada jogador. */
public class SingularityBlockEntity extends BlockEntity {
    private static final int REACH = 24;
    private static final int RISE = 10;
    public static final ResourceKey<LootTable> LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "chests/observatory/heart"));

    private final Set<UUID> claimed = new HashSet<>();
    private boolean awake;
    /** O Guardião já foi chamado. */
    private boolean guarded;
    /** Só no cliente. */
    private int age;
    private float grown;
    private float grownBefore;
    private int burst;
    private boolean known;
    private List<BlockPos> lit = List.of();
    private int search = 10;

    public SingularityBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.SINGULARITY_BE.get(), pos, state);
    }

    public boolean relic() {
        return getBlockState().getBlock() instanceof SingularityBlock block && block.relic();
    }

    public boolean awake() {
        return awake;
    }

    /** Alguém acendeu um pedestal: avisa a singularidade mais próxima dele. */
    public static void pedestalLit(ServerLevel level, BlockPos pedestal) {
        SingularityBlockEntity best = null;
        for (BlockPos pos : BlockPos.betweenClosed(pedestal.offset(-REACH, -RISE, -REACH), pedestal.offset(REACH, RISE, REACH))) {
            if (level.getBlockState(pos).is(ModRegistry.SINGULARITY.get()) && level.getBlockEntity(pos) instanceof SingularityBlockEntity be
                    && (best == null || pos.distSqr(pedestal) < best.worldPosition.distSqr(pedestal))) {
                best = be;
            }
        }
        if (best != null) {
            best.check(level);
        }
    }

    private void check(ServerLevel level) {
        int[] pedestals = pedestals(level);
        changed();
        if (!awake && pedestals[1] > 0 && pedestals[0] == pedestals[1]) {
            Quests.actionNear(level, worldPosition, "light_pedestals");
            // No pacífico, ou com ele desligado na configuração, não há luta.
            if (!Config.GUARDIAN.get() || level.getDifficulty() == Difficulty.PEACEFUL) {
                wake(level);
            } else if (!guarded || guardian(level) == null) {
                guarded = true;
                setChanged();
                StarGuardian.summon(level, worldPosition);
            }
        }
    }

    private StarGuardian guardian(ServerLevel level) {
        return level.getEntitiesOfClass(StarGuardian.class, new AABB(worldPosition).inflate(REACH * 2)).stream().findFirst().orElse(null);
    }

    /** O Guardião caiu: a singularidade está livre. */
    public static void guardianFell(ServerLevel level, BlockPos heart) {
        if (level.isLoaded(heart) && level.getBlockEntity(heart) instanceof SingularityBlockEntity be && !be.awake) {
            Quests.actionNear(level, heart, "beat_guardian");
            be.wake(level);
        }
    }

    private void wake(ServerLevel level) {
        awake = true;
        changed();
        level.playSound(null, worldPosition, ModSounds.STAR_COLLAPSE.get(), SoundSource.BLOCKS, 2, 1);
    }

    /** Quantos acesos e quantos existem. */
    private int[] pedestals(ServerLevel level) {
        int lit = 0;
        int all = 0;
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition.offset(-REACH, -RISE, -REACH), worldPosition.offset(REACH, RISE, REACH))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(ModRegistry.PEDESTAL.get())) {
                all++;
                lit += state.getValue(PedestalBlock.LIT) ? 1 : 0;
            }
        }
        return new int[] {lit, all};
    }

    public void touch(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!awake) {
            check(level);
        }
        if (!awake) {
            int[] pedestals = pedestals(level);
            player.displayClientMessage(guarded ? Component.translatable("message.fabrica_galactica.singularity_guarded")
                    : Component.translatable("message.fabrica_galactica.singularity_asleep", pedestals[0], pedestals[1]), true);
            level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 0.5F, 0.6F);
            return;
        }
        // Marca antes de entregar: nada que aconteça na entrega paga duas vezes.
        if (!claimed.add(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.singularity_claimed"), true);
            return;
        }
        changed();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, worldPosition.getCenter())
                .withParameter(LootContextParams.THIS_ENTITY, player).withLuck(player.getLuck()).create(LootContextParamSets.CHEST);
        for (ItemStack stack : level.getServer().reloadableRegistries().getLootTable(LOOT).getRandomItems(params)) {
            ItemHandlerHelper.giveItemToPlayer(player, stack);
        }
        level.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.8F, 1.2F);
        Quests.action(player, "claim_relic");
    }

    private void changed() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void clientTick() {
        age++;
        grownBefore = grown;
        grown = Mth.approach(grown, awake ? 1 : 0, 0.025F);
        burst = Math.max(0, burst - 1);
        if (relic()) {
            return;
        }
        if (search > 0 && --search == 0 || age == 80 || age == 400) {
            // Os pedestais quase nunca mudam: procura uma vez, e de novo quando o servidor avisa.
            lit = BlockPos.betweenClosedStream(worldPosition.offset(-REACH, -RISE, -REACH), worldPosition.offset(REACH, RISE, REACH))
                    .filter(pos -> level.getBlockState(pos).is(ModRegistry.PEDESTAL.get()) && level.getBlockState(pos).getValue(PedestalBlock.LIT))
                    .map(BlockPos::immutable).toList();
        }
        if (age % 3 == 0) {
            // Poeira de luz flutuando pelo salão.
            RandomSource random = level.random;
            level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL, worldPosition.getX() + 0.5 + random.nextGaussian() * 6,
                    worldPosition.getY() - 3 + random.nextDouble() * 8, worldPosition.getZ() + 0.5 + random.nextGaussian() * 6, 0, 0.015, 0);
        }
    }

    /** Pedestais acesos em volta. Só no cliente. */
    public List<BlockPos> lit() {
        return lit;
    }

    public float age(float partialTick) {
        return age + partialTick;
    }

    /** De 0, dormindo, a 1, acordada. */
    public float grown(float partialTick) {
        return Mth.lerp(partialTick, grownBefore, grown);
    }

    public float burst(float partialTick) {
        return Math.max(0, burst - partialTick) / 100;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("awake", awake);
        tag.putBoolean("guarded", guarded);
        ListTag list = new ListTag();
        claimed.forEach(id -> list.add(NbtUtils.createUUID(id)));
        tag.put("claimed", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        boolean before = awake;
        awake = tag.getBoolean("awake");
        guarded = tag.getBoolean("guarded");
        claimed.clear();
        for (Tag id : tag.getList("claimed", Tag.TAG_INT_ARRAY)) {
            claimed.add(NbtUtils.loadUUID(id));
        }
        if (known && awake && !before) {
            burst = 60;
        } else if (!known && awake) {
            grown = grownBefore = 1;
        }
        known = true;
        search = 3;
    }

    /** O cliente não precisa saber quem já pegou. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("awake", awake);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

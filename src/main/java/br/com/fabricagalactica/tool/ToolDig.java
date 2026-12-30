package br.com.fabricagalactica.tool;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.armor.ArmorGifts;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorSky;
import br.com.fabricagalactica.item.StarControllerItem;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.storage.ItemKey;
import br.com.fabricagalactica.storage.StorageNetwork;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** O que a picareta faz: veio, área, fundição e bolso. Cada bloco a mais passa pelas regras do jogo, então terreno protegido continua protegido. */
public final class ToolDig {
    /** Quem está quebrando os blocos de volta: esses não puxam outros. */
    private static final Set<UUID> BUSY = new HashSet<>();

    private ToolDig() {}

    public static void speed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        ItemStack stack = player.getMainHandItem();
        if (!StarTool.is(stack, ToolKind.PICKAXE)) {
            return;
        }
        if (!StarTool.powered(stack)) {
            event.setNewSpeed(event.getNewSpeed() * 0.6F);
            return;
        }
        float speed = 1 + 0.5F * StarTool.level(stack, ArmorModule.PULSE);
        if (ArmorGifts.awake(player, ArmorSky.HERCULES)) {
            speed *= 2;
        }
        event.setNewSpeed(event.getNewSpeed() * speed);
    }

    /** Os outros blocos que saem junto com este. O cliente usa a mesma conta para o contorno. */
    public static List<BlockPos> together(Player player, ItemStack stack, BlockPos origin) {
        if (player.isShiftKeyDown() || !StarTool.is(stack, ToolKind.PICKAXE)) {
            return List.of();
        }
        Level level = player.level();
        BlockState state = level.getBlockState(origin);
        if (StarTool.level(stack, ArmorModule.VEIN) > 0 && Config.TOOL_VEIN.get() > 1 && state.is(Tags.Blocks.ORES)) {
            return vein(level, origin, state);
        }
        int area = Math.min(StarTool.level(stack, ArmorModule.AREA), Config.TOOL_AREA.get());
        return area == 0 || !stack.isCorrectToolForDrops(state) ? List.of() : area(player, stack, origin, state, area);
    }

    private static List<BlockPos> vein(Level level, BlockPos origin, BlockState ore) {
        Set<BlockPos> found = new LinkedHashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        found.add(origin);
        open.add(origin);
        int most = Config.TOOL_VEIN.get();
        while (!open.isEmpty() && found.size() < most) {
            BlockPos at = open.poll();
            for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (found.size() < most && !found.contains(near) && level.isLoaded(near) && level.getBlockState(near).is(ore.getBlock())) {
                    BlockPos keep = near.immutable();
                    found.add(keep);
                    open.add(keep);
                }
            }
        }
        found.remove(origin);
        return List.copyOf(found);
    }

    private static List<BlockPos> area(Player player, ItemStack stack, BlockPos origin, BlockState state, int reach) {
        Level level = player.level();
        HitResult hit = player.pick(player.blockInteractionRange() + 1, 1, false);
        Direction face = hit instanceof BlockHitResult block && block.getBlockPos().equals(origin) ? block.getDirection() : Direction.getNearest(player.getLookAngle()).getOpposite();
        // No 5 por 5 a base fica um bloco abaixo da mira: o buraco sai no chão de quem anda.
        int up = face.getAxis().isHorizontal() ? 1 : 0;
        float hard = state.getDestroySpeed(level, origin);
        List<BlockPos> all = new ArrayList<>();
        for (int a = -reach; a <= reach; a++) {
            for (int b = -reach; b <= reach; b++) {
                int high = reach == 2 ? b + up : b;
                BlockPos at = switch (face.getAxis()) {
                    case X -> origin.offset(0, high, a);
                    case Y -> origin.offset(a, 0, b);
                    case Z -> origin.offset(a, high, 0);
                };
                if (at.equals(origin) || !level.isLoaded(at)) {
                    continue;
                }
                BlockState there = level.getBlockState(at);
                float need = there.getDestroySpeed(level, at);
                // Nada muito mais duro que o bloco mirado, e nada com coisas dentro.
                if (!there.isAir() && need >= 0 && need <= hard + 3 && !there.hasBlockEntity() && stack.isCorrectToolForDrops(there) && there.is(StarPickaxeItem.MINES)) {
                    all.add(at);
                }
            }
        }
        return all;
    }

    public static void mined(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || BUSY.contains(player.getUUID())) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!StarTool.is(stack, ToolKind.PICKAXE) || !StarTool.powered(stack)) {
            return;
        }
        double cost = Config.TOOL_DIG_COST.get() * (ArmorGifts.awake(player, ArmorSky.HERCULES) ? 0.5 : 1);
        List<BlockPos> others = together(player, stack, event.getPos());
        Tools.pay(player, stack, cost);
        if (others.isEmpty()) {
            return;
        }
        boolean ore = event.getState().is(Tags.Blocks.ORES);
        BUSY.add(player.getUUID());
        try {
            int broken = 0;
            for (BlockPos at : others) {
                if (!Tools.pay(player, stack, cost)) {
                    break;
                }
                broken += player.gameMode.destroyBlock(at) ? 1 : 0;
            }
            if (broken > 0) {
                Quests.action(player, ore ? "tool_vein" : "tool_area");
            }
        } finally {
            BUSY.remove(player.getUUID());
        }
    }

    public static void drops(BlockDropsEvent event) {
        ItemStack stack = event.getTool();
        if (!(event.getBreaker() instanceof ServerPlayer player) || !StarTool.is(stack, ToolKind.PICKAXE) || !StarTool.powered(stack) || event.getDrops().isEmpty()) {
            return;
        }
        if (StarTool.level(stack, ArmorModule.SMELTING) > 0 && StarTool.level(stack, ArmorModule.MIDAS) != 2 && event.getState().is(Tags.Blocks.ORES)) {
            // O jogo entrega uma cópia da ferramenta: a conta vai para a que está na mão.
            smelt(event.getLevel(), player, player.getMainHandItem(), event);
        }
        if (StarTool.level(stack, ArmorModule.POCKET) > 0) {
            pocket(player, event);
        }
    }

    private static void smelt(ServerLevel level, ServerPlayer player, ItemStack tool, BlockDropsEvent event) {
        boolean any = false;
        for (ItemEntity drop : event.getDrops()) {
            ItemStack raw = drop.getItem();
            ItemStack done = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(raw), level)
                    .map(recipe -> recipe.value().assemble(new SingleRecipeInput(raw), level.registryAccess())).orElse(ItemStack.EMPTY);
            if (!done.isEmpty() && Tools.pay(player, tool, Config.TOOL_SMELT_COST.get())) {
                drop.setItem(done.copyWithCount(Math.min(done.getMaxStackSize(), done.getCount() * raw.getCount())));
                any = true;
            }
        }
        if (any) {
            level.sendParticles(ParticleTypes.FLAME, event.getPos().getX() + 0.5, event.getPos().getY() + 0.5, event.getPos().getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.02);
            Quests.action(player, "tool_smelt");
        }
    }

    /** Vai para a rede do Controle Estelar que ele leva. Sem rede, ou sem espaço nela, para a mochila. O que não couber cai no chão. */
    private static void pocket(ServerPlayer player, BlockDropsEvent event) {
        StorageNetwork network = StarControllerItem.network(player);
        boolean stored = false;
        for (ItemEntity drop : List.copyOf(event.getDrops())) {
            ItemStack stack = drop.getItem().copy();
            if (network != null) {
                long moved = network.insert(ItemKey.of(stack), stack.getCount(), false);
                stack.shrink((int) moved);
                stored |= moved > 0;
            }
            if (!stack.isEmpty()) {
                player.getInventory().add(stack);
            }
            if (stack.isEmpty()) {
                event.getDrops().remove(drop);
            } else {
                drop.setItem(stack);
            }
        }
        if (stored) {
            Quests.action(player, "tool_pocket");
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.1F, 1.6F);
    }
}

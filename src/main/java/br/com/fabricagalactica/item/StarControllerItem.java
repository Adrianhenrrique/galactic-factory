package br.com.fabricagalactica.item;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.entity.TerminalBlockEntity;
import br.com.fabricagalactica.menu.TerminalMenu;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.StorageNetwork;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.items.IItemHandler;

/** Controle Estelar: lembra de um terminal e abre ele de qualquer lugar, se a rede tiver uma Antena. */
public class StarControllerItem extends TooltipItem {
    /** Os espaços do Curios. Sem o Curios, ninguém responde por ela. */
    private static final EntityCapability<IItemHandler, Void> CURIOS =
            EntityCapability.createVoid(ResourceLocation.fromNamespaceAndPath("curios", "item_handler"), IItemHandler.class);
    /** O nome da tecla, que só o cliente sabe. */
    public static Component key = Component.empty();

    public StarControllerItem(Properties properties) {
        super(properties);
    }

    private static boolean is(ItemStack stack) {
        return stack.getItem() instanceof StarControllerItem;
    }

    /** O primeiro que servir: nas mãos, no Curios e por fim no inventário. */
    public static ItemStack find(Player player, Predicate<ItemStack> wanted) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (is(player.getItemInHand(hand)) && wanted.test(player.getItemInHand(hand))) {
                return player.getItemInHand(hand);
            }
        }
        IItemHandler curios = player.getCapability(CURIOS);
        for (int slot = 0; curios != null && slot < curios.getSlots(); slot++) {
            if (is(curios.getStackInSlot(slot)) && wanted.test(curios.getStackInSlot(slot))) {
                return curios.getStackInSlot(slot);
            }
        }
        for (ItemStack stack : player.getInventory().items) {
            if (is(stack) && wanted.test(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** A tecla. Prefere um controle que já esteja conectado. */
    public static void open(ServerPlayer player) {
        ItemStack stack = find(player, any -> any.has(ModRegistry.TERMINAL_AT.get()));
        if (stack.isEmpty()) {
            stack = find(player, any -> true);
        }
        if (stack.isEmpty()) {
            say(player, "none");
        } else {
            open(player, stack);
        }
    }

    /** A rede do primeiro controle conectado que ele leva, ou nulo se ela não responde agora. */
    public static StorageNetwork network(ServerPlayer player) {
        GlobalPos at = find(player, any -> any.has(ModRegistry.TERMINAL_AT.get())).get(ModRegistry.TERMINAL_AT.get());
        ServerLevel level = at == null ? null : player.server.getLevel(at.dimension());
        if (level == null || !level.isLoaded(at.pos()) || !(level.getBlockEntity(at.pos()) instanceof TerminalBlockEntity terminal)) {
            return null;
        }
        StorageNetwork network = terminal.network();
        return network.wireless() && network.online() ? network : null;
    }

    private static void say(Player player, String what) {
        player.displayClientMessage(Component.translatable("message.fabrica_galactica.controller." + what), true);
    }

    private static void open(ServerPlayer player, ItemStack stack) {
        GlobalPos at = stack.get(ModRegistry.TERMINAL_AT.get());
        if (at == null) {
            say(player, "unbound");
            return;
        }
        ServerLevel level = player.server.getLevel(at.dimension());
        if (level == null || !level.isLoaded(at.pos())) {
            say(player, "asleep");
            return;
        }
        if (!(level.getBlockEntity(at.pos()) instanceof TerminalBlockEntity terminal)) {
            say(player, "gone");
            return;
        }
        StorageNetwork network = terminal.network();
        if (!network.wireless()) {
            say(player, "no_antenna");
        } else if (!network.online()) {
            say(player, "no_power");
        } else {
            boolean crafting = terminal.crafting();
            player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new TerminalMenu(id, inventory, terminal, at), stack.getHoverName()),
                    buf -> buf.writeBlockPos(at.pos()).writeBoolean(crafting));
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.6F);
        }
    }

    /** Antes do bloco, senão o terminal abriria em vez de conectar. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context.getPlayer() == null || !(level.getBlockEntity(pos) instanceof TerminalBlockEntity)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            stack.set(ModRegistry.TERMINAL_AT.get(), GlobalPos.of(level.dimension(), pos.immutable()));
            say(context.getPlayer(), "bound");
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.5F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            open(server, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        GlobalPos at = stack.get(ModRegistry.TERMINAL_AT.get());
        tooltip.add(at == null ? Component.translatable(getDescriptionId() + ".unbound").withStyle(ChatFormatting.GOLD)
                : Component.translatable(getDescriptionId() + ".bound", at.pos().getX(), at.pos().getY(), at.pos().getZ(), dimension(at)).withStyle(ChatFormatting.AQUA));
        if (at != null) {
            tooltip.add(Component.translatable(getDescriptionId() + ".key", key).withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    /** 0 mundo normal, 1 Nether, 2 End, 3 outra. */
    public static int dimensionIndex(ResourceKey<Level> dimension) {
        return dimension == Level.OVERWORLD ? 0 : dimension == Level.NETHER ? 1 : dimension == Level.END ? 2 : 3;
    }

    private static Component dimension(GlobalPos at) {
        int index = dimensionIndex(at.dimension());
        return index == 3 ? Component.literal(at.dimension().location().toString()) : Component.translatable("gui." + FabricaGalactica.ID + ".archive.dim." + index);
    }
}

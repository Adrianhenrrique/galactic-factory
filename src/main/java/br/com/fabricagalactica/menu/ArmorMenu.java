package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorModuleItem;
import br.com.fabricagalactica.armor.ArmorSign;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.armor.Installed;
import br.com.fabricagalactica.armor.Socketed;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import br.com.fabricagalactica.tool.StarTool;
import br.com.fabricagalactica.tool.ToolKind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** As estrelas da armadura vestida e da ferramenta na mão. Os módulos moram nas peças: esta tela só mostra e muda. */
public class ArmorMenu extends AbstractContainerMenu {
    public static final int WIDTH = 232;
    public static final int HEIGHT = 246;
    /** Onde começa a tela de 200 por 100 das constelações. */
    public static final int SKY_X = 16;
    public static final int SKY_Y = 21;
    public static final int TABS_Y = 129;
    public static final int INVENTORY_Y = 163;

    private static final ArmorItem.Type[] PIECES = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
    /** A aba da ferramenta vem depois das quatro da armadura. */
    public static final int TOOL = PIECES.length;
    private static final int TABS = TOOL + 1;
    /** Força de cada encaixe, para quem ainda não tem módulo. */
    private static final int NONE = -1;

    /** Um encaixe: a peça, e o número dele nela. */
    private record Socket(int piece, int index) {}

    private final Player player;
    /** Em que lugar do inventário está a ferramenta, ou -1. */
    private final int held;
    private final ToolKind kind;
    private final List<Socket> sockets = new ArrayList<>();
    private final SimpleContainer modules;
    private final ContainerData levels;
    /** O que estava em cada encaixe, para saber quando trocou. */
    private final ArmorModule[] before;
    /** As peças vestidas quando a tela abriu. Trocou uma, a tela fecha. Só no servidor. */
    private final ItemStack[] worn = new ItemStack[TABS];
    /** A peça que a tela mostra agora. Só no cliente. */
    private int shown;

    public ArmorMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory);
    }

    public ArmorMenu(int id, Inventory inventory) {
        super(ModRegistry.ARMOR_MENU.get(), id);
        player = inventory.player;
        held = inventory.getSelected().getItem() instanceof StarTool ? inventory.selected : player.getOffhandItem().getItem() instanceof StarTool ? Inventory.SLOT_OFFHAND : -1;
        kind = held >= 0 && inventory.getItem(held).getItem() instanceof StarTool tool ? tool.kind() : ToolKind.PICKAXE;
        shown = held >= 0 ? TOOL : 0;
        for (int piece = 0; piece < TABS; piece++) {
            worn[piece] = holding(piece);
            for (int index = 0; index < sign(piece).sockets(); index++) {
                sockets.add(new Socket(piece, index));
            }
        }
        modules = new SimpleContainer(sockets.size());
        levels = new SimpleContainerData(sockets.size());
        before = new ArmorModule[sockets.size()];
        for (int i = 0; i < sockets.size(); i++) {
            levels.set(i, NONE);
        }
        for (int piece = 0; piece < PIECES.length; piece++) {
            addSlot(new WornSlot(inventory, 39 - piece, 8 + piece * 20, TABS_Y));
        }
        addSlot(held < 0 ? new WornSlot(new SimpleContainer(1), 0, 8 + TOOL * 20, TABS_Y) : new WornSlot(inventory, held, 8 + TOOL * 20, TABS_Y));
        for (int i = 0; i < sockets.size(); i++) {
            Socket socket = sockets.get(i);
            ArmorSign sign = sign(socket.piece);
            int star = sign.star(socket.index);
            addSlot(new ModuleSlot(i, SKY_X + sign.x(star) - 8, SKY_Y + sign.y(star) - 8));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 35 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(col == held ? new WornSlot(inventory, col, 35 + col * 18, INVENTORY_Y + 58) : new Slot(inventory, col, 35 + col * 18, INVENTORY_Y + 58));
        }
        addDataSlots(levels);
        if (!player.level().isClientSide) {
            // Uma ferramenta nova pega as cores da armadura.
            ArmorLook.of(player).wear(player);
            load();
            modules.addListener(container -> save());
        }
    }

    public static void open(ServerPlayer player) {
        if (!ArmorSuit.wearing(player) && StarTool.held(player).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.armor.none"), true);
            return;
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new ArmorMenu(id, inventory), Component.translatable("gui.fabrica_galactica.armor")), buf -> {});
        player.playNotifySound(ModSounds.ARMOR_OPEN.get(), SoundSource.PLAYERS, 0.5F, 1);
    }

    /** A constelação de cada aba, da cabeça aos pés e por fim a ferramenta. */
    public ArmorSign sign(int piece) {
        return piece == TOOL ? ((StarTool) ModRegistry.TOOLS.get(kind).get()).sign() : ModRegistry.ARMOR.get(PIECES[piece]).get().sign();
    }

    public static int pieces() {
        return TABS;
    }

    private ItemStack holding(int piece) {
        return piece < TOOL ? player.getItemBySlot(PIECES[piece].getSlot()) : held < 0 ? ItemStack.EMPTY : player.getInventory().getItem(held);
    }

    /** O que está vestido naquela aba, ou vazio. */
    public ItemStack piece(int piece) {
        ItemStack stack = piece < 0 ? ItemStack.EMPTY : slots.get(piece).getItem();
        return stack.getItem() instanceof Socketed ? stack : ItemStack.EMPTY;
    }

    /** As cores e o desenho valem para o conjunto vestido. Só no servidor. */
    public void look(ArmorLook look) {
        look.wear(player);
        if (player instanceof ServerPlayer server) {
            Quests.action(server, "armor_look");
        }
    }

    public int shown() {
        return shown;
    }

    public void show(int piece) {
        shown = piece;
    }

    /** O encaixe deste slot, ou -1. */
    public int socketOf(Slot slot) {
        return slot instanceof ModuleSlot module ? module.socket : -1;
    }

    public int level(int socket) {
        return levels.get(socket);
    }

    public boolean fits(int socket, ArmorModule module) {
        int piece = sockets.get(socket).piece;
        return piece == TOOL ? module.fits(kind) : module.fits(PIECES[piece]);
    }

    private void load() {
        for (int i = 0; i < sockets.size(); i++) {
            Socket socket = sockets.get(i);
            for (Installed each : ArmorSuit.modules(piece(socket.piece))) {
                if (each.star() == socket.index) {
                    modules.setItem(i, new ItemStack(ModRegistry.MODULE_ITEMS.get(each.module()).get()));
                    levels.set(i, each.level());
                    before[i] = each.module();
                }
            }
        }
    }

    private void save() {
        for (int i = 0; i < sockets.size(); i++) {
            ArmorModule now = ArmorModuleItem.of(modules.getItem(i));
            if (now != before[i]) {
                before[i] = now;
                levels.set(i, now == null ? NONE : 1);
                click(now == null ? ModSounds.MODULE_OUT.get() : ModSounds.MODULE_IN.get(), 1);
            }
        }
        for (int piece = 0; piece < TABS; piece++) {
            ItemStack stack = piece(piece);
            if (stack.isEmpty() || stack != worn[piece]) {
                continue;
            }
            List<Installed> all = new ArrayList<>();
            for (int i = 0; i < sockets.size(); i++) {
                if (sockets.get(i).piece == piece && before[i] != null) {
                    all.add(new Installed(sockets.get(i).index, before[i], levels.get(i)));
                }
            }
            if (!all.equals(ArmorSuit.modules(stack))) {
                if (all.isEmpty()) {
                    stack.remove(ModRegistry.MODULES.get());
                } else {
                    stack.set(ModRegistry.MODULES.get(), List.copyOf(all));
                }
                // Sem o módulo de energia cabe menos.
                ArmorSuit.setEnergy(stack, ArmorSuit.energy(stack));
            }
        }
        if (player instanceof ServerPlayer server) {
            int armor = (int) sockets.stream().filter(socket -> socket.piece < TOOL).count();
            if (Arrays.stream(before, 0, armor).allMatch(Objects::nonNull)) {
                Quests.action(server, "armor_full");
            }
            if (Arrays.stream(before, armor, before.length).allMatch(Objects::nonNull)) {
                Quests.action(server, "tool_full");
            }
        }
    }

    /** Muda a força do módulo: desligado, 1, 2... e de volta. */
    @Override
    public boolean clickMenuButton(Player player, int socket) {
        if (socket < 0 || socket >= sockets.size() || before[socket] == null || !stillValid(player)) {
            return false;
        }
        levels.set(socket, (levels.get(socket) + 1) % (before[socket].levels() + 1));
        save();
        // Cada nível soa mais agudo; desligado, grave.
        click(ModSounds.MODULE_SWITCH.get(), 0.8F + levels.get(socket) * 0.2F);
        return true;
    }

    private void click(SoundEvent sound, float pitch) {
        if (player instanceof ServerPlayer server) {
            server.playNotifySound(sound, SoundSource.PLAYERS, 0.6F, pitch);
        }
    }

    private boolean accepts(int socket, ItemStack stack) {
        ArmorModule module = ArmorModuleItem.of(stack);
        Socket at = sockets.get(socket);
        if (module == null || !fits(socket, module) || piece(at.piece).isEmpty()) {
            return false;
        }
        for (int i = 0; i < sockets.size(); i++) {
            // Um de cada por peça.
            if (i != socket && sockets.get(i).piece == at.piece && ArmorModuleItem.of(modules.getItem(i)) == module) {
                return false;
            }
        }
        return true;
    }

    /** A tecla de número troca sem perguntar ao slot: a ferramenta aberta fica onde está. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (type != ClickType.SWAP || button != held) {
            super.clicked(slot, button, type, player);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        int first = TABS;
        int last = first + sockets.size();
        if (index < first || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = false;
        if (index < last) {
            moved = moveItemStackTo(stack, last, slots.size(), true);
        } else {
            int tool = sign(TOOL).sockets();
            // Um por clique: senão uma pilha se espalharia por todas as peças.
            for (int turn = first; turn < last && !moved; turn++) {
                // Os da ferramenta, que são os últimos, vêm primeiro: os módulos dela não servem em outro lugar.
                int i = turn < first + tool ? last - tool + turn - first : turn - tool;
                if (!slots.get(i).hasItem() && slots.get(i).mayPlace(stack)) {
                    slots.get(i).setByPlayer(stack.split(1));
                    moved = true;
                }
            }
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return index < last ? original : ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level().isClientSide) {
            return true;
        }
        for (int piece = 0; piece < TABS; piece++) {
            if (holding(piece) != worn[piece]) {
                return false;
            }
        }
        return player.isAlive();
    }

    /** A peça vestida, que daqui não sai. */
    private static final class WornSlot extends Slot {
        WornSlot(Container inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    private final class ModuleSlot extends Slot {
        private final int socket;

        ModuleSlot(int socket, int x, int y) {
            super(modules, socket, x, y);
            this.socket = socket;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return accepts(socket, stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return stillValid(player);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        /** No cliente, só a peça mostrada aparece. */
        @Override
        public boolean isActive() {
            return !player.level().isClientSide || sockets.get(socket).piece == shown && !piece(shown).isEmpty();
        }
    }
}

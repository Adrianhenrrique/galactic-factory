package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.entity.LinkBlockEntity;
import br.com.fabricagalactica.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** O modo do Elo e o que ele achou em cada lado. */
public class LinkMenu extends DeviceMenu {
    public static final int BUTTON_MODE = 0;
    private static final int VALUES = 2 + Direction.values().length;

    private final ContainerData data;
    /** Nulo no cliente. */
    private final LinkBlockEntity link;

    public LinkMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new SimpleContainerData(VALUES), null);
    }

    public LinkMenu(int id, Inventory inventory, LinkBlockEntity link) {
        this(id, inventory, link.getBlockPos(), new ContainerData() {
            @Override
            public int get(int index) {
                return index == 0 ? link.mode().ordinal() : index == VALUES - 1 ? link.priority() : link.kinds(index - 1);
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return VALUES;
            }
        }, link);
    }

    private LinkMenu(int id, Inventory inventory, BlockPos pos, ContainerData data, LinkBlockEntity link) {
        super(ModRegistry.LINK_MENU.get(), id, inventory, pos, DeviceBlock.Kind.LINK);
        this.data = data;
        this.link = link;
        addDataSlots(data);
    }

    public BlockPos pos() {
        return pos;
    }

    public LinkBlockEntity.Mode mode() {
        return LinkBlockEntity.Mode.values()[data.get(0)];
    }

    /** Tipos de item naquele lado, -1 se não há inventário. */
    public int kinds(Direction side) {
        return data.get(1 + side.ordinal());
    }

    public int priority() {
        return data.get(VALUES - 1);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (link == null || button != BUTTON_MODE) {
            return prioritize(link, button);
        }
        link.nextMode();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}

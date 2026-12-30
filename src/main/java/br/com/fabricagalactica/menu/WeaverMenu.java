package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.block.DeviceBlock;
import br.com.fabricagalactica.block.entity.WeaverBlockEntity;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.PatternData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Os nove padrões de um Tecelão. */
public class WeaverMenu extends DeviceMenu {
    public static final int BUTTON_AUTO = 0;

    private final ContainerData data;
    /** Nulo no cliente. */
    private final WeaverBlockEntity weaver;

    public WeaverMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new ItemStackHandler(WeaverBlockEntity.PATTERNS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return PatternData.of(stack) != null;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }
        }, new SimpleContainerData(3), null);
    }

    public WeaverMenu(int id, Inventory inventory, WeaverBlockEntity weaver) {
        this(id, inventory, weaver.getBlockPos(), weaver.patternSlots(), new ContainerData() {
            @Override
            public int get(int index) {
                return index == 0 ? weaver.auto() ? 1 : 0 : index == 1 ? weaver.learned() : weaver.priority();
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 3;
            }
        }, weaver);
    }

    private WeaverMenu(int id, Inventory inventory, BlockPos pos, IItemHandlerModifiable patterns, ContainerData data, WeaverBlockEntity weaver) {
        super(ModRegistry.WEAVER_MENU.get(), id, inventory, pos, DeviceBlock.Kind.WEAVER);
        for (int i = 0; i < WeaverBlockEntity.PATTERNS; i++) {
            addSlot(new MachineMenu.MachineSlot(patterns, i, 8 + i * 18, 24));
        }
        addInventory(inventory, 8, 110);
        this.data = data;
        this.weaver = weaver;
        addDataSlots(data);
    }

    public boolean auto() {
        return data.get(0) != 0;
    }

    public int learned() {
        return data.get(1);
    }

    public int priority() {
        return data.get(2);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (weaver == null || button != BUTTON_AUTO) {
            return prioritize(weaver, button);
        }
        weaver.setAuto(!weaver.auto());
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return shift(player, index, WeaverBlockEntity.PATTERNS);
    }
}

package br.com.fabricagalactica.menu;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.entity.TelescopeBlockEntity;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import br.com.fabricagalactica.sky.Constellation;
import br.com.fabricagalactica.sky.NightSky;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** O céu desta noite. Ligar uma constelação dá o presente dela, uma vez por noite para cada jogador. */
public class TelescopeMenu extends DeviceMenu {
    public static final int CLOSED = 0;
    public static final int DAYLIGHT = 1;
    public static final int READY = 2;
    public static final int BLESSED = 3;

    /** Noites da previsão, contando a de hoje. */
    public static final int FORECAST = 7;
    private static final String TAG = FabricaGalactica.ID + ":blessed_night";

    private final ContainerData data;
    /** Nulo no cliente. */
    private final TelescopeBlockEntity telescope;

    public TelescopeMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, buf.readBlockPos(), new SimpleContainerData(3), null);
    }

    public TelescopeMenu(int id, Inventory inventory, TelescopeBlockEntity telescope) {
        this(id, inventory, telescope.getBlockPos(), data(telescope, inventory.player), telescope);
    }

    private TelescopeMenu(int id, Inventory inventory, BlockPos pos, ContainerData data, TelescopeBlockEntity telescope) {
        super(ModRegistry.TELESCOPE_MENU.get(), id, inventory, pos, ModRegistry.GADGETS.get(GadgetBlock.Kind.TELESCOPE).get());
        this.data = data;
        this.telescope = telescope;
        addDataSlots(data);
    }

    private static ContainerData data(TelescopeBlockEntity telescope, Player player) {
        ServerLevel level = (ServerLevel) telescope.getLevel();
        return new ContainerData() {
            @Override
            public int get(int index) {
                long night = NightSky.night(level);
                if (index == 0) {
                    return serverState(telescope, player);
                }
                if (index == 1) {
                    return NightSky.constellations(level, night);
                }
                int showers = 0;
                for (int i = 0; i < FORECAST; i++) {
                    showers |= NightSky.showerOn(level, night + i) ? 1 << i : 0;
                }
                return showers;
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 3;
            }
        };
    }

    private static int serverState(TelescopeBlockEntity telescope, Player player) {
        if (!telescope.seesSky()) {
            return CLOSED;
        }
        if (!NightSky.isNight(telescope.getLevel())) {
            return DAYLIGHT;
        }
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return kept.contains(TAG) && kept.getLong(TAG) == NightSky.night(telescope.getLevel()) ? BLESSED : READY;
    }

    public int state() {
        return data.get(0);
    }

    public boolean visible(Constellation constellation) {
        return (data.get(1) >> constellation.ordinal() & 1) != 0;
    }

    /** Se chove meteoro daqui a tantas noites. */
    public boolean shower(int nights) {
        return (data.get(2) >> nights & 1) != 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (telescope == null || button < 0 || button >= Constellation.values().length || state() != READY || !visible(Constellation.values()[button])) {
            return false;
        }
        // Fica fora do que some quando o jogador morre.
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putLong(TAG, NightSky.night(telescope.getLevel()));
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        for (Constellation.Gift gift : Constellation.values()[button].gifts()) {
            player.addEffect(new MobEffectInstance(gift.effect(), Config.BLESSING_MINUTES.get() * 1200, gift.amplifier(), true, false, true));
        }
        telescope.getLevel().playSound(null, pos, ModSounds.STAR_FORM.get(), SoundSource.PLAYERS, 0.6F, 1.4F);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}

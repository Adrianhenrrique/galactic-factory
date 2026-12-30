package br.com.fabricagalactica.client;

import br.com.fabricagalactica.armor.ArmorPower;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.armor.ConstellationArmorItem;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.tool.StarTool;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A tecla que abre a armadura, e a carga dela ao lado da barra de itens. */
final class ArmorKey {
    static final KeyMapping KEY = new KeyMapping("key.fabrica_galactica.armor", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N,
            "key.categories.fabrica_galactica");
    static final KeyMapping POWER = new KeyMapping("key.fabrica_galactica.armor_power", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H,
            "key.categories.fabrica_galactica");
    private static final int BAR = 40;

    private ArmorKey() {}

    static void register(RegisterKeyMappingsEvent event) {
        event.register(KEY);
        event.register(POWER);
        ConstellationArmorItem.power = Component.keybind(POWER.getName());
        ConstellationArmorItem.key = Component.keybind(KEY.getName());
    }

    /** Nulo até o primeiro tick no mundo: quem entra já vestido não precisa do aviso. */
    private static Boolean wore;

    /** Vestiu a primeira peça e ela está vazia: diz qual é a tecla. */
    private static void teach() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            wore = null;
            return;
        }
        boolean wearing = ArmorSuit.wearing(player);
        if (wearing && Boolean.FALSE.equals(wore) && ArmorSuit.SLOTS.stream().allMatch(slot -> ArmorSuit.modules(ArmorSuit.worn(player, slot)).isEmpty())) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.armor.teach", KEY.getTranslatedKeyMessage()), true);
        }
        wore = wearing;
    }

    static void tick(ClientTickEvent.Post event) {
        teach();
        while (KEY.consumeClick()) {
            PacketDistributor.sendToServer(new Packets.OpenArmor());
        }
        while (POWER.consumeClick()) {
            PacketDistributor.sendToServer(new Packets.UseArmor(Minecraft.getInstance().player.isShiftKeyDown()));
        }
    }

    static void hud(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator() || !ClientConfig.ARMOR_HUD.get()) {
            return;
        }
        // A ferramenta na mão entra na conta: a energia é uma só.
        ItemStack tool = StarTool.held(minecraft.player);
        long capacity = ArmorSuit.capacity(minecraft.player) + (tool.isEmpty() ? 0 : ArmorSuit.capacity(tool));
        if (capacity == 0) {
            return;
        }
        double filled = (double) (ArmorSuit.energy(minecraft.player) + ArmorSuit.energy(tool)) / capacity;
        // O indicador de golpe pode ficar ao lado da barra de itens.
        int x = graphics.guiWidth() / 2 + (minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR ? 120 : 98);
        int y = graphics.guiHeight() - 14;
        int color = filled < 0.1 ? DeviceScreen.RED : DeviceScreen.CYAN;
        TelescopeScreen.star(graphics, x + 3, y + 3, 3, color);
        graphics.fill(x + 10, y, x + 10 + BAR, y + 7, DeviceScreen.LINE);
        graphics.fill(x + 11, y + 1, x + 9 + BAR, y + 6, DeviceScreen.DARK);
        graphics.fill(x + 11, y + 1, x + 11 + (int) Math.round((BAR - 2) * Math.min(1, filled)), y + 6, color);
        String text = filled > 0 && filled < 0.01 ? "<1%" : (int) (filled * 100) + "%";
        graphics.drawString(minecraft.font, text, x + 10, y - 10, color, true);
        if (ArmorPower.complete(minecraft.player)) {
            power(graphics, minecraft, delta, false, x + 38);
            power(graphics, minecraft, delta, true, x + 47);
        }
    }

    /** Uma estrela para cada poder: enche de baixo para cima enquanto recarrega, e brilha pronta. */
    private static void power(GuiGraphics graphics, Minecraft minecraft, DeltaTracker delta, boolean burst, int x) {
        int y = graphics.guiHeight() - 21;
        float wait = minecraft.player.getCooldowns().getCooldownPercent(ArmorPower.clock(burst), delta.getGameTimeDeltaPartialTick(false));
        int color = burst ? DeviceScreen.MAGENTA : DeviceScreen.CYAN;
        TelescopeScreen.star(graphics, x, y, 3, 0xFF3A3160);
        int top = y - 3 + Math.round(7 * wait);
        graphics.enableScissor(x - 4, top, x + 5, y + 4);
        TelescopeScreen.star(graphics, x, y, 3, color);
        graphics.disableScissor();
    }
}

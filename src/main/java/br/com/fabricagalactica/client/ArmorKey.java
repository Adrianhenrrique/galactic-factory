package br.com.fabricagalactica.client;

import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.armor.ConstellationArmorItem;
import br.com.fabricagalactica.net.Packets;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A tecla que abre a armadura, e a carga dela ao lado da barra de itens. */
final class ArmorKey {
    static final KeyMapping KEY = new KeyMapping("key.fabrica_galactica.armor", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N,
            "key.categories.fabrica_galactica");
    private static final int BAR = 40;

    private ArmorKey() {}

    static void register(RegisterKeyMappingsEvent event) {
        event.register(KEY);
        ConstellationArmorItem.key = Component.keybind(KEY.getName());
    }

    static void tick(ClientTickEvent.Post event) {
        while (KEY.consumeClick()) {
            PacketDistributor.sendToServer(new Packets.OpenArmor());
        }
    }

    static void hud(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator() || !ClientConfig.ARMOR_HUD.get()) {
            return;
        }
        long capacity = ArmorSuit.capacity(minecraft.player);
        if (capacity == 0) {
            return;
        }
        double filled = (double) ArmorSuit.energy(minecraft.player) / capacity;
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
    }
}

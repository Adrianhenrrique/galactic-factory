package br.com.fabricagalactica.client;

import br.com.fabricagalactica.item.StarControllerItem;
import br.com.fabricagalactica.net.Packets;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A tecla que abre o Controle Estelar. Dá para trocar nos controles do jogo. */
final class ControllerKey {
    static final KeyMapping KEY = new KeyMapping("key.fabrica_galactica.controller", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y,
            "key.categories.fabrica_galactica");

    private ControllerKey() {}

    static void register(RegisterKeyMappingsEvent event) {
        event.register(KEY);
        StarControllerItem.key = Component.keybind(KEY.getName());
    }

    static void tick(ClientTickEvent.Post event) {
        while (KEY.consumeClick()) {
            PacketDistributor.sendToServer(new Packets.OpenController());
        }
    }
}

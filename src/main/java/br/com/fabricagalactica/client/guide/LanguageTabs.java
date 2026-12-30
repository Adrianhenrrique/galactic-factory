package br.com.fabricagalactica.client.guide;

import br.com.fabricagalactica.client.ClientConfig.ModLanguageChoice;
import br.com.fabricagalactica.client.ModLanguage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** As etiquetas EN e PT na lateral do livro: trocam o idioma do mod sem mexer no do jogo. */
final class LanguageTabs {
    private static final int WIDTH = 23;
    private static final int HEIGHT = 14;
    private static final ModLanguageChoice[] CHOICES = {ModLanguageChoice.ENGLISH, ModLanguageChoice.PORTUGUESE};
    private static final String[] NAMES = {"EN", "PT"};

    private LanguageTabs() {}

    /** {@code right} é a borda do livro e {@code y} o topo da primeira. Devolve o nome do idioma apontado, ou nulo. */
    static ModLanguageChoice draw(GuiGraphics graphics, Font font, int right, int y, int mouseX, int mouseY) {
        ModLanguageChoice pointed = null;
        boolean portuguese = ModLanguage.portuguese();
        for (int i = 0; i < CHOICES.length; i++) {
            int top = y + i * (HEIGHT + 2);
            boolean active = portuguese == (i == 1);
            boolean over = at(right, y, mouseX, mouseY) == i;
            int left = right - WIDTH - (active || over ? 1 : -2);
            graphics.fill(left, top, right, top + HEIGHT, active ? 0xFF6FF2E0 : over ? 0xFFD6A03E : 0xFF7A4F1C);
            graphics.fill(left + 1, top + 1, right, top + HEIGHT - 1, active ? 0xFF3A2A70 : 0xFF1F1840);
            graphics.drawString(font, NAMES[i], left + 6, top + 3, active ? 0xFF6FF2E0 : 0xFFA79FD6, false);
            if (over) {
                pointed = CHOICES[i];
            }
        }
        return pointed;
    }

    /** Troca o idioma se o clique foi em uma delas. */
    static boolean click(int right, int y, double mouseX, double mouseY) {
        int index = at(right, y, mouseX, mouseY);
        if (index < 0) {
            return false;
        }
        ModLanguage.pick(CHOICES[index]);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
        return true;
    }

    private static int at(int right, int y, double mouseX, double mouseY) {
        int index = (int) Math.floor((mouseY - y) / (HEIGHT + 2));
        return mouseX >= right - WIDTH && mouseX < right && index >= 0 && index < CHOICES.length && (mouseY - y) % (HEIGHT + 2) < HEIGHT ? index : -1;
    }
}

package br.com.fabricagalactica.client;

import br.com.fabricagalactica.FabricaGalactica;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/**
 * Troca o idioma só dos textos deste mod. Sem escolha do jogador, o próprio jogo já usa pt_br em
 * português e en_us em qualquer idioma sem tradução.
 */
public final class ModLanguage {
    private ModLanguage() {}

    /** Chamar na thread do cliente, depois de cada recarga de recursos e de cada mudança da opção. */
    static void apply() {
        if (!ClientConfig.SPEC.isLoaded()) {
            return;
        }
        Language current = Language.getInstance();
        Language game = current instanceof Overlay overlay ? overlay.game : current;
        String file = ClientConfig.LANGUAGE.get().file;
        Language wanted = file == null ? game : new Overlay(game, load(file));
        if (wanted != current) {
            Language.inject(wanted);
        }
    }

    /** Se os textos do mod estão saindo em português agora, por escolha ou pelo idioma do jogo. */
    public static boolean portuguese() {
        return Component.translatable("gui.fabrica_galactica.language.code").getString().equals("pt");
    }

    static void cycle() {
        pick(ClientConfig.LANGUAGE.get().next());
    }

    public static void pick(ClientConfig.ModLanguageChoice choice) {
        ClientConfig.LANGUAGE.set(choice);
        ClientConfig.LANGUAGE.save();
        apply();
    }

    private static Map<String, String> load(String file) {
        Map<String, String> texts = new HashMap<>();
        String path = "/assets/" + FabricaGalactica.ID + "/lang/" + file + ".json";
        try (InputStream in = ModLanguage.class.getResourceAsStream(path)) {
            Language.loadFromJson(in, texts::put);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return texts;
    }

    /** Responde pelos textos do mod e repassa todo o resto ao idioma do jogo. */
    private static final class Overlay extends Language {
        private final Language game;
        private final Map<String, String> texts;

        Overlay(Language game, Map<String, String> texts) {
            this.game = game;
            this.texts = texts;
        }

        @Override
        public String getOrDefault(String key, String fallback) {
            String text = texts.get(key);
            return text != null ? text : game.getOrDefault(key, fallback);
        }

        @Override
        public boolean has(String key) {
            return texts.containsKey(key) || game.has(key);
        }

        @Override
        public boolean isDefaultRightToLeft() {
            return game.isDefaultRightToLeft();
        }

        @Override
        public FormattedCharSequence getVisualOrder(FormattedText text) {
            return game.getVisualOrder(text);
        }

        @Override
        public Map<String, String> getLanguageData() {
            Map<String, String> all = new HashMap<>(game.getLanguageData());
            all.putAll(texts);
            return all;
        }

        /** Traduções ricas do NeoForge. Sem repassar, as de outros mods sumiriam. */
        @Override
        public Component getComponent(String key) {
            return texts.containsKey(key) ? null : game.getComponent(key);
        }
    }
}

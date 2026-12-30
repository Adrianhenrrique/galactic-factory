package br.com.fabricagalactica.client;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Preferências de cada jogador. */
public final class ClientConfig {
    public enum ModLanguageChoice implements TranslatableEnum {
        AUTO(null),
        ENGLISH("en_us"),
        PORTUGUESE("pt_br");

        /** Arquivo em assets/fabrica_galactica/lang, ou nulo para seguir o jogo. */
        final String file;

        ModLanguageChoice(String file) {
            this.file = file;
        }

        ModLanguageChoice next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public Component getTranslatedName() {
            return switch (this) {
                case AUTO -> Component.translatable("gui.fabrica_galactica.language.auto");
                case ENGLISH -> Component.literal("English");
                case PORTUGUESE -> Component.literal("Português");
            };
        }
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<ModLanguageChoice> LANGUAGE = BUILDER
            .comment("Language of this mod only. AUTO follows the game language, falling back to English.")
            .defineEnum("language", ModLanguageChoice.AUTO);

    public static final ModConfigSpec.BooleanValue REDUCE_MOTION = BUILDER
            .comment("Keeps this mod's items still and turns off their hand particles.")
            .define("reduceMotion", false);
    public static final ModConfigSpec.IntValue MAX_PARTICLES = BUILDER
            .comment("Most hand particles from this mod's items alive at the same time.")
            .defineInRange("maxParticles", 200, 0, 2_000);
    public static final ModConfigSpec.BooleanValue PAUSE_HIDDEN = BUILDER
            .comment("Rests the animation of this mod's items while they are not on screen. Turn it off if another mod shows them frozen.")
            .define("pauseHiddenAnimations", true);

    public static final ModConfigSpec.IntValue MACHINE_VOLUME = BUILDER
            .comment("Volume of the machines, reactor and star, in percent. 0 turns them off. The game's Blocks slider also applies.")
            .defineInRange("machineVolume", 70, 0, 100);

    public static final ModConfigSpec.EnumValue<ShaderLight.Mode> SHADER_LIGHT = BUILDER
            .comment("How this mod's lights are drawn with an Iris shader pack. OVERLAY adds them over the finished image and looks right in any pack. PACK lets the shader pack draw them.")
            .defineEnum("shaderLight", ShaderLight.Mode.OVERLAY);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> FAVORITES = BUILDER
            .comment("Items marked as favorites in the Star Terminal. In the game, point at an item there and press F.")
            .defineListAllowEmpty("favorites", List.of(), () -> "minecraft:diamond", value -> value instanceof String);

    public static final ModConfigSpec.BooleanValue ARMOR_HUD = BUILDER
            .comment("Shows the energy of the Constellation Armor next to the hotbar.")
            .define("armorEnergyOnScreen", true);
    public static final ModConfigSpec.BooleanValue ARMOR_EFFECTS = BUILDER
            .comment("Draws the wings, the stars and the shield of the Constellation Armor.")
            .define("armorEffects", true);
    public static final ModConfigSpec.IntValue ARMOR_DETAIL = BUILDER
            .comment("How much light the Constellation Armor draws up close: 2 is everything, 1 leaves out the sparks and circles, 0 keeps only the metal, the wings and the shield.")
            .defineInRange("armorEffectsDetail", 2, 0, 2);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {}
}

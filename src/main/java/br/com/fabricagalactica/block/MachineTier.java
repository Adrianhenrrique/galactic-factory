package br.com.fabricagalactica.block;

import br.com.fabricagalactica.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.ItemLike;

/** Nível de uma máquina. É uma propriedade do bloco: subir de nível não mexe no que está dentro dela. */
public enum MachineTier implements StringRepresentable {
    BASIC("basic", "", ChatFormatting.WHITE, 50_000, 1),
    STELLAR("stellar", " II", ChatFormatting.AQUA, 200_000, 1),
    GALACTIC("galactic", " III", ChatFormatting.LIGHT_PURPLE, 800_000, 0.75);

    private final String id;
    private final String numeral;
    private final ChatFormatting color;
    private final int capacity;
    private final double energyPerItem;
    private final String idle;
    private final String running;

    MachineTier(String id, String numeral, ChatFormatting color, int capacity, double energyPerItem) {
        this.id = id;
        this.numeral = numeral;
        this.color = color;
        this.capacity = capacity;
        this.energyPerItem = energyPerItem;
        this.idle = numeral.isEmpty() ? "" : "_" + id;
        this.running = "_on" + idle;
    }

    /** Quantas vezes mais rápida que a básica. */
    public double speed() {
        // A configuração só existe dentro de um mundo.
        boolean loaded = Config.SPEC.isLoaded();
        return switch (this) {
            case BASIC -> 1;
            case STELLAR -> loaded ? Config.STELLAR_SPEED.get() : Config.STELLAR_SPEED.getDefault();
            case GALACTIC -> loaded ? Config.GALACTIC_SPEED.get() : Config.GALACTIC_SPEED.getDefault();
        };
    }

    /** Gasto por tick em relação à básica: acompanha a velocidade, com o desconto do nível. */
    public double cost() {
        return speed() * energyPerItem;
    }

    public int capacity() {
        return capacity;
    }

    /** Entrada por tick, na mesma proporção da capacidade. */
    public int maxReceive() {
        return capacity / 10;
    }

    /** Fim do nome dos modelos deste nível. */
    public String modelSuffix(boolean lit) {
        return lit ? running : idle;
    }

    public ChatFormatting color() {
        return color;
    }

    public MutableComponent name(Component machine) {
        return this == BASIC ? machine.copy() : Component.empty().append(machine).append(numeral).withStyle(color);
    }

    /** Uma linha com o que o nível dá. */
    public Component summary() {
        return Component.translatable("tooltip.fabrica_galactica.tier", numeral.isEmpty() ? "I" : numeral.trim(),
                speed() == Math.rint(speed()) ? String.valueOf((long) speed()) : String.valueOf(speed()), String.format("%,d", capacity)).withStyle(color);
    }

    public static MachineTier of(ItemStack stack) {
        MachineTier tier = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(MachineBlock.TIER);
        return tier == null ? BASIC : tier;
    }

    /** A básica sai sem marca nenhuma, para empilhar com a que vem da bancada. */
    public ItemStack stack(ItemLike machine) {
        ItemStack stack = new ItemStack(machine);
        if (this != BASIC) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(MachineBlock.TIER, this));
        }
        return stack;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}

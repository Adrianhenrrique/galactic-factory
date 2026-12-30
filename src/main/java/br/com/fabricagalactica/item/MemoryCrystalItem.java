package br.com.fabricagalactica.item;

import br.com.fabricagalactica.registry.ModRegistry;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Guarda itens de qualquer tipo, sem limite de tipos: só a quantidade total conta. O conteúdo fica salvo no mundo, não no item. */
public class MemoryCrystalItem extends Item {
    private final long capacity;

    public MemoryCrystalItem(long capacity, Properties properties) {
        super(properties);
        this.capacity = capacity;
    }

    public long capacity() {
        return capacity;
    }

    /** O número deste cristal, criado na primeira vez em que ele entra em um Arquivo. */
    public static UUID id(ItemStack stack) {
        UUID id = stack.get(ModRegistry.CRYSTAL.get());
        if (id == null) {
            id = UUID.randomUUID();
            stack.set(ModRegistry.CRYSTAL.get(), id);
        }
        return id;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.STORED.get(), 0L) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.clamp(13 * stack.getOrDefault(ModRegistry.STORED.get(), 0L) / capacity, 1, 13);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.STORED.get(), 0L) >= capacity ? 0xFF5A5A : 0x3FD8FF;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.fabrica_galactica.memory_crystal.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.fabrica_galactica.memory_crystal.stored",
                String.format("%,d", stack.getOrDefault(ModRegistry.STORED.get(), 0L)), String.format("%,d", capacity)).withStyle(ChatFormatting.DARK_AQUA));
    }
}

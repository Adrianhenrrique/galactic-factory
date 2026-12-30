package br.com.fabricagalactica.tool;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.armor.ArmorModule;
import br.com.fabricagalactica.armor.ArmorSuit;
import br.com.fabricagalactica.armor.Installed;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A energia das ferramentas, que vem da armadura quando a delas está acabando. */
public final class Tools {
    private static final int STEP = 10;

    private Tools() {}

    public static boolean has(ItemStack stack, ArmorModule module) {
        return ArmorSuit.modules(stack).stream().anyMatch(each -> each.module() == module);
    }

    /** Passa o módulo para o nível seguinte, sem desligar. Devolve o novo. */
    static int next(ItemStack stack, ArmorModule module) {
        List<Installed> all = new ArrayList<>();
        int now = 0;
        for (Installed each : ArmorSuit.modules(stack)) {
            if (each.module() == module) {
                now = each.level() % module.levels() + 1;
                all.add(new Installed(each.star(), module, now));
            } else {
                all.add(each);
            }
        }
        stack.set(ModRegistry.MODULES.get(), List.copyOf(all));
        return now;
    }

    /** Cobra da ferramenta. Com menos que o preço, ela gasta o que tem e apaga. */
    static boolean pay(Player player, ItemStack stack, double cost) {
        int have = ArmorSuit.energy(stack);
        if (have <= 0) {
            return false;
        }
        if (!player.hasInfiniteMaterials()) {
            long price = Math.round(cost * Config.TOOL_COST.get());
            ArmorSuit.setEnergy(stack, (int) Math.max(0, have - price));
            return have >= price;
        }
        return true;
    }

    /** As que estão nas mãos bebem da armadura abaixo da metade. No criativo, uma vazia enche sozinha. */
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % STEP != 0) {
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof StarTool)) {
                continue;
            }
            int most = ArmorSuit.capacity(stack);
            int have = ArmorSuit.energy(stack);
            if (have == 0 && player.hasInfiniteMaterials()) {
                ArmorSuit.setEnergy(stack, most);
            } else if (have < most / 2) {
                ArmorSuit.setEnergy(stack, have + (int) ArmorSuit.lend(player, Math.min(ArmorSuit.TRANSFER, most / 2 - have)));
            }
        }
    }

    /** Carrega as que estão com o jogador, depois da armadura. Devolve quanto entrou. */
    public static int charge(LivingEntity entity, int offer) {
        if (!(entity instanceof Player player)) {
            return 0;
        }
        int left = offer;
        for (int slot = 0; slot < player.getInventory().getContainerSize() && left > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof StarTool) {
                int moved = Math.min(left, ArmorSuit.capacity(stack) - ArmorSuit.energy(stack));
                if (moved > 0) {
                    ArmorSuit.setEnergy(stack, ArmorSuit.energy(stack) + moved);
                    left -= moved;
                }
            }
        }
        return offer - left;
    }
}

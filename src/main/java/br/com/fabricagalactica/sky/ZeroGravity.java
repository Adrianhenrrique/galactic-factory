package br.com.fabricagalactica.sky;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.quest.Quests;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Quem está em um campo de gravidade zero, e o que tirar dele quando sai. */
public final class ZeroGravity {
    /** O campo avisa a cada {@link #RENEW} ticks. Sem aviso por este tempo, o jogador saiu. */
    public static final int RENEW = 5;
    private static final int LASTS = 12;
    private static final int SOFT_LANDING = 160;
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "zero_gravity");
    private static final Map<UUID, Long> INSIDE = new HashMap<>();

    private ZeroGravity() {}

    public static void hold(Player player, boolean fly) {
        if (INSIDE.put(player.getUUID(), player.level().getGameTime() + LASTS) == null && player instanceof ServerPlayer server) {
            Quests.action(server, "zero_gravity");
        }
        set(player, NeoForgeMod.CREATIVE_FLIGHT, fly ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.GRAVITY, fly ? 0 : -0.92, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(player, Attributes.FALL_DAMAGE_MULTIPLIER, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    /** Nunca fica gravado no jogador: se o servidor cair, ele volta normal. */
    private static void set(Player player, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier there = instance.getModifier(ID);
        if (amount == 0) {
            instance.removeModifier(ID);
        } else if (there == null || there.amount() != amount) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(ID, amount, operation));
        }
    }

    public static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }
        Long until = INSIDE.get(player.getUUID());
        // Outra dimensão tem o mesmo relógio, então a conta vale em qualquer uma.
        if (until == null || player.level().getGameTime() <= until) {
            return;
        }
        release(player);
    }

    private static void release(Player player) {
        INSIDE.remove(player.getUUID());
        set(player, NeoForgeMod.CREATIVE_FLIGHT, 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.GRAVITY, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(player, Attributes.FALL_DAMAGE_MULTIPLIER, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (!player.mayFly() && player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        // Saiu no alto: desce devagar em vez de despencar.
        if (!player.onGround() && !player.getAbilities().flying && !player.isSpectator()) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT_LANDING, 0, true, false, true));
        }
    }

    public static void reset() {
        INSIDE.clear();
    }
}

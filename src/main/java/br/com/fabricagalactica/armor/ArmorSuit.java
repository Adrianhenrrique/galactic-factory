package br.com.fabricagalactica.armor;

import br.com.fabricagalactica.Config;
import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.quest.Quests;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.registry.ModSounds;
import br.com.fabricagalactica.tool.StarTool;
import br.com.fabricagalactica.tool.Tools;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** O conjunto vestido: as peças dividem a energia, e cada módulo ligado trabalha daqui, no servidor. */
public final class ArmorSuit {
    /** Na ordem da tela, da cabeça aos pés. */
    public static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    /** FE por tick que cada peça aceita. */
    public static final int TRANSFER = 100_000;

    /** A conta é cobrada de uma vez: mudar a peça a cada tick mandaria a armadura para todos os jogadores sem parar. */
    private static final int BILL = 20;
    private static final int SIGHT = 260;
    private static final int SIGHT_RENEW = 230;
    private static final int SOFT_LANDING = 160;
    /** FE por tick, antes do multiplicador da configuração. */
    private static final int SPEED_COST = 10;
    private static final int SIGHT_COST = 5;
    private static final int BREATH_COST = 10;
    private static final int LEAP_COST = 100;
    private static final int LANDING_COST = 40;
    private static final int HEAL_COST = 2_000;

    private static final class State {
        private long bill;
        private boolean flight;
        /** Voando com as asas, para o som de quando elas abrem. */
        private boolean wings;
        private boolean powered = true;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private ArmorSuit() {}

    // Uma peça.

    public static List<Installed> modules(ItemStack piece) {
        return piece.getOrDefault(ModRegistry.MODULES.get(), List.of());
    }

    /** Força do módulo nesta peça, zero se não tem ou está desligado. */
    public static int level(ItemStack piece, ArmorModule module) {
        for (Installed each : modules(piece)) {
            if (each.module() == module) {
                return each.level();
            }
        }
        return 0;
    }

    public static int energy(ItemStack piece) {
        return piece.getOrDefault(ModRegistry.ENERGY.get(), 0);
    }

    public static int capacity(ItemStack piece) {
        // Um item pode ser olhado antes de entrar em um mundo, sem a configuração do servidor.
        boolean ready = Config.SPEC.isLoaded();
        if (piece.getItem() instanceof StarTool) {
            return ready ? Config.TOOL_ENERGY.get() : Config.TOOL_ENERGY.getDefault();
        }
        long all = ready ? Config.ARMOR_ENERGY.get() : Config.ARMOR_ENERGY.getDefault();
        if (level(piece, ArmorModule.ENERGY) > 0) {
            all += ready ? Config.ARMOR_ENERGY_MODULE.get() : Config.ARMOR_ENERGY_MODULE.getDefault();
        }
        return (int) Math.min(all, Integer.MAX_VALUE);
    }

    public static void setEnergy(ItemStack piece, int amount) {
        int now = Math.clamp(amount, 0, capacity(piece));
        if (now != energy(piece)) {
            piece.set(ModRegistry.ENERGY.get(), now);
        }
    }

    // O conjunto.

    /** A peça vestida ali, ou vazio se não for desta armadura. */
    public static ItemStack worn(LivingEntity entity, EquipmentSlot slot) {
        ItemStack stack = entity.getItemBySlot(slot);
        return stack.getItem() instanceof ConstellationArmorItem ? stack : ItemStack.EMPTY;
    }

    public static boolean wearing(LivingEntity entity) {
        for (EquipmentSlot slot : SLOTS) {
            if (!worn(entity, slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static long energy(LivingEntity entity) {
        long all = 0;
        for (EquipmentSlot slot : SLOTS) {
            all += energy(worn(entity, slot));
        }
        return all;
    }

    public static long capacity(LivingEntity entity) {
        long all = 0;
        for (EquipmentSlot slot : SLOTS) {
            ItemStack piece = worn(entity, slot);
            all += piece.isEmpty() ? 0 : capacity(piece);
        }
        return all;
    }

    /** A maior força deste módulo no conjunto. */
    public static int level(LivingEntity entity, ArmorModule module) {
        int most = 0;
        for (EquipmentSlot slot : SLOTS) {
            most = Math.max(most, level(worn(entity, slot), module));
        }
        return most;
    }

    /** Em quantas peças o módulo está ligado. */
    public static int count(LivingEntity entity, ArmorModule module) {
        int count = 0;
        for (EquipmentSlot slot : SLOTS) {
            count += level(worn(entity, slot), module) > 0 ? 1 : 0;
        }
        return count;
    }

    /** Se os módulos têm de onde tirar energia. No criativo, sempre. */
    public static boolean powered(LivingEntity entity) {
        return entity instanceof Player player && player.hasInfiniteMaterials() || energy(entity) > 0;
    }

    /** Carrega as peças vestidas, da mais vazia para a mais cheia, e depois as ferramentas. Devolve quanto entrou. */
    public static int charge(LivingEntity entity, int offer) {
        int left = offer;
        for (int turn = 0; turn < SLOTS.size() && left > 0; turn++) {
            ItemStack emptiest = ItemStack.EMPTY;
            for (EquipmentSlot slot : SLOTS) {
                ItemStack piece = worn(entity, slot);
                if (!piece.isEmpty() && energy(piece) < capacity(piece) && (emptiest.isEmpty() || energy(piece) < energy(emptiest))) {
                    emptiest = piece;
                }
            }
            if (emptiest.isEmpty()) {
                break;
            }
            // O que sobrar para as outras voltas é repartido: ninguém enche sozinho enquanto as outras esperam.
            int moved = Math.min((left + SLOTS.size() - turn - 1) / (SLOTS.size() - turn), capacity(emptiest) - energy(emptiest));
            setEnergy(emptiest, energy(emptiest) + moved);
            left -= moved;
        }
        return offer - left + Tools.charge(entity, left);
    }

    /** Passa energia da armadura para uma ferramenta. Devolve quanto saiu. */
    public static long lend(Player player, long amount) {
        return player.hasInfiniteMaterials() ? 0 : drain(player, amount);
    }

    /** Tira do conjunto, começando pela peça mais cheia. Devolve quanto saiu. */
    private static long drain(Player player, long amount) {
        long left = amount;
        while (left > 0) {
            ItemStack fullest = ItemStack.EMPTY;
            for (EquipmentSlot slot : SLOTS) {
                ItemStack piece = worn(player, slot);
                if (energy(piece) > energy(fullest)) {
                    fullest = piece;
                }
            }
            if (energy(fullest) == 0) {
                break;
            }
            int moved = (int) Math.min(left, energy(fullest));
            setEnergy(fullest, energy(fullest) - moved);
            left -= moved;
        }
        return amount - left;
    }

    private static void bill(Player player, double cost) {
        if (!player.hasInfiniteMaterials()) {
            STATES.computeIfAbsent(player.getUUID(), id -> new State()).bill += Math.round(cost * Config.ARMOR_COST.get());
        }
    }

    /** Cobra tudo de uma vez, ou nada se não der. */
    static boolean pay(ServerPlayer player, int cost) {
        if (player.hasInfiniteMaterials()) {
            return true;
        }
        settle(player, STATES.computeIfAbsent(player.getUUID(), id -> new State()));
        long price = Math.round(cost * Config.ARMOR_COST.get());
        if (energy(player) < Math.max(1, price)) {
            return false;
        }
        drain(player, price);
        return true;
    }

    /** Paga o que o conjunto gastou desde a última vez. */
    private static void settle(Player player, State state) {
        if (state.bill > 0) {
            drain(player, state.bill);
            state.bill = 0;
        }
    }

    // O trabalho dos módulos.

    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        State state = STATES.get(player.getUUID());
        boolean wearing = wearing(player) && player.isAlive() && !player.isSpectator();
        if (!wearing && state == null) {
            return;
        }
        if (state == null) {
            state = new State();
            STATES.put(player.getUUID(), state);
        }
        if (player.tickCount % BILL == 0) {
            settle(player, state);
            if (wearing) {
                sunlight(player);
            }
        }
        boolean on = wearing && powered(player);
        attributes(player, state, on);
        ArmorGifts.tick(player, on);
        boolean wings = state.flight && player.getAbilities().flying;
        if (wings && !state.wings) {
            player.level().playSound(null, player.blockPosition(), ModSounds.ARMOR_WINGS.get(), SoundSource.PLAYERS, 0.6F, 1);
        }
        state.wings = wings;
        if (on) {
            sustain(player);
        } else {
            sight(player, false);
        }
        if (wearing && !on && state.powered && SLOTS.stream().anyMatch(slot -> !modules(worn(player, slot)).isEmpty())) {
            player.displayClientMessage(Component.translatable("message.fabrica_galactica.armor.empty"), true);
            player.playNotifySound(ModSounds.ARMOR_EMPTY.get(), SoundSource.PLAYERS, 0.7F, 1);
        }
        state.powered = on || !wearing;
        if (!wearing) {
            ArmorGifts.off(player);
            STATES.remove(player.getUUID());
        }
    }

    private static void attributes(ServerPlayer player, State state, boolean on) {
        boolean flight = on && Config.ARMOR_FLIGHT.get() && level(player, ArmorModule.FLIGHT) > 0;
        int speed = on ? level(player, ArmorModule.SPEED) : 0;
        int leap = on ? level(player, ArmorModule.LEAP) : 0;
        boolean landing = on && level(player, ArmorModule.LANDING) > 0;
        set(player, NeoForgeMod.CREATIVE_FLIGHT, "armor_flight", flight ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, "armor_speed", speed * Config.ARMOR_SPEED.get(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.JUMP_STRENGTH, "armor_leap", leap * 0.12, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.SAFE_FALL_DISTANCE, "armor_leap", leap * 2.5, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.STEP_HEIGHT, "armor_leap", leap > 0 ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.FALL_DAMAGE_MULTIPLIER, "armor_landing", landing ? -1 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (state.flight && !flight) {
            ground(player);
        } else if (flight && !state.flight) {
            Quests.action(player, "armor_flight");
        }
        state.flight = flight;
    }

    /** Perdeu o voo no ar: desce devagar em vez de despencar. */
    private static void ground(ServerPlayer player) {
        boolean flying = player.getAbilities().flying;
        if (!player.mayFly() && flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            if (!player.onGround()) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT_LANDING, 0, true, false, true));
            }
        }
    }

    private static void sustain(ServerPlayer player) {
        if (player.getAbilities().flying && level(player, ArmorModule.FLIGHT) > 0) {
            bill(player, Config.ARMOR_FLIGHT_COST.get());
        }
        int speed = level(player, ArmorModule.SPEED);
        if (speed > 0 && player.getKnownMovement().horizontalDistanceSqr() > 1.0E-3 && !player.isPassenger()) {
            bill(player, SPEED_COST * speed);
        }
        if (level(player, ArmorModule.BREATHING) > 0 && player.isUnderWater()) {
            player.setAirSupply(player.getMaxAirSupply());
            bill(player, BREATH_COST);
        }
        sight(player, level(player, ArmorModule.NIGHT_VISION) > 0);
        if (level(player, ArmorModule.REGENERATION) > 0 && player.tickCount % Config.ARMOR_HEAL_TICKS.get() == 0 && player.getHealth() < player.getMaxHealth()) {
            player.heal(1);
            ArmorGifts.healed(player);
            bill(player, HEAL_COST);
        }
    }

    private static void sight(ServerPlayer player, boolean on) {
        MobEffectInstance now = player.getEffect(MobEffects.NIGHT_VISION);
        // Uma poção de verdade dura mais que a nossa, e fica como está.
        if (on) {
            bill(player, SIGHT_COST);
            if (now == null || now.getDuration() < SIGHT_RENEW && !now.isInfiniteDuration()) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT, 0, true, false, false));
            }
        } else if (now != null && now.isAmbient() && !now.showIcon() && now.getDuration() <= SIGHT && !now.isInfiniteDuration()) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    private static void sunlight(ServerPlayer player) {
        Level level = player.level();
        if (level(player, ArmorModule.SUNLIGHT) == 0 || !level.dimensionType().hasSkyLight() || !level.canSeeSky(BlockPos.containing(player.getEyePosition()))) {
            return;
        }
        charge(player, (int) Math.min(Integer.MAX_VALUE, (long) (level.isDay() ? Config.ARMOR_DAY : Config.ARMOR_NIGHT).get() * BILL));
    }

    public static void damaged(LivingDamageEvent.Pre event) {
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || event.getNewDamage() <= 0) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            event.setNewDamage(ArmorGifts.share(event.getEntity(), event.getNewDamage()));
            return;
        }
        if (ArmorPower.light(player)) {
            event.setNewDamage(0);
            return;
        }
        if (ArmorGifts.fireproof(player, event.getSource())) {
            event.setNewDamage(0);
            return;
        }
        event.setNewDamage(ArmorGifts.share(player, event.getNewDamage()));
        int shields = count(player, ArmorModule.DEFENSE);
        if (shields == 0 || !powered(player)) {
            return;
        }
        float held = event.getNewDamage() * (float) Math.min(0.95, shields * Config.ARMOR_DEFENSE.get());
        if (!player.hasInfiniteMaterials()) {
            settle(player, STATES.computeIfAbsent(player.getUUID(), id -> new State()));
            double price = Config.ARMOR_DEFENSE_COST.get() * Config.ARMOR_COST.get();
            long cost = (long) Math.ceil(held * price);
            // Sem energia para tudo, segura só o que dá para pagar.
            if (cost > 0) {
                held *= (float) drain(player, cost) / cost;
            }
        }
        event.setNewDamage(event.getNewDamage() - held);
        player.level().playSound(null, player.blockPosition(), ModSounds.ARMOR_SHIELD.get(), SoundSource.PLAYERS, 0.5F, 0.9F + player.getRandom().nextFloat() * 0.2F);
    }

    public static void jumped(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && powered(player)) {
            int leap = level(player, ArmorModule.LEAP);
            if (leap > 0) {
                bill(player, LEAP_COST * leap);
            }
        }
    }

    public static void landed(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getDistance() > player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)
                && level(player, ArmorModule.LANDING) > 0 && powered(player)) {
            bill(player, LANDING_COST * event.getDistance());
        }
    }

    public static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        ArmorGifts.forget(event.getEntity().getUUID());
        ArmorPower.forget(event.getEntity().getUUID());
        State state = STATES.remove(event.getEntity().getUUID());
        if (state != null) {
            settle(event.getEntity(), state);
        }
    }

    /** Nunca fica gravado no jogador: se o servidor cair, ele volta normal. */
    static void set(Player player, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, name);
        AttributeModifier there = instance.getModifier(id);
        if (amount == 0) {
            if (there != null) {
                instance.removeModifier(id);
            }
        } else if (there == null || there.amount() != amount) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }

    public static void reset() {
        STATES.clear();
        ArmorPower.reset();
        ArmorGifts.reset();
    }
}

package br.com.fabricagalactica.registry;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.MachineType;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, FabricaGalactica.ID);

    /** Som contínuo de cada máquina ligada. */
    public static final Map<MachineType, Supplier<SoundEvent>> MACHINES = new EnumMap<>(MachineType.class);

    static {
        for (MachineType type : MachineType.values()) {
            MACHINES.put(type, sound(type.getSerializedName() + "_loop"));
        }
    }

    public static final Supplier<SoundEvent> REACTOR = sound("reactor_loop");
    public static final Supplier<SoundEvent> STAR = sound("star_loop");
    public static final Supplier<SoundEvent> DWARF_STAR = sound("dwarf_loop");
    public static final Supplier<SoundEvent> REACTOR_IGNITE = sound("reactor_ignite");
    public static final Supplier<SoundEvent> REACTOR_ALARM = sound("reactor_alarm");
    public static final Supplier<SoundEvent> BLACK_HOLE = sound("black_hole_loop");
    public static final Supplier<SoundEvent> MACHINE_START = sound("machine_start");
    public static final Supplier<SoundEvent> MACHINE_STOP = sound("machine_stop");
    public static final Supplier<SoundEvent> MACHINE_UPGRADE = sound("machine_upgrade");
    public static final Supplier<SoundEvent> COLLECTOR_SHOT = sound("collector_shot");
    public static final Supplier<SoundEvent> PRESS_SLAM = sound("press_slam");
    public static final Supplier<SoundEvent> STAR_FORM = sound("star_form");
    public static final Supplier<SoundEvent> STAR_OUT = sound("star_out");
    public static final Supplier<SoundEvent> STAR_COLLAPSE = sound("star_collapse");
    public static final Supplier<SoundEvent> METEOR_CALL = sound("meteor_call");
    public static final Supplier<SoundEvent> METEOR_IMPACT = sound("meteor_impact");
    public static final Supplier<SoundEvent> MAGNET_ON = sound("magnet_on");
    public static final Supplier<SoundEvent> MAGNET_OFF = sound("magnet_off");
    public static final Supplier<SoundEvent> WRENCH = sound("wrench");
    public static final Supplier<SoundEvent> ARMOR_OPEN = sound("armor_open");
    public static final Supplier<SoundEvent> MODULE_IN = sound("module_in");
    public static final Supplier<SoundEvent> MODULE_OUT = sound("module_out");
    public static final Supplier<SoundEvent> MODULE_SWITCH = sound("module_switch");
    public static final Supplier<SoundEvent> ARMOR_DASH = sound("armor_dash");
    public static final Supplier<SoundEvent> ARMOR_BURST = sound("armor_burst");
    public static final Supplier<SoundEvent> ARMOR_WINGS = sound("armor_wings");
    public static final Supplier<SoundEvent> ARMOR_SHIELD = sound("armor_shield");
    public static final Supplier<SoundEvent> ARMOR_EMPTY = sound("armor_empty");
    public static final Supplier<SoundEvent> STAR_SHOT = sound("star_shot");
    public static final Supplier<SoundEvent> HORIZON_CATCH = sound("horizon_catch");
    public static final Supplier<SoundEvent> ARMOR_REWIND = sound("armor_rewind");
    public static final Supplier<SoundEvent> STAR_AWAKE = sound("star_awake");
    public static final Supplier<SoundEvent> METEOR_SLAM = sound("meteor_slam");

    public static final Supplier<SoundEvent> TOOL_SLASH = sound("tool_slash");
    public static final Supplier<SoundEvent> TOOL_BLINK = sound("tool_blink");
    public static final Supplier<SoundEvent> TOOL_SHOT = sound("tool_shot");
    public static final Supplier<SoundEvent> TOOL_WELL = sound("tool_well");

    private ModSounds() {}

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}

package br.com.fabricagalactica.registry;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.entity.CrystalShard;
import br.com.fabricagalactica.entity.FallingStar;
import br.com.fabricagalactica.entity.LightArrow;
import br.com.fabricagalactica.entity.StarGuardian;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, FabricaGalactica.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FabricaGalactica.ID);

    public static final Supplier<EntityType<StarGuardian>> STAR_GUARDIAN = ENTITIES.register("star_guardian",
            () -> EntityType.Builder.of(StarGuardian::new, MobCategory.MONSTER).sized(1.8F, 4.6F).eyeHeight(4.1F).fireImmune()
                    .canSpawnFarFromPlayer().clientTrackingRange(10).build("star_guardian"));
    public static final Supplier<EntityType<CrystalShard>> CRYSTAL_SHARD = ENTITIES.register("crystal_shard",
            () -> EntityType.Builder.<CrystalShard>of(CrystalShard::new, MobCategory.MISC).sized(0.4F, 0.4F).fireImmune().noSave().noSummon()
                    .clientTrackingRange(6).updateInterval(2).build("crystal_shard"));

    public static final Supplier<EntityType<FallingStar>> FALLING_STAR = ENTITIES.register("falling_star",
            () -> EntityType.Builder.<FallingStar>of(FallingStar::new, MobCategory.MISC).sized(0.6F, 0.6F).fireImmune().noSave().noSummon()
                    .clientTrackingRange(6).updateInterval(1).build("falling_star"));

    public static final Supplier<EntityType<LightArrow>> LIGHT_ARROW = ENTITIES.register("light_arrow",
            () -> EntityType.Builder.<LightArrow>of(LightArrow::new, MobCategory.MISC).sized(0.4F, 0.4F).fireImmune().noSave().noSummon()
                    .clientTrackingRange(6).updateInterval(2).build("light_arrow"));

    public static final DeferredItem<DeferredSpawnEggItem> STAR_GUARDIAN_SPAWN_EGG = ITEMS.register("star_guardian_spawn_egg",
            () -> new DeferredSpawnEggItem(STAR_GUARDIAN, 0x261C66, 0xFFAB24, new Item.Properties()));

    private ModEntities() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(STAR_GUARDIAN.get(), StarGuardian.attributes().build()));
    }
}

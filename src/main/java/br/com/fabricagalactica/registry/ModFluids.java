package br.com.fabricagalactica.registry;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.fluid.CosmicLiquidBlock;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Os líquidos: plasma, que queima e vira energia, e nebulosa, que cura e apressa o que cresce. */
public final class ModFluids {
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, FabricaGalactica.ID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, FabricaGalactica.ID);

    /** Um líquido com tudo o que o jogo pede dele. */
    public static final class Liquid {
        public final Supplier<FluidType> type;
        public final Supplier<FlowingFluid> still;
        public final Supplier<FlowingFluid> flowing;
        public final DeferredBlock<CosmicLiquidBlock> block;
        public final DeferredItem<Item> bucket;

        private Liquid(String name, FluidType.Properties properties, boolean hot, int light) {
            type = TYPES.register(name, () -> new FluidType(properties.lightLevel(light).descriptionId("block.fabrica_galactica.liquid_" + name)
                    .sound(SoundActions.BUCKET_FILL, hot ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, hot ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY)));
            still = FLUIDS.register(name, () -> new BaseFlowingFluid.Source(shape(hot)));
            flowing = FLUIDS.register("flowing_" + name, () -> new BaseFlowingFluid.Flowing(shape(hot)));
            block = ModRegistry.BLOCKS.register("liquid_" + name, () -> new CosmicLiquidBlock(still.get(), hot, BlockBehaviour.Properties.of()
                    .mapColor(hot ? MapColor.COLOR_ORANGE : MapColor.COLOR_PURPLE).replaceable().noCollission().strength(100).pushReaction(PushReaction.DESTROY)
                    .noLootTable().liquid().lightLevel(state -> light)));
            bucket = ModRegistry.ITEMS.registerItem(name + "_bucket", item -> new BucketItem(still.get(), item), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET));
        }

        private BaseFlowingFluid.Properties shape(boolean hot) {
            return new BaseFlowingFluid.Properties(type, still, flowing).bucket(bucket).block(block)
                    .slopeFindDistance(hot ? 2 : 4).levelDecreasePerBlock(hot ? 2 : 1).tickRate(hot ? 15 : 8).explosionResistance(100);
        }
    }

    public static final Liquid PLASMA = new Liquid("plasma", FluidType.Properties.create().density(2_000).viscosity(3_000).temperature(8_000)
            .motionScale(0.0023).canSwim(false).canDrown(false), true, 15);
    public static final Liquid NEBULA = new Liquid("nebula", FluidType.Properties.create().density(600).viscosity(800).temperature(80)
            .motionScale(0.008).canDrown(false).canExtinguish(true).fallDistanceModifier(0).supportsBoating(true), false, 10);

    private ModFluids() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
    }
}

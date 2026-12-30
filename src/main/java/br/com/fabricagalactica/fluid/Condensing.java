package br.com.fabricagalactica.fluid;

import br.com.fabricagalactica.FabricaGalactica;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/** O que o Condensador derrete e no quê. Fica em data_maps/item/condensing.json, então datapack e KubeJS podem mudar. */
public record Condensing(Fluid fluid, int amount, int energy) {
    private static final Codec<Condensing> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Condensing::fluid),
            ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(Condensing::amount),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("energy", 4_000).forGetter(Condensing::energy)).apply(i, Condensing::new));
    public static final DataMapType<Item, Condensing> MAP = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "condensing"), Registries.ITEM, CODEC).synced(CODEC, false).build();

    /** Nulo se este item não derrete. */
    public static Condensing of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.getItemHolder().getData(MAP);
    }

    public FluidStack result() {
        return new FluidStack(fluid, amount);
    }
}

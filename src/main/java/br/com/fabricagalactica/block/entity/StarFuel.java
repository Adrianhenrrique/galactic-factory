package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.FabricaGalactica;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/** O que alimenta a estrela e quanta massa dá. Fica em data_maps/item/star_fuel.json, então datapack e KubeJS podem mudar. */
public final class StarFuel {
    /** Vai também para o cliente, que precisa saber o que cabe no slot. */
    public static final DataMapType<Item, Integer> MASS = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "star_fuel"), Registries.ITEM, ExtraCodecs.POSITIVE_INT)
            .synced(ExtraCodecs.POSITIVE_INT, false)
            .build();

    private StarFuel() {}

    public static int mass(ItemStack stack) {
        Integer mass = stack.getItemHolder().getData(MASS);
        return mass == null ? 0 : mass;
    }

    /** Todos os combustíveis, do mais fraco ao mais forte. */
    public static List<ItemStack> all() {
        return BuiltInRegistries.ITEM.getDataMap(MASS).entrySet().stream()
                .sorted(Comparator.comparing(entry -> entry.getValue()))
                .map(entry -> new ItemStack(BuiltInRegistries.ITEM.get(entry.getKey())))
                .toList();
    }
}

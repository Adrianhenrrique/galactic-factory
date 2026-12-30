package br.com.fabricagalactica.compat.jade;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.CableBlock;
import br.com.fabricagalactica.block.DuctBlock;
import br.com.fabricagalactica.block.GeneratorBlock;
import br.com.fabricagalactica.block.MachineBlock;
import br.com.fabricagalactica.block.NebulaGlassBlock;
import br.com.fabricagalactica.block.StarChamberBlock;
import br.com.fabricagalactica.block.StellarFrameBlock;
import br.com.fabricagalactica.block.entity.CableBlockEntity;
import br.com.fabricagalactica.block.entity.DuctBlockEntity;
import br.com.fabricagalactica.block.entity.GeneratorBlockEntity;
import br.com.fabricagalactica.block.entity.MachineBlockEntity;
import br.com.fabricagalactica.block.entity.StarChamberBlockEntity;
import br.com.fabricagalactica.reactor.DwarfReactorBlock;
import br.com.fabricagalactica.reactor.DwarfReactorBlockEntity;
import br.com.fabricagalactica.reactor.ReactorPortBlock;
import br.com.fabricagalactica.reactor.ReactorPortBlockEntity;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Informações na caixa do Jade. A barra de energia e os itens o próprio Jade já mostra; aqui entra o que só o mod sabe.
 * Só é carregada pelo Jade, então o mod continua funcionando sem ele.
 */
@WailaPlugin
public class JadeIntegration implements IWailaPlugin {
    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, name);
    }

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(MachineData.INSTANCE, MachineBlockEntity.class);
        registration.registerBlockDataProvider(GeneratorData.INSTANCE, GeneratorBlockEntity.class);
        registration.registerBlockDataProvider(CableData.INSTANCE, CableBlockEntity.class);
        registration.registerBlockDataProvider(DuctData.INSTANCE, DuctBlockEntity.class);
        registration.registerBlockDataProvider(ReactorTooltip.INSTANCE, DwarfReactorBlockEntity.class);
        registration.registerBlockDataProvider(ReactorTooltip.INSTANCE, ReactorPortBlockEntity.class);
        registration.registerBlockDataProvider(StarData.INSTANCE, StarChamberBlockEntity.class);
        registration.registerBlockDataProvider(StarData.INSTANCE, StellarFrameBlock.class);
        registration.registerBlockDataProvider(StarData.INSTANCE, NebulaGlassBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(MachineTooltip.INSTANCE, MachineBlock.class);
        registration.registerBlockComponent(GeneratorTooltip.INSTANCE, GeneratorBlock.class);
        registration.registerBlockComponent(CableTooltip.INSTANCE, CableBlock.class);
        registration.registerBlockComponent(DuctTooltip.INSTANCE, DuctBlock.class);
        registration.registerBlockComponent(ReactorTooltip.INSTANCE, DwarfReactorBlock.class);
        registration.registerBlockComponent(ReactorTooltip.INSTANCE, ReactorPortBlock.class);
        registration.registerBlockComponent(StarTooltip.INSTANCE, StarChamberBlock.class);
        registration.registerBlockComponent(StarTooltip.INSTANCE, StellarFrameBlock.class);
        registration.registerBlockComponent(StarTooltip.INSTANCE, NebulaGlassBlock.class);
    }
}

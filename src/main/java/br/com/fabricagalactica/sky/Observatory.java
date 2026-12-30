package br.com.fabricagalactica.sky;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.quest.Quests;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** O Observatório abandonado do End. A construção fica em data/fabrica_galactica/worldgen e structure, e um datapack pode trocar. */
public final class Observatory {
    public static final TagKey<Structure> STRUCTURES =
            TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "observatories"));
    private static final int CHECK = 40;

    private Observatory() {}

    /** Percebe quem chegou lá. */
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension() == Level.END
                && (player.tickCount + player.getId()) % CHECK == 0 && !Quests.did(player, "find_observatory")
                && player.serverLevel().structureManager().getStructureWithPieceAt(player.blockPosition(), STRUCTURES).isValid()) {
            Quests.action(player, "find_observatory");
        }
    }
}

package com.thaumaturgicexploration.compat.castersgauntlet;

import com.thaumaturgicexploration.TXConfig;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Optional Caster's Gauntlet support. Nothing here touches Caster's Gauntlet classes unless that mod is loaded.
 * Its parts, recipes, research, models, textures and names live in the built-in pack
 * {@code resourcepacks/casters_gauntlet_compat}, which is only added when Caster's Gauntlet is present and the
 * casters_gauntlet switch is on. Each part also needs its own group (the caps groups, wand_cores for the inlay).
 */
public final class GauntletCompat {
    public static final String CG = "casters_gauntlet";
    private static final String PACK = "resourcepacks/casters_gauntlet_compat";

    private GauntletCompat() {}

    public static void init(IEventBus modBus) {
        if (!ModList.get().isLoaded(CG) || !TXConfig.Group.CASTERS_GAUNTLET.on()) {
            return;
        }
        TXGauntletParts.register(modBus);
        modBus.addListener(GauntletCompat::addPacks);
    }

    private static void addPacks(AddPackFindersEvent event) {
        event.addPackFinders(ThaumaturgicExploration.id(PACK), event.getPackType(), Component.literal("Thaumaturgic Exploration: Caster's Gauntlet"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
        if (event.getPackType() == PackType.SERVER_DATA) {
            GauntletAssemblyPack.addPackFinder(event, ThaumaturgicExploration.MODID);
        }
    }
}

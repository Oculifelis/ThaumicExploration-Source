package com.thaumaturgicexploration.compat.castersgauntlet;

import com.bocha.castersgauntlet.init.CastersGauntletModCreativeTabs;
import com.bocha.castersgauntlet.item.GauntletCapItem;
import com.bocha.castersgauntlet.item.GauntletRodItem;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import com.thaumaturgicexploration.wand.RodBehaviour;
import java.util.List;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sojourner's and Mechanist's finger caps and an amber circuit inlay for the Caster's Gauntlet. The caps mirror the
 * wand caps (0.95 vis cost, craft cost 6); the inlay holds 0.8x the amber wand rod (10 to 8) at the same craft cost 8.
 * What they do while held comes from the same data maps as the wand parts (cap_recharge, vis_trickle), with entries
 * for these gauntlet parts in the compat pack.
 */
final class TXGauntletParts {
    static final DeferredRegister<WandCap> CAPS = DeferredRegister.create(WandCap.REGISTRY_KEY, ThaumaturgicExploration.MODID);
    static final DeferredRegister<WandRod> RODS = DeferredRegister.create(WandRod.REGISTRY_KEY, ThaumaturgicExploration.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThaumaturgicExploration.MODID);

    static final DeferredHolder<WandCap, WandCap> CAP_SOJOURNER = cap("sojourner");
    static final DeferredHolder<WandCap, WandCap> CAP_MECHANIST = cap("mechanist");
    static final DeferredHolder<WandRod, WandRod> ROD_AMBER = RODS.register("gauntlet_amber", () -> new WandRod(8, 8,
            ThaumaturgicExploration.id("textures/models/wand_rod_amber.png"), RodBehaviour::update, true, false, false,
            ThaumaturgicExploration.id("inlay_amber")));

    static final DeferredItem<Item> FINGER_CAPS_SOJOURNER_INERT = ITEMS.registerSimpleItem("finger_caps_sojourner_inert");
    static final DeferredItem<GauntletCapItem> FINGER_CAPS_SOJOURNER = ITEMS.registerItem("finger_caps_sojourner",
            p -> new GauntletCapItem(p, CAP_SOJOURNER));
    static final DeferredItem<Item> FINGER_CAPS_MECHANIST_INERT = ITEMS.registerSimpleItem("finger_caps_mechanist_inert");
    static final DeferredItem<GauntletCapItem> FINGER_CAPS_MECHANIST = ITEMS.registerItem("finger_caps_mechanist",
            p -> new GauntletCapItem(p, CAP_MECHANIST));
    static final DeferredItem<GauntletRodItem> INLAY_AMBER = ITEMS.registerItem("magic_circuit_inlay_amber",
            p -> new GauntletRodItem(p, ROD_AMBER));

    private TXGauntletParts() {}

    private static DeferredHolder<WandCap, WandCap> cap(String name) {
        return CAPS.register("gauntlet_" + name, () -> new WandCap(0.95F, List.of(), 0.95F, 6,
                ThaumaturgicExploration.id("textures/models/wand_cap_" + name + ".png")));
    }

    static void register(IEventBus modBus) {
        CAPS.register(modBus);
        RODS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(TXGauntletParts::fillTab);
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CastersGauntletModCreativeTabs.CASTERS_GAUNTLET.getKey())) {
            event.accept(FINGER_CAPS_SOJOURNER_INERT);
            event.accept(FINGER_CAPS_SOJOURNER);
            event.accept(FINGER_CAPS_MECHANIST_INERT);
            event.accept(FINGER_CAPS_MECHANIST);
            event.accept(INLAY_AMBER);
        }
    }
}

package com.thaumaturgicexploration.compat.castersgauntlet;

import com.bocha.castersgauntlet.init.CastersGauntletModCreativeTabs;
import com.bocha.castersgauntlet.item.GauntletCapItem;
import com.bocha.castersgauntlet.item.GauntletRodItem;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.thaumaturgicexploration.TXConfig.Group;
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

    static final DeferredHolder<WandCap, WandCap> CAP_SOJOURNER = cap(Group.SOJOURNER_CAPS, "sojourner");
    static final DeferredHolder<WandCap, WandCap> CAP_MECHANIST = cap(Group.MECHANIST_CAPS, "mechanist");
    static final DeferredHolder<WandRod, WandRod> ROD_AMBER = !Group.WAND_CORES.on()
            ? DeferredHolder.create(WandRod.REGISTRY_KEY, ThaumaturgicExploration.id("gauntlet_amber"))
            : RODS.register("gauntlet_amber", () -> new WandRod(8, 8,
            ThaumaturgicExploration.id("textures/models/wand_rod_amber.png"), RodBehaviour::update, true, false, false,
            ThaumaturgicExploration.id("inlay_amber")));

    static final DeferredItem<Item> FINGER_CAPS_SOJOURNER_INERT = item(Group.SOJOURNER_CAPS, "finger_caps_sojourner_inert", Item::new);
    static final DeferredItem<GauntletCapItem> FINGER_CAPS_SOJOURNER = item(Group.SOJOURNER_CAPS, "finger_caps_sojourner",
            p -> new GauntletCapItem(p, CAP_SOJOURNER));
    static final DeferredItem<Item> FINGER_CAPS_MECHANIST_INERT = item(Group.MECHANIST_CAPS, "finger_caps_mechanist_inert", Item::new);
    static final DeferredItem<GauntletCapItem> FINGER_CAPS_MECHANIST = item(Group.MECHANIST_CAPS, "finger_caps_mechanist",
            p -> new GauntletCapItem(p, CAP_MECHANIST));
    static final DeferredItem<GauntletRodItem> INLAY_AMBER = item(Group.WAND_CORES, "magic_circuit_inlay_amber",
            p -> new GauntletRodItem(p, ROD_AMBER));

    private TXGauntletParts() {}

    private static <I extends Item> DeferredItem<I> item(Group group, String name, java.util.function.Function<Item.Properties, I> factory) {
        return group.on() ? ITEMS.registerItem(name, factory) : DeferredItem.createItem(ThaumaturgicExploration.id(name));
    }

    private static DeferredHolder<WandCap, WandCap> cap(Group group, String name) {
        if (!group.on()) {
            return DeferredHolder.create(WandCap.REGISTRY_KEY, ThaumaturgicExploration.id("gauntlet_" + name));
        }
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
            for (DeferredItem<?> item : java.util.List.of(FINGER_CAPS_SOJOURNER_INERT, FINGER_CAPS_SOJOURNER,
                    FINGER_CAPS_MECHANIST_INERT, FINGER_CAPS_MECHANIST, INLAY_AMBER)) {
                if (item.isBound()) {
                    event.accept(item);
                }
            }
        }
    }
}

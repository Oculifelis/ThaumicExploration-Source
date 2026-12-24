package com.thaumaturgicexploration;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import com.thaumaturgicexploration.compat.castersgauntlet.GauntletCompat;
import com.thaumaturgicexploration.boots.BootEvents;
import com.thaumaturgicexploration.brain.SoulCrucibleBlockEntity;
import com.thaumaturgicexploration.brazier.BrazierTickets;
import com.thaumaturgicexploration.brazier.PendingWarp;
import com.thaumaturgicexploration.trinket.FloatingCandleBlockEntity;
import com.thaumaturgicexploration.wand.RodEvents;
import com.thaumaturgicexploration.boots.TXBoots;
import com.thaumaturgicexploration.taint.TXTaint;
import com.thaumaturgicexploration.trinket.TXCurios;
import com.thaumaturgicexploration.wand.TXCaps;
import com.thaumaturgicexploration.wand.TXRods;
import com.thaumaturgicexploration.TXConfig.Group;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

/** Thaumic Exploration (GTNH 1.5.29), ported from the Thaumcraft 4 addon to Thaumaturge (NeoForge 26.1.2). */
@Mod(ThaumaturgicExploration.MODID)
public final class ThaumaturgicExploration {
    public static final String MODID = "thaumaturgicexploration";
    public static final Logger LOG = LogUtils.getLogger();
    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MODID);

    public ThaumaturgicExploration(IEventBus modBus, ModContainer container) {
        // The startup config is read here, before anything registers, so the switches hold for the whole run.
        container.registerConfig(ModConfig.Type.STARTUP, TXConfig.SPEC, TXConfig.FILE);
        CONDITIONS.register("feature", () -> FeatureCondition.CODEC);
        CONDITIONS.register(modBus);
        TXRegistry.register(modBus);
        SelfTest.register();
        TXRods.register(modBus);
        TXCaps.register(modBus);
        GauntletCompat.init(modBus);
        TXBoots.register(modBus);
        TXTaint.register(modBus);
        RodEvents.register();
        modBus.addListener(BrazierTickets::onRegister);
        modBus.addListener(TXDataMaps::register);
        if (Group.TRINKETS.on()) {
            NeoForge.EVENT_BUS.addListener(TXCurios::onCurioAttributes);
            NeoForge.EVENT_BUS.addListener(FloatingCandleBlockEntity::onChunkLoad);
        }
        if (Group.BOOTS.on()) {
            NeoForge.EVENT_BUS.addListener(BootEvents::onAttributes);
            NeoForge.EVENT_BUS.addListener(BootEvents::onJump);
            NeoForge.EVENT_BUS.addListener(BootEvents::onPlayerTick);
        }
        if (Group.SOJOURNER_CAPS.on() || Group.MECHANIST_CAPS.on()) {
            NeoForge.EVENT_BUS.addListener(TXCaps::onPlayerTick);
        }
        if (Group.TAINT_CHARMS.on()) {
            NeoForge.EVENT_BUS.addListener(TXTaint::onIncomingDamage);
            NeoForge.EVENT_BUS.addListener(TXTaint::onDamaged);
        }
        if (Group.ENCHANTMENTS.on()) {
            NeoForge.EVENT_BUS.addListener(TXTaint::onEnderTeleport);
            NeoForge.EVENT_BUS.addListener(TXTaint::onPearlTeleport);
            NeoForge.EVENT_BUS.addListener(TXTaint::onEntityTick);
        }
        if (Group.WAND_CORES.on()) {
            NeoForge.EVENT_BUS.addListener(RodEvents::onDeath);
            NeoForge.EVENT_BUS.addListener(RodEvents::onDamage);
        }
        if (Group.SOUL_CRUCIBLE.on()) {
            NeoForge.EVENT_BUS.addListener(ThaumaturgicExploration::onDrops);
        }
        NeoForge.EVENT_BUS.addListener(PendingWarp::onLogin);
    }

    /** As in the original, a mob the Crucible of Souls kills gives essentia instead of its drops. */
    private static void onDrops(LivingDropsEvent event) {
        if (event.getSource().is(SoulCrucibleBlockEntity.DAMAGE)) {
            event.setCanceled(true);
        }
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}

package com.thaumaturgicexploration.client;

import com.thaumaturgicexploration.TXRegistry;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Block entity renderers: what moves on the mod's blocks. A switched-off group has none. */
@EventBusSubscriber(modid = ThaumaturgicExploration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class TXRenderers {
    @SubscribeEvent
    static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (TXRegistry.BOUND_JAR_BE.isBound()) {
            event.registerBlockEntityRenderer(TXRegistry.BOUND_JAR_BE.get(), BoundJarRenderer::new);
        }
        if (TXRegistry.BOUND_CHEST_BE.isBound()) {
            event.registerBlockEntityRenderer(TXRegistry.BOUND_CHEST_BE.get(), BoundChestRenderer::new);
        }
        if (TXRegistry.THINK_TANK_BE.isBound()) {
            event.registerBlockEntityRenderer(TXRegistry.THINK_TANK_BE.get(), ThinkTankRenderer::new);
        }
        if (TXRegistry.SOUL_CRUCIBLE_BE.isBound()) {
            event.registerBlockEntityRenderer(TXRegistry.SOUL_CRUCIBLE_BE.get(), SoulCrucibleRenderer::new);
        }
        if (TXRegistry.FLOATING_CANDLE_BE.isBound()) {
            event.registerBlockEntityRenderer(TXRegistry.FLOATING_CANDLE_BE.get(), FloatingCandleRenderer::new);
        }
        if (TXRegistry.REPLICATOR_BE.isBound()) {
            event.registerBlockEntityRenderer(TXRegistry.REPLICATOR_BE.get(), ReplicatorRenderer::new);
        }
    }

    private TXRenderers() {
    }
}

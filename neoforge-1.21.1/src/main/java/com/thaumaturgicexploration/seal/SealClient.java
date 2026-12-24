package com.thaumaturgicexploration.seal;

import com.thaumaturgicexploration.TXRegistry;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** The linked chest seal shows the colour of the seal it was made from: 0 with no colour, (id + 1) / 16 otherwise. */
@EventBusSubscriber(modid = ThaumaturgicExploration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SealClient {
    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        if (!TXRegistry.LINKED_CHEST_SEAL.isBound()) {
            return;
        }
        event.enqueueWork(() -> ItemProperties.register(TXRegistry.LINKED_CHEST_SEAL.get(), ThaumaturgicExploration.id("seal_color"),
                (stack, level, entity, seed) -> {
                    DyeColor color = stack.get(DataComponents.BASE_COLOR);
                    return color == null ? 0F : (color.getId() + 1) / 16F;
                }));
    }

    private SealClient() {
    }
}

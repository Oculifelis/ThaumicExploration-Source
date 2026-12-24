package com.thaumaturgicexploration.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.client.render.blockentity.JarRenderer;
import com.leclowndu93150.thaumaturge.content.essentia.jar.BlockEntityJar;
import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicexploration.seal.BoundJarBlockEntity;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** The essentia standing in a bound jar, drawn the way Thaumaturge draws a warded jar's. */
public final class BoundJarRenderer implements BlockEntityRenderer<BoundJarBlockEntity> {
    public BoundJarRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BoundJarBlockEntity jar, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        List<AspectInstance> held = jar.shownContents().entries();
        if (!held.isEmpty()) {
            JarRenderer.submitFluid(held.getFirst().amount(), BlockEntityJar.CAPACITY, 0xFF000000 | held.getFirst().aspect().value().color(), light,
                    JarRenderer.ANIMATED_GLOW_MATERIAL.sprite(), poseStack, buffers);
        }
    }
}

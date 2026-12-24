package com.thaumaturgicexploration.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.client.render.blockentity.JarRenderer;
import com.leclowndu93150.thaumaturge.content.essentia.jar.BlockEntityJar;
import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicexploration.seal.BoundJarBlockEntity;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The essentia standing in a bound jar, drawn the way Thaumaturge draws a warded jar's. */
public final class BoundJarRenderer implements BlockEntityRenderer<BoundJarBlockEntity, BoundJarRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        int amount;
        int color;
    }

    private final SpriteGetter sprites;

    public BoundJarRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BoundJarBlockEntity jar, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(jar, state, partialTicks, cameraPosition, breakProgress);
        List<AspectInstance> held = jar.shownContents().entries();
        state.amount = held.isEmpty() ? 0 : held.getFirst().amount();
        state.color = held.isEmpty() ? 0 : 0xFF000000 | held.getFirst().aspect().value().color();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.amount > 0) {
            JarRenderer.submitFluid(state.amount, BlockEntityJar.CAPACITY, state.color, state.lightCoords, sprites.get(JarRenderer.ANIMATED_GLOW_SPRITE), poseStack, collector);
        }
    }
}

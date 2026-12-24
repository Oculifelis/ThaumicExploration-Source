package com.thaumaturgicexploration.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicexploration.brain.SoulCrucibleBlockEntity;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The liquid in a Crucible of Souls: it stands as high as the flux waiting to get out, and drops when it does. */
public final class SoulCrucibleRenderer implements BlockEntityRenderer<SoulCrucibleBlockEntity, SoulCrucibleRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        float liquid;
    }

    /** Minecraft's water, tinted the original's purple. */
    private static final int COLOR = 0xFF2A0072;

    private static final SpriteId WATER = new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/water_still"));
    private final SpriteGetter getter;
    /** Looked up once; a resource reload makes a new renderer. */
    private @Nullable TextureAtlasSprite water;

    public SoulCrucibleRenderer(BlockEntityRendererProvider.Context context) {
        this.getter = context.sprites();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SoulCrucibleBlockEntity be, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        state.liquid = be.liquid(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.liquid <= 0) {
            return;
        }
        if (water == null) {
            water = getter.get(WATER);
        }
        // The original's height: from just over the floor to just under the rim.
        collector.submitCustomGeometry(poseStack, Sheets.translucentBlockItemSheet(), (pose, buffer) ->
                Faces.sprite(buffer, pose, Direction.UP, 2, 0, 2, 14, 4.8f + 11 * state.liquid, 14, water, 2, 2, 14, 14, COLOR, state.lightCoords));
    }
}

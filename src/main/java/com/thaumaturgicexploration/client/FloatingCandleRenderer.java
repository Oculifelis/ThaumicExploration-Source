package com.thaumaturgicexploration.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import com.thaumaturgicexploration.trinket.FloatingCandleBlock;
import com.thaumaturgicexploration.trinket.FloatingCandleBlockEntity;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A floating candle, drifting up and down as the original's did. */
public final class FloatingCandleRenderer implements BlockEntityRenderer<FloatingCandleBlockEntity, FloatingCandleRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        float drift;
        @Nullable TextureAtlasSprite sprite;
    }

    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    private static final DyeColor[] COLORS = DyeColor.values();
    private final SpriteGetter getter;
    /** Looked up once per colour; a resource reload makes a new renderer. */
    private final TextureAtlasSprite[] sprites = new TextureAtlasSprite[COLORS.length];

    public FloatingCandleRenderer(BlockEntityRendererProvider.Context context) {
        this.getter = context.sprites();
    }

    @Override
    public AABB getRenderBoundingBox(FloatingCandleBlockEntity candle) {
        return new AABB(candle.getBlockPos()).inflate(0, 0.25, 0);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FloatingCandleBlockEntity be, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        if (be.getLevel() != null && be.getBlockState().getBlock() instanceof FloatingCandleBlock block) {
            state.drift = FloatingCandleBlockEntity.drift(be.getBlockPos(), FloatingCandleBlockEntity.time(be.getLevel(), partialTicks));
            state.sprite = sprite(block.color());
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.sprite == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0, state.drift, 0);
        collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, buffer) -> candle(pose, buffer, state.sprite, state.lightCoords));
        poseStack.popPose();
    }

    private TextureAtlasSprite sprite(DyeColor color) {
        TextureAtlasSprite sprite = sprites[color.ordinal()];
        if (sprite == null) {
            sprite = getter.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, ThaumaturgicExploration.id("block/floating_candle_" + color.getSerializedName())));
            sprites[color.ordinal()] = sprite;
        }
        return sprite;
    }

    private static void candle(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light) {
        for (Direction side : SIDES) {
            Faces.sprite(buffer, pose, side, 6, 4, 6, 10, 12, 10, sprite, 0, 0, 4, 8, -1, light);
        }
        Faces.sprite(buffer, pose, Direction.UP, 6, 4, 6, 10, 12, 10, sprite, 4, 0, 8, 4, -1, light);
        Faces.sprite(buffer, pose, Direction.DOWN, 6, 4, 6, 10, 12, 10, sprite, 4, 0, 8, 4, -1, light);
        // The wick: two flat planes, crossed.
        Faces.sprite(buffer, pose, Direction.NORTH, 7.5f, 12, 8, 8.5f, 13.5f, 8, sprite, 8, 0, 9, 2, -1, light);
        Faces.sprite(buffer, pose, Direction.SOUTH, 7.5f, 12, 8, 8.5f, 13.5f, 8, sprite, 8, 0, 9, 2, -1, light);
        Faces.sprite(buffer, pose, Direction.WEST, 8, 12, 7.5f, 8, 13.5f, 8.5f, sprite, 8, 0, 9, 2, -1, light);
        Faces.sprite(buffer, pose, Direction.EAST, 8, 12, 7.5f, 8, 13.5f, 8.5f, sprite, 8, 0, 9, 2, -1, light);
    }
}

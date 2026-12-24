package com.thaumaturgicexploration.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import com.thaumaturgicexploration.seal.BoundChestBlock;
import com.thaumaturgicexploration.seal.BoundChestBlockEntity;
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
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The lid of a bound chest and the seal on it; the box below is the block's own model. */
public final class BoundChestRenderer implements BlockEntityRenderer<BoundChestBlockEntity, BoundChestRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        float yaw;
        float lid;
        @Nullable TextureAtlasSprite seal;
    }

    private static final RenderType INSIDE = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/entity/chest/normal.png"));
    private final SpriteGetter getter;
    /** Looked up once; a resource reload makes a new renderer. */
    private @Nullable TextureAtlasSprite front;
    private @Nullable TextureAtlasSprite side;
    private @Nullable TextureAtlasSprite top;
    private final TextureAtlasSprite[] seals = new TextureAtlasSprite[DyeColor.values().length];

    public BoundChestRenderer(BlockEntityRendererProvider.Context context) {
        this.getter = context.sprites();
    }

    /** The open lid stands above the block. */
    @Override
    public AABB getRenderBoundingBox(BoundChestBlockEntity chest) {
        return new AABB(chest.getBlockPos()).expandTowards(0, 0.5, 0);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BoundChestBlockEntity be, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        if (front == null) {
            front = sprite("bound_chest_front");
            side = sprite("bound_chest_side");
            top = sprite("bound_chest_top");
        }
        DyeColor color = be.getBlockState().getValue(BoundChestBlock.COLOR);
        if (seals[color.ordinal()] == null) {
            seals[color.ordinal()] = sprite("seal/chest_seal_" + color.getSerializedName());
        }
        state.seal = seals[color.ordinal()];
        state.yaw = 180 - be.getBlockState().getValue(BoundChestBlock.FACING).toYRot();
        state.lid = be.lid(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.seal == null) {
            return;
        }
        poseStack.pushPose();
        turn(poseStack, state.yaw);
        if (state.lid > 0) {
            collector.submitCustomGeometry(poseStack, INSIDE, (pose, buffer) -> boxInside(pose, buffer, state.lightCoords));
        }
        hinge(poseStack, state.lid);
        if (state.lid > 0) {
            collector.submitCustomGeometry(poseStack, INSIDE, (pose, buffer) -> lidInside(pose, buffer, state.lightCoords));
        }
        collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, buffer) -> lid(pose, buffer, front, side, top, state.seal, state.lightCoords));
        poseStack.popPose();
    }

    private TextureAtlasSprite sprite(String name) {
        return getter.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, ThaumaturgicExploration.id("block/" + name)));
    }

    /** Turns the pose to the chest's front. */
    private static void turn(PoseStack poseStack, float yaw) {
        poseStack.translate(0.5F, 0, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.translate(-0.5F, 0, -0.5F);
    }

    /** Moves to the hinge and lifts. The lid eases as a chest's does, up to standing straight. */
    private static void hinge(PoseStack poseStack, float lid) {
        float shut = 1 - lid;
        poseStack.translate(0, 9 / 16F, 15 / 16F);
        poseStack.mulPose(Axis.XP.rotation((1 - shut * shut * shut) * Mth.HALF_PI));
    }

    /** The lid seen from its hinge: the top five pixels of the box, with the seal on its front. */
    private static void lid(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite front, TextureAtlasSprite side, TextureAtlasSprite top, TextureAtlasSprite seal, int light) {
        Faces.sprite(buffer, pose, Direction.NORTH, 1, 0, -14, 15, 5, 0, front, 1, 2, 15, 7, -1, light);
        Faces.sprite(buffer, pose, Direction.SOUTH, 1, 0, -14, 15, 5, 0, side, 1, 2, 15, 7, -1, light);
        Faces.sprite(buffer, pose, Direction.EAST, 1, 0, -14, 15, 5, 0, side, 1, 2, 15, 7, -1, light);
        Faces.sprite(buffer, pose, Direction.WEST, 1, 0, -14, 15, 5, 0, side, 1, 2, 15, 7, -1, light);
        Faces.sprite(buffer, pose, Direction.UP, 1, 0, -14, 15, 5, 0, top, 1, 1, 15, 15, -1, light);
        Faces.sprite(buffer, pose, Direction.NORTH, 5.5f, -3, -14.4f, 10.5f, 2, -14, seal, 1, 0, 15, 14, -1, light);
    }

    /** The inside of the lid, from Minecraft's own chest texture. */
    private static void lidInside(PoseStack.Pose pose, VertexConsumer buffer, int light) {
        Faces.face(buffer, pose, Direction.DOWN, 1, 0, -14, 15, 5, 0, 14 / 64F, 0, 28 / 64F, 14 / 64F, -1, light);
    }

    /** The inside of the box, from the same texture. */
    private static void boxInside(PoseStack.Pose pose, VertexConsumer buffer, int light) {
        Faces.face(buffer, pose, Direction.UP, 1, 0, 1, 15, 9, 15, 28 / 64F, 19 / 64F, 42 / 64F, 33 / 64F, -1, light);
    }
}

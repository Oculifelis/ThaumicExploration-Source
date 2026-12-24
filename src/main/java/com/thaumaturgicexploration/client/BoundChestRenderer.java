package com.thaumaturgicexploration.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import com.thaumaturgicexploration.seal.BoundChestBlock;
import com.thaumaturgicexploration.seal.BoundChestBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** The lid of a bound chest and the seal on it; the box below is the block's own model. */
public final class BoundChestRenderer implements BlockEntityRenderer<BoundChestBlockEntity> {
    private static final RenderType INSIDE = RenderType.entityCutout(ResourceLocation.withDefaultNamespace("textures/entity/chest/normal.png"));
    /** Looked up once; a resource reload makes a new renderer. */
    private @Nullable TextureAtlasSprite front;
    private @Nullable TextureAtlasSprite side;
    private @Nullable TextureAtlasSprite top;
    private final TextureAtlasSprite[] seals = new TextureAtlasSprite[DyeColor.values().length];

    public BoundChestRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** The open lid stands above the block. */
    @Override
    public AABB getRenderBoundingBox(BoundChestBlockEntity chest) {
        return new AABB(chest.getBlockPos()).expandTowards(0, 0.5, 0);
    }

    @Override
    public void render(BoundChestBlockEntity chest, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (front == null) {
            front = sprite("bound_chest_front");
            side = sprite("bound_chest_side");
            top = sprite("bound_chest_top");
        }
        BlockState state = chest.getBlockState();
        DyeColor color = state.getValue(BoundChestBlock.COLOR);
        TextureAtlasSprite seal = seals[color.ordinal()];
        if (seal == null) {
            seal = sprite("seal/chest_seal_" + color.getSerializedName());
            seals[color.ordinal()] = seal;
        }
        float lid = chest.lid(partialTick);
        poseStack.pushPose();
        turn(poseStack, 180 - state.getValue(BoundChestBlock.FACING).toYRot());
        if (lid > 0) {
            boxInside(poseStack.last(), buffers.getBuffer(INSIDE), light);
        }
        hinge(poseStack, lid);
        if (lid > 0) {
            lidInside(poseStack.last(), buffers.getBuffer(INSIDE), light);
        }
        lid(poseStack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), front, side, top, seal, light);
        poseStack.popPose();
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ThaumaturgicExploration.id("block/" + name));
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

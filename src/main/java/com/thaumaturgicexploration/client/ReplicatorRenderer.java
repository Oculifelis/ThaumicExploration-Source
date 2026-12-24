package com.thaumaturgicexploration.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import com.thaumaturgicexploration.brain.ReplicatorBlockEntity;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The template turning above a Replicator, and the runes on its sides, as in the original. The runes fill with the
 * colours of the essentia as it comes in; the template grows from nothing while the copy forms.
 */
public final class ReplicatorRenderer implements BlockEntityRenderer<ReplicatorBlockEntity, ReplicatorRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        final int[] filled = new int[4];
        final int[] colors = new int[4];
        float time;
        float scale;
    }

    private static final int FULL_BRIGHT = 0xF000F0;
    /** The order the original gave its sides, one aspect to each. */
    private static final Direction[] SIDES = {Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST};
    private static final SpriteId RUNES = new SpriteId(TextureAtlas.LOCATION_BLOCKS, ThaumaturgicExploration.id("block/replicator_runes"));
    private final ItemModelResolver items;
    private final SpriteGetter getter;
    /** Looked up once; a resource reload makes a new renderer. */
    private @Nullable TextureAtlasSprite runes;

    public ReplicatorRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
        this.getter = context.sprites();
    }

    @Override
    public AABB getRenderBoundingBox(ReplicatorBlockEntity rep) {
        return new AABB(rep.getBlockPos()).expandTowards(0, 1, 0);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ReplicatorBlockEntity rep, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(rep, state, partialTicks, cameraPosition, breakProgress);
        List<AspectInstance> cost = rep.crafting() ? rep.cost().entries() : List.of();
        for (int i = 0; i < SIDES.length; i++) {
            AspectInstance aspect = cost.isEmpty() ? null : cost.get(i % cost.size());
            state.filled[i] = aspect == null ? 0 : filled(aspect, rep.required());
            state.colors[i] = aspect == null ? 0 : 0xFF000000 | aspect.aspect().value().color();
        }
        boolean open = rep.getLevel() != null && !rep.getLevel().getBlockState(rep.getBlockPos().above()).canOcclude();
        state.scale = open ? rep.shownSize(partialTicks) : 0;
        state.time = rep.getLevel() == null ? 0 : rep.getLevel().getGameTime() % 32760 + partialTicks;
        if (rep.getLevel() != null) { // the Replicator is a full cube and dark inside: light the block by the air it hangs in
            state.lightCoords = LevelRenderer.getLightCoords(rep.getLevel(), rep.getBlockPos().above());
        }
        state.item.clear();
        if (state.scale > 0) {
            items.updateForTopItem(state.item, rep.template(), ItemDisplayContext.FIXED, rep.getLevel(), null, (int) rep.getBlockPos().asLong());
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.filled[0] + state.filled[1] + state.filled[2] + state.filled[3] > 0) {
            if (runes == null) {
                runes = getter.get(RUNES);
            }
            collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, buffer) -> {
                for (int i = 0; i < SIDES.length; i++) {
                    if (state.filled[i] > 0) {
                        runes(pose, buffer, SIDES[i], runes, state.filled[i], state.colors[i]);
                    }
                }
            });
        }
        if (state.item.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5F, 1.4F + (float) Math.sin(state.time / 16) * 0.05F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.time % 360));
        poseStack.scale(state.scale, state.scale, state.scale);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    /** One side's runes, filled from below as far as this aspect has come in. */
    private static void runes(PoseStack.Pose pose, VertexConsumer buffer, Direction side, TextureAtlasSprite sprite, int filled, int color) {
        Faces.sprite(buffer, pose, side, -0.02f, 3, -0.02f, 16.02f, 3 + filled, 16.02f, sprite, 0, 13 - filled, 16, 13, color, FULL_BRIGHT);
    }

    /** The runes stand ten pixels high. */
    private static int filled(AspectInstance cost, AspectList required) {
        return Mth.clamp(Math.round((cost.amount() - required.amountOf(cost.aspect())) * 10F / cost.amount()), 0, 10);
    }
}

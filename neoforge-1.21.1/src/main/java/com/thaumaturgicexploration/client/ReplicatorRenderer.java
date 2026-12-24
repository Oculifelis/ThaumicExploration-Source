package com.thaumaturgicexploration.client;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import com.thaumaturgicexploration.brain.ReplicatorBlockEntity;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * The template turning above a Replicator, and the runes on its sides, as in the original. The runes fill with the
 * colours of the essentia as it comes in; the template grows from nothing while the copy forms.
 */
public final class ReplicatorRenderer implements BlockEntityRenderer<ReplicatorBlockEntity> {
    private static final int FULL_BRIGHT = 0xF000F0;
    /** The order the original gave its sides, one aspect to each. */
    private static final Direction[] SIDES = {Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST};
    private final ItemRenderer items;
    /** Looked up once; a resource reload makes a new renderer. */
    private @Nullable TextureAtlasSprite runes;

    public ReplicatorRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public AABB getRenderBoundingBox(ReplicatorBlockEntity rep) {
        return new AABB(rep.getBlockPos()).expandTowards(0, 1, 0);
    }

    @Override
    public void render(ReplicatorBlockEntity rep, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Level level = rep.getLevel();
        if (rep.crafting()) {
            if (runes == null) {
                runes = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ThaumaturgicExploration.id("block/replicator_runes"));
            }
            List<AspectInstance> cost = rep.cost().entries();
            for (int i = 0; i < SIDES.length && !cost.isEmpty(); i++) {
                AspectInstance aspect = cost.get(i % cost.size());
                int filled = filled(aspect, rep.required());
                if (filled > 0) {
                    runes(poseStack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), SIDES[i], runes, filled, 0xFF000000 | aspect.aspect().value().color());
                }
            }
        }
        float scale = rep.shownSize(partialTick);
        if (level == null || scale <= 0 || level.getBlockState(rep.getBlockPos().above()).canOcclude()) {
            return;
        }
        float time = level.getGameTime() % 32760 + partialTick;
        poseStack.pushPose();
        poseStack.translate(0.5F, 1.4F + (float) Math.sin(time / 16) * 0.05F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(time % 360));
        poseStack.scale(scale, scale, scale);
        // The Replicator is a full cube and dark inside: light the block by the air it hangs in.
        items.renderStatic(rep.template(), ItemDisplayContext.FIXED, LevelRenderer.getLightColor(level, rep.getBlockPos().above()), overlay, poseStack, buffers, level,
                (int) rep.getBlockPos().asLong());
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

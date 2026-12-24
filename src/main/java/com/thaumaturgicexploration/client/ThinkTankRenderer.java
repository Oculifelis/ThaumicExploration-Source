package com.thaumaturgicexploration.client;

import com.leclowndu93150.thaumaturge.client.entity.TTModelLayers;
import com.leclowndu93150.thaumaturge.client.model.entity.BrainModel;
import com.leclowndu93150.thaumaturge.client.model.entity.JarBrineModel;
import com.leclowndu93150.thaumaturge.client.render.blockentity.JarBrainRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thaumaturgicexploration.brain.ThinkTankBlockEntity;
import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The Think Tank's insides: its three brains in brine, and the books that circle it while it reads. */
public final class ThinkTankRenderer implements BlockEntityRenderer<ThinkTankBlockEntity> {
    private static final RenderType BRAIN = RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("thaumaturge", "textures/entity/brain2.png"));
    private static final RenderType BRINE = RenderType.entityTranslucent(ResourceLocation.fromNamespaceAndPath("thaumaturge", "textures/entity/jarbrine.png"));
    private static final RenderType BOOK = RenderType.entityTranslucent(ResourceLocation.withDefaultNamespace("textures/entity/enchanting_table_book.png"));
    /** Both bobs come round in this many ticks, so cutting the time there keeps it exact and never shows. */
    private static final double PULSE = 56 * Math.PI;
    private static final float[] BRAIN_LAG = {0, 9.32F, 4.66F};
    // The original's jar was a full block; ours is Thaumaturge's, ten pixels wide, so its insides are drawn to that size.
    private static final float JAR = 10 / 16F;
    private static final float BRAIN_SCALE = 0.3F * JAR;
    private static final float BRAIN_RING = 0.266F * JAR;

    private final BrainModel brain;
    private final JarBrineModel brine;
    private final BookModel book;

    public ThinkTankRenderer(BlockEntityRendererProvider.Context context) {
        this.brain = new BrainModel(context.bakeLayer(TTModelLayers.BRAIN));
        this.brine = new JarBrineModel(context.bakeLayer(TTModelLayers.JAR_BRINE));
        this.book = new BookModel(context.bakeLayer(ModelLayers.BOOK));
    }

    @Override
    public AABB getRenderBoundingBox(ThinkTankBlockEntity tank) {
        return new AABB(tank.getBlockPos()).inflate(2, 0.5, 2);
    }

    @Override
    public void render(ThinkTankBlockEntity tank, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (tank.getLevel() == null) {
            return;
        }
        float time = (float) (tank.getLevel().getGameTime() % PULSE) + partialTick;
        float turned = tank.turned(partialTick);
        float warmth = tank.warmth(partialTick);
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        brain.setupAnim(time, 0);
        for (int i = 0; i < BRAIN_LAG.length; i++) {
            poseStack.pushPose();
            poseBrain(poseStack, i, time, turned, warmth);
            brain.root.render(poseStack, buffers.getBuffer(BRAIN), light, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
        if (warmth > 0) {
            boolean wide = tank.wideRing();
            int color = Math.round(warmth * 255) << 24 | 0xFFFFFF;
            int seed = tank.getBlockPos().hashCode();
            for (int i = 0; i < books(wide); i++) {
                poseStack.pushPose();
                poseBook(poseStack, i, wide, time, turned);
                book.setupAnim(turned, page(i, turned, seed), 0, 0.75F);
                book.renderToBuffer(poseStack, buffers.getBuffer(BOOK), light, OverlayTexture.NO_OVERLAY, color);
                poseStack.popPose();
            }
        }
        poseStack.popPose();
        poseStack.pushPose();
        JarBrainRenderer.poseBrine(poseStack);
        brine.root.render(poseStack, buffers.getBuffer(BRINE), light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    /** Three brains circle in the brine, each bobbing at its own point, and rise a little as they warm up. */
    private static void poseBrain(PoseStack poseStack, int brain, float time, float turned, float warmth) {
        float bob = Mth.sin((time + BRAIN_LAG[brain]) / 14) * 0.03F + 0.03F;
        poseStack.mulPose(Axis.XP.rotationDegrees(180));
        poseStack.translate(0, (-0.55F + bob - warmth * 0.25F) * JAR, 0);
        poseStack.mulPose(Axis.YP.rotationDegrees(2 * turned % 360 + 120 * brain));
        poseStack.translate(0, 0, -BRAIN_RING);
        poseStack.scale(BRAIN_SCALE, BRAIN_SCALE, BRAIN_SCALE);
    }

    private static int books(boolean wide) {
        return wide ? 8 : 6;
    }

    /** Books circle the jar the other way round while it reads. */
    private static void poseBook(PoseStack poseStack, int book, boolean wide, float time, float turned) {
        poseStack.mulPose(Axis.XP.rotationDegrees(180));
        poseStack.translate(0, -0.5F + (book % 2 == 0 ? 1 : -1) * Mth.sin(time / 28) * 0.24F, 0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-2 * turned % 360 + 360F / books(wide) * book));
        poseStack.translate(wide ? -2F : -1.4F, 0, 0);
    }

    /** Every seven ticks a book turns a page one way, the other way, or rests. */
    private static float page(int book, float turned, int seed) {
        float at = turned + book;
        int turn = (int) at / 7;
        float part = at / 7 - turn;
        return switch (Mth.murmurHash3Mixer(seed + turn * 31 + book) & 3) {
            case 0 -> 1 - part;
            case 1 -> part;
            default -> 0;
        };
    }
}

package com.thaumaturgicexploration.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.thaumaturgicexploration.brain.SoulCrucibleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** The liquid in a Crucible of Souls: it stands as high as the flux waiting to get out, and drops when it does. */
public final class SoulCrucibleRenderer implements BlockEntityRenderer<SoulCrucibleBlockEntity> {
    /** Minecraft's water, tinted the original's purple. */
    private static final int COLOR = 0xFF2A0072;

    /** Looked up once; a resource reload makes a new renderer. */
    private @Nullable TextureAtlasSprite water;

    public SoulCrucibleRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(SoulCrucibleBlockEntity crucible, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        float liquid = crucible.liquid(partialTick);
        if (liquid <= 0) {
            return;
        }
        if (water == null) {
            water = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ResourceLocation.withDefaultNamespace("block/water_still"));
        }
        // The original's height: from just over the floor to just under the rim.
        Faces.sprite(buffers.getBuffer(Sheets.translucentCullBlockSheet()), poseStack.last(), Direction.UP, 2, 0, 2, 14, 4.8f + 11 * liquid, 14, water, 2, 2, 14, 14, COLOR, light);
    }
}

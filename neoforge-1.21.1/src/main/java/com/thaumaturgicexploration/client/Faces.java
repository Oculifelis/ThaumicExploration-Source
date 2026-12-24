package com.thaumaturgicexploration.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** Single faces of a box, in pixels, textured the way a block model would be. */
final class Faces {
    /** One face with texture coordinates in pixels of a sprite. */
    static void sprite(VertexConsumer buffer, PoseStack.Pose pose, Direction face, float x0, float y0, float z0, float x1, float y1, float z1,
                       TextureAtlasSprite sprite, float u0, float v0, float u1, float v1, int color, int light) {
        face(buffer, pose, face, x0, y0, z0, x1, y1, z1, sprite.getU(u0 / 16), sprite.getV(v0 / 16), sprite.getU(u1 / 16), sprite.getV(v1 / 16), color, light);
    }

    /** One face with ready texture coordinates; the corners run counterclockwise seen from outside. */
    static void face(VertexConsumer buffer, PoseStack.Pose pose, Direction face, float x0, float y0, float z0, float x1, float y1, float z1,
                     float u0, float v0, float u1, float v1, int color, int light) {
        switch (face) {
            case NORTH -> {
                vertex(buffer, pose, x1, y1, z0, u0, v0, color, light, 0, 0, -1);
                vertex(buffer, pose, x1, y0, z0, u0, v1, color, light, 0, 0, -1);
                vertex(buffer, pose, x0, y0, z0, u1, v1, color, light, 0, 0, -1);
                vertex(buffer, pose, x0, y1, z0, u1, v0, color, light, 0, 0, -1);
            }
            case SOUTH -> {
                vertex(buffer, pose, x0, y1, z1, u0, v0, color, light, 0, 0, 1);
                vertex(buffer, pose, x0, y0, z1, u0, v1, color, light, 0, 0, 1);
                vertex(buffer, pose, x1, y0, z1, u1, v1, color, light, 0, 0, 1);
                vertex(buffer, pose, x1, y1, z1, u1, v0, color, light, 0, 0, 1);
            }
            case WEST -> {
                vertex(buffer, pose, x0, y1, z0, u0, v0, color, light, -1, 0, 0);
                vertex(buffer, pose, x0, y0, z0, u0, v1, color, light, -1, 0, 0);
                vertex(buffer, pose, x0, y0, z1, u1, v1, color, light, -1, 0, 0);
                vertex(buffer, pose, x0, y1, z1, u1, v0, color, light, -1, 0, 0);
            }
            case EAST -> {
                vertex(buffer, pose, x1, y1, z1, u0, v0, color, light, 1, 0, 0);
                vertex(buffer, pose, x1, y0, z1, u0, v1, color, light, 1, 0, 0);
                vertex(buffer, pose, x1, y0, z0, u1, v1, color, light, 1, 0, 0);
                vertex(buffer, pose, x1, y1, z0, u1, v0, color, light, 1, 0, 0);
            }
            case UP -> {
                vertex(buffer, pose, x0, y1, z0, u0, v0, color, light, 0, 1, 0);
                vertex(buffer, pose, x0, y1, z1, u0, v1, color, light, 0, 1, 0);
                vertex(buffer, pose, x1, y1, z1, u1, v1, color, light, 0, 1, 0);
                vertex(buffer, pose, x1, y1, z0, u1, v0, color, light, 0, 1, 0);
            }
            case DOWN -> {
                vertex(buffer, pose, x0, y0, z1, u0, v0, color, light, 0, -1, 0);
                vertex(buffer, pose, x0, y0, z0, u0, v1, color, light, 0, -1, 0);
                vertex(buffer, pose, x1, y0, z0, u1, v1, color, light, 0, -1, 0);
                vertex(buffer, pose, x1, y0, z1, u1, v0, color, light, 0, -1, 0);
            }
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz) {
        buffer.addVertex(pose, x / 16, y / 16, z / 16).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private Faces() {
    }
}

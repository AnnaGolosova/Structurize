package com.ldtteam.structurize.util;

// TODO(meadowmark 26.1): rendering is disabled until the renderer is ported to the 26.1 render pipeline;
// the original implementation is in git history (ldtteam/Structurize version/1.21).

import com.ldtteam.structurize.storage.rendering.types.BlueprintPreviewData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.Collection;
import java.util.List;

/**
 * Helpers for rendering lines, boxes, text and blueprints into the world. Kept with the 1.21 API so that callers
 * (WorldRenderContext, MineColonies) compile; every draw call is a no-op in the 26.1 port for now.
 */
public abstract class WorldRenderMacros
{
    /**
     * Render stages of the 1.21 RenderLevelStageEvent.Stage enum that callers compare against.
     * NeoForge 26.1 replaced the enum with one event subclass per stage.
     */
    public enum Stage
    {
        AFTER_SKY, AFTER_SOLID_BLOCKS, AFTER_CUTOUT_MIPPED_BLOCKS_BLOCKS, AFTER_CUTOUT_BLOCKS, AFTER_ENTITIES,
        AFTER_BLOCK_ENTITIES, AFTER_TRANSLUCENT_BLOCKS, AFTER_TRIPWIRE_BLOCKS, AFTER_PARTICLES, AFTER_WEATHER, AFTER_LEVEL
    }

    // 4 chunks squared
    public static final int MAX_DEBUG_TEXT_RENDER_DIST_SQUARED = Mth.square(4 * 16);
    public static final RenderType LINES = RenderTypes.LINES;
    public static final RenderType LINES_WITH_WIDTH = RenderTypes.LINES_WITH_WIDTH;
    public static final RenderType LINES_WITH_WIDTH_DEPTH_INVERT = RenderTypes.LINES_WITH_WIDTH_DEPTH_INVERT;
    public static final RenderType GLINT_LINES = RenderTypes.GLINT_LINES;
    public static final RenderType GLINT_LINES_WITH_WIDTH = RenderTypes.GLINT_LINES_WITH_WIDTH;
    public static final RenderType COLORED_TRIANGLES = RenderTypes.COLORED_TRIANGLES;
    public static final RenderType COLORED_TRIANGLES_NC_ND = RenderTypes.COLORED_TRIANGLES_NC_ND;
    public static final Stage STAGE_FOR_LINES = Stage.AFTER_ENTITIES;
    public static final float DEFAULT_LINE_WIDTH = 0.025f;

    public Minecraft mc;
    public RenderLevelStageEvent event;
    public LocalPlayer clientPlayer;
    public BufferSource bufferSource;
    public PoseStack poseStack;
    public DeltaTracker deltaTracker;
    public ClientLevel clientLevel;
    public ItemStack mainHandItem;
    public Vec3 cameraPosition;
    /**
     * In chunks
     */
    public int clientRenderDist;

    /**
     * Call this from the render level stage event handler.
     */
    public void renderWorldLastEvent(final RenderLevelStageEvent e)
    {
        mc = Minecraft.getInstance();
        event = e;
        clientPlayer = mc.player;
        if (clientPlayer == null) // server login phase
        {
            return;
        }

        bufferSource = mc.renderBuffers().bufferSource();
        poseStack = event.getPoseStack();
        clientLevel = mc.level;
        mainHandItem = clientPlayer.getMainHandItem();
        clientRenderDist = mc.options.renderDistance().get();

        final Stage stage = toStage(e);
        if (stage != null)
        {
            renderWithinContext(stage);
        }
    }

    private static Stage toStage(final RenderLevelStageEvent e)
    {
        if (e instanceof RenderLevelStageEvent.AfterOpaqueFeatures) return Stage.AFTER_ENTITIES;
        if (e instanceof RenderLevelStageEvent.AfterTranslucentBlocks) return Stage.AFTER_TRANSLUCENT_BLOCKS;
        if (e instanceof RenderLevelStageEvent.AfterTranslucentFeatures) return Stage.AFTER_BLOCK_ENTITIES;
        if (e instanceof RenderLevelStageEvent.AfterLevel) return Stage.AFTER_LEVEL;
        return null;
    }

    /**
     * This is called with properly prepared context. Do here what you want
     *
     * @param stage render world stage
     */
    protected abstract void renderWithinContext(Stage stage);

    public final void pushPoseCameraToPos(final BlockPos pos)
    {
    }

    public final void popPose()
    {
    }

    public void pushShaderMvMatrixFromPose()
    {
    }

    public void popShaderMvMatrix()
    {
    }

    public final boolean isVisible(final AABB aabb)
    {
        return true;
    }

    public final boolean isVisible(final BlockPos pos)
    {
        return true;
    }

    public final boolean isVisible(final BlockPos posA, final BlockPos posB)
    {
        return true;
    }

    public final void renderBlueprint(final BlueprintPreviewData blueprint, final BlockPos pos)
    {
    }

    public final void renderBlueprint(final BlueprintPreviewData blueprint, final Collection<BlockPos> points)
    {
    }

    public final void renderBlackLineBox(final BlockPos posA, final BlockPos posB, final float lineWidth)
    {
    }

    public final void renderRedGlintLineBox(final BlockPos posA, final BlockPos posB, final float lineWidth)
    {
    }

    public final void renderWhiteLineBox(final BlockPos posA, final BlockPos posB, final float lineWidth)
    {
    }

    public final void renderLineAABB(final RenderType renderType, final AABB aabb, final int argbColor, final float lineWidth)
    {
    }

    public final void renderLineAABB(final RenderType renderType, final AABB aabb, final int red, final int green, final int blue, final int alpha, final float lineWidth)
    {
    }

    public final void renderLineBox(final RenderType renderType, final BlockPos pos, final int argbColor, final float lineWidth)
    {
    }

    public final void renderLineBox(final RenderType renderType, final BlockPos posA, final BlockPos posB, final int argbColor, final float lineWidth)
    {
    }

    public final void renderLineBox(final RenderType renderType, final BlockPos posA, final BlockPos posB, final int red, final int green, final int blue, final int alpha, final float lineWidth)
    {
    }

    public final void renderLineBox(final RenderType renderType, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, final int red, final int green, final int blue, final int alpha, final float lineWidth)
    {
    }

    public final void renderBox(final RenderType renderType, final BlockPos posA, final BlockPos posB, final int argbColor)
    {
    }

    public final void renderBox(final RenderType renderType, final BlockPos posA, final BlockPos posB, final int red, final int green, final int blue, final int alpha)
    {
    }

    public final void renderFillRectangle(final int x, final int y, final int z, final int w, final int h, final int argbColor)
    {
    }

    public final void renderDebugText(final BlockPos pos, final List<String> text, final boolean forceWhite, final int mergeEveryXListElements)
    {
    }

    public final void renderDebugText(final BlockPos renderPos, final BlockPos worldPos, final List<String> text, final boolean forceWhite, final int mergeEveryXListElements)
    {
    }

    public static final class RenderTypes
    {
        public static final RenderType LINES = net.minecraft.client.renderer.rendertype.RenderTypes.lines();
        public static final RenderType LINES_WITH_WIDTH = net.minecraft.client.renderer.rendertype.RenderTypes.lines();
        public static final RenderType LINES_WITH_WIDTH_DEPTH_INVERT = net.minecraft.client.renderer.rendertype.RenderTypes.lines();
        public static final RenderType GLINT_LINES = net.minecraft.client.renderer.rendertype.RenderTypes.lines();
        public static final RenderType GLINT_LINES_WITH_WIDTH = net.minecraft.client.renderer.rendertype.RenderTypes.lines();
        public static final RenderType COLORED_TRIANGLES = net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads();
        public static final RenderType COLORED_TRIANGLES_NC_ND = net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads();

        private RenderTypes()
        {
        }

        public static void registerBuffer(final RegisterRenderBuffersEvent event)
        {
        }

        public static void finishBuffer(final RenderLevelStageEvent event)
        {
        }
    }
}

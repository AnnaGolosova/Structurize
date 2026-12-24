package com.ldtteam.structurize.util;

import com.ldtteam.structurize.api.constants.Constants;
import com.ldtteam.structurize.client.BlueprintHandler;
import com.ldtteam.structurize.storage.rendering.types.BlueprintPreviewData;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Helpers for rendering lines, boxes, text and blueprints into the world.
 *
 * <p>26.1 port: the stage events give an identity pose stack while the camera rotation sits in the shared model-view
 * matrix, so everything is drawn camera-relative (callers move the pose with {@link #pushPoseCameraToPos}). Lines are
 * vanilla lines whose width is in pixels; the old thick-line geometry and its custom render types are gone, and the
 * old line widths (world units, default 0.025) are mapped to pixels.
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
        if (clientPlayer == null || mc.level == null) // server login phase
        {
            return;
        }

        final Stage stage = toStage(e);
        if (stage == null)
        {
            return;
        }

        bufferSource = mc.renderBuffers().bufferSource();
        poseStack = event.getPoseStack();
        deltaTracker = mc.getDeltaTracker();
        clientLevel = mc.level;
        mainHandItem = clientPlayer.getMainHandItem();
        cameraPosition = mc.gameRenderer.getMainCamera().position();
        clientRenderDist = mc.options.renderDistance().get();

        renderWithinContext(stage);
        bufferSource.endBatch();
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

    /**
     * Moves the pose to the given pos, relative to the camera.
     *
     * @see #popPose()
     */
    public final void pushPoseCameraToPos(final BlockPos pos)
    {
        poseStack.pushPose();
        poseStack.translate(pos.getX() - cameraPosition.x(), pos.getY() - cameraPosition.y(), pos.getZ() - cameraPosition.z());
    }

    public final void popPose()
    {
        poseStack.popPose();
    }

    /**
     * 26.1: vertices are transformed by the pose on the CPU, so there is no shader matrix to push.
     */
    public void pushShaderMvMatrixFromPose()
    {
    }

    public void popShaderMvMatrix()
    {
    }

    /**
     * @return true if given aabb can be in any way seen by camera (26.1: a distance check, the stage events carry
     * no frustum)
     */
    public final boolean isVisible(final AABB aabb)
    {
        final double reach = (clientRenderDist + 1) * 16.0;
        return aabb.inflate(reach).contains(cameraPosition);
    }

    /**
     * @return true if given pos can be in any way seen by camera
     */
    public final boolean isVisible(final BlockPos pos)
    {
        return isVisible(pos, pos);
    }

    /**
     * @return true if given box can be in any way seen by camera
     */
    public final boolean isVisible(final BlockPos posA, final BlockPos posB)
    {
        return isVisible(AABB.encapsulatingFullBlocks(posA, posB));
    }

    /**
     * Draw a blueprint at given pos.
     */
    public final void renderBlueprint(final BlueprintPreviewData blueprint, final BlockPos pos)
    {
        BlueprintHandler.getInstance().draw(blueprint, pos, event);
    }

    /**
     * Draw a blueprint at list of given pos.
     */
    public final void renderBlueprint(final BlueprintPreviewData blueprint, final Collection<BlockPos> points)
    {
        BlueprintHandler.getInstance().drawAtListOfPositions(blueprint, points, event);
    }

    public final void renderBlackLineBox(final BlockPos posA, final BlockPos posB, final float lineWidth)
    {
        renderLineBox(LINES_WITH_WIDTH, posA, posB, 0x00, 0x00, 0x00, 0xff, lineWidth);
    }

    public final void renderRedGlintLineBox(final BlockPos posA, final BlockPos posB, final float lineWidth)
    {
        renderLineBox(GLINT_LINES_WITH_WIDTH, posA, posB, 0xff, 0x0, 0x0, 0xff, lineWidth);
    }

    public final void renderWhiteLineBox(final BlockPos posA, final BlockPos posB, final float lineWidth)
    {
        renderLineBox(LINES_WITH_WIDTH, posA, posB, 0xff, 0xff, 0xff, 0xff, lineWidth);
    }

    public final void renderLineAABB(final RenderType renderType, final AABB aabb, final int argbColor, final float lineWidth)
    {
        renderLineAABB(renderType, aabb, ARGB.red(argbColor), ARGB.green(argbColor), ARGB.blue(argbColor), ARGB.alpha(argbColor), lineWidth);
    }

    public final void renderLineAABB(final RenderType renderType,
        final AABB aabb,
        final int red,
        final int green,
        final int blue,
        final int alpha,
        final float lineWidth)
    {
        renderLineBox(renderType,
            (float) aabb.minX,
            (float) aabb.minY,
            (float) aabb.minZ,
            (float) aabb.maxX,
            (float) aabb.maxY,
            (float) aabb.maxZ,
            red,
            green,
            blue,
            alpha,
            lineWidth);
    }

    public final void renderLineBox(final RenderType renderType, final BlockPos pos, final int argbColor, final float lineWidth)
    {
        renderLineBox(renderType, pos, pos, argbColor, lineWidth);
    }

    public final void renderLineBox(final RenderType renderType, final BlockPos posA, final BlockPos posB, final int argbColor, final float lineWidth)
    {
        renderLineBox(renderType, posA, posB, ARGB.red(argbColor), ARGB.green(argbColor), ARGB.blue(argbColor), ARGB.alpha(argbColor), lineWidth);
    }

    public final void renderLineBox(final RenderType renderType,
        final BlockPos posA,
        final BlockPos posB,
        final int red,
        final int green,
        final int blue,
        final int alpha,
        final float lineWidth)
    {
        renderLineBox(renderType,
            Math.min(posA.getX(), posB.getX()),
            Math.min(posA.getY(), posB.getY()),
            Math.min(posA.getZ(), posB.getZ()),
            Math.max(posA.getX(), posB.getX()) + 1,
            Math.max(posA.getY(), posB.getY()) + 1,
            Math.max(posA.getZ(), posB.getZ()) + 1,
            red,
            green,
            blue,
            alpha,
            lineWidth);
    }

    public final void renderLineBox(final RenderType renderType,
        final float minX,
        final float minY,
        final float minZ,
        final float maxX,
        final float maxY,
        final float maxZ,
        final int red,
        final int green,
        final int blue,
        final int alpha,
        final float lineWidth)
    {
        if (alpha == 0 || maxX <= minX || maxY <= minY || maxZ <= minZ)
        {
            return;
        }
        ShapeRenderer.renderShape(poseStack,
            bufferSource.getBuffer(renderType),
            Shapes.box(minX, minY, minZ, maxX, maxY, maxZ),
            0,
            0,
            0,
            ARGB.color(alpha, red, green, blue),
            toPixels(lineWidth));
    }

    /**
     * The 1.21 lines were quads lineWidth world units thick; 26.1 lines have a width in pixels.
     */
    private float toPixels(final float lineWidth)
    {
        final float base = mc.gameRenderer.getGameRenderState().windowRenderState.appropriateLineWidth;
        return Mth.clamp(base * lineWidth / DEFAULT_LINE_WIDTH, 1.0f, base * 4.0f);
    }

    public final void renderBox(final RenderType renderType, final BlockPos posA, final BlockPos posB, final int argbColor)
    {
        renderBox(renderType, posA, posB, ARGB.red(argbColor), ARGB.green(argbColor), ARGB.blue(argbColor), ARGB.alpha(argbColor));
    }

    public final void renderBox(final RenderType renderType,
        final BlockPos posA,
        final BlockPos posB,
        final int red,
        final int green,
        final int blue,
        final int alpha)
    {
        if (alpha == 0)
        {
            return;
        }

        final float minX = Math.min(posA.getX(), posB.getX());
        final float minY = Math.min(posA.getY(), posB.getY());
        final float minZ = Math.min(posA.getZ(), posB.getZ());

        final float maxX = Math.max(posA.getX(), posB.getX()) + 1;
        final float maxY = Math.max(posA.getY(), posB.getY()) + 1;
        final float maxZ = Math.max(posA.getZ(), posB.getZ()) + 1;

        populateCuboid(minX, minY, minZ, maxX, maxY, maxZ, ARGB.color(alpha, red, green, blue), poseStack.last().pose(), bufferSource.getBuffer(quadsFor(renderType)));
    }

    /**
     * The 1.21 filled types were triangle lists; the 26.1 ones are quads.
     */
    private static RenderType quadsFor(final RenderType renderType)
    {
        return renderType == COLORED_TRIANGLES_NC_ND ? RenderTypes.QUADS_NO_DEPTH : RenderTypes.QUADS;
    }

    protected final void populateCuboid(final float minX,
        final float minY,
        final float minZ,
        final float maxX,
        final float maxY,
        final float maxZ,
        final int color,
        final Matrix4f m,
        final VertexConsumer buf)
    {
        // z planes
        quad(buf, m, color, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, maxX, minY, minZ);
        quad(buf, m, color, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ);
        // y planes
        quad(buf, m, color, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ);
        quad(buf, m, color, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ);
        // x planes
        quad(buf, m, color, minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ);
        quad(buf, m, color, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ);
    }

    private static void quad(final VertexConsumer buf, final Matrix4f m, final int color,
        final float x1, final float y1, final float z1,
        final float x2, final float y2, final float z2,
        final float x3, final float y3, final float z3,
        final float x4, final float y4, final float z4)
    {
        buf.addVertex(m, x1, y1, z1).setColor(color);
        buf.addVertex(m, x2, y2, z2).setColor(color);
        buf.addVertex(m, x3, y3, z3).setColor(color);
        buf.addVertex(m, x4, y4, z4).setColor(color);
    }

    public final void renderFillRectangle(final int x, final int y, final int z, final int w, final int h, final int argbColor)
    {
        if (ARGB.alpha(argbColor) == 0)
        {
            return;
        }
        quad(bufferSource.getBuffer(RenderTypes.QUADS_NO_DEPTH), poseStack.last().pose(), argbColor,
            x, y, z, x, y + h, z, x + w, y + h, z, x + w, y, z);
    }

    /**
     * Renders the given list of strings, 3 elements a row.
     */
    public final void renderDebugText(final BlockPos pos, final List<String> text, final boolean forceWhite, final int mergeEveryXListElements)
    {
        renderDebugText(pos, pos, text, forceWhite, mergeEveryXListElements);
    }

    /**
     * Renders the given list of strings, 3 elements a row.
     *
     * @param renderPos               position to render at (relative to the current pose)
     * @param worldPos                (logic) position in world
     * @param text                    text list
     * @param forceWhite              force white for no depth rendering
     * @param mergeEveryXListElements merge every X elements of text list using a tostring call
     */
    public final void renderDebugText(final BlockPos renderPos,
        final BlockPos worldPos,
        final List<String> text,
        final boolean forceWhite,
        final int mergeEveryXListElements)
    {
        if (mergeEveryXListElements < 1)
        {
            throw new IllegalArgumentException("mergeEveryXListElements is less than 1");
        }

        final int cap = text.size();
        if (cap == 0 || worldPos.distToCenterSqr(cameraPosition) > MAX_DEBUG_TEXT_RENDER_DIST_SQUARED)
        {
            return;
        }

        final Font font = mc.font;
        final Camera camera = mc.gameRenderer.getMainCamera();

        poseStack.pushPose();
        poseStack.translate(renderPos.getX() + 0.5d, renderPos.getY() + 0.6d, renderPos.getZ() + 0.5d);
        poseStack.mulPose(camera.rotation());
        poseStack.scale(0.014f, -0.014f, 0.014f);

        final float backgroundTextOpacity = mc.options.getBackgroundOpacity(0.25F);
        final int background = (int) (backgroundTextOpacity * 255.0F) << 24;

        for (int i = 0; i < cap; i += mergeEveryXListElements)
        {
            final MutableComponent renderText = Component.literal(
                mergeEveryXListElements == 1 ? text.get(i) : text.subList(i, Math.min(i + mergeEveryXListElements, cap)).toString());
            final float textCenterShift = (float) (-font.width(renderText) / 2);
            final Matrix4f rawPosMatrix = poseStack.last().pose();

            font.drawInBatch(renderText, textCenterShift, 0, forceWhite ? 0xffffffff : 0x20ffffff, false, rawPosMatrix, bufferSource,
                Font.DisplayMode.SEE_THROUGH, background, 0x00f000f0);
            if (!forceWhite)
            {
                font.drawInBatch(renderText, textCenterShift, 0, 0xffffffff, false, rawPosMatrix, bufferSource, Font.DisplayMode.NORMAL, 0, 0x00f000f0);
            }
            poseStack.translate(0.0d, font.lineHeight + 1, 0.0d);
        }

        poseStack.popPose();
    }

    public static final class RenderTypes
    {
        /**
         * Filled quads that ignore depth (the 1.21 "no cull, no depth" triangles).
         */
        public static final RenderPipeline QUADS_NO_DEPTH_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "pipeline/quads_no_depth"))
            .withCull(false)
            .withDepthStencilState(Optional.empty())
            .build();

        /**
         * Lines that ignore depth, for the boxes that must show through walls.
         */
        public static final RenderPipeline LINES_NO_DEPTH_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "pipeline/lines_no_depth"))
            .withDepthStencilState(Optional.empty())
            .build();

        public static final RenderType QUADS = net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads();
        public static final RenderType QUADS_NO_DEPTH =
            RenderType.create("structurize_quads_no_depth", RenderSetup.builder(QUADS_NO_DEPTH_PIPELINE).sortOnUpload().createRenderSetup());
        public static final RenderType LINES_NO_DEPTH =
            RenderType.create("structurize_lines_no_depth", RenderSetup.builder(LINES_NO_DEPTH_PIPELINE).createRenderSetup());

        public static final RenderType LINES = net.minecraft.client.renderer.rendertype.RenderTypes.lines();
        public static final RenderType LINES_WITH_WIDTH = LINES;
        public static final RenderType LINES_WITH_WIDTH_DEPTH_INVERT = LINES_NO_DEPTH;
        public static final RenderType GLINT_LINES = LINES_NO_DEPTH;
        public static final RenderType GLINT_LINES_WITH_WIDTH = LINES_NO_DEPTH;
        public static final RenderType COLORED_TRIANGLES = QUADS;
        public static final RenderType COLORED_TRIANGLES_NC_ND = QUADS_NO_DEPTH;

        private RenderTypes()
        {
        }

        public static void registerPipelines(final RegisterRenderPipelinesEvent event)
        {
            event.registerPipeline(QUADS_NO_DEPTH_PIPELINE);
            event.registerPipeline(LINES_NO_DEPTH_PIPELINE);
        }

        public static void registerBuffer(final RegisterRenderBuffersEvent event)
        {
        }

        public static void finishBuffer(final RenderLevelStageEvent event)
        {
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        }
    }
}

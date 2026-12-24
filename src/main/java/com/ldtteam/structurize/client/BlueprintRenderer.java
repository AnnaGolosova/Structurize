package com.ldtteam.structurize.client;

import com.ldtteam.structurize.Structurize;
import com.ldtteam.structurize.blockentities.BlockEntityTagSubstitution;
import com.ldtteam.structurize.blocks.ModBlocks;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.blueprints.v1.BlueprintUtils;
import com.ldtteam.structurize.client.fakelevel.BlueprintBlockAccess;
import com.ldtteam.structurize.storage.rendering.types.BlueprintPreviewData;
import com.ldtteam.structurize.util.BlockInfo;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.CrashReport;
import net.minecraft.ReportType;
import net.minecraft.ReportedException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.model.data.ModelData;
import org.joml.Vector3fc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Renders a blueprint preview into the world.
 *
 * <p>26.1 port: the 1.21 renderer baked every layer into a VertexBuffer, which 26.1 removed. Here the blocks are
 * tesselated once (with face culling against the blueprint itself, so only the visible surface is kept) into plain
 * vertex arrays per chunk layer, and every frame those vertices are copied into the immediate buffer of the moving
 * block render types, camera-relative. Fluids, block entities and entities of the blueprint are not drawn yet.
 */
public class BlueprintRenderer implements AutoCloseable
{
    private static final Logger LOGGER = LoggerFactory.getLogger(BlueprintRenderer.class);

    /** Floats per vertex: x, y, z, u, v, nx, ny, nz. */
    private static final int FLOATS = 8;
    /** Ints per vertex: color, light. */
    private static final int INTS = 2;

    private final BlueprintBlockAccess blockAccess;
    List<Entity> entities = List.of();

    private Map<ChunkSectionLayer, Mesh> meshes = null;
    private Set<Object> crashingObjects = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean hasWarnedExceptions = false;

    private BlueprintRenderer(final BlueprintBlockAccess blockAccess)
    {
        this.blockAccess = blockAccess;
    }

    /**
     * Static factory utility method to handle the extraction of the values from the blueprint.
     *
     * @param blueprint The blueprint to create an instance for.
     * @return The renderer.
     */
    public static BlueprintRenderer buildRendererForBlueprint(final Blueprint blueprint)
    {
        return new BlueprintRenderer(new BlueprintBlockAccess(blueprint));
    }

    /**
     * Updates blueprint reference if it has same hash.
     *
     * @param previewData blueprint and context from active structure
     */
    public void updateBlueprint(final BlueprintPreviewData previewData)
    {
        if (blockAccess.getLevelSource() != previewData.getBlueprint() && blockAccess.getLevelSource().hashCode() == previewData.getBlueprint().hashCode())
        {
            blockAccess.setLevelSource(previewData.getBlueprint());
        }
    }

    private void init(final BlueprintPreviewData previewData, final Map<Object, Exception> suppressedExceptions)
    {
        final Minecraft mc = Minecraft.getInstance();
        final Blueprint blueprint = previewData.getBlueprint();

        final Map<BlockPos, ModelData> teModelData = new HashMap<>();
        final Map<BlockPos, BlockEntity> tileEntitiesMap = BlueprintUtils.instantiateTileEntities(blueprint, blockAccess, teModelData);
        entities = BlueprintUtils.instantiateEntities(blueprint, blockAccess);

        blockAccess.setBlockEntities(tileEntitiesMap);
        blockAccess.setEntities(entities);
        blockAccess.setSolidSubstitutionOverride(previewData.getSolidSubstitutionOverride());
        blockAccess.setRenderBlocksNiceOverride(previewData.getRenderBlocksNice());

        final com.ldtteam.structurize.client.fakelevel.BlueprintTintGetter tintGetter = new com.ldtteam.structurize.client.fakelevel.BlueprintTintGetter(blockAccess);
        final ModelBlockRenderer tesselator = new ModelBlockRenderer(mc.options.ambientOcclusion().get(), true, mc.getBlockColors());
        final Map<ChunkSectionLayer, Mesh> built = new EnumMap<>(ChunkSectionLayer.class);

        for (final BlockInfo blockInfo : blueprint.getBlockInfoAsList())
        {
            final BlockPos blockPos = blockInfo.getPos();
            BlockState state = blockInfo.getState();
            // specially handle blockTagSub here cuz of block entity changes
            if (previewData.getRenderBlocksNice() && state.getBlock() == ModBlocks.blockTagSubstitution.get())
            {
                state = tileEntitiesMap.get(blockPos) instanceof final BlockEntityTagSubstitution tagTE
                    ? tagTE.getReplacement().blockState()
                    : Blocks.AIR.defaultBlockState();
            }
            else
            {
                state = blockAccess.prepareBlockStateForRendering(state, blockPos);
            }

            if (state.getRenderShape() == RenderShape.INVISIBLE)
            {
                continue;
            }

            try
            {
                final BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(state);
                tesselator.tesselateBlock((x, y, z, quad, instance) -> built.computeIfAbsent(quad.materialInfo().layer(), l -> new Mesh()).add(x, y, z, quad, instance),
                    blockPos.getX(),
                    blockPos.getY(),
                    blockPos.getZ(),
                    tintGetter,
                    blockPos,
                    state,
                    model,
                    state.getSeed(blockPos));
            }
            catch (final RuntimeException e)
            {
                suppressedExceptions.put(blockInfo, e);
            }
        }

        blockAccess.setSolidSubstitutionOverride(null);
        blockAccess.setRenderBlocksNiceOverride(Structurize.getConfig().getClient().renderPlaceholdersNice.get());
        meshes = built;
    }

    /**
     * Draws structure into world.
     */
    public void draw(final BlueprintPreviewData previewData, final BlockPos pos, final RenderLevelStageEvent ctx)
    {
        // we've crashed hard before, full skip
        if (crashingObjects == null)
        {
            return;
        }

        try
        {
            final Map<Object, Exception> suppressedExceptions = drawUnsafe(previewData, pos, ctx);
            if (!suppressedExceptions.isEmpty())
            {
                if (!hasWarnedExceptions)
                {
                    hasWarnedExceptions = true;
                    Minecraft.getInstance().player.sendSystemMessage(Component.translatable("structurize.preview_renderer.exception"));
                }

                boolean crashReported = false;
                boolean isEmpty = true;
                for (final Map.Entry<Object, Exception> e : suppressedExceptions.entrySet())
                {
                    if (!crashingObjects.add(e.getKey()))
                    {
                        continue;
                    }
                    isEmpty = false;

                    if (e.getValue() instanceof final ReportedException reportedException)
                    {
                        printCrashReport(reportedException.getReport(), previewData);
                        crashReported = true;
                    }
                    else
                    {
                        LOGGER.error("", e.getValue());
                    }
                }

                if (!crashReported && !isEmpty)
                {
                    printCrashReport(CrashReport.forThrowable(new Exception(), "Small exception, rendering partially"), previewData);
                }
            }
        }
        catch (final Exception e)
        {
            printCrashReport(CrashReport.forThrowable(e, "Fatal exception, cannot render"), previewData);

            crashingObjects = null;
            Minecraft.getInstance().player.sendSystemMessage(
                Component.translatable("structurize.preview_renderer.cannot_render", previewData.getBlueprint().getName()));
        }
    }

    private static void printCrashReport(final CrashReport report, final BlueprintPreviewData previewData)
    {
        previewData.getBlueprint().describeSelfInCrashReport(report.addCategory("Blueprint"));
        LOGGER.error(report.getFriendlyReport(new ReportType("Problem during blueprint rendering", ReportType.TEST.nuggets())));
    }

    /**
     * Draws structure into world.
     *
     * @return suppressed exceptions
     */
    public Map<Object, Exception> drawUnsafe(final BlueprintPreviewData previewData, final BlockPos pos, final RenderLevelStageEvent ctx)
    {
        final Minecraft mc = Minecraft.getInstance();
        final BlockPos anchorPos = pos.subtract(previewData.getBlueprint().getPrimaryBlockOffset());
        final Vec3 camera = mc.gameRenderer.getMainCamera().position();

        // cull entire rendering: the stage events carry no frustum in 26.1, so only skip what is out of render distance
        final double reach = (mc.options.renderDistance().get() + 1) * 16.0;
        if (!previewData.getBlueprint().getAABB().move(anchorPos).inflate(reach).contains(camera))
        {
            return Map.of();
        }

        final Map<Object, Exception> suppressedExceptions = new IdentityHashMap<>();

        // make sure instances are synced
        updateBlueprint(previewData);
        blockAccess.setWorldPos(anchorPos);

        if (meshes == null)
        {
            init(previewData, suppressedExceptions);
        }

        final float ox = (float) (anchorPos.getX() - camera.x());
        final float oy = (float) (anchorPos.getY() - camera.y());
        final float oz = (float) (anchorPos.getZ() - camera.z());
        final float alpha = previewAlpha(previewData);
        final MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        for (final ChunkSectionLayer layer : ChunkSectionLayer.values())
        {
            final Mesh mesh = meshes.get(layer);
            if (mesh == null || mesh.isEmpty())
            {
                continue;
            }
            final RenderType renderType = alpha < 1.0f ? RenderTypes.translucentMovingBlock() : switch (layer)
            {
                case SOLID -> RenderTypes.solidMovingBlock();
                case CUTOUT -> RenderTypes.cutoutMovingBlock();
                case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
            };
            mesh.emit(buffers.getBuffer(renderType), ox, oy, oz, alpha);
            buffers.endBatch(renderType);
        }
        return suppressedExceptions;
    }

    /**
     * @return the preview alpha: the per-preview override if set, else the config value; 1 means opaque
     */
    private static float previewAlpha(final BlueprintPreviewData previewData)
    {
        float alpha = Structurize.getConfig().getClient().rendererTransparency.get().floatValue();
        if (previewData.getOverridePreviewTransparency() != -1)
        {
            alpha = Mth.clamp(previewData.getOverridePreviewTransparency(), 0, 1);
        }
        return alpha < 0 || alpha > TransparencyHack.THRESHOLD ? 1.0f : alpha;
    }

    @Override
    public void close()
    {
        meshes = null;
        entities = List.of();
    }

    /**
     * Kept for callers of the 1.21 API; the alpha is now part of the vertex colours.
     */
    public static class TransparencyHack
    {
        public static final float THRESHOLD = 0.99f;

        public static void apply(final float overrideValue)
        {
        }

        public static void reset()
        {
        }
    }

    /**
     * Tesselated vertices of one chunk layer, relative to the blueprint origin.
     */
    private static final class Mesh
    {
        private final FloatArrayList floats = new FloatArrayList();
        private final IntArrayList ints = new IntArrayList();

        void add(final float x, final float y, final float z, final BakedQuad quad, final QuadInstance instance)
        {
            final Vector3fc normal = quad.direction().getUnitVec3f();
            final int lightEmission = quad.materialInfo().lightEmission();
            for (int vertex = 0; vertex < 4; vertex++)
            {
                final Vector3fc p = quad.position(vertex);
                final long uv = quad.packedUV(vertex);
                floats.add(p.x() + x);
                floats.add(p.y() + y);
                floats.add(p.z() + z);
                floats.add(UVPair.unpackU(uv));
                floats.add(UVPair.unpackV(uv));
                floats.add(normal.x());
                floats.add(normal.y());
                floats.add(normal.z());
                ints.add(ARGB.multiply(instance.getColor(vertex), quad.bakedColors().color(vertex)));
                ints.add(instance.getLightCoordsWithEmission(vertex, lightEmission));
            }
        }

        boolean isEmpty()
        {
            return ints.isEmpty();
        }

        void emit(final VertexConsumer consumer, final float ox, final float oy, final float oz, final float alpha)
        {
            final float[] f = floats.elements();
            final int[] i = ints.elements();
            final int vertices = ints.size() / INTS;
            for (int v = 0; v < vertices; v++)
            {
                final int fo = v * FLOATS;
                final int io = v * INTS;
                int color = i[io];
                if (alpha < 1.0f)
                {
                    color = ARGB.color(Math.round(ARGB.alpha(color) * alpha), color);
                }
                consumer.addVertex(f[fo] + ox, f[fo + 1] + oy, f[fo + 2] + oz, color, f[fo + 3], f[fo + 4], OverlayTexture.NO_OVERLAY, i[io + 1],
                    f[fo + 5], f[fo + 6], f[fo + 7]);
            }
        }
    }
}

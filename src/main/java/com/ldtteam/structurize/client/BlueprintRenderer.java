package com.ldtteam.structurize.client;

// TODO(meadowmark 26.1): rendering is disabled until the renderer is ported to the 26.1 render pipeline;
// the original implementation is in git history (ldtteam/Structurize version/1.21).

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.storage.rendering.types.BlueprintPreviewData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;
import java.util.Map;

/**
 * Renders a blueprint preview into the world. Disabled in the 26.1 port for now: builds nothing and draws nothing.
 */
public class BlueprintRenderer implements AutoCloseable
{
    List<Entity> entities = List.of();

    private BlueprintRenderer()
    {
    }

    public static BlueprintRenderer buildRendererForBlueprint(final Blueprint blueprint)
    {
        return new BlueprintRenderer();
    }

    public void updateBlueprint(final BlueprintPreviewData previewData)
    {
    }

    public void draw(final BlueprintPreviewData previewData, final BlockPos pos, final RenderLevelStageEvent ctx)
    {
    }

    public Map<Object, Exception> drawUnsafe(final BlueprintPreviewData previewData, final BlockPos pos, final RenderLevelStageEvent ctx)
    {
        return Map.of();
    }

    @Override
    public void close()
    {
        entities = List.of();
    }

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
}

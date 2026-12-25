package com.ldtteam.structurize.client;

import com.ldtteam.structurize.blockentities.BlockEntityTagSubstitution;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Tag anchor renderer: draws the replacement block slightly shrunk inside the anchor's overlay model.
 *
 * <p>26.1 port of the 1.21 renderer to the render-state pipeline. The replacement's own block entity (a chest inside
 * the anchor, say) is not drawn, and the item form shows only the anchor (BlockEntityWithoutLevelRenderer is gone).
 */
public class TagSubstitutionRenderer implements BlockEntityRenderer<BlockEntityTagSubstitution, TagSubstitutionRenderer.State>
{
    private static final BlockDisplayContext DISPLAY_CONTEXT = BlockDisplayContext.create();

    private final BlockModelResolver blockModelResolver;

    public TagSubstitutionRenderer(final BlockEntityRendererProvider.Context context)
    {
        this.blockModelResolver = context.blockModelResolver();
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(final BlockEntityTagSubstitution blockEntity, final State state, final float partialTicks,
        final Vec3 cameraPosition, final ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderState.extractBase(blockEntity, state, breakProgress);
        state.replacement.clear();
        final com.ldtteam.structurize.component.CapturedBlock replacement = blockEntity.getReplacement();
        if (!replacement.blockState().isAir())
        {
            blockModelResolver.update(state.replacement, replacement.blockState(), DISPLAY_CONTEXT);
        }
    }

    @Override
    public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector submitNodeCollector, final CameraRenderState camera)
    {
        if (state.replacement.isEmpty())
        {
            return;
        }
        poseStack.pushPose();
        poseStack.scale(0.98f, 0.98f, 0.98f);
        poseStack.translate(0.01f, 0.01f, 0.01f);
        state.replacement.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    public static class State extends BlockEntityRenderState
    {
        public final BlockModelRenderState replacement = new BlockModelRenderState();
    }
}

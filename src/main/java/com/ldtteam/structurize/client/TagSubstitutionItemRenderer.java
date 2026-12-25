package com.ldtteam.structurize.client;

import com.ldtteam.structurize.api.constants.Constants;
import com.ldtteam.structurize.component.CapturedBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * The tag anchor item draws the block it absorbed, slightly shrunk, inside the anchor frame (26.1 port of the 1.21
 * BlockEntityWithoutLevelRenderer part of TagSubstitutionRenderer). Used by assets/structurize/items/blocktagsubstitution.json
 * as the special model "structurize:tag_substitution", composed with the anchor's own model.
 */
public class TagSubstitutionItemRenderer implements SpecialModelRenderer<BlockState>
{
    public static final Identifier ID = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "tag_substitution");
    private static final BlockDisplayContext DISPLAY_CONTEXT = BlockDisplayContext.create();

    private final BlockModelRenderState renderState = new BlockModelRenderState();

    @Override
    public void submit(@Nullable final BlockState state, final PoseStack poseStack, final SubmitNodeCollector collector,
        final int lightCoords, final int overlayCoords, final boolean hasFoil, final int outlineColor)
    {
        if (state == null || state.isAir())
        {
            return;
        }
        Minecraft.getInstance().getBlockModelResolver().update(renderState, state, DISPLAY_CONTEXT);
        poseStack.pushPose();
        poseStack.translate(0.01f, 0.01f, 0.01f);
        poseStack.scale(0.98f, 0.98f, 0.98f);
        renderState.submit(poseStack, collector, lightCoords, overlayCoords, outlineColor);
        poseStack.popPose();
    }

    @Override
    public void getExtents(final Consumer<Vector3fc> output)
    {
        output.accept(new Vector3f(0, 0, 0));
        output.accept(new Vector3f(1, 1, 1));
    }

    @Override
    public @Nullable BlockState extractArgument(final ItemStack stack)
    {
        final BlockState state = CapturedBlock.readFromItemStack(stack).blockState();
        return state.isAir() ? null : state;
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked<BlockState>
    {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type()
        {
            return MAP_CODEC;
        }

        @Override
        public TagSubstitutionItemRenderer bake(final SpecialModelRenderer.BakingContext context)
        {
            return new TagSubstitutionItemRenderer();
        }
    }
}

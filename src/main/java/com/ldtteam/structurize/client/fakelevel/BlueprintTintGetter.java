package com.ldtteam.structurize.client.fakelevel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * The blueprint level seen as a {@link BlockAndTintGetter}, which the 26.1 block tesselator needs and a plain Level
 * no longer is. Blocks, block entities and light come from the blueprint; tints come from the client level at the
 * place the blueprint is previewed.
 */
public class BlueprintTintGetter implements BlockAndTintGetter
{
    private final BlueprintBlockAccess blockAccess;

    public BlueprintTintGetter(final BlueprintBlockAccess blockAccess)
    {
        this.blockAccess = blockAccess;
    }

    @Override
    public CardinalLighting cardinalLighting()
    {
        final ClientLevel level = Minecraft.getInstance().level;
        return level == null ? CardinalLighting.DEFAULT : level.cardinalLighting();
    }

    @Override
    public int getBlockTint(final BlockPos pos, final ColorResolver color)
    {
        final ClientLevel level = Minecraft.getInstance().level;
        final BlockPos anchor = blockAccess.getWorldPos();
        return level == null ? -1 : level.getBlockTint(anchor == null ? pos : anchor.offset(pos), color);
    }

    @Override
    public LevelLightEngine getLightEngine()
    {
        return blockAccess.getLightEngine();
    }

    @Override
    public int getBrightness(final LightLayer layer, final BlockPos pos)
    {
        return blockAccess.getBrightness(layer, pos);
    }

    @Override
    public int getRawBrightness(final BlockPos pos, final int darkening)
    {
        return blockAccess.getRawBrightness(pos, darkening);
    }

    @Override
    public @Nullable BlockEntity getBlockEntity(final BlockPos pos)
    {
        return blockAccess.getBlockEntity(pos);
    }

    @Override
    public BlockState getBlockState(final BlockPos pos)
    {
        return blockAccess.getBlockState(pos);
    }

    @Override
    public FluidState getFluidState(final BlockPos pos)
    {
        return blockAccess.getFluidState(pos);
    }

    @Override
    public int getHeight()
    {
        return blockAccess.getHeight();
    }

    @Override
    public int getMinY()
    {
        return blockAccess.getMinY();
    }
}

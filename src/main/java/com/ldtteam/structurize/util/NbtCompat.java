package com.ldtteam.structurize.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Bridges the CompoundTag based code of Structurize to the ValueInput / ValueOutput save API of Minecraft 1.21.6+.
 */
public final class NbtCompat
{
    private NbtCompat()
    {
    }

    /**
     * @return a value input reading the given tag.
     */
    public static ValueInput input(final CompoundTag tag, final HolderLookup.Provider provider)
    {
        return TagValueInput.create(ProblemReporter.DISCARDING, provider, tag);
    }

    /**
     * Same as the 1.21.1 BlockEntity#saveWithId(Provider): the block entity data with its type id, without the position.
     */
    public static CompoundTag saveWithId(final BlockEntity blockEntity, final HolderLookup.Provider provider)
    {
        final TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, provider);
        blockEntity.saveWithId(output);
        return output.buildResult();
    }

    /**
     * Same as the 1.21.1 Entity#save(CompoundTag): writes the entity with its type id.
     *
     * @return the tag, or null if the entity does not want to be saved.
     */
    public static CompoundTag saveEntity(final Entity entity)
    {
        final TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        return entity.save(output) ? output.buildResult() : null;
    }

    /**
     * Same as the 1.21.1 Entity#saveWithoutId(CompoundTag).
     */
    public static CompoundTag saveEntityWithoutId(final Entity entity)
    {
        final TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }

    /**
     * Same as the 1.21.1 Entity#load(CompoundTag).
     */
    public static void loadEntity(final Entity entity, final CompoundTag tag)
    {
        entity.load(input(tag, entity.registryAccess()));
    }
}

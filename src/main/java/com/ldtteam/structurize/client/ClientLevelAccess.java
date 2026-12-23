package com.ldtteam.structurize.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/**
 * Hands the client level out as a plain {@link Level}, so that classes shared with the dedicated server do not
 * mention ClientLevel: the bytecode verifier would load it while checking them and fail on a server.
 */
public final class ClientLevelAccess
{
    private ClientLevelAccess()
    {
    }

    public static Level level()
    {
        return Minecraft.getInstance().level;
    }
}

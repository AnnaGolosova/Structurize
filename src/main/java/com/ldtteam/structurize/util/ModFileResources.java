package com.ldtteam.structurize.util;

import com.ldtteam.structurize.api.Log;
import net.neoforged.neoforgespi.locating.IModFile;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds a folder inside a mod file. FML 11 (NeoForge 26.1) removed IModFile#findResource(String...), which returned a
 * path inside the jar; this opens the jar as a zip file system once and keeps it open, like FML did before.
 */
public final class ModFileResources
{
    private static final Map<Path, FileSystem> JAR_FILE_SYSTEMS = new ConcurrentHashMap<>();

    private ModFileResources()
    {
    }

    /**
     * @return the path of the given folder inside the mod file (it may not exist).
     */
    public static Path find(final IModFile file, final String first, final String... more)
    {
        Path fallback = null;
        for (final Path root : file.getContents().getContentRoots())
        {
            final Path base = Files.isDirectory(root) ? root : jarRoot(root);
            if (base == null)
            {
                continue;
            }
            final Path candidate = base.resolve(first);
            Path resolved = candidate;
            for (final String part : more)
            {
                resolved = resolved.resolve(part);
            }
            if (Files.exists(resolved))
            {
                return resolved;
            }
            if (fallback == null)
            {
                fallback = resolved;
            }
        }
        return fallback != null ? fallback : file.getFilePath().resolve(first);
    }

    private static Path jarRoot(final Path jar)
    {
        final FileSystem fs = JAR_FILE_SYSTEMS.computeIfAbsent(jar, p -> {
            try
            {
                return FileSystems.newFileSystem(p);
            }
            catch (final IOException e)
            {
                Log.getLogger().warn("Could not open mod file {}", p, e);
                return null;
            }
        });
        return fs == null ? null : fs.getPath("/");
    }
}

/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  org.apache.logging.log4j.LogManager
 */
package xyz.daikirai.render.weaponmodel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileAttribute;
import java.util.zip.ZipError;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;

public final class BlockDeltaPaths {
    private static final String PACK_NAME = "blockdelta-config-assets.zip";
    private static FileSystem zip;
    private static Path cachedRoot;

    private BlockDeltaPaths() {
    }

    public static Path modelDirectory() {
        return BlockDeltaPaths.gameDirectory().resolve("config/model");
    }

    private static Path gameDirectory() {
        return Minecraft.getMinecraft().mcDataDir.toPath().toAbsolutePath().normalize();
    }

    public static boolean hasModels() {
        return BlockDeltaPaths.root() != null;
    }

    static Path root() {
        if (cachedRoot != null) {
            return cachedRoot;
        }
        Path models = BlockDeltaPaths.modelDirectory();
        try {
            Files.createDirectories(models, new FileAttribute[0]);
        }
        catch (IOException | SecurityException error) {
            LogManager.getLogger((String)"WeaponModel").warn("Could not create model directory {}", (Object)models, (Object)error);
            return null;
        }
        Path override = models.resolve("blockdelta_path.txt");
        try {
            Path custom;
            String path;
            if (Files.isRegularFile(override, new LinkOption[0]) && !(path = new String(Files.readAllBytes(override), StandardCharsets.UTF_8).trim()).isEmpty() && (cachedRoot = BlockDeltaPaths.open(custom = BlockDeltaPaths.gameDirectory().resolve(Paths.get(path, new String[0])).normalize())) != null) {
                return cachedRoot;
            }
        }
        catch (IOException | RuntimeException error) {
            LogManager.getLogger((String)"WeaponModel").warn("Could not read model path from {}", (Object)override, (Object)error);
        }
        cachedRoot = BlockDeltaPaths.open(models);
        if (cachedRoot == null) {
            cachedRoot = BlockDeltaPaths.open(models.resolve(PACK_NAME));
        }
        return cachedRoot;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Path open(Path input) {
        if (Files.isDirectory(input, new LinkOption[0])) {
            return BlockDeltaPaths.findRoot(input);
        }
        if (!Files.isRegularFile(input, new LinkOption[0])) {
            return null;
        }
        try {
            FileSystem candidate = FileSystems.newFileSystem(input, (ClassLoader)null);
            try {
                Path root = BlockDeltaPaths.findRoot(candidate.getPath("/", new String[0]));
                if (root != null) {
                    zip = candidate;
                }
                return root;
            }
            catch (Throwable throwable) {
                try {
                    if (zip != candidate) {
                        candidate.close();
                    }
                }
                catch (IOException error) {
                    // ignore secondary close failure
                }
                LogManager.getLogger((String)"WeaponModel").warn("Could not open model assets at {}", (Object)input, throwable);
                return null;
            }
            finally {
                if (zip != candidate) {
                    try {
                        candidate.close();
                    }
                    catch (IOException error) {
                        // ignore secondary close failure
                    }
                }
            }
        }
        catch (IOException | RuntimeException | ZipError error) {
            LogManager.getLogger((String)"WeaponModel").warn("Could not open model assets at {}", (Object)input, (Object)error);
            return null;
        }
    }

    private static Path findRoot(Path input) {
        for (Path root : new Path[]{input, input.resolve("blockdelta"), input.resolve("assets/blockdelta"), input.resolve("augustus/blockdelta"), input.resolve("config/augustus/blockdelta"), input.resolve("config/model/blockdelta")}) {
            Path weapons = root.resolve("weapon");
            if (!Files.isDirectory(weapons, new LinkOption[0])) continue;
            for (int i = 1; i <= 19; ++i) {
                Path weapon = weapons.resolve((i < 10 ? "w0" : "w") + i);
                if (!Files.isRegularFile(weapon.resolve("first_person.bin"), new LinkOption[0]) && !Files.isRegularFile(weapon.resolve("world.bin"), new LinkOption[0])) continue;
                return root;
            }
        }
        return null;
    }

    static void reset() {
        if (zip != null) {
            try {
                zip.close();
            }
            catch (IOException error) {
                LogManager.getLogger((String)"WeaponModel").warn("Could not close asset archive", (Throwable)error);
            }
            zip = null;
        }
        cachedRoot = null;
    }
}


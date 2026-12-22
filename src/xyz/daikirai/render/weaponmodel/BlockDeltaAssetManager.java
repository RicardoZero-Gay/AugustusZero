/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.renderer.texture.DynamicTexture
 *  net.minecraft.client.renderer.texture.ITextureObject
 *  net.minecraft.client.renderer.texture.TextureManager
 *  net.minecraft.util.ResourceLocation
 */
package xyz.daikirai.render.weaponmodel;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.render.weaponmodel.AssetInput;
import xyz.daikirai.render.weaponmodel.BdpMotionLibrary;
import xyz.daikirai.render.weaponmodel.BlockDeltaPaths;
import xyz.daikirai.render.weaponmodel.RbmModel;
import xyz.daikirai.render.weaponmodel.WeaponAnimationSet;
import xyz.daikirai.render.weaponmodel.WeaponSoundEngine;

public final class BlockDeltaAssetManager {
    private static final BlockDeltaAssetManager INSTANCE = new BlockDeltaAssetManager();
    private static final ResourceLocation DEFAULT_MRA_ID = new ResourceLocation("clickgui", "weaponmodel/default_mra");
    private static final ResourceLocation DEFAULT_NORMAL_ID = new ResourceLocation("clickgui", "weaponmodel/default_normal");
    private BdpMotionLibrary motionLibrary;
    private boolean motionLoadAttempted;
    private boolean defaultMraRegistered;
    private boolean defaultNormalRegistered;
    private LoadedWeapon activeWeapon;
    private String failedWeaponId;

    private BlockDeltaAssetManager() {
    }

    public static BlockDeltaAssetManager getInstance() {
        return INSTANCE;
    }

    public ResourceLocation getDefaultMraTexture() {
        Minecraft client;
        if (!this.defaultMraRegistered && (client = Minecraft.getMinecraft()) != null && client.getTextureManager() != null) {
            BufferedImage img = new BufferedImage(1, 1, 2);
            img.setRGB(0, 0, -3913473);
            DynamicTexture tex = new DynamicTexture(img);
            client.getTextureManager().loadTexture(DEFAULT_MRA_ID, (ITextureObject)tex);
            this.defaultMraRegistered = true;
        }
        return DEFAULT_MRA_ID;
    }

    public ResourceLocation getDefaultNormalTexture() {
        Minecraft client;
        if (!this.defaultNormalRegistered && (client = Minecraft.getMinecraft()) != null && client.getTextureManager() != null) {
            BufferedImage img = new BufferedImage(1, 1, 2);
            img.setRGB(0, 0, -8355585);
            DynamicTexture tex = new DynamicTexture(img);
            client.getTextureManager().loadTexture(DEFAULT_NORMAL_ID, (ITextureObject)tex);
            this.defaultNormalRegistered = true;
        }
        return DEFAULT_NORMAL_ID;
    }

    public BdpMotionLibrary getMotionLibrary() {
        if (this.motionLibrary != null) {
            return this.motionLibrary;
        }
        if (this.motionLoadAttempted) {
            return null;
        }
        this.motionLoadAttempted = true;
        Path root = BlockDeltaPaths.root();
        if (root == null) {
            return null;
        }
        Path motionPath = root.resolve("player").resolve("motion.bin");
        if (!Files.isRegularFile(motionPath, new LinkOption[0])) {
            return null;
        }
        try {
            this.motionLibrary = BdpMotionLibrary.load(motionPath);
        }
        catch (Exception e) {
            System.err.println("[WeaponModel] Failed to load player/motion.bin: " + e.getMessage());
        }
        return this.motionLibrary;
    }

    public LoadedWeapon getWeapon(String weaponId) {
        if (weaponId == null || !weaponId.matches("w(?:0[1-9]|1[0-9])")) {
            return null;
        }
        if (this.activeWeapon != null && this.activeWeapon.id.equals(weaponId)) {
            return this.activeWeapon;
        }
        if (weaponId.equals(this.failedWeaponId)) {
            return null;
        }
        this.unloadActiveWeaponTextures();
        WeaponSoundEngine.getInstance().clearBuffers();
        this.activeWeapon = this.loadWeaponInternal(weaponId);
        this.failedWeaponId = this.activeWeapon == null ? weaponId : null;
        return this.activeWeapon;
    }

    public void reloadAll() {
        this.unloadActiveWeaponTextures();
        WeaponSoundEngine.getInstance().clearBuffers();
        this.activeWeapon = null;
        this.failedWeaponId = null;
        this.motionLibrary = null;
        this.motionLoadAttempted = false;
        BlockDeltaPaths.reset();
    }

    private void unloadActiveWeaponTextures() {
        if (this.activeWeapon == null) {
            return;
        }
        Minecraft client = Minecraft.getMinecraft();
        if (client != null && client.getTextureManager() != null) {
            TextureManager tm = client.getTextureManager();
            HashSet<ResourceLocation> destroyed = new HashSet<ResourceLocation>();
            BlockDeltaAssetManager.destroyMap(tm, this.activeWeapon.materialTextures, destroyed);
            BlockDeltaAssetManager.destroyMap(tm, this.activeWeapon.materialMraTextures, destroyed);
            BlockDeltaAssetManager.destroyMap(tm, this.activeWeapon.materialNormalTextures, destroyed);
            BlockDeltaAssetManager.destroyMap(tm, this.activeWeapon.materialMaskTextures, destroyed);
            BlockDeltaAssetManager.destroyMap(tm, this.activeWeapon.materialPatternTextures, destroyed);
        }
    }

    private static void destroyMap(TextureManager tm, Map<String, ResourceLocation> map, Set<ResourceLocation> destroyed) {
        if (map == null) {
            return;
        }
        for (ResourceLocation id : map.values()) {
            if (id == null || DEFAULT_MRA_ID.equals((Object)id) || DEFAULT_NORMAL_ID.equals((Object)id) || !destroyed.add(id)) continue;
            try {
                tm.deleteTexture(id);
            }
            catch (Exception exception) {}
        }
    }

    private LoadedWeapon loadWeaponInternal(String weaponId) {
        Path root = BlockDeltaPaths.root();
        if (root == null) {
            return null;
        }
        Path weaponDir = root.resolve("weapon").resolve(weaponId);
        if (!Files.isDirectory(weaponDir, new LinkOption[0])) {
            return null;
        }
        try {
            WeaponAnimationSet.Metadata meta = WeaponAnimationSet.Metadata.load(weaponDir, weaponId);
            Path fpPath = weaponDir.resolve("first_person.bin");
            Path wpPath = weaponDir.resolve("world.bin");
            Path animPath = weaponDir.resolve("animations.bin");
            Path tpAnimPath = weaponDir.resolve("third_person_animations.bin");
            Path handsPath = weaponDir.resolve("hands.bin");
            Path camPath = weaponDir.resolve("camera.bin");
            RbmModel fpModel = Files.isRegularFile(fpPath, new LinkOption[0]) ? RbmModel.load(fpPath) : null;
            RbmModel worldModel = Files.isRegularFile(wpPath, new LinkOption[0]) ? RbmModel.load(wpPath) : fpModel;
            WeaponAnimationSet.BoneTrackSet fpAnims = Files.isRegularFile(animPath, new LinkOption[0]) ? WeaponAnimationSet.BoneTrackSet.load(animPath) : null;
            WeaponAnimationSet.BoneTrackSet tpAnims = Files.isRegularFile(tpAnimPath, new LinkOption[0]) ? WeaponAnimationSet.BoneTrackSet.load(tpAnimPath) : fpAnims;
            WeaponAnimationSet.HandTrackSet handTracks = Files.isRegularFile(handsPath, new LinkOption[0]) ? WeaponAnimationSet.HandTrackSet.load(handsPath) : null;
            WeaponAnimationSet.CameraTrackSet camTracks = Files.isRegularFile(camPath, new LinkOption[0]) ? WeaponAnimationSet.CameraTrackSet.load(camPath) : null;
            ArrayList<LoadedProp> loadedProps = new ArrayList<LoadedProp>();
            if (meta != null && meta.props != null) {
                for (WeaponAnimationSet.PropDefinition propDefinition : meta.props) {
                    Path propDir = AssetInput.within(weaponDir, propDefinition.resourceRoot);
                    Path pModelPath = propDir.resolve("model.bin");
                    Path pAnimPath = propDir.resolve("animations.bin");
                    if (!Files.isRegularFile(pModelPath, new LinkOption[0])) continue;
                    try {
                        RbmModel pModel = RbmModel.load(pModelPath);
                        WeaponAnimationSet.BoneTrackSet pAnims = Files.isRegularFile(pAnimPath, new LinkOption[0]) ? WeaponAnimationSet.BoneTrackSet.load(pAnimPath) : null;
                        loadedProps.add(new LoadedProp(propDefinition.name, pModel, pAnims, propDefinition.clips));
                    }
                    catch (Exception e) {
                        System.err.println("[WeaponModel] Failed to load prop " + propDefinition.name + ": " + e.getMessage());
                    }
                }
            }
            ArrayList<RbmModel> allModels = new ArrayList<RbmModel>();
            if (fpModel != null) {
                allModels.add(fpModel);
            }
            if (worldModel != null && worldModel != fpModel) {
                allModels.add(worldModel);
            }
            for (LoadedProp lp : loadedProps) {
                if (lp.model == null) continue;
                allModels.add(lp.model);
            }
            Map<String, Path> map = BlockDeltaAssetManager.resolveMaterialAuxiliaryPaths(root, weaponId, meta, allModels, "mra", "mra.png");
            Map<String, ResourceLocation> textures = this.registerWeaponTextures(root, weaponId, meta, allModels, map);
            Map<String, ResourceLocation> mraTextures = this.registerAuxTextures(weaponId, "mra", map, this.getDefaultMraTexture());
            Map<String, Path> normalPaths = BlockDeltaAssetManager.resolveMaterialAuxiliaryPaths(root, weaponId, meta, allModels, "normal", "normal.png");
            Map<String, ResourceLocation> normalTextures = this.registerAuxTextures(weaponId, "nrm", normalPaths, this.getDefaultNormalTexture());
            Map<String, Path> maskPaths = BlockDeltaAssetManager.resolveMaterialAuxiliaryPaths(root, weaponId, meta, allModels, "special_mask", "special_mask.png");
            Map<String, ResourceLocation> maskTextures = this.registerAuxTextures(weaponId, "msk", maskPaths, null);
            Map<String, Path> patternPaths = BlockDeltaAssetManager.resolveMaterialAuxiliaryPaths(root, weaponId, meta, allModels, "energy_pattern", "energy_pattern.png");
            Map<String, ResourceLocation> patternTextures = this.registerAuxTextures(weaponId, "pat", patternPaths, null);
            if (textures.isEmpty() || fpModel == null && worldModel == null) {
                return null;
            }
            return new LoadedWeapon(weaponId, meta, fpModel, worldModel, fpAnims, tpAnims, handTracks, camTracks, Collections.unmodifiableList(loadedProps), textures, mraTextures, normalTextures, maskTextures, patternTextures);
        }
        catch (Exception e) {
            System.err.println("[WeaponModel] Failed to load weapon " + weaponId + ": " + e.getMessage());
            return null;
        }
    }

    private Map<String, ResourceLocation> registerWeaponTextures(Path root, String weaponId, WeaponAnimationSet.Metadata meta, List<RbmModel> models, Map<String, Path> mraPaths) {
        Map<String, Path> resolvedPaths = BlockDeltaAssetManager.resolveMaterialTexturePaths(root, weaponId, meta, models);
        LinkedHashMap<String, ResourceLocation> registered = new LinkedHashMap<String, ResourceLocation>();
        Minecraft client = Minecraft.getMinecraft();
        if (client == null || client.getTextureManager() == null) {
            return registered;
        }
        TextureManager tm = client.getTextureManager();
        for (Map.Entry<String, Path> entry : resolvedPaths.entrySet()) {
            String mat = entry.getKey();
            Path pngPath = entry.getValue();
            try {
                InputStream is = Files.newInputStream(pngPath, new OpenOption[0]);
                Throwable throwable = null;
                try {
                    boolean isHologramOrGlass;
                    BufferedImage image = ImageIO.read(is);
                    if (image == null) continue;
                    WeaponAnimationSet.MaterialFlags flags = meta != null ? meta.getMaterialFlags(mat) : WeaponAnimationSet.MaterialFlags.DEFAULT;
                    boolean bl = isHologramOrGlass = flags.translucent || "glass".equalsIgnoreCase(mat) || "logo".equalsIgnoreCase(mat) || "motion_blur".equalsIgnoreCase(mat);
                    if (flags.opacityFromMraAlpha) {
                        Path mraPath;
                        Path path = mraPath = mraPaths != null ? mraPaths.get(mat) : null;
                        if (mraPath != null && Files.isRegularFile(mraPath, new LinkOption[0])) {
                            try (InputStream mis2 = Files.newInputStream(mraPath, new OpenOption[0]);){
                                BufferedImage mraImg = ImageIO.read(mis2);
                                if (mraImg != null) {
                                    BlockDeltaAssetManager.applyMraAlphaCutout(image, mraImg, flags.alphaCutoff);
                                }
                            }
                            catch (Exception mis2) {}
                        }
                    } else if (!flags.baseAlphaIsOpacity && !isHologramOrGlass) {
                        BlockDeltaAssetManager.forceOpaqueAlpha(image);
                    }
                    String safeMat = mat.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]", "_");
                    ResourceLocation texId = new ResourceLocation("clickgui", "weaponmodel/" + weaponId + "/base_" + safeMat);
                    DynamicTexture tex = new DynamicTexture(image);
                    tm.loadTexture(texId, (ITextureObject)tex);
                    registered.put(mat, texId);
                }
                catch (Throwable throwable2) {
                    throwable = throwable2;
                    throw throwable2;
                }
                finally {
                    if (is == null) continue;
                    if (throwable != null) {
                        try {
                            is.close();
                        }
                        catch (Throwable throwable3) {
                            throwable.addSuppressed(throwable3);
                        }
                        continue;
                    }
                    is.close();
                }
            }
            catch (Exception e) {
                System.err.println("[WeaponModel] Texture load failed (" + pngPath + "): " + e.getMessage());
            }
        }
        return registered;
    }

    private Map<String, ResourceLocation> registerAuxTextures(String weaponId, String prefix, Map<String, Path> paths, ResourceLocation fallbackId) {
        LinkedHashMap<String, ResourceLocation> registered = new LinkedHashMap<String, ResourceLocation>();
        Minecraft client = Minecraft.getMinecraft();
        if (client == null || client.getTextureManager() == null) {
            return registered;
        }
        TextureManager tm = client.getTextureManager();
        LinkedHashMap<Path, ResourceLocation> pathDedup = new LinkedHashMap<Path, ResourceLocation>();
        for (Map.Entry<String, Path> entry : paths.entrySet()) {
            String mat = entry.getKey();
            Path pngPath = entry.getValue();
            if (pngPath == null) {
                if (fallbackId == null) continue;
                registered.put(mat, fallbackId);
                continue;
            }
            ResourceLocation existing = (ResourceLocation)pathDedup.get(pngPath);
            if (existing != null) {
                registered.put(mat, existing);
                continue;
            }
            try {
                InputStream is = Files.newInputStream(pngPath, new OpenOption[0]);
                Throwable throwable = null;
                try {
                    BufferedImage image = ImageIO.read(is);
                    if (image == null) continue;
                    String safeMat = mat.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]", "_");
                    ResourceLocation texId = new ResourceLocation("clickgui", "weaponmodel/" + weaponId + "/" + prefix + "_" + safeMat);
                    DynamicTexture tex = new DynamicTexture(image);
                    tm.loadTexture(texId, (ITextureObject)tex);
                    pathDedup.put(pngPath, texId);
                    registered.put(mat, texId);
                }
                catch (Throwable throwable2) {
                    throwable = throwable2;
                    throw throwable2;
                }
                finally {
                    if (is == null) continue;
                    if (throwable != null) {
                        try {
                            is.close();
                        }
                        catch (Throwable throwable3) {
                            throwable.addSuppressed(throwable3);
                        }
                        continue;
                    }
                    is.close();
                }
            }
            catch (Exception e) {
                if (fallbackId == null) continue;
                registered.put(mat, fallbackId);
            }
        }
        return registered;
    }

    private static void applyMraAlphaCutout(BufferedImage base, BufferedImage mra, float cutoff) {
        int bw = base.getWidth();
        int bh = base.getHeight();
        int mw = mra.getWidth();
        int mh = mra.getHeight();
        int cutoffByte = Math.max(1, Math.min(254, Math.round(cutoff * 255.0f)));
        for (int y = 0; y < bh; ++y) {
            int my = y * mh / bh;
            for (int x = 0; x < bw; ++x) {
                int mx = x * mw / bw;
                int mraAlpha = mra.getRGB(mx, my) >>> 24 & 0xFF;
                int outAlpha = mraAlpha >= cutoffByte ? 255 : 0;
                int rgb = base.getRGB(x, y) & 0xFFFFFF;
                base.setRGB(x, y, outAlpha << 24 | rgb);
            }
        }
    }

    private static void forceOpaqueAlpha(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        for (int y = 0; y < h; ++y) {
            for (int x = 0; x < w; ++x) {
                int argb = image.getRGB(x, y);
                if ((argb & 0xFF000000) == -16777216) continue;
                image.setRGB(x, y, argb | 0xFF000000);
            }
        }
    }

    public static Map<String, Path> resolveMaterialTexturePaths(Path root, String weaponId, WeaponAnimationSet.Metadata meta, List<RbmModel> models) {
        LinkedHashMap<String, Path> resolved = new LinkedHashMap<String, Path>();
        Path texDir = root.resolve("textures").resolve("weapon").resolve(weaponId);
        for (RbmModel model : models) {
            if (model == null) continue;
            for (RbmModel.Primitive prim : model.primitives) {
                Path mp;
                Path bound;
                WeaponAnimationSet.MaterialFlags flags;
                String mat = prim.material;
                if (resolved.containsKey(mat)) continue;
                if ("screen".equalsIgnoreCase(mat)) {
                    Path s2 = texDir.resolve("screen02.png");
                    Path s1 = texDir.resolve("screen01.png");
                    if (BlockDeltaAssetManager.isNonTinyPng(s2)) {
                        resolved.put(mat, s2);
                        continue;
                    }
                    if (BlockDeltaAssetManager.isNonTinyPng(s1)) {
                        resolved.put(mat, s1);
                        continue;
                    }
                }
                WeaponAnimationSet.MaterialFlags materialFlags = flags = meta != null ? meta.getMaterialFlags(mat) : null;
                if (flags != null && flags.bindings != null && flags.bindings.containsKey("blade") && Files.isRegularFile(bound = BlockDeltaAssetManager.texturePath(texDir, flags.bindings.get("blade") + ".png"), new LinkOption[0])) {
                    resolved.put(mat, bound);
                    continue;
                }
                Path subBlade = BlockDeltaAssetManager.texturePath(texDir, mat + "_blade.png");
                if (Files.isRegularFile(subBlade, new LinkOption[0])) {
                    resolved.put(mat, subBlade);
                    continue;
                }
                Path subBladeLower = BlockDeltaAssetManager.texturePath(texDir, mat.toLowerCase(Locale.ROOT) + "_blade.png");
                if (Files.isRegularFile(subBladeLower, new LinkOption[0])) {
                    resolved.put(mat, subBladeLower);
                    continue;
                }
                Path direct = BlockDeltaAssetManager.texturePath(texDir, mat + ".png");
                if (Files.isRegularFile(direct, new LinkOption[0])) {
                    resolved.put(mat, direct);
                    continue;
                }
                Path lower = BlockDeltaAssetManager.texturePath(texDir, mat.toLowerCase(Locale.ROOT) + ".png");
                if (Files.isRegularFile(lower, new LinkOption[0])) {
                    resolved.put(mat, lower);
                    continue;
                }
                if (meta != null && meta.materialTextureFiles.containsKey(mat) && Files.isRegularFile(mp = BlockDeltaAssetManager.texturePath(root, meta.materialTextureFiles.get(mat)), new LinkOption[0])) {
                    resolved.put(mat, mp);
                    continue;
                }
                Path bladeFallback = texDir.resolve("blade.png");
                if (!Files.isRegularFile(bladeFallback, new LinkOption[0])) continue;
                resolved.put(mat, bladeFallback);
            }
        }
        return resolved;
    }

    private static Map<String, Path> resolveMaterialAuxiliaryPaths(Path root, String weaponId, WeaponAnimationSet.Metadata meta, List<RbmModel> models, String bindingKey, String defaultFileName) {
        LinkedHashMap<String, Path> resolved = new LinkedHashMap<String, Path>();
        Path texDir = root.resolve("textures").resolve("weapon").resolve(weaponId);
        Path mainFallback = texDir.resolve(defaultFileName);
        for (RbmModel model : models) {
            if (model == null) continue;
            for (RbmModel.Primitive prim : model.primitives) {
                Path bound;
                WeaponAnimationSet.MaterialFlags flags;
                String mat = prim.material;
                if (resolved.containsKey(mat)) continue;
                WeaponAnimationSet.MaterialFlags materialFlags = flags = meta != null ? meta.getMaterialFlags(mat) : null;
                if (flags != null && flags.bindings != null && flags.bindings.containsKey(bindingKey) && BlockDeltaAssetManager.isNonTinyPng(bound = BlockDeltaAssetManager.texturePath(texDir, flags.bindings.get(bindingKey) + ".png"))) {
                    resolved.put(mat, bound);
                    continue;
                }
                Path sub = BlockDeltaAssetManager.texturePath(texDir, mat + "_" + bindingKey + ".png");
                if (BlockDeltaAssetManager.isNonTinyPng(sub)) {
                    resolved.put(mat, sub);
                    continue;
                }
                Path subLower = BlockDeltaAssetManager.texturePath(texDir, mat.toLowerCase(Locale.ROOT) + "_" + bindingKey + ".png");
                if (BlockDeltaAssetManager.isNonTinyPng(subLower)) {
                    resolved.put(mat, subLower);
                    continue;
                }
                if ("blade".equalsIgnoreCase(mat) && BlockDeltaAssetManager.isNonTinyPng(mainFallback)) {
                    resolved.put(mat, mainFallback);
                    continue;
                }
                if ("mra".equals(bindingKey) && BlockDeltaAssetManager.isNonTinyPng(mainFallback)) {
                    resolved.put(mat, mainFallback);
                    continue;
                }
                resolved.put(mat, null);
            }
        }
        return resolved;
    }

    private static Path texturePath(Path directory, String relativePath) {
        try {
            return AssetInput.within(directory, relativePath);
        }
        catch (IOException | RuntimeException e) {
            return directory;
        }
    }

    private static boolean isNonTinyPng(Path p) {
        try {
            return Files.isRegularFile(p, new LinkOption[0]) && Files.size(p) > 256L;
        }
        catch (Exception e) {
            return false;
        }
    }

    public static final class LoadedWeapon {
        public final String id;
        public final WeaponAnimationSet.Metadata metadata;
        public final RbmModel firstPersonModel;
        public final RbmModel worldModel;
        public final WeaponAnimationSet.BoneTrackSet firstPersonAnims;
        public final WeaponAnimationSet.BoneTrackSet thirdPersonAnims;
        public final WeaponAnimationSet.HandTrackSet handTracks;
        public final WeaponAnimationSet.CameraTrackSet cameraTracks;
        public final List<LoadedProp> props;
        public final Map<String, ResourceLocation> materialTextures;
        public final Map<String, ResourceLocation> materialMraTextures;
        public final Map<String, ResourceLocation> materialNormalTextures;
        public final Map<String, ResourceLocation> materialMaskTextures;
        public final Map<String, ResourceLocation> materialPatternTextures;
        public final float[] fpBoneTrsScratch;
        public final float[] tpBoneTrsScratch;

        LoadedWeapon(String id, WeaponAnimationSet.Metadata metadata, RbmModel firstPersonModel, RbmModel worldModel, WeaponAnimationSet.BoneTrackSet firstPersonAnims, WeaponAnimationSet.BoneTrackSet thirdPersonAnims, WeaponAnimationSet.HandTrackSet handTracks, WeaponAnimationSet.CameraTrackSet cameraTracks, List<LoadedProp> props, Map<String, ResourceLocation> materialTextures, Map<String, ResourceLocation> materialMraTextures, Map<String, ResourceLocation> materialNormalTextures, Map<String, ResourceLocation> materialMaskTextures, Map<String, ResourceLocation> materialPatternTextures) {
            this.id = id;
            this.metadata = metadata;
            this.firstPersonModel = firstPersonModel;
            this.worldModel = worldModel;
            this.firstPersonAnims = firstPersonAnims;
            this.thirdPersonAnims = thirdPersonAnims;
            this.handTracks = handTracks;
            this.cameraTracks = cameraTracks;
            this.props = props;
            this.materialTextures = materialTextures;
            this.materialMraTextures = materialMraTextures;
            this.materialNormalTextures = materialNormalTextures;
            this.materialMaskTextures = materialMaskTextures;
            this.materialPatternTextures = materialPatternTextures;
            this.fpBoneTrsScratch = firstPersonModel != null ? new float[firstPersonModel.bones.length * 10] : new float[]{};
            this.tpBoneTrsScratch = worldModel != null ? new float[worldModel.bones.length * 10] : new float[]{};
        }
    }

    public static final class LoadedProp {
        public final String name;
        public final RbmModel model;
        public final WeaponAnimationSet.BoneTrackSet anims;
        public final Map<String, WeaponAnimationSet.PropClipWindow> clipWindows;
        public final float[] boneTrsScratch;

        LoadedProp(String name, RbmModel model, WeaponAnimationSet.BoneTrackSet anims, Map<String, WeaponAnimationSet.PropClipWindow> clipWindows) {
            this.name = name;
            this.model = model;
            this.anims = anims;
            this.clipWindows = clipWindows;
            this.boneTrsScratch = model != null ? new float[model.bones.length * 10] : new float[]{};
        }
    }
}


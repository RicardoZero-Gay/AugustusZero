/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonArray
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Quaternionf
 *  org.joml.Quaternionfc
 *  org.joml.Vector3f
 *  org.joml.Vector3fc
 */
package xyz.daikirai.render.weaponmodel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import xyz.daikirai.render.weaponmodel.AssetInput;

public final class WeaponAnimationSet {
    private static JsonObject readJson(Path path) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
            JsonObject jsonObject = new JsonParser().parse((Reader)reader).getAsJsonObject();
            return jsonObject;
        }
    }

    public static final class Metadata {
        public final String displayName;
        public final Map<String, String> materialTextureFiles;
        public final Map<String, Integer> materialColors;
        public final Map<String, MaterialFlags> materialFlags;
        public final Map<String, List<SoundMarker>> clipSoundMarkers;
        public final Map<String, List<String>> soundEventSamples;
        public final List<PropDefinition> props;
        public final String defaultForm;
        public final float specialEquipProbability;
        public final float fireInterval;

        Metadata(String displayName, Map<String, String> materialTextureFiles, Map<String, Integer> materialColors, Map<String, MaterialFlags> materialFlags, Map<String, List<SoundMarker>> clipSoundMarkers, Map<String, List<String>> soundEventSamples, List<PropDefinition> props, String defaultForm, float specialEquipProbability, float fireInterval) {
            this.displayName = displayName;
            this.materialTextureFiles = materialTextureFiles;
            this.materialColors = materialColors;
            this.materialFlags = materialFlags;
            this.clipSoundMarkers = clipSoundMarkers;
            this.soundEventSamples = soundEventSamples;
            this.props = props;
            this.defaultForm = defaultForm;
            this.specialEquipProbability = specialEquipProbability;
            this.fireInterval = fireInterval;
        }

        public MaterialFlags getMaterialFlags(String material) {
            if (material == null) {
                return MaterialFlags.DEFAULT;
            }
            MaterialFlags f = this.materialFlags.get(material);
            if (f != null) {
                return f;
            }
            f = this.materialFlags.get(material.toLowerCase());
            return f != null ? f : MaterialFlags.DEFAULT;
        }

        public static Metadata load(Path weaponDir, String fallbackName) {
            Path soundsPath;
            Path playbackPath;
            Path effectsPath;
            LinkedHashMap<String, String> texFiles = new LinkedHashMap<String, String>();
            LinkedHashMap<String, Integer> colors = new LinkedHashMap<String, Integer>();
            LinkedHashMap<String, MaterialFlags> matFlags = new LinkedHashMap<String, MaterialFlags>();
            HashMap<String, List<SoundMarker>> soundMarkers = new HashMap<String, List<SoundMarker>>();
            HashMap<String, List<String>> eventSamples = new HashMap<String, List<String>>();
            String name = fallbackName;
            float specialProb = 0.3f;
            float fireInterval = 0.45f;
            Path manifestPath = weaponDir.resolve("manifest.json");
            if (Files.isRegularFile(manifestPath, new LinkOption[0])) {
                try {
                    JsonObject obj = WeaponAnimationSet.readJson(manifestPath);
                    if (obj.has("name")) {
                        name = obj.get("name").getAsString();
                    }
                    if (obj.has("textures") && obj.get("textures").isJsonArray()) {
                        for (JsonElement el : obj.getAsJsonArray("textures")) {
                            JsonArray arr;
                            JsonObject tObj;
                            String mat;
                            if (!el.isJsonObject() || (mat = (tObj = el.getAsJsonObject()).has("material") ? tObj.get("material").getAsString() : null) == null) continue;
                            if (tObj.has("file")) {
                                texFiles.put(mat, tObj.get("file").getAsString());
                            }
                            if (!tObj.has("color") || !tObj.get("color").isJsonArray() || (arr = tObj.getAsJsonArray("color")).size() < 4) continue;
                            int r = Metadata.clampByte(arr.get(0).getAsFloat());
                            int g = Metadata.clampByte(arr.get(1).getAsFloat());
                            int b = Metadata.clampByte(arr.get(2).getAsFloat());
                            int a = Metadata.clampByte(arr.get(3).getAsFloat());
                            colors.put(mat, a << 24 | r << 16 | g << 8 | b);
                        }
                    }
                }
                catch (Exception obj) {
                    // empty catch block
                }
            }
            if (Files.isRegularFile(effectsPath = weaponDir.resolve("effects.json"), new LinkOption[0])) {
                try {
                    JsonObject obj = WeaponAnimationSet.readJson(effectsPath);
                    if (obj.has("materials") && obj.get("materials").isJsonObject()) {
                        JsonObject mats = obj.getAsJsonObject("materials");
                        for (Map.Entry entry : mats.entrySet()) {
                            boolean translucent;
                            if (!((JsonElement)entry.getValue()).isJsonObject()) continue;
                            JsonObject mObj = ((JsonElement)entry.getValue()).getAsJsonObject();
                            String matName = (String)entry.getKey();
                            String profile = mObj.has("profile") && !mObj.get("profile").isJsonNull() ? mObj.get("profile").getAsString() : "default";
                            boolean alphaIsOpacity = !mObj.has("baseAlphaIsOpacity") || mObj.get("baseAlphaIsOpacity").getAsBoolean();
                            boolean opacityFromMraAlpha = mObj.has("opacityFromMraAlpha") && mObj.get("opacityFromMraAlpha").getAsBoolean();
                            float alphaCutoff = mObj.has("alphaCutoff") ? mObj.get("alphaCutoff").getAsFloat() : 0.1f;
                            boolean bl = translucent = mObj.has("translucent") && mObj.get("translucent").getAsBoolean();
                            if ("hologram".equalsIgnoreCase(profile) || "glass".equalsIgnoreCase(profile) || "motion_blur".equalsIgnoreCase(profile)) {
                                translucent = true;
                            }
                            LinkedHashMap bindings = new LinkedHashMap();
                            if (mObj.has("bindings") && mObj.get("bindings").isJsonObject()) {
                                for (Map.Entry bEl : mObj.getAsJsonObject("bindings").entrySet()) {
                                    if (!((JsonElement)bEl.getValue()).isJsonPrimitive()) continue;
                                    bindings.put(bEl.getKey(), ((JsonElement)bEl.getValue()).getAsString());
                                }
                            }
                            matFlags.put(matName, new MaterialFlags(alphaIsOpacity, opacityFromMraAlpha, alphaCutoff, translucent, profile, Collections.unmodifiableMap(bindings)));
                        }
                    }
                }
                catch (Exception obj) {
                    // empty catch block
                }
            }
            ArrayList<PropDefinition> props = new ArrayList<PropDefinition>();
            Path propsPath = weaponDir.resolve("props.json");
            if (Files.isRegularFile(propsPath, new LinkOption[0])) {
                try {
                    JsonObject obj = WeaponAnimationSet.readJson(propsPath);
                    if (obj.has("props") && obj.get("props").isJsonObject()) {
                        for (Map.Entry pEntry : obj.getAsJsonObject("props").entrySet()) {
                            if (!((JsonElement)pEntry.getValue()).isJsonObject()) continue;
                            JsonObject pObj = ((JsonElement)pEntry.getValue()).getAsJsonObject();
                            String pName = (String)pEntry.getKey();
                            String resRoot = pObj.has("resourceRoot") ? pObj.get("resourceRoot").getAsString() : "props/" + pName + "/";
                            ArrayList<String> pMats = new ArrayList<String>();
                            if (pObj.has("materials") && pObj.get("materials").isJsonArray()) {
                                for (JsonElement mEl : pObj.getAsJsonArray("materials")) {
                                    pMats.add(mEl.getAsString());
                                }
                            }
                            LinkedHashMap clipWins = new LinkedHashMap();
                            if (pObj.has("clips") && pObj.get("clips").isJsonObject()) {
                                java.util.Iterator clipIt = pObj.getAsJsonObject("clips").entrySet().iterator();
                                while (clipIt.hasNext()) {
                                    Map.Entry cEl = (Map.Entry)clipIt.next();
                                    if (!((JsonElement)cEl.getValue()).isJsonObject()) continue;
                                    JsonObject wObj = ((JsonElement)cEl.getValue()).getAsJsonObject();
                                    float s = wObj.has("start") ? wObj.get("start").getAsFloat() : 0.0f;
                                    float e = wObj.has("end") ? wObj.get("end").getAsFloat() : 999.0f;
                                    clipWins.put(cEl.getKey(), new PropClipWindow(s, e));
                                }
                            }
                            props.add(new PropDefinition(pName, resRoot, Collections.unmodifiableList(pMats), Collections.unmodifiableMap(clipWins)));
                        }
                    }
                }
                catch (Exception obj) {
                    // empty catch block
                }
            }
            String defaultForm = null;
            Path formsPath = weaponDir.resolve("forms.json");
            if (Files.isRegularFile(formsPath, new LinkOption[0])) {
                try {
                    JsonObject obj = WeaponAnimationSet.readJson(formsPath);
                    if (obj.has("default") && obj.get("default").isJsonPrimitive()) {
                        defaultForm = obj.get("default").getAsString();
                    }
                }
                catch (Exception obj) {
                    // empty catch block
                }
            }
            if (Files.isRegularFile(playbackPath = weaponDir.resolve("playback.json"), new LinkOption[0])) {
                try {
                    JsonObject uo;
                    JsonObject obj = WeaponAnimationSet.readJson(playbackPath);
                    if (obj.has("fireInterval")) {
                        fireInterval = obj.get("fireInterval").getAsFloat();
                    }
                    if (obj.has("userOverride") && obj.get("userOverride").isJsonObject() && (uo = obj.getAsJsonObject("userOverride")).has("specialEquipProbability")) {
                        specialProb = uo.get("specialEquipProbability").getAsFloat();
                    }
                    if (obj.has("clips") && obj.get("clips").isJsonObject()) {
                        JsonObject clipsObj = obj.getAsJsonObject("clips");
                        for (Map.Entry entry : clipsObj.entrySet()) {
                            JsonObject clipObj;
                            if (!((JsonElement)entry.getValue()).isJsonObject() || !(clipObj = ((JsonElement)entry.getValue()).getAsJsonObject()).has("soundMarkers") || !clipObj.get("soundMarkers").isJsonArray()) continue;
                            ArrayList<SoundMarker> list = new ArrayList<SoundMarker>();
                            for (JsonElement mEl : clipObj.getAsJsonArray("soundMarkers")) {
                                JsonObject mObj;
                                if (!mEl.isJsonObject() || !(mObj = mEl.getAsJsonObject()).has("event")) continue;
                                String ev = mObj.get("event").getAsString();
                                float start = mObj.has("start") ? mObj.get("start").getAsFloat() : 0.0f;
                                boolean stopOnExit = !mObj.has("stopOnSequenceExit") || mObj.get("stopOnSequenceExit").getAsBoolean();
                                list.add(new SoundMarker(ev, start, stopOnExit));
                            }
                            if (list.isEmpty()) continue;
                            soundMarkers.put((String)entry.getKey(), (List<SoundMarker>)list);
                        }
                    }
                }
                catch (Exception obj) {
                    // empty catch block
                }
            }
            if (Files.isRegularFile(soundsPath = weaponDir.resolve("sounds-manifest.json"), new LinkOption[0])) {
                try {
                    JsonObject obj = WeaponAnimationSet.readJson(soundsPath);
                    if (obj.has("events") && obj.get("events").isJsonObject()) {
                        JsonObject evs = obj.getAsJsonObject("events");
                        for (Map.Entry entry : evs.entrySet()) {
                            JsonObject eObj;
                            if (!((JsonElement)entry.getValue()).isJsonObject() || !(eObj = ((JsonElement)entry.getValue()).getAsJsonObject()).has("sampleIds") || !eObj.get("sampleIds").isJsonArray()) continue;
                            ArrayList<String> ids = new ArrayList<String>();
                            for (JsonElement sEl : eObj.getAsJsonArray("sampleIds")) {
                                ids.add(sEl.getAsString());
                            }
                            if (ids.isEmpty()) continue;
                            eventSamples.put((String)entry.getKey(), (List<String>)ids);
                        }
                    }
                }
                catch (Exception exception) {
                    // empty catch block
                }
            }
            return new Metadata(name, texFiles, colors, matFlags, soundMarkers, eventSamples, Collections.unmodifiableList(props), defaultForm, specialProb, fireInterval);
        }

        private static int clampByte(float v) {
            return Math.max(0, Math.min(255, Math.round(v * 255.0f)));
        }
    }

    public static final class SoundMarker {
        public final String eventId;
        public final float startSec;
        public final boolean stopOnExit;

        public SoundMarker(String eventId, float startSec, boolean stopOnExit) {
            this.eventId = eventId;
            this.startSec = startSec;
            this.stopOnExit = stopOnExit;
        }
    }

    public static final class PropDefinition {
        public final String name;
        public final String resourceRoot;
        public final List<String> materials;
        public final Map<String, PropClipWindow> clips;

        public PropDefinition(String name, String resourceRoot, List<String> materials, Map<String, PropClipWindow> clips) {
            this.name = name;
            this.resourceRoot = resourceRoot;
            this.materials = materials;
            this.clips = clips;
        }
    }

    public static final class PropClipWindow {
        public final float start;
        public final float end;

        public PropClipWindow(float start, float end) {
            this.start = start;
            this.end = end;
        }
    }

    public static final class MaterialFlags {
        public final boolean baseAlphaIsOpacity;
        public final boolean opacityFromMraAlpha;
        public final float alphaCutoff;
        public final boolean translucent;
        public final String profile;
        public final Map<String, String> bindings;
        public static final MaterialFlags DEFAULT = new MaterialFlags(true, false, 0.1f, false, "default", Collections.emptyMap());

        public MaterialFlags(boolean baseAlphaIsOpacity, boolean opacityFromMraAlpha, float alphaCutoff, boolean translucent, String profile, Map<String, String> bindings) {
            this.baseAlphaIsOpacity = baseAlphaIsOpacity;
            this.opacityFromMraAlpha = opacityFromMraAlpha;
            this.alphaCutoff = alphaCutoff;
            this.translucent = translucent;
            this.profile = profile;
            this.bindings = bindings;
        }

        public boolean isBloodProfile() {
            return "blood".equalsIgnoreCase(this.profile);
        }
    }

    public static final class CameraTrackSet {
        public final Map<String, CameraClip> clips;

        CameraTrackSet(Map<String, CameraClip> clips) {
            this.clips = Collections.unmodifiableMap(clips);
        }

        public static CameraTrackSet load(Path path) throws IOException {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path, new OpenOption[0]), 32768));){
                int magic = in.readInt();
                if (magic != 1380074289) {
                    throw new IOException("Invalid RBC1 magic: 0x" + Integer.toHexString(magic));
                }
                int clipCount = AssetInput.count(in, 2048, "clips");
                HashMap<String, CameraClip> map = new HashMap<String, CameraClip>(Math.max(8, clipCount * 2));
                for (int c = 0; c < clipCount; ++c) {
                    String name = in.readUTF();
                    float fps = in.readFloat();
                    int frames = AssetInput.count(in, 24000, "frames");
                    int floats = AssetInput.samples(frames, 7);
                    float[] data = new float[floats];
                    for (int i = 0; i < floats; ++i) {
                        data[i] = in.readFloat();
                    }
                    map.put(name, new CameraClip(name, fps, frames, data));
                }
                CameraTrackSet cameraTrackSet = new CameraTrackSet(map);
                return cameraTrackSet;
            }
        }

        public Quaternionf sampleRotation(String clipName, double timeSec, boolean loop) {
            CameraClip clip = this.clips.get(clipName);
            if (clip == null || clip.frameCount <= 0) {
                return new Quaternionf();
            }
            int last = clip.frameCount - 1;
            double fp = timeSec * (double)clip.fps;
            if (loop) {
                if ((fp %= (double)clip.frameCount) < 0.0) {
                    fp += (double)clip.frameCount;
                }
            } else {
                fp = Math.max(0.0, Math.min((double)last, fp));
            }
            int f0 = (int)Math.floor(fp);
            int f1 = loop ? (f0 + 1) % clip.frameCount : Math.min(f0 + 1, last);
            float t = (float)(fp - (double)f0);
            int o0 = f0 * 7;
            int o1 = f1 * 7;
            Quaternionf qa = new Quaternionf(clip.data[o0 + 3], clip.data[o0 + 4], clip.data[o0 + 5], clip.data[o0 + 6]).normalize();
            Quaternionf qb = new Quaternionf(clip.data[o1 + 3], clip.data[o1 + 4], clip.data[o1 + 5], clip.data[o1 + 6]).normalize();
            return qa.slerp((Quaternionfc)qb, t);
        }
    }

    public static final class CameraClip {
        public final String name;
        public final float fps;
        public final int frameCount;
        public final float[] data;

        CameraClip(String name, float fps, int frameCount, float[] data) {
            this.name = name;
            this.fps = fps > 0.0f ? fps : 60.0f;
            this.frameCount = Math.max(1, frameCount);
            this.data = data;
        }
    }

    public static final class HandTrackSet {
        public final Map<String, HandClip> clips;

        HandTrackSet(Map<String, HandClip> clips) {
            this.clips = Collections.unmodifiableMap(clips);
        }

        public static HandTrackSet load(Path path) throws IOException {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path, new OpenOption[0]), 65536));){
                int magic = in.readInt();
                if (magic != 1380075570) {
                    throw new IOException("Invalid RBH2 magic: 0x" + Integer.toHexString(magic));
                }
                int clipCount = AssetInput.count(in, 2048, "clips");
                HashMap<String, HandClip> map = new HashMap<String, HandClip>(Math.max(16, clipCount * 2));
                for (int c = 0; c < clipCount; ++c) {
                    String name = in.readUTF();
                    float fps = in.readFloat();
                    int frames = AssetInput.count(in, 24000, "frames");
                    int floats = frames * 80;
                    float[] data = new float[floats];
                    for (int i = 0; i < floats; ++i) {
                        data[i] = in.readFloat();
                    }
                    map.put(name, new HandClip(name, fps, frames, data));
                }
                HandTrackSet handTrackSet = new HandTrackSet(map);
                return handTrackSet;
            }
        }

        public HandClip getClip(String name) {
            return this.clips.get(name);
        }

        public void sample(HandClip clip, double timeSec, boolean loop, HandPose out) {
            if (clip == null || clip.frameCount <= 0) {
                return;
            }
            int last = clip.frameCount - 1;
            double fp = timeSec * (double)clip.fps;
            if (loop) {
                if ((fp %= (double)clip.frameCount) < 0.0) {
                    fp += (double)clip.frameCount;
                }
            } else {
                fp = Math.max(0.0, Math.min((double)last, fp));
            }
            int f0 = (int)Math.floor(fp);
            int f1 = loop ? (f0 + 1) % clip.frameCount : Math.min(f0 + 1, last);
            float t = (float)(fp - (double)f0);
            int off0 = f0 * 80;
            int off1 = f1 * 80;
            HandTrackSet.lerpMat(clip.data, off0, off1, t, out.knife);
            HandTrackSet.lerpMat(clip.data, off0 + 16, off1 + 16, t, out.rightWrist);
            HandTrackSet.lerpMat(clip.data, off0 + 32, off1 + 32, t, out.leftWrist);
            HandTrackSet.lerpMat(clip.data, off0 + 48, off1 + 48, t, out.rightForearm);
            HandTrackSet.lerpMat(clip.data, off0 + 64, off1 + 64, t, out.leftForearm);
        }

        public static void blend(HandPose a, HandPose b, float alpha, HandPose out) {
            HandTrackSet.blendMat(a.knife, b.knife, alpha, out.knife);
            HandTrackSet.blendMat(a.rightWrist, b.rightWrist, alpha, out.rightWrist);
            HandTrackSet.blendMat(a.leftWrist, b.leftWrist, alpha, out.leftWrist);
            HandTrackSet.blendMat(a.rightForearm, b.rightForearm, alpha, out.rightForearm);
            HandTrackSet.blendMat(a.leftForearm, b.leftForearm, alpha, out.leftForearm);
        }

        private static void lerpMat(float[] data, int offA, int offB, float t, Matrix4f out) {
            Matrix4f ma = new Matrix4f().set(data, offA);
            if (t <= 1.0E-4f || offA == offB) {
                out.set((Matrix4fc)ma);
                return;
            }
            Matrix4f mb = new Matrix4f().set(data, offB);
            HandTrackSet.blendMat(ma, mb, t, out);
        }

        private static void blendMat(Matrix4f a, Matrix4f b, float t, Matrix4f out) {
            Vector3f ta = a.getTranslation(new Vector3f());
            Vector3f tb = b.getTranslation(new Vector3f());
            Vector3f sa = a.getScale(new Vector3f());
            Vector3f sb = b.getScale(new Vector3f());
            Quaternionf qa = a.getNormalizedRotation(new Quaternionf());
            Quaternionf qb = b.getNormalizedRotation(new Quaternionf());
            ta.lerp((Vector3fc)tb, t);
            sa.lerp((Vector3fc)sb, t);
            qa.slerp((Quaternionfc)qb, t);
            out.translationRotateScale((Vector3fc)ta, (Quaternionfc)qa, (Vector3fc)sa);
        }
    }

    public static final class HandClip {
        public final String name;
        public final float fps;
        public final int frameCount;
        public final float duration;
        public final float[] data;

        HandClip(String name, float fps, int frameCount, float[] data) {
            this.name = name;
            this.fps = fps > 0.0f ? fps : 60.0f;
            this.frameCount = Math.max(1, frameCount);
            this.duration = this.frameCount > 1 ? (float)(this.frameCount - 1) / this.fps : 0.0f;
            this.data = data;
        }
    }

    public static final class HandPose {
        public final Matrix4f knife = new Matrix4f();
        public final Matrix4f rightWrist = new Matrix4f();
        public final Matrix4f leftWrist = new Matrix4f();
        public final Matrix4f rightForearm = new Matrix4f();
        public final Matrix4f leftForearm = new Matrix4f();
    }

    public static final class BoneTrackSet {
        public final int boneCount;
        public final Map<String, BoneClip> clips;

        BoneTrackSet(int boneCount, Map<String, BoneClip> clips) {
            this.boneCount = boneCount;
            this.clips = Collections.unmodifiableMap(clips);
        }

        public static BoneTrackSet load(Path path) throws IOException {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path, new OpenOption[0]), 65536));){
                int magic = in.readInt();
                if (magic != 1380073777) {
                    throw new IOException("Invalid RBA1 magic: 0x" + Integer.toHexString(magic));
                }
                int boneCount = AssetInput.count(in, 512, "bones");
                int clipCount = AssetInput.count(in, 2048, "clips");
                HashMap<String, BoneClip> map = new HashMap<String, BoneClip>(Math.max(8, clipCount * 2));
                for (int c = 0; c < clipCount; ++c) {
                    String name = in.readUTF();
                    float fps = in.readFloat();
                    int frames = AssetInput.count(in, 24000, "frames");
                    int floats = AssetInput.samples(frames, boneCount * 10);
                    float[] data = new float[floats];
                    for (int i = 0; i < floats; ++i) {
                        data[i] = in.readFloat();
                    }
                    map.put(name, new BoneClip(name, fps, frames, data));
                }
                BoneTrackSet boneTrackSet = new BoneTrackSet(boneCount, map);
                return boneTrackSet;
            }
        }

        public BoneClip getClip(String name) {
            return this.clips.get(name);
        }

        public void sample(BoneClip clip, double timeSec, boolean loop, float[] outTrs) {
            int bc = this.boneCount;
            if (clip == null || clip.frameCount <= 0) {
                return;
            }
            int last = clip.frameCount - 1;
            if (last == 0) {
                System.arraycopy(clip.data, 0, outTrs, 0, bc * 10);
                return;
            }
            double fp = timeSec * (double)clip.fps;
            if (loop) {
                if ((fp %= (double)clip.frameCount) < 0.0) {
                    fp += (double)clip.frameCount;
                }
            } else {
                fp = Math.max(0.0, Math.min((double)last, fp));
            }
            int f0 = (int)Math.floor(fp);
            int f1 = loop ? (f0 + 1) % clip.frameCount : Math.min(f0 + 1, last);
            float t = (float)(fp - (double)f0);
            int off0 = f0 * bc * 10;
            int off1 = f1 * bc * 10;
            for (int b = 0; b < bc; ++b) {
                float qw;
                float qz;
                float qy;
                float qx;
                float len;
                int o = b * 10;
                int oa = off0 + o;
                int ob = off1 + o;
                float inv = 1.0f - t;
                outTrs[o] = clip.data[oa] * inv + clip.data[ob] * t;
                outTrs[o + 1] = clip.data[oa + 1] * inv + clip.data[ob + 1] * t;
                outTrs[o + 2] = clip.data[oa + 2] * inv + clip.data[ob + 2] * t;
                float ax = clip.data[oa + 3];
                float bx = clip.data[ob + 3];
                float ay = clip.data[oa + 4];
                float by = clip.data[ob + 4];
                float az = clip.data[oa + 5];
                float bz = clip.data[ob + 5];
                float aw = clip.data[oa + 6];
                float bw = clip.data[ob + 6];
                if (ax * bx + ay * by + az * bz + aw * bw < 0.0f) {
                    bx = -bx;
                    by = -by;
                    bz = -bz;
                    bw = -bw;
                }
                if ((len = (float)Math.sqrt((qx = ax * inv + bx * t) * qx + (qy = ay * inv + by * t) * qy + (qz = az * inv + bz * t) * qz + (qw = aw * inv + bw * t) * qw)) > 1.0E-6f) {
                    float rl = 1.0f / len;
                    qx *= rl;
                    qy *= rl;
                    qz *= rl;
                    qw *= rl;
                } else {
                    qx = 0.0f;
                    qy = 0.0f;
                    qz = 0.0f;
                    qw = 1.0f;
                }
                outTrs[o + 3] = qx;
                outTrs[o + 4] = qy;
                outTrs[o + 5] = qz;
                outTrs[o + 6] = qw;
                outTrs[o + 7] = clip.data[oa + 7] * inv + clip.data[ob + 7] * t;
                outTrs[o + 8] = clip.data[oa + 8] * inv + clip.data[ob + 8] * t;
                outTrs[o + 9] = clip.data[oa + 9] * inv + clip.data[ob + 9] * t;
            }
        }
    }

    public static final class BoneClip {
        public final String name;
        public final float fps;
        public final int frameCount;
        public final float duration;
        public final float[] data;

        BoneClip(String name, float fps, int frameCount, float[] data) {
            this.name = name;
            this.fps = fps > 0.0f ? fps : 60.0f;
            this.frameCount = Math.max(1, frameCount);
            this.duration = this.frameCount > 1 ? (float)(this.frameCount - 1) / this.fps : 0.0f;
            this.data = data;
        }
    }
}


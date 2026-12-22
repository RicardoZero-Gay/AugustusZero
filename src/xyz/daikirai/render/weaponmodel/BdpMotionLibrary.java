/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.joml.Quaternionf
 *  org.joml.Quaternionfc
 *  org.joml.Vector3f
 *  org.joml.Vector3fc
 */
package xyz.daikirai.render.weaponmodel;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import xyz.daikirai.render.weaponmodel.AssetInput;

public final class BdpMotionLibrary {
    public static final int BONE_ROOT = 0;
    public static final int BONE_HIPS = 1;
    public static final int BONE_SPINE = 2;
    public static final int BONE_SPINE1 = 3;
    public static final int BONE_SPINE2 = 4;
    public static final int BONE_RIGHT_SHOULDER = 5;
    public static final int BONE_RIGHT_ARM = 6;
    public static final int BONE_RIGHT_FOREARM = 7;
    public static final int BONE_RIGHT_HAND = 8;
    public static final int BONE_WEAPON_RIGHT = 9;
    public static final int BONE_NECK = 11;
    public static final int BONE_HEAD = 12;
    public static final int BONE_LEFT_SHOULDER = 13;
    public static final int BONE_LEFT_ARM = 14;
    public static final int BONE_LEFT_FOREARM = 15;
    public static final int BONE_LEFT_HAND = 16;
    public static final int BONE_WEAPON_LEFT = 17;
    public static final int BONE_LEFT_UP_LEG = 19;
    public static final int BONE_LEFT_LEG = 20;
    public static final int BONE_LEFT_FOOT = 21;
    public static final int BONE_RIGHT_UP_LEG = 23;
    public static final int BONE_RIGHT_LEG = 24;
    public static final int BONE_RIGHT_FOOT = 25;
    public static final boolean[] UPPER_BODY_MASK = new boolean[27];
    public final int boneCount;
    public final String[] boneNames;
    public final int[] parentIndices;
    private final Map<String, Clip> clips;

    private BdpMotionLibrary(int boneCount, String[] boneNames, int[] parentIndices, Map<String, Clip> clips) {
        this.boneCount = boneCount;
        this.boneNames = boneNames;
        this.parentIndices = parentIndices;
        this.clips = Collections.unmodifiableMap(clips);
    }

    public static BdpMotionLibrary load(Path motionBinPath) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(motionBinPath, new OpenOption[0]), 65536));){
            int magic = in.readInt();
            if (magic != 1111773233) {
                throw new IOException("Invalid BDP1 magic: 0x" + Integer.toHexString(magic));
            }
            int boneCount = AssetInput.count(in, 27, "BDP1 bones");
            if (boneCount != 27) {
                throw new IOException("Expected a 27-bone BDP1 skeleton");
            }
            String[] names = new String[boneCount];
            int[] parents = new int[boneCount];
            for (int i = 0; i < boneCount; ++i) {
                names[i] = in.readUTF();
                parents[i] = in.readInt();
            }
            int clipCount = AssetInput.count(in, 2048, "clips");
            HashMap<String, Clip> map = new HashMap<String, Clip>(Math.max(16, clipCount * 2));
            for (int c = 0; c < clipCount; ++c) {
                String clipName = in.readUTF();
                float fps = in.readFloat();
                int frames = AssetInput.count(in, 24000, "frames");
                int floats = AssetInput.samples(frames, boneCount * 10);
                float[] data = new float[floats];
                for (int i = 0; i < floats; ++i) {
                    data[i] = in.readFloat();
                }
                map.put(clipName, new Clip(clipName, fps, frames, data));
            }
            BdpMotionLibrary bdpMotionLibrary = new BdpMotionLibrary(boneCount, names, parents, map);
            return bdpMotionLibrary;
        }
    }

    public Clip getClip(String name) {
        return this.clips.get(name);
    }

    public boolean hasClip(String name) {
        return this.clips.containsKey(name);
    }

    public void sampleClip(Clip clip, double timeSec, boolean loop, float[] outTrs) {
        int bc = this.boneCount;
        if (clip == null || clip.frameCount <= 0) {
            BdpMotionLibrary.fillIdentity(outTrs, bc);
            return;
        }
        int last = clip.frameCount - 1;
        if (last == 0) {
            System.arraycopy(clip.data, 0, outTrs, 0, bc * 10);
            return;
        }
        double framePos = timeSec * (double)clip.fps;
        if (loop) {
            if ((framePos %= (double)clip.frameCount) < 0.0) {
                framePos += (double)clip.frameCount;
            }
        } else if (framePos < 0.0) {
            framePos = 0.0;
        } else if (framePos > (double)last) {
            framePos = last;
        }
        int f0 = (int)Math.floor(framePos);
        int f1 = loop ? (f0 + 1) % clip.frameCount : Math.min(f0 + 1, last);
        float alpha = (float)(framePos - (double)f0);
        int off0 = f0 * bc * 10;
        int off1 = f1 * bc * 10;
        BdpMotionLibrary.interpolateTrs(clip.data, off0, clip.data, off1, alpha, outTrs, bc);
    }

    public static void blendTrs(float[] a, float[] b, float alpha, float[] out, int boneCount) {
        if (alpha <= 1.0E-4f) {
            System.arraycopy(a, 0, out, 0, boneCount * 10);
            return;
        }
        if (alpha >= 0.9999f) {
            System.arraycopy(b, 0, out, 0, boneCount * 10);
            return;
        }
        BdpMotionLibrary.interpolateTrs(a, 0, b, 0, alpha, out, boneCount);
    }

    public static void blendMasked(float[] base, float[] overlay, boolean[] mask, float weight, float[] out, int boneCount) {
        System.arraycopy(base, 0, out, 0, boneCount * 10);
        if (weight <= 1.0E-4f) {
            return;
        }
        for (int b = 0; b < boneCount; ++b) {
            if (b >= mask.length || !mask[b]) continue;
            int o = b * 10;
            if (weight >= 0.9999f) {
                System.arraycopy(overlay, o, out, o, 10);
                continue;
            }
            BdpMotionLibrary.blendSingleBone(base, o, overlay, o, weight, out, o);
        }
    }

    private static void interpolateTrs(float[] srcA, int offA, float[] srcB, int offB, float t, float[] out, int boneCount) {
        for (int b = 0; b < boneCount; ++b) {
            int o = b * 10;
            BdpMotionLibrary.blendSingleBone(srcA, offA + o, srcB, offB + o, t, out, o);
        }
    }

    private static void blendSingleBone(float[] a, int oa, float[] b, int ob, float t, float[] out, int oo) {
        float qw;
        float qz;
        float qy;
        float qx;
        float len;
        float inv = 1.0f - t;
        out[oo] = a[oa] * inv + b[ob] * t;
        out[oo + 1] = a[oa + 1] * inv + b[ob + 1] * t;
        out[oo + 2] = a[oa + 2] * inv + b[ob + 2] * t;
        float ax = a[oa + 3];
        float bx = b[ob + 3];
        float ay = a[oa + 4];
        float by = b[ob + 4];
        float az = a[oa + 5];
        float bz = b[ob + 5];
        float aw = a[oa + 6];
        float bw = b[ob + 6];
        float dot = ax * bx + ay * by + az * bz + aw * bw;
        if (dot < 0.0f) {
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
        out[oo + 3] = qx;
        out[oo + 4] = qy;
        out[oo + 5] = qz;
        out[oo + 6] = qw;
        out[oo + 7] = a[oa + 7] * inv + b[ob + 7] * t;
        out[oo + 8] = a[oa + 8] * inv + b[ob + 8] * t;
        out[oo + 9] = a[oa + 9] * inv + b[ob + 9] * t;
    }

    private static void fillIdentity(float[] out, int boneCount) {
        for (int b = 0; b < boneCount; ++b) {
            int o = b * 10;
            out[o] = 0.0f;
            out[o + 1] = 0.0f;
            out[o + 2] = 0.0f;
            out[o + 3] = 0.0f;
            out[o + 4] = 0.0f;
            out[o + 5] = 0.0f;
            out[o + 6] = 1.0f;
            out[o + 7] = 1.0f;
            out[o + 8] = 1.0f;
            out[o + 9] = 1.0f;
        }
    }

    public void evaluateFk(float[] trs, Vector3f[] worldPos, Quaternionf[] worldRot) {
        Vector3f tmp = new Vector3f();
        Quaternionf localQ = new Quaternionf();
        for (int i = 0; i < this.boneCount; ++i) {
            int o = i * 10;
            float tx = trs[o];
            float ty = trs[o + 1];
            float tz = trs[o + 2];
            localQ.set(trs[o + 3], trs[o + 4], trs[o + 5], trs[o + 6]).normalize();
            int par = this.parentIndices[i];
            if (par < 0 || par >= i) {
                worldPos[i].set(tx, ty, tz);
                worldRot[i].set((Quaternionfc)localQ);
                continue;
            }
            tmp.set(tx, ty, tz).rotate((Quaternionfc)worldRot[par]);
            worldPos[i].set((Vector3fc)worldPos[par]).add((Vector3fc)tmp);
            worldRot[i].set((Quaternionfc)worldRot[par]).mul((Quaternionfc)localQ).normalize();
        }
    }

    static {
        BdpMotionLibrary.UPPER_BODY_MASK[3] = true;
        BdpMotionLibrary.UPPER_BODY_MASK[4] = true;
        for (int i = 5; i <= 18; ++i) {
            BdpMotionLibrary.UPPER_BODY_MASK[i] = true;
        }
    }

    public static final class Clip {
        public final String name;
        public final float fps;
        public final int frameCount;
        public final float duration;
        public final float[] data;

        Clip(String name, float fps, int frameCount, float[] data) {
            this.name = name;
            this.fps = fps > 0.0f ? fps : 30.0f;
            this.frameCount = Math.max(1, frameCount);
            this.duration = this.frameCount > 1 ? (float)(this.frameCount - 1) / this.fps : 0.0f;
            this.data = data;
        }
    }
}


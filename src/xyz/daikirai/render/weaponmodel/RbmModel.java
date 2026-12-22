/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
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
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import xyz.daikirai.render.weaponmodel.AssetInput;

public final class RbmModel {
    public final Bone[] bones;
    public final Primitive[] primitives;
    private final Matrix4f[] localMats;
    private final Matrix4f[] worldMats;
    private final Matrix4f[] skinMats;
    private final Quaternionf tmpQuat = new Quaternionf();
    private final Vector3f tmpPos = new Vector3f();
    private final Vector3f tmpScale = new Vector3f();

    private RbmModel(Bone[] bones, Primitive[] primitives) {
        this.bones = bones;
        this.primitives = primitives;
        this.localMats = new Matrix4f[bones.length];
        this.worldMats = new Matrix4f[bones.length];
        this.skinMats = new Matrix4f[bones.length];
        for (int i = 0; i < bones.length; ++i) {
            this.localMats[i] = new Matrix4f();
            this.worldMats[i] = new Matrix4f();
            this.skinMats[i] = new Matrix4f();
        }
    }

    public static RbmModel load(Path path) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path, new OpenOption[0]), 65536));){
            int magic = in.readInt();
            if (magic != 1380076849) {
                throw new IOException("Invalid RBM1 magic: 0x" + Integer.toHexString(magic));
            }
            int boneCount = AssetInput.count(in, 512, "RBM1 bones");
            Bone[] bones = new Bone[boneCount];
            for (int i = 0; i < boneCount; ++i) {
                String name = in.readUTF();
                int parent = in.readInt();
                float[] bindTrs = new float[10];
                for (int k = 0; k < 10; ++k) {
                    bindTrs[k] = in.readFloat();
                }
                float[] m = new float[16];
                for (int k = 0; k < 16; ++k) {
                    m[k] = in.readFloat();
                }
                Matrix4f invBind = new Matrix4f().set(m);
                bones[i] = new Bone(name, parent, bindTrs, invBind);
            }
            int primCount = AssetInput.count(in, 512, "RBM1 primitives");
            Primitive[] prims = new Primitive[primCount];
            for (int p = 0; p < primCount; ++p) {
                String mat = in.readUTF();
                int vc = AssetInput.count(in, 350000, "RBM1 vertices");
                int ic = AssetInput.count(in, 1500000, "RBM1 indices");
                float[] pos = new float[vc * 3];
                float[] norm = new float[vc * 3];
                float[] uvs = new float[vc * 2];
                short[] joints = new short[vc * 4];
                float[] weights = new float[vc * 4];
                for (int v = 0; v < vc; ++v) {
                    int p3 = v * 3;
                    int p2 = v * 2;
                    int p4 = v * 4;
                    pos[p3] = in.readFloat();
                    pos[p3 + 1] = in.readFloat();
                    pos[p3 + 2] = in.readFloat();
                    norm[p3] = in.readFloat();
                    norm[p3 + 1] = in.readFloat();
                    norm[p3 + 2] = in.readFloat();
                    uvs[p2] = in.readFloat();
                    uvs[p2 + 1] = in.readFloat();
                    joints[p4] = in.readShort();
                    joints[p4 + 1] = in.readShort();
                    joints[p4 + 2] = in.readShort();
                    joints[p4 + 3] = in.readShort();
                    weights[p4] = in.readFloat();
                    weights[p4 + 1] = in.readFloat();
                    weights[p4 + 2] = in.readFloat();
                    weights[p4 + 3] = in.readFloat();
                }
                int[] indices = new int[ic];
                for (int idx = 0; idx < ic; ++idx) {
                    indices[idx] = in.readInt();
                    if (indices[idx] >= 0 && indices[idx] < vc) continue;
                    throw new IOException("Invalid RBM1 index");
                }
                prims[p] = new Primitive(mat, vc, ic, pos, norm, uvs, joints, weights, indices);
            }
            RbmModel rbmModel = new RbmModel(bones, prims);
            return rbmModel;
        }
    }

    public void skin(float[] animTrs) {
        int bc = this.bones.length;
        if (animTrs == null || animTrs.length < bc * 10) {
            for (Primitive prim : this.primitives) {
                System.arraycopy(prim.basePos, 0, prim.skinnedPos, 0, prim.basePos.length);
                System.arraycopy(prim.baseNorm, 0, prim.skinnedNorm, 0, prim.baseNorm.length);
            }
            return;
        }
        for (int i = 0; i < bc; ++i) {
            int o = i * 10;
            this.tmpPos.set(animTrs[o], animTrs[o + 1], animTrs[o + 2]);
            this.tmpQuat.set(animTrs[o + 3], animTrs[o + 4], animTrs[o + 5], animTrs[o + 6]).normalize();
            this.tmpScale.set(animTrs[o + 7], animTrs[o + 8], animTrs[o + 9]);
            this.localMats[i].translationRotateScale((Vector3fc)this.tmpPos, (Quaternionfc)this.tmpQuat, (Vector3fc)this.tmpScale);
            int par = this.bones[i].parent;
            if (par >= 0 && par < i) {
                this.worldMats[par].mul((Matrix4fc)this.localMats[i], this.worldMats[i]);
            } else {
                this.worldMats[i].set((Matrix4fc)this.localMats[i]);
            }
            this.worldMats[i].mul((Matrix4fc)this.bones[i].inverseBind, this.skinMats[i]);
        }
        for (Primitive prim : this.primitives) {
            RbmModel.skinPrimitive(prim, this.skinMats, bc);
        }
    }

    private static void skinPrimitive(Primitive prim, Matrix4f[] skinMats, int boneCount) {
        int vc = prim.vertexCount;
        float[] bp = prim.basePos;
        float[] bn = prim.baseNorm;
        float[] sp = prim.skinnedPos;
        float[] sn = prim.skinnedNorm;
        short[] joints = prim.joints;
        float[] weights = prim.weights;
        for (int v = 0; v < vc; ++v) {
            int p3 = v * 3;
            int p4 = v * 4;
            float px = bp[p3];
            float py = bp[p3 + 1];
            float pz = bp[p3 + 2];
            float nx = bn[p3];
            float ny = bn[p3 + 1];
            float nz = bn[p3 + 2];
            float ox = 0.0f;
            float oy = 0.0f;
            float oz = 0.0f;
            float onx = 0.0f;
            float ony = 0.0f;
            float onz = 0.0f;
            float totalW = 0.0f;
            for (int k = 0; k < 4; ++k) {
                int j;
                float w = weights[p4 + k];
                if (w <= 1.0E-5f || (j = joints[p4 + k] & 0xFFFF) >= boneCount) continue;
                Matrix4f m = skinMats[j];
                ox += w * (m.m00() * px + m.m10() * py + m.m20() * pz + m.m30());
                oy += w * (m.m01() * px + m.m11() * py + m.m21() * pz + m.m31());
                oz += w * (m.m02() * px + m.m12() * py + m.m22() * pz + m.m32());
                onx += w * (m.m00() * nx + m.m10() * ny + m.m20() * nz);
                ony += w * (m.m01() * nx + m.m11() * ny + m.m21() * nz);
                onz += w * (m.m02() * nx + m.m12() * ny + m.m22() * nz);
                totalW += w;
            }
            if (totalW <= 1.0E-5f) {
                sp[p3] = px;
                sp[p3 + 1] = py;
                sp[p3 + 2] = pz;
                sn[p3] = nx;
                sn[p3 + 1] = ny;
                sn[p3 + 2] = nz;
                continue;
            }
            sp[p3] = ox;
            sp[p3 + 1] = oy;
            sp[p3 + 2] = oz;
            float nLen = (float)Math.sqrt(onx * onx + ony * ony + onz * onz);
            if (nLen > 1.0E-6f) {
                float inv = 1.0f / nLen;
                sn[p3] = onx * inv;
                sn[p3 + 1] = ony * inv;
                sn[p3 + 2] = onz * inv;
                continue;
            }
            sn[p3] = nx;
            sn[p3 + 1] = ny;
            sn[p3 + 2] = nz;
        }
    }

    public static final class Primitive {
        public final String material;
        public final int vertexCount;
        public final int indexCount;
        public final float[] basePos;
        public final float[] baseNorm;
        public final float[] uvs;
        public final short[] joints;
        public final float[] weights;
        public final int[] indices;
        public final float[] skinnedPos;
        public final float[] skinnedNorm;

        Primitive(String material, int vertexCount, int indexCount, float[] basePos, float[] baseNorm, float[] uvs, short[] joints, float[] weights, int[] indices) {
            this.material = material;
            this.vertexCount = vertexCount;
            this.indexCount = indexCount;
            this.basePos = basePos;
            this.baseNorm = baseNorm;
            this.uvs = uvs;
            this.joints = joints;
            this.weights = weights;
            this.indices = indices;
            this.skinnedPos = new float[vertexCount * 3];
            this.skinnedNorm = new float[vertexCount * 3];
            System.arraycopy(basePos, 0, this.skinnedPos, 0, basePos.length);
            System.arraycopy(baseNorm, 0, this.skinnedNorm, 0, baseNorm.length);
        }
    }

    public static final class Bone {
        public final String name;
        public final int parent;
        public final float[] bindTrs;
        public final Matrix4f inverseBind;

        Bone(String name, int parent, float[] bindTrs, Matrix4f inverseBind) {
            this.name = name;
            this.parent = parent;
            this.bindTrs = bindTrs;
            this.inverseBind = inverseBind;
        }
    }
}


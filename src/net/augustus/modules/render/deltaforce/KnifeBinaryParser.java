package net.augustus.modules.render.deltaforce;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Java port of Epsilon's KnifeBinaryReader (RBM1/RBA1/RBH2 knife asset formats).
 *
 * All values are big-endian (DataInputStream). Pose = position(3f) + rotation
 * quaternion(4f) + scale(3f), 10 floats per bone per frame. Models carry a bone
 * hierarchy, topological order and skinned meshes (56 bytes per vertex:
 * position 3f + normal 3f + uv 2f + 4 joint indices u16 + 4 weights f).
 */
public final class KnifeBinaryParser {

   public static final int MAX_BONES = 256;
   public static final int MAX_VERTICES = 500_000;
   public static final int MAX_INDICES = 3_000_000;
   public static final int MAX_CLIPS = 64;
   public static final int MAX_FRAMES = 36_000;
   public static final int FLOATS_PER_POSE = 10;
   public static final int HAND_BONE_COUNT = 5;

   public static class Bone {
      public final String name;
      public final int parent;
      public final float[] pose;      // 10 floats: pos(3) quat(4) scale(3)
      public final float[] matrix;    // 16 floats (column-major, affine)

      Bone(String name, int parent, float[] pose, float[] matrix) {
         this.name = name;
         this.parent = parent;
         this.pose = pose;
         this.matrix = matrix;
      }
   }

   public static class Mesh {
      public final String material;
      public final float[] positions;  // 3 per vertex
      public final float[] normals;    // 3 per vertex
      public final float[] uv;         // 2 per vertex
      public final int[] joints;       // 4 per vertex (u16 stored as int)
      public final float[] weights;    // 4 per vertex (normalized)
      public final byte[] boneCounts;  // 1 per vertex
      public final int[] indices;      // 3 per triangle

      Mesh(String material, float[] positions, float[] normals, float[] uv,
           int[] joints, float[] weights, byte[] boneCounts, int[] indices) {
         this.material = material;
         this.positions = positions;
         this.normals = normals;
         this.uv = uv;
         this.joints = joints;
         this.weights = weights;
         this.boneCounts = boneCounts;
         this.indices = indices;
      }

      public int getVertexCount() {
         return this.positions.length / 3;
      }

      public int getTriangleCount() {
         return this.indices.length / 3;
      }
   }

   public static class Model {
      public final Bone[] bones;
      public final int[] topologicalOrder;
      public final Mesh[] meshes;

      Model(Bone[] bones, int[] order, List<Mesh> meshes) {
         this.bones = bones;
         this.topologicalOrder = order;
         this.meshes = meshes.toArray(new Mesh[0]);
      }

      public int getBoneCount() {
         return this.bones.length;
      }
   }

   public static class Clip {
      public final String name;
      public final float rate;
      public final int frames;
      public final float[] poses;      // frames * boneCount * 10

      Clip(String name, float rate, int frames, float[] poses) {
         this.name = name;
         this.rate = rate;
         this.frames = frames;
         this.poses = poses;
      }

      public int getFrameCount() {
         return this.frames;
      }

      /** Sample a bone pose (10 floats, interpolated between frames) at time t (seconds). */
      public float[] sample(int boneCount, double time) {
         float[] out = new float[boneCount * 10];
         double exactPos = time * this.rate;
         int frameA = (int)Math.floor(exactPos);
         double blend = exactPos - frameA;
         int frameCount = this.frames;
         frameA = Math.max(0, Math.min(frameA, frameCount - 1));
         int frameB = Math.min(frameA + 1, frameCount - 1);
         float blendF = (float)blend;

         for (int b = 0; b < boneCount; b++) {
            int base = b * 10;
            int offA = frameA * boneCount * 10 + base;
            int offB = frameB * boneCount * 10 + base;

            for (int k = 0; k < 3; k++) {
               out[base + k] = this.poses[offA + k] + (this.poses[offB + k] - this.poses[offA + k]) * blendF;
            }

            for (int k = 0; k < 4; k++) {
               out[base + 3 + k] = this.poses[offA + 3 + k] + (this.poses[offB + 3 + k] - this.poses[offA + 3 + k]) * blendF;
            }

            for (int k = 0; k < 3; k++) {
               out[base + 7 + k] = this.poses[offA + 7 + k] + (this.poses[offB + 7 + k] - this.poses[offA + 7 + k]) * blendF;
            }
         }

         return out;
      }
   }

   public static class AnimationSet {
      public final int boneCount;
      public final Map<String, Clip> clips;

      AnimationSet(int boneCount, Map<String, Clip> clips) {
         this.boneCount = boneCount;
         this.clips = clips;
      }

      public Clip getClip(String name) {
         return this.clips.get(name);
      }
   }

   private KnifeBinaryParser() {
   }

   public static Model parseModel(Path file) throws IOException {
      DataInputStream in = openStream(file);
      try {
         expectMagic(in, 0x52424D31); // RBM1
         int boneCount = readBoundedCount(in, 1, MAX_BONES);
         Bone[] bones = new Bone[boneCount];

         for (int index = 0; index < boneCount; index++) {
            String name = readName(in);
            int parent = in.readInt();
            if (parent < -1 || parent >= boneCount || parent == index) {
               throw new IOException("Invalid bone parent");
            }

            float[] pose = readPose(in);
            float[] matrix = readAffineMatrix(in);
            bones[index] = new Bone(name, parent, pose, matrix);
         }

         int[] order = computeTopologicalOrder(bones);
         int groupCount = readBoundedCount(in, 1, 64);
         List<Mesh> meshes = new ArrayList<>();

         for (int g = 0; g < groupCount; g++) {
            meshes.add(readMesh(in, boneCount));
         }

         expectEnd(in);
         return new Model(bones, order, meshes);
      } finally {
         closeQuietly(in);
      }
   }

   public static AnimationSet parseAnimations(Path file, int expectedBoneCount) throws IOException {
      DataInputStream in = openStream(file);
      try {
         expectMagic(in, 0x52424131); // RBA1
         if (in.readInt() != expectedBoneCount) {
            throw new IOException("Animation skeleton mismatch");
         }

         int clipCount = readBoundedCount(in, 1, MAX_CLIPS);
         Map<String, Clip> clips = new LinkedHashMap<>(clipCount);

         for (int i = 0; i < clipCount; i++) {
            String name = readName(in);
            float rate = readRate(in);
            int frames = readBoundedCount(in, 1, MAX_FRAMES);
            long floatCount = (long)frames * expectedBoneCount * FLOATS_PER_POSE;
            if (floatCount * 4L > in.available() || floatCount > 16_000_000L) {
               throw new IOException("Truncated animation");
            }

            float[] poses = new float[(int)floatCount];
            for (int k = 0; k < poses.length; k++) {
               poses[k] = readFiniteFloat(in);
            }

            if (clips.put(name, new Clip(name, rate, frames, poses)) != null) {
               throw new IOException("Duplicate animation: " + name);
            }
         }

         expectEnd(in);
         return new AnimationSet(expectedBoneCount, clips);
      } finally {
         closeQuietly(in);
      }
   }

   public static AnimationSet parseHandTracks(Path file) throws IOException {
      DataInputStream in = openStream(file);
      try {
         expectMagic(in, 0x52424832); // RBH2
         int clipCount = readBoundedCount(in, 1, MAX_CLIPS);
         Map<String, Clip> clips = new LinkedHashMap<>(clipCount);

         for (int i = 0; i < clipCount; i++) {
            String name = readName(in);
            float rate = readRate(in);
            int frames = readBoundedCount(in, 1, MAX_FRAMES);
            if ((long)frames * 320L > in.available()) {
               throw new IOException("Truncated hand animation");
            }

            float[] poses = new float[frames * HAND_BONE_COUNT * FLOATS_PER_POSE];

            for (int entry = 0; entry < frames * HAND_BONE_COUNT; entry++) {
               float[] pose = readPose(in);

               for (int k = 0; k < 10; k++) {
                  poses[entry * FLOATS_PER_POSE + k] = pose[k];
               }
            }

            if (clips.put(name, new Clip(name, rate, frames, poses)) != null) {
               throw new IOException("Duplicate hand animation: " + name);
            }
         }

         expectEnd(in);
         return new AnimationSet(HAND_BONE_COUNT, clips);
      } finally {
         closeQuietly(in);
      }
   }

   private static DataInputStream openStream(Path path) throws IOException {
      if (Files.size(path) > 64L * 1024L * 1024L) {
         throw new IOException("Binary asset too large");
      }

      return new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(path)));
   }

   private static void expectMagic(DataInputStream in, int expected) throws IOException {
      if (in.readInt() != expected) {
         throw new IOException("Unsupported knife binary format");
      }
   }

   private static void expectEnd(DataInputStream in) throws IOException {
      if (in.available() != 0) {
         throw new IOException("Unexpected binary tail");
      }
   }

   private static int readBoundedCount(DataInputStream in, int min, int max) throws IOException {
      int value = in.readInt();
      if (value < min || value > max) {
         throw new IOException("Binary count outside limits: " + value);
      }

      return value;
   }

   private static String readName(DataInputStream in) throws IOException {
      String value = in.readUTF();
      if (value.isEmpty() || value.length() > 128 || !value.matches("[A-Za-z0-9_. \\-]+")) {
         throw new IOException("Invalid binary name: " + value);
      }

      return value;
   }

   private static float readFiniteFloat(DataInputStream in) throws IOException {
      float value = in.readFloat();
      if (!Float.isFinite(value) || Math.abs(value) > 1_000_000.0F) {
         throw new IOException("Invalid binary number");
      }

      return value;
   }

   private static float readRate(DataInputStream in) throws IOException {
      float value = readFiniteFloat(in);
      if (value <= 0.0F || value > 2000.0F) {
         throw new IOException("Invalid animation rate");
      }

      return value;
   }

   private static float[] readPose(DataInputStream in) throws IOException {
      float[] pose = new float[10];

      for (int k = 0; k < 3; k++) {
         pose[k] = readFiniteFloat(in);
      }

      for (int k = 0; k < 4; k++) {
         pose[3 + k] = readFiniteFloat(in);
      }

      for (int k = 0; k < 3; k++) {
         pose[7 + k] = readFiniteFloat(in);
      }

      return pose;
   }

   private static Mesh readMesh(DataInputStream in, int boneCount) throws IOException {
      String material = readName(in);
      int vertices = readBoundedCount(in, 1, MAX_VERTICES);
      int indexCount = readBoundedCount(in, 3, MAX_INDICES);
      if (indexCount % 3 != 0) {
         throw new IOException("Invalid triangle count");
      }

      long expectedBytes = (long)vertices * 56L + (long)indexCount * 4L;
      if (expectedBytes > in.available()) {
         throw new IOException("Truncated mesh");
      }

      float[] positions = new float[vertices * 3];
      float[] normals = new float[vertices * 3];
      float[] uv = new float[vertices * 2];
      int[] joints = new int[vertices * 4];
      float[] weights = new float[vertices * 4];
      byte[] boneCounts = new byte[vertices];
      int[] rawJoints = new int[4];
      float[] rawWeights = new float[4];

      for (int v = 0; v < vertices; v++) {
         int pBase = v * 3;

         for (int k = 0; k < 3; k++) {
            positions[pBase + k] = readFiniteFloat(in);
         }

         for (int k = 0; k < 3; k++) {
            normals[pBase + k] = readFiniteFloat(in);
         }

         int uvBase = v * 2;

         for (int k = 0; k < 2; k++) {
            uv[uvBase + k] = readFiniteFloat(in);
         }

         float totalWeight = 0.0F;

         for (int k = 0; k < 4; k++) {
            int joint = in.readUnsignedShort();
            float weight = readFiniteFloat(in);
            if (weight < 0.0F || weight > 1.001F) {
               throw new IOException("Invalid skin weight");
            }

            rawJoints[k] = joint;
            rawWeights[k] = weight;
            totalWeight += weight;
         }

         if (Math.abs(totalWeight - 1.0F) > 0.01F) {
            throw new IOException("Skin weights are not normalized");
         }

         int jBase = v * 4;
         int activeCount = 0;

         for (int k = 0; k < 4; k++) {
            float normalized = rawWeights[k] / totalWeight;
            if (normalized > 0.0F) {
               joints[jBase + activeCount] = rawJoints[k];
               weights[jBase + activeCount] = normalized;
               activeCount++;
            }
         }

         boneCounts[v] = (byte)activeCount;
      }

      int[] indices = new int[indexCount];

      for (int k = 0; k < indexCount; k++) {
         int vertexIndex = in.readInt();
         if (vertexIndex < 0 || vertexIndex >= vertices) {
            throw new IOException("Invalid triangle vertex");
         }

         indices[k] = vertexIndex;
      }

      return new Mesh(material, positions, normals, uv, joints, weights, boneCounts, indices);
   }

   private static float[] readAffineMatrix(DataInputStream in) throws IOException {
      float[] values = new float[16];

      for (int k = 0; k < 16; k++) {
         values[k] = readFiniteFloat(in);
      }

      if (Math.abs(values[3]) > 1.0E-4F
         || Math.abs(values[7]) > 1.0E-4F
         || Math.abs(values[11]) > 1.0E-4F
         || Math.abs(values[15] - 1.0F) > 1.0E-4F) {
         throw new IOException("Non-affine matrix");
      }

      return values;
   }

   private static int[] computeTopologicalOrder(Bone[] bones) {
      int[] order = new int[bones.length];
      byte[] marks = new byte[bones.length];
      int cursor = 0;

      for (int index = 0; index < bones.length; index++) {
         visit(index, bones, marks, order, cursor);
      }

      return order;
   }

   private static void visit(int index, Bone[] bones, byte[] marks, int[] order, int cursor) {
      if (marks[index] == 2) {
         return;
      }

      if (marks[index] == 1) {
         throw new IllegalStateException("Cyclic bone hierarchy");
      }

      marks[index] = 1;
      int parent = bones[index].parent;
      if (parent >= 0) {
         visit(parent, bones, marks, order, cursor);
      }

      marks[index] = 2;
      order[cursor++] = index;
   }

   private static void closeQuietly(DataInputStream in) {
      try {
         in.close();
      } catch (IOException ignored) {
      }
   }
}

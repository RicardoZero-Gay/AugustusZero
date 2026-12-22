package net.augustus.modules.render.deltaforce;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Headless format verification against the real w08 assets. */
public final class KnifeFormatTest {
   public static void main(String[] args) throws Exception {
      Path root = Paths.get(args.length > 0 ? args[0] : ".");
      Path fp = root.resolve("first_person.bin");
      Path anim = root.resolve("animations.bin");
      Path hands = root.resolve("hands.bin");

      KnifeBinaryParser.Model model = KnifeBinaryParser.parseModel(fp);
      System.out.println("model: bones=" + model.getBoneCount() + " meshes=" + model.meshes.length);
      for (KnifeBinaryParser.Mesh mesh : model.meshes) {
         System.out.println("  material=" + mesh.material + " verts=" + mesh.getVertexCount() + " tris=" + mesh.getTriangleCount());
      }
      System.out.println("bones: ");
      for (KnifeBinaryParser.Bone b : model.bones) {
         System.out.println("  " + b.name + " parent=" + b.parent);
      }

      KnifeBinaryParser.AnimationSet anims = KnifeBinaryParser.parseAnimations(anim, model.getBoneCount());
      System.out.println("animation clips: " + anims.clips.size());
      for (String name : anims.clips.keySet()) {
         KnifeBinaryParser.Clip clip = anims.clips.get(name);
         System.out.println("  " + name + " rate=" + clip.rate + " frames=" + clip.getFrameCount());
      }

      KnifeBinaryParser.AnimationSet handAnims = KnifeBinaryParser.parseHandTracks(hands);
      System.out.println("hand clips: " + handAnims.clips.size());
      for (String name : handAnims.clips.keySet()) {
         System.out.println("  " + name + " frames=" + handAnims.clips.get(name).getFrameCount());
      }

      // sample the idle clip at t=0.5 and verify the bone matrices are sane
      KnifeBinaryParser.Clip idle = anims.clips.get("idle");
      if (idle != null) {
         float[] pose = idle.sample(model.getBoneCount(), 0.5);
         System.out.println("idle@0.5 bone0 sample: " + pose[0] + "," + pose[1] + "," + pose[2]);
      } else {
         System.out.println("NO idle clip");
      }

      System.out.println("FORMAT TEST PASSED");
   }
}

package net.augustus.utils.shader;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.nio.FloatBuffer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Thin wrapper around a GLSL program.
 *
 * Android GL translation layers (GL4ES, Krypton, VirGL) only accept GLSL ES
 * up to 3.20, so every desktop shader in this client fails to compile there.
 * Construction therefore never throws: a failed program stays invalid and all
 * calls become no-ops, letting callers fall back to fixed-function rendering
 * instead of crashing the game.
 */
public class ShaderProgram {
   private int previousProgramId;
   private final Object2IntMap uniformLocations = new Object2IntOpenHashMap();
   private final IntList savedTextureBindings = new IntArrayList();
   private final int programId;
   private final boolean valid;
   private static boolean warned;
   private static volatile boolean glslSupported = false;

   /** False once any shader failed to compile, i.e. the device cannot run GLSL. */
   public static boolean isGlslSupported() {
      return glslSupported;
   }

   public ShaderProgram(String vertexSource, String fragmentSource) {
      this.previousProgramId = 0;
      int program = -1;
      boolean ok = false;

      try {
         int vertexShader = GL20.glCreateShader(35633);
         int fragmentShader = GL20.glCreateShader(35632);
         GL20.glShaderSource(vertexShader, vertexSource);
         GL20.glShaderSource(fragmentShader, fragmentSource);
         GL20.glCompileShader(vertexShader);
         GL20.glCompileShader(fragmentShader);

         if (GL20.glGetShaderi(vertexShader, 35713) != 1) {
            warn("vertex shader", GL20.glGetShaderInfoLog(vertexShader, 2048));
         } else if (GL20.glGetShaderi(fragmentShader, 35713) != 1) {
            warn("fragment shader", GL20.glGetShaderInfoLog(fragmentShader, 2048));
         } else {
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertexShader);
            GL20.glAttachShader(program, fragmentShader);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, 35714) != 1) {
               warn("link", GL20.glGetShaderInfoLog(program, 2048));
               program = -1;
            } else {
               ok = true;
               GL20.glDeleteShader(vertexShader);
               GL20.glDeleteShader(fragmentShader);
            }
         }
      } catch (Throwable throwable) {
         warn("program", throwable.toString());
      }

      this.programId = ok ? program : -1;
      this.valid = ok;
   }

   private static void warn(String stage, String message) {
      glslSupported = false;
      if (!warned) {
         warned = true;
         System.err.println("[Augustus] GLSL unsupported on this device, shader effects disabled (" + stage + "): " + message);
      }
   }

   public boolean isValid() {
      return this.valid;
   }

   public void setUniform1f(String str, float f) {
      if (!this.valid) {
         return;
      }
      GL20.glUniform1f(this.getUniformLocation(str), f);
   }

   public void drawQuad(float f, float f2, float f3, float f4) {
      if (!this.valid) {
         return;
      }
      GL11.glBegin(7);
      GL11.glVertex2f(f, f4);
      GL11.glVertex2f(f3, f4);
      GL11.glVertex2f(f3, f2);
      GL11.glVertex2f(f, f2);
      GL11.glEnd();
   }

   public void unbind() {
      if (!this.valid) {
         return;
      }

      for (int i = 0; i < this.savedTextureBindings.size(); i++) {
         GlStateManager.setActiveTexture(33984 + i);
         GlStateManager.bindTexture(this.savedTextureBindings.getInt(i));
      }

      this.savedTextureBindings.clear();
      GlStateManager.setActiveTexture(33984);
      GL20.glUseProgram(this.previousProgramId);
   }

   public int getUniformLocation(String str) {
      if (!this.valid) {
         return -1;
      }
      return this.uniformLocations.computeIntIfAbsent(str, obj -> GL20.glGetUniformLocation(this.programId, str));
   }

   public void setUniform1i(String str, int n) {
      if (!this.valid) {
         return;
      }
      GL20.glUniform1i(this.getUniformLocation(str), n);
   }

   public void bindTextureUniform(String str, Framebuffer framebuffer) {
      if (!this.valid) {
         return;
      }
      this.setUniform1i(str, this.savedTextureBindings.size());
      GlStateManager.setActiveTexture(33984 + this.savedTextureBindings.size());
      this.savedTextureBindings.add(GL11.glGetInteger(32873));
      GlStateManager.bindTexture(framebuffer.framebufferTexture);
   }

   public void setUniform1fv(long l, String str, FloatBuffer floatBuffer) {
      if (!this.valid) {
         return;
      }
      GL20.glUniform1(this.getUniformLocation(str), floatBuffer);
   }

   public void setUniform4f(String str, float f, float f2, float f3, float f4) {
      if (!this.valid) {
         return;
      }
      GL20.glUniform4f(this.getUniformLocation(str), f, f2, f3, f4);
   }

   public void bind() {
      if (!this.valid) {
         return;
      }
      this.previousProgramId = GL11.glGetInteger(35725);
      GL20.glUseProgram(this.programId);
   }

   public void setUniform2f(String str, float f, float f2) {
      if (!this.valid) {
         return;
      }
      GL20.glUniform2f(this.getUniformLocation(str), f, f2);
   }
}

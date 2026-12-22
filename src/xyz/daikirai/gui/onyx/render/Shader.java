/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.renderer.OpenGlHelper
 *  org.lwjgl.BufferUtils
 */
package xyz.daikirai.gui.onyx.render;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;

public final class Shader {
    private static final String ROOT = "/assets/onyx/shaders/core/";
    private static final int LOG_SIZE = 1024;
    private static final Pattern INCLUDE = Pattern.compile("(?m)^#include \"([a-z0-9_]+\\.glsl)\"[ \\t]*\\r?$");
    private final String name;
    private String vertexName;
    private final Map<String, Integer> uniforms = new HashMap<String, Integer>();
    private final FloatBuffer buffer = BufferUtils.createFloatBuffer((int)4);
    private int program;
    private boolean valid;

    private Shader(String name) {
        this.name = name;
    }

    public static Shader load(String name) {
        return Shader.load(name, name);
    }

    public static Shader load(String name, String vertexName) {
        Shader shader = new Shader(name);
        shader.vertexName = vertexName;
        try {
            shader.compile();
        }
        catch (Throwable t) {
            System.err.println("[onyx] failed to build shader '" + name + "': " + t);
            shader.valid = false;
        }
        return shader;
    }

    private void compile() throws IOException {
        if (!OpenGlHelper.shadersSupported) {
            System.err.println("[onyx] shaders unsupported, '" + this.name + "' disabled");
            return;
        }
        int vertex = this.compileShader(OpenGlHelper.GL_VERTEX_SHADER, this.vertexName + ".vsh");
        int fragment = this.compileShader(OpenGlHelper.GL_FRAGMENT_SHADER, this.name + ".fsh");
        if (vertex == 0 || fragment == 0) {
            if (vertex != 0) {
                OpenGlHelper.glDeleteShader((int)vertex);
            }
            if (fragment != 0) {
                OpenGlHelper.glDeleteShader((int)fragment);
            }
            return;
        }
        this.program = OpenGlHelper.glCreateProgram();
        OpenGlHelper.glAttachShader((int)this.program, (int)vertex);
        OpenGlHelper.glAttachShader((int)this.program, (int)fragment);
        OpenGlHelper.glLinkProgram((int)this.program);
        OpenGlHelper.glDeleteShader((int)vertex);
        OpenGlHelper.glDeleteShader((int)fragment);
        if (OpenGlHelper.glGetProgrami((int)this.program, (int)OpenGlHelper.GL_LINK_STATUS) == 0) {
            System.err.println("[onyx] failed to link shader '" + this.name + "': " + OpenGlHelper.glGetProgramInfoLog((int)this.program, (int)1024));
            OpenGlHelper.glDeleteProgram((int)this.program);
            this.program = 0;
            return;
        }
        this.valid = true;
    }

    private int compileShader(int type, String file) throws IOException {
        int shader = OpenGlHelper.glCreateShader((int)type);
        OpenGlHelper.glShaderSource((int)shader, (ByteBuffer)Shader.source(file));
        OpenGlHelper.glCompileShader((int)shader);
        if (OpenGlHelper.glGetShaderi((int)shader, (int)OpenGlHelper.GL_COMPILE_STATUS) == 0) {
            System.err.println("[onyx] failed to compile '" + file + "': " + OpenGlHelper.glGetShaderInfoLog((int)shader, (int)1024));
            OpenGlHelper.glDeleteShader((int)shader);
            return 0;
        }
        return shader;
    }

    private static ByteBuffer source(String file) throws IOException {
        Matcher includes = INCLUDE.matcher(Shader.read(file));
        StringBuffer source = new StringBuffer();
        while (includes.find()) {
            includes.appendReplacement(source, Matcher.quoteReplacement(Shader.read(includes.group(1))));
        }
        includes.appendTail(source);
        byte[] bytes = source.toString().getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = BufferUtils.createByteBuffer((int)bytes.length);
        buffer.put(bytes).flip();
        return buffer;
    }

    private static String read(String file) throws IOException {
        try (InputStream in = Shader.class.getResourceAsStream(ROOT + file);){
            int length;
            if (in == null) {
                throw new IOException("Missing shader resource " + file);
            }
            ByteArrayOutputStream source = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            while ((length = in.read(chunk)) != -1) {
                source.write(chunk, 0, length);
            }
            String string = new String(source.toByteArray(), StandardCharsets.UTF_8);
            return string;
        }
    }

    public boolean valid() {
        return this.valid;
    }

    public void use() {
        if (this.valid) {
            OpenGlHelper.glUseProgram((int)this.program);
        }
    }

    public static void unbind() {
        if (OpenGlHelper.shadersSupported) {
            OpenGlHelper.glUseProgram((int)0);
        }
    }

    private int location(String uniform) {
        if (!this.valid) {
            return -1;
        }
        Integer cached = this.uniforms.get(uniform);
        if (cached == null) {
            cached = OpenGlHelper.glGetUniformLocation((int)this.program, (CharSequence)uniform);
            this.uniforms.put(uniform, cached);
        }
        return cached;
    }

    public void uniform1f(String uniform, float value) {
        int location = this.location(uniform);
        if (location >= 0) {
            this.buffer.clear();
            this.buffer.put(value).flip();
            OpenGlHelper.glUniform1((int)location, (FloatBuffer)this.buffer);
        }
    }

    public void uniform2f(String uniform, float x, float y) {
        int location = this.location(uniform);
        if (location >= 0) {
            this.buffer.clear();
            this.buffer.put(x).put(y).flip();
            OpenGlHelper.glUniform2((int)location, (FloatBuffer)this.buffer);
        }
    }

    public void uniform3f(String uniform, float x, float y, float z) {
        int location = this.location(uniform);
        if (location >= 0) {
            this.buffer.clear();
            this.buffer.put(x).put(y).put(z).flip();
            OpenGlHelper.glUniform3((int)location, (FloatBuffer)this.buffer);
        }
    }

    public void uniform4f(String uniform, float x, float y, float z, float w) {
        int location = this.location(uniform);
        if (location >= 0) {
            this.buffer.clear();
            this.buffer.put(x).put(y).put(z).put(w).flip();
            OpenGlHelper.glUniform4((int)location, (FloatBuffer)this.buffer);
        }
    }

    public void uniform1i(String uniform, int value) {
        int location = this.location(uniform);
        if (location >= 0) {
            OpenGlHelper.glUniform1i((int)location, (int)value);
        }
    }

    public void uniformColor(String uniform, int argb) {
        this.uniform3f(uniform, (float)(argb >> 16 & 0xFF) / 255.0f, (float)(argb >> 8 & 0xFF) / 255.0f, (float)(argb & 0xFF) / 255.0f);
    }
}


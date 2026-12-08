package me.sorihiko.dango.shader

import me.sorihiko.dango.DangoLogger
import me.sorihiko.dango.utils.Color

import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20

import java.nio.ByteBuffer
import java.nio.FloatBuffer

/**
 * GLSL 程序封装。
 *
 * 安卓的 GLES 翻译层（GL4ES / Krypton / VirGL）只接受 ES 3.20 语法，Dango 的
 * 桌面 GLSL 全部编译不过。这里把编译/链接失败降级为「程序无效」：
 * 不抛异常，绑定与 uniform 调用全部变成空操作，调用方照常跑，
 * 只是看不到液态玻璃之类的特效（形状仍会以固定管线颜色画出来）。
 */
abstract class GlShader(
    val vertPath: String,
    val fragPath: String,
) {
    private var programId: Int = 0
    private var uniforms = mutableMapOf<String, Int>()

    /** 编译或链接失败后为 false，此时所有 GL 调用都是空操作。 */
    var valid: Boolean = false
        private set

    fun linkProgram() {
        if (programId != 0 || valid) return

        try {
            val vsh = compileShader(vertPath, GL20.GL_VERTEX_SHADER)
            val fsh = compileShader(fragPath, GL20.GL_FRAGMENT_SHADER)

            if (vsh == 0 || fsh == 0) {
                invalidate("shader unavailable on this GL driver")
                return
            }

            val program = GL20.glCreateProgram()
            GL20.glAttachShader(program, vsh)
            GL20.glAttachShader(program, fsh)
            GL20.glLinkProgram(program)

            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                val log = GL20.glGetProgramInfoLog(program, 1024)
                invalidate("link failed: $log")
                return
            }

            GL20.glDeleteShader(vsh)
            GL20.glDeleteShader(fsh)

            programId = program
            valid = true

            uniformsFields().forEach {
                getUniformId(it)
            }
        } catch (t: Throwable) {
            invalidate(t.toString())
        }
    }

    private fun invalidate(reason: String) {
        valid = false
        programId = 0
        if (!warned) {
            warned = true
            DangoLogger.warn("Dango Music shaders disabled on this device ({})", reason)
        }
    }

    open fun uniformsFields(): Array<String> {
        return emptyArray()
    }

    fun bind() {
        if (!valid) return
        GL20.glUseProgram(programId)
    }

    fun unbind() {
        if (!valid) return
        GL20.glUseProgram(0)
    }

    private fun getUniformId(name: String): Int {
        if (!valid) return -1
        if (uniforms.containsKey(name)) return uniforms[name]!!
        val i = GL20.glGetUniformLocation(programId, name)
        uniforms[name] = i
        return i
    }

    /** 返回 0 表示这个着色器在本机不可用（不抛异常）。 */
    private fun compileShader(srcPath: String, type: Int): Int {
        val bytes = this.javaClass
            .getResourceAsStream("/assets/dangomusic/shaders/$srcPath")
            ?.readBytes()

        if (bytes == null) {
            invalidate("missing shader resource $srcPath")
            return 0
        }

        val buffer = ByteBuffer.allocateDirect(bytes.size)
        buffer.put(bytes)
        buffer.flip()

        val shaderId = GL20.glCreateShader(type)
        GL20.glShaderSource(shaderId, buffer)
        GL20.glCompileShader(shaderId)

        if (GL20.glGetShaderi(shaderId, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            val log = GL20.glGetShaderInfoLog(shaderId, 1024)
            invalidate("compile failed ($srcPath): $log")
            return 0
        }

        return shaderId
    }


    protected fun setUniform1f(field: String, a: Float) {
        if (!valid) return
        GL20.glUniform1f(getUniformId(field), a)
    }

    protected fun setUniform1i(field: String, a: Int) {
        if (!valid) return
        GL20.glUniform1i(getUniformId(field), a)
    }

    protected fun setUniformMat4(field: String, matrix: FloatBuffer) {
        if (!valid) return
        GL20.glUniformMatrix4(getUniformId(field), false, matrix)
    }

    protected fun setUniform2f(field: String, a: Float, b: Float) {
        if (!valid) return
        GL20.glUniform2f(getUniformId(field), a, b)
    }

    protected fun setUniform4f(field: String, a: Float, b: Float, c: Float, d: Float) {
        if (!valid) return
        GL20.glUniform4f(getUniformId(field), a, b, c, d)
    }

    protected fun setUniformColor(field: String, color: Color) {
        setUniform4f(field, color.r, color.g, color.b, color.a)
    }

    private companion object {
        var warned = false
    }
}

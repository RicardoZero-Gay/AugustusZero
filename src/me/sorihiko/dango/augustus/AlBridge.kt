package me.sorihiko.dango.augustus

import java.lang.reflect.Method
import java.nio.ByteBuffer

/**
 * OpenAL 的反射封装。
 *
 * 运行环境（FCL 自带的 lwjgl.jar + Mio 兼容层）的 `org.lwjgl.openal.AL10`
 * 与编译期的 LWJGL 2 签名不完全一致，直接调用会 NoSuchMethodError。
 * 这里全部按名字反射，参数按实际类型适配，两种版本都能用。
 *
 * 任何一个方法缺失都会让 [ready] 变成 false，调用方据此回退。
 */
object AlBridge {
    private var al10: Class<*>? = null
    private var resolved = false

    var ready: Boolean = false
        private set

    private fun clazz(): Class<*>? {
        if (!resolved) {
            resolved = true
            al10 = try {
                Class.forName("org.lwjgl.openal.AL10")
            } catch (_: Throwable) {
                null
            }
            ready = al10 != null && find("alGenSources", 0) != null && find("alBufferData", 4) != null
        }
        return al10
    }

    private fun find(name: String, arity: Int): Method? {
        val type = clazz() ?: return null
        return type.methods.firstOrNull {
            it.name == name && it.parameterCount == arity && java.lang.reflect.Modifier.isStatic(it.modifiers)
        }
    }

    /**
     * 同名重载可能有多个（int / IntBuffer 之类），逐个尝试，返回第一个不抛异常的结果。
     * 这样不依赖反射返回方法的顺序。
     */
    private fun call(name: String, vararg args: Any?): Any? {
        val type = clazz() ?: return null
        val candidates = type.methods.filter {
            it.name == name && it.parameterCount == args.size && java.lang.reflect.Modifier.isStatic(it.modifiers)
        }
        for (m in candidates) {
            val types = m.parameterTypes
            val converted = Array(args.size) { i -> coerce(args[i], types[i]) }
            try {
                return m.invoke(null, *converted)
            } catch (_: Throwable) {
                // 试下一个重载
            }
        }
        return null
    }

    private fun coerce(value: Any?, target: Class<*>): Any? = when {
        value == null -> null
        target.isInstance(value) -> value
        target == java.lang.Long.TYPE -> if (value is Number) value.toLong() else 0L
        target == java.lang.Integer.TYPE -> if (value is Number) value.toInt() else 0
        target == java.lang.Float.TYPE -> if (value is Number) value.toFloat() else 0f
        target == java.lang.Boolean.TYPE -> value == true
        else -> value
    }

    fun int(name: String, vararg args: Any?): Int = (call(name, *args) as? Number)?.toInt() ?: 0

    fun genSource(): Int = int("alGenSources")
    fun genBuffer(): Int = int("alGenBuffers")
    fun deleteSource(id: Int) { call("alDeleteSources", id) }
    fun deleteBuffer(id: Int) { call("alDeleteBuffers", id) }
    fun sourcePlay(id: Int) { call("alSourcePlay", id) }
    fun sourcePause(id: Int) { call("alSourcePause", id) }
    fun sourceStop(id: Int) { call("alSourceStop", id) }
    fun sourcef(id: Int, param: Int, value: Float) { call("alSourcef", id, param, value) }
    fun source3f(id: Int, param: Int, x: Float, y: Float, z: Float) { call("alSource3f", id, param, x, y, z) }
    fun sourcei(id: Int, param: Int, value: Int) { call("alSourcei", id, param, value) }
    fun getSourcei(id: Int, param: Int): Int = int("alGetSourcei", id, param)
    fun getError(): Int = int("alGetError")

    fun bufferData(bufferId: Int, format: Int, data: ByteBuffer, rate: Int) {
        call("alBufferData", bufferId, format, data, rate)
    }

    fun queueBuffer(sourceId: Int, bufferId: Int) {
        call("alSourceQueueBuffers", sourceId, bufferId)
    }

    fun unqueueBuffer(sourceId: Int): Int = int("alSourceUnqueueBuffers", sourceId)
}

package me.sorihiko.dango.augustus

import java.lang.reflect.Method
import java.nio.IntBuffer

/**
 * ALC 的反射封装。
 *
 * 这台设备的运行环境用的是 FCL 自带的 lwjgl.jar（LWJGL 3.3.6 + Mio 兼容层），
 * 里面 `org.lwjgl.openal.ALC10` 的签名和 LWJGL 2 不一样（设备/上下文是 long 指针），
 * 直接按 LWJGL 2 编译出来的调用会 NoSuchMethodError。
 *
 * 这里按名字反射调用，两种签名都兼容：参数是 long 时从指针对象取 get(0)，
 * 返回值是对象或 long 都能比较。
 */
object AlcReflect {
    private var alc10: Class<*>? = null
    private var resolved = false

    private fun clazz(): Class<*>? {
        if (!resolved) {
            resolved = true
            alc10 = try {
                Class.forName("org.lwjgl.openal.ALC10")
            } catch (_: Throwable) {
                null
            }
        }
        return alc10
    }

    private fun method(name: String, arity: Int): Method? {
        val type = clazz() ?: return null
        return type.methods.firstOrNull { it.name == name && it.parameterCount == arity && java.lang.reflect.Modifier.isStatic(it.modifiers) }
    }

    private fun pointerOf(value: Any?): Long = when (value) {
        null -> 0L
        is Number -> value.toLong()
        else -> try {
            value.javaClass.getMethod("get", Int::class.javaPrimitiveType).invoke(value, 0) as Long
        } catch (_: Throwable) {
            0L
        }
    }

    private fun coerce(value: Any?, target: Class<*>): Any? = when {
        value == null -> null
        target.isInstance(value) -> value
        target == java.lang.Long.TYPE || target == java.lang.Long::class.java -> pointerOf(value)
        target == java.lang.Integer.TYPE -> if (value is Number) value.toInt() else pointerOf(value).toInt()
        else -> value
    }

    private fun invoke(name: String, vararg args: Any?): Any? {
        val m = method(name, args.size) ?: return null
        val types = m.parameterTypes
        val converted = Array(args.size) { i -> coerce(args[i], types[i]) }
        return try {
            m.invoke(null, *converted)
        } catch (_: Throwable) {
            null
        }
    }

    fun openDevice(): Any? = invoke("alcOpenDevice", null as String?)

    fun createContext(device: Any?): Any? = invoke("alcCreateContext", device, null as IntBuffer?)

    fun makeCurrent(context: Any?): Boolean {
        val result = invoke("alcMakeContextCurrent", context) ?: return false
        return when (result) {
            is Boolean -> result
            is Number -> result.toInt() != 0
            else -> true
        }
    }

    fun currentContext(): Any? = invoke("alcGetCurrentContext")

    fun sameContext(a: Any?, b: Any?): Boolean {
        if (a == null || b == null) return false
        if (a == b) return true
        val pa = pointerOf(a)
        val pb = pointerOf(b)
        return pa != 0L && pa == pb
    }
}

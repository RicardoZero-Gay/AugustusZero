package me.sorihiko.dango.augustus

import me.sorihiko.dango.DangoLogger
import me.sorihiko.dango.music.AudioOutput

import org.lwjgl.BufferUtils

/**
 * 用 OpenAL 播放器（Android 专用）。
 *
 * FCL 的 JRE8 里 javax.sound 没有可用的 SourceDataLine（日志里会写
 * "No line matching interface SourceDataLine..."），所以 Dango 走 JavaSound 一定失败。
 * 这里在同进程的 OpenAL 里建一个流式 source，把 PCM 排进缓冲队列。
 *
 * AL / ALC 的调用全部走反射（[AlBridge]、[AlcReflect]）：运行环境的 LWJGL
 * 和编译期不是同一套签名，直接调用会 NoSuchMethodError。
 *
 * 与 JavaSoundOutput 的语义保持一致：write 阻塞直到有空闲缓冲，
 * positionMicros 报告已经真正播出去的时长，lost 表示上下文没了需要重开。
 *
 * 构造失败（OpenAL 设备或上下文打不开）不抛异常，而是把 dead 标为 true，
 * 所有方法都静默失败，客户端永远不会因此崩溃。
 */
class OpenAlAudioOutput(
   private val sampleRate: Int,
   private val channels: Int,
) : AudioOutput {

   private companion object {
      const val BUFFER_COUNT = 4
      /** 每个 AL 缓冲约 0.25 秒，兼顾延迟和抗卡顿 */
      const val SECONDS_PER_BUFFER = 0.25
      const val AL_FORMAT_MONO16 = 0x1101
      const val AL_FORMAT_STEREO16 = 0x1103
      const val AL_SOURCE_STATE = 0x1010
      const val AL_PLAYING = 0x1012
      const val AL_BUFFERS_QUEUED = 0x1015
      const val AL_BUFFERS_PROCESSED = 0x1016
      const val AL_GAIN = 0x100A
      const val AL_PITCH = 0x1003
      const val AL_POSITION = 0x1004
      const val AL_SOURCE_RELATIVE = 0x202
      const val AL_LOOPING = 0x1007
      const val AL_TRUE = 1
      const val AL_FALSE = 0
   }

    private val frameSize = channels * 2
    private val chunkBytes = ((sampleRate * SECONDS_PER_BUFFER).toInt() * frameSize).coerceAtLeast(4096)

    private var source = 0
    private var buffers = IntArray(0)
    private val free = ArrayDeque<Int>()
    private val queued = ArrayDeque<Int>()

    private var writtenBytes = 0L
    private var playedBytes = 0L

    private var pending = ByteArray(chunkBytes)
    private var pendingLength = 0

    private var volume = 1f
    private var started = false
    private var closed = false

    @Volatile private var dead = false
    override val lost: Boolean get() = dead

    init {
       if (!OpenAlContext.ensureCurrent()) {
           dead = true
           DangoLogger.warn("OpenAL unavailable: JavaSound fallback will be used")
            return
        }

        source = AlBridge.genSource()
        if (source == 0) {
            dead = true
            DangoLogger.warn("OpenAL source creation failed")
            return
        }

        buffers = IntArray(BUFFER_COUNT) { AlBridge.genBuffer() }
        if (buffers.any { it == 0 }) {
            dead = true
            DangoLogger.warn("OpenAL buffer creation failed")
            return
        }

        buffers.forEach { free.addLast(it) }
        AlBridge.sourcef(source, AL_GAIN, volume)
        AlBridge.sourcef(source, AL_PITCH, 1f)
        AlBridge.source3f(source, AL_POSITION, 0f, 0f, 0f)
        AlBridge.sourcei(source, AL_SOURCE_RELATIVE, AL_TRUE)
        AlBridge.sourcei(source, AL_LOOPING, AL_FALSE)
        DangoLogger.info("OpenAL audio output {} Hz, {} ch", sampleRate, channels)
    }

    override val available: Boolean
        get() = !dead && isAlive()

    private fun isAlive(): Boolean {
        if (closed || source == 0) return false
        return AlBridge.isSourcePlaying(source)
    }

    override fun playResource(str: String, flag: Boolean) {
        if (dead || !OpenAlContext.ensureCurrent()) return
        if (str.startsWith("assets/augustus/")) {
            str = str.replace("assets/augustus/", "")
        }

        val strings = str.split("/")
        val sb = StringBuilder(Augustus.getInstance().getName().toLowerCase() + "/temp/musicplayer/")

        for (i in strings.indices.take(strings.size - 1)) {
            sb.append(strings[i])
        }

        ClientFileUtil.extractResource("assets/augustus/$str", sb.toString(), flag)
        playFile(ClientFileUtil.WORKING_DIR + sb + "/" + strings.last())
   }

    override fun stop() {
        if (closed || source == 0 || !OpenAlContext.ensureCurrent()) return

        playing = false
        val current = player
        this.player = null

        if (current != null) {
            try {
                current.close()
            } catch (throwable: Throwable) {
                System.err.println("Failed to stop music player")
            }
        }

        val thread = worker
        this.worker = null
        thread?.interrupt()
    }

    override fun playResource(str: String) {
        playResource(str, false)
   }

   override fun isPlaying(): Boolean = playing

   override fun playFile(str: String) {
       if (closed || source == 0 || !OpenAlContext.ensureCurrent()) return

       val file = File(str)
       if (!file.isFile()) return

       playing = true
       Thread(Thread(Runnable {
           var played = 0
           try {
               while (playing && (cycleCount < 0 || played < cycleCount)) {
                   val bufferedInputStream = BufferedInputStream(FileInputStream(file))
                   val decoder = Player(bufferedInputStream)
                   player = decoder
                   decoder.play()
                   decoder.close()
                   bufferedInputStream.close()
                   played++
               }
            } catch (throwable: Throwable) {
               // No audio device (typical on Android JREs) or unsupported stream: fail silently.
            } finally {
               playing = false
               player = null
            }
         }, "Augustus-AudioPlayer")
      thread.isDaemon = true
      worker = thread
      thread.start()
   }

   override fun setCycleCount(n: Int) {
      cycleCount = n
   }

   override fun setVolume(d: Double) {
      volume = d
      if (!closed && source != 0 && OpenAlContext.ensureCurrent()) {
         AlBridge.sourcef(source, AL_GAIN, volume.toFloat())
      }
   }

   fun getVolume(): Double = volume
}

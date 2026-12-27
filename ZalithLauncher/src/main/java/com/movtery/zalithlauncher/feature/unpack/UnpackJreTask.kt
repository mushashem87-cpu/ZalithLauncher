package com.movtery.zalithlauncher.feature.unpack

import android.content.Context
import android.content.res.AssetManager
import com.movtery.zalithlauncher.feature.log.Logging
import net.kdt.pojavlaunch.Architecture
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.multirt.MultiRTUtils

class UnpackJreTask(val context: Context, val jre: Jre) : AbstractUnpackTask() {
    private lateinit var assetManager: AssetManager
    private lateinit var launcherRuntimeVersion: String
    private var isCheckFailed: Boolean = false

    init {
        runCatching {
            assetManager = context.assets
            launcherRuntimeVersion = Tools.read(assetManager.open(jre.jrePath + "/version"))
        }.getOrElse {
            isCheckFailed = true
        }
    }

    fun isCheckFailed() = isCheckFailed

    override fun isNeedUnpack(): Boolean {
        if (isCheckFailed) return false

        runCatching {
            val installedRuntimeVersion = MultiRTUtils.readInternalRuntimeVersion(jre.jreName)
            return launcherRuntimeVersion != installedRuntimeVersion
        }.getOrElse { e ->
            Logging.e("CheckInternalRuntime", Tools.printToString(e))
            return false
        }
    }

    companion object {
        @Volatile var onBytes: ((String, Int) -> Unit)? = null
    }

    override fun run() {
        listener?.onTaskStart()
        runCatching {
            var read = 0L
            var total = 1L
            var last = -1
            fun counted(input: java.io.InputStream) = object : java.io.FilterInputStream(input) {
                init { total += input.available() }
                fun add(n: Int) {
                    if (n <= 0) return
                    read += n
                    val percent = (read * 100 / total).toInt().coerceAtMost(99)
                    if (percent != last) { last = percent; onBytes?.invoke(jre.jreName, percent) }
                }
                override fun read(): Int = super.read().also { if (it >= 0) add(1) }
                override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { add(it) }
            }
            val universal = counted(assetManager.open(jre.jrePath + "/universal.tar.xz"))
            val bin = counted(assetManager.open(
                    jre.jrePath + "/bin-" + Architecture.archAsString(
                        Tools.DEVICE_ARCHITECTURE
                    ) + ".tar.xz"
                ))
            MultiRTUtils.installRuntimeNamedBinpack(
                universal, bin,
                jre.jreName, launcherRuntimeVersion
            )
            MultiRTUtils.postPrepare(jre.jreName)
        }.getOrElse { e -> Logging.e("UnpackJREAuto", "Internal JRE unpack failed", e) }
        listener?.onTaskEnd()
    }
}
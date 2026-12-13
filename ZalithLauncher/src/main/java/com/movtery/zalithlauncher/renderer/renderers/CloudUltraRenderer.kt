package com.movtery.zalithlauncher.renderer.renderers

import com.movtery.zalithlauncher.context.ContextExecutor
import com.movtery.zalithlauncher.renderer.RendererInterface
import java.io.File

class CloudUltraRenderer : RendererInterface {
    override fun getRendererId(): String = "opengles3"

    override fun getUniqueIdentifier(): String = "c7d4b1e2-8f19-4c63-a29b-11e8f0d4a501"

    override fun getRendererName(): String = "Cloud Ultra (Turbo)"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        val env = HashMap<String, String>()
        env["LIBGL_ES"] = "3"
        env["POJAVEXEC_EGL"] = "libmobileglues.so"
        env["LIBGL_EGL"] = "libmobileglues.so"
        env["LIBGL_NOERROR"] = "1"
        env["MESA_NO_ERROR"] = "1"
        env["LIBGL_MIPMAP"] = "0"
        env["LIBGL_FB"] = "0"
        try {
            val mgDir = File(ContextExecutor.getApplication().filesDir, "mobileglues_ultra")
            if (!mgDir.exists()) mgDir.mkdirs()
            val cfg = File(mgDir, "config.json")
            cfg.writeText(
                """
                {
                  "enableANGLE": 0,
                  "enableNoError": 1,
                  "enableExtGL43": 0,
                  "enableExtComputeShader": 0,
                  "maxGlslCacheSize": 128,
                  "multidrawMode": 2,
                  "customGLVersion": "4.0.0"
                }
                """.trimIndent()
            )
            env["MG_DIR_PATH"] = mgDir.absolutePath
        } catch (_: Throwable) {
        }
        env
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { listOf("libspirv-cross-c-shared.so") }

    override fun getRendererLibrary(): String = "libmobileglues.so"
}

package com.movtery.zalithlauncher.renderer.renderers

import com.movtery.zalithlauncher.context.ContextExecutor
import com.movtery.zalithlauncher.renderer.RendererInterface
import java.io.File

class CloudGluesRenderer : RendererInterface {
    override fun getRendererId(): String = "opengles3"

    override fun getUniqueIdentifier(): String = "0943bb7a-7c38-4d57-a9c0-6e419fe96428"

    override fun getRendererName(): String = "Cloud Glues"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        val env = HashMap<String, String>()
        env["LIBGL_ES"] = "3"
        env["POJAVEXEC_EGL"] = "libmobileglues.so"
        env["LIBGL_EGL"] = "libmobileglues.so"
        try {
            val mgDir = File(ContextExecutor.getApplication().filesDir, "mobileglues")
            if (!mgDir.exists()) mgDir.mkdirs()
            val cfg = File(mgDir, "config.json")
            if (cfg.exists()) {
                val txt = cfg.readText()
                if (txt.contains("\"maxGlslCacheSize\": 32")) {
                    cfg.writeText(txt.replace("\"maxGlslCacheSize\": 32", "\"maxGlslCacheSize\": 64"))
                }
            } else {
                cfg.writeText(
                    """
                    {
                      "enableANGLE": 0,
                      "enableNoError": 1,
                      "enableExtGL43": 0,
                      "enableExtComputeShader": 0,
                      "maxGlslCacheSize": 64,
                      "multidrawMode": 2,
                      "customGLVersion": "4.0.0"
                    }
                    """.trimIndent()
                )
            }
            env["MG_DIR_PATH"] = mgDir.absolutePath
        } catch (_: Throwable) {
        }
        env
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { listOf("libspirv-cross-c-shared.so") }

    override fun getRendererLibrary(): String = "libmobileglues.so"
}

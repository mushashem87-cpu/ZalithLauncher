package com.movtery.zalithlauncher.renderer.renderers

import com.movtery.zalithlauncher.renderer.RendererInterface

class CloudGluesRenderer : RendererInterface {
    override fun getRendererId(): String = "opengles3"

    override fun getUniqueIdentifier(): String = "0943bb7a-7c38-4d57-a9c0-6e419fe96428"

    override fun getRendererName(): String = "Cloud Glues"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        mapOf(
            "LIBGL_ES" to "3",
            "POJAVEXEC_EGL" to "libmobileglues.so",
            "LIBGL_EGL" to "libmobileglues.so"
        )
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { listOf("libspirv-cross-c-shared.so") }

    override fun getRendererLibrary(): String = "libmobileglues.so"
}

package com.matrix.prismalfx

import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

internal actual fun runtimeShadersSupported(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AndroidShader(source: String) : PlatformShader {
    val shader = RuntimeShader(source)

    // RuntimeShader throws for a uniform the shader does not declare. A custom ShaderEffect can get that
    // wrong, and it must not take the app down in the middle of a draw.
    private inline fun guarded(name: String, write: () -> Unit) {
        try {
            write()
        } catch (e: IllegalArgumentException) {
            if (reported.add(name)) Log.w("PrismalFX", "Uniform $name was not set: ${e.message}")
        }
    }

    private val reported = HashSet<String>()

    override fun set(name: String, a: Float) = guarded(name) { shader.setFloatUniform(name, a) }
    override fun set(name: String, a: Float, b: Float) = guarded(name) { shader.setFloatUniform(name, a, b) }
    override fun set(name: String, a: Float, b: Float, c: Float) =
        guarded(name) { shader.setFloatUniform(name, a, b, c) }
    override fun set(name: String, a: Float, b: Float, c: Float, d: Float) =
        guarded(name) { shader.setFloatUniform(name, a, b, c, d) }
}

internal actual fun createPlatformShader(source: String): PlatformShader {
    check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { "RuntimeShader needs Android 13" }
    return AndroidShader(source)
}

internal actual fun chainShaders(shaders: List<PlatformShader>): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    var chain: android.graphics.RenderEffect? = null
    for (shader in shaders) {
        val effect = android.graphics.RenderEffect.createRuntimeShaderEffect(
            (shader as AndroidShader).shader,
            "content",
        )
        val inner = chain
        chain = if (inner == null) effect else android.graphics.RenderEffect.createChainEffect(effect, inner)
    }
    return chain?.asComposeRenderEffect()
}

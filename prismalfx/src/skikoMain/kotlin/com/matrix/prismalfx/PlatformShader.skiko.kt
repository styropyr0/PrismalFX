package com.matrix.prismalfx

import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

internal actual fun runtimeShadersSupported(): Boolean = true

private class SkikoShader(source: String) : PlatformShader {
    val builder = RuntimeShaderBuilder(RuntimeEffect.makeForShader(source))

    override fun set(name: String, a: Float) = builder.uniform(name, a)
    override fun set(name: String, a: Float, b: Float) = builder.uniform(name, a, b)
    override fun set(name: String, a: Float, b: Float, c: Float) = builder.uniform(name, a, b, c)
    override fun set(name: String, a: Float, b: Float, c: Float, d: Float) = builder.uniform(name, a, b, c, d)
}

internal actual fun createPlatformShader(source: String): PlatformShader = SkikoShader(source)

internal actual fun chainShaders(shaders: List<PlatformShader>): RenderEffect? {
    var chain: ImageFilter? = null
    for (shader in shaders) {
        chain = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = (shader as SkikoShader).builder,
            shaderName = "content",
            input = chain,
        )
    }
    return chain?.asComposeRenderEffect()
}

package com.matrix.prismalfx

import androidx.compose.ui.graphics.RenderEffect

/** A compiled runtime shader whose `content` child is the layer it is applied to. */
internal interface PlatformShader {
    fun set(name: String, a: Float)
    fun set(name: String, a: Float, b: Float)
    fun set(name: String, a: Float, b: Float, c: Float)
    fun set(name: String, a: Float, b: Float, c: Float, d: Float)
}

/** True where the platform can run AGSL against screen content (everywhere except Android 12 and below). */
internal expect fun runtimeShadersSupported(): Boolean

/** Compiles [source]. Throws if the source does not compile. */
internal expect fun createPlatformShader(source: String): PlatformShader

/**
 * Snapshots the current uniforms of [shaders] into one render effect. The first shader runs on the
 * content and each following shader runs on the result of the previous one.
 */
internal expect fun chainShaders(shaders: List<PlatformShader>): RenderEffect?

package com.matrix.prismalfx

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matrix.prismalfx.effects.AuroraEdge
import com.matrix.prismalfx.effects.BlobMerge
import com.matrix.prismalfx.effects.BreathingHalo
import com.matrix.prismalfx.effects.BubbleRise
import com.matrix.prismalfx.effects.CausticDrift
import com.matrix.prismalfx.effects.ChargeRipple
import com.matrix.prismalfx.effects.ClearSpot
import com.matrix.prismalfx.effects.Condensation
import com.matrix.prismalfx.effects.CrystalFacets
import com.matrix.prismalfx.effects.EdgeComet
import com.matrix.prismalfx.effects.FrostedSweep
import com.matrix.prismalfx.effects.GlassSheen
import com.matrix.prismalfx.effects.LiquidFill
import com.matrix.prismalfx.effects.LiquidLens
import com.matrix.prismalfx.effects.LiquidReveal
import com.matrix.prismalfx.effects.LiquidRim
import com.matrix.prismalfx.effects.PrismSplit
import com.matrix.prismalfx.effects.RainOnGlass
import com.matrix.prismalfx.effects.Shockwave
import com.matrix.prismalfx.effects.TouchRipple
import com.matrix.prismalfx.effects.Vortex
import com.matrix.prismalfx.effects.EdgePulse
import com.matrix.prismalfx.effects.EdgeSparkle
import com.matrix.prismalfx.effects.ScanBeam
import com.matrix.prismalfx.effects.Spotlight
import com.matrix.prismalfx.effects.Holofoil
import com.matrix.prismalfx.effects.Splash
import com.matrix.prismalfx.effects.PondRipples
import com.matrix.prismalfx.effects.Underwater
import com.matrix.prismalfx.effects.TideWash
import com.matrix.prismalfx.effects.HeatHaze
import com.matrix.prismalfx.effects.FlutedGlass
import com.matrix.prismalfx.effects.GlassBlocks
import com.matrix.prismalfx.effects.CrackedGlass
import com.matrix.prismalfx.effects.FrostedEdge
import com.matrix.prismalfx.effects.GlassPress
import com.matrix.prismalfx.effects.Jelly
import com.matrix.prismalfx.effects.MeltDown
import com.matrix.prismalfx.effects.InkBloom
import com.matrix.prismalfx.effects.LavaLamp
import com.matrix.prismalfx.effects.GravityWell
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

/** Every effect with the two moments (in seconds) that the preview sheets show. */
private class Sample(val name: String, val effect: PrismalEffect, val t1: Float, val t2: Float)

private val samples = listOf(
    Sample("AuroraEdge", AuroraEdge(), 1.0f, 3.0f),
    Sample("LiquidRim", LiquidRim(), 1.0f, 3.0f),
    Sample("BreathingHalo", BreathingHalo(), 1.8f, 3.6f),
    Sample("EdgeComet", EdgeComet(), 0.7f, 1.5f),
    Sample("CausticDrift", CausticDrift(), 1.5f, 4.0f),
    Sample("ChargeRipple", ChargeRipple(), 0.7f, 1.5f),
    Sample("TouchRipple", TouchRipple(), 0.2f, 0.5f),
    Sample("Shockwave", Shockwave(), 0.15f, 0.4f),
    Sample("LiquidFill", LiquidFill(), 0.9f, 4.0f),
    Sample("RainOnGlass", RainOnGlass(), 2.0f, 5.0f),
    Sample("LiquidLens", LiquidLens(), 1.0f, 2.5f),
    Sample("PrismSplit", PrismSplit(), 0.15f, 0.45f),
    Sample("GlassSheen", GlassSheen(), 0.45f, 0.7f),
    Sample("FrostedSweep", FrostedSweep(), 0.6f, 1.0f),
    Sample(
        "Condensation",
        Condensation(clearSpots = listOf(ClearSpot(FxPoint.fraction(0.5f, 0.45f)))),
        1.0f,
        3.0f,
    ),
    Sample("CrystalFacets", CrystalFacets(), 0.35f, 0.75f),
    Sample("BlobMerge", BlobMerge(), 0.45f, 2.5f),
    Sample("Vortex", Vortex(), 0.45f, 0.8f),
    Sample("LiquidReveal", LiquidReveal(), 0.35f, 0.6f),
    Sample("BubbleRise", BubbleRise(), 1.0f, 3.0f),
    Sample("EdgePulse", EdgePulse(), 0.4f, 0.9f),
    Sample("EdgeSparkle", EdgeSparkle(), 1.0f, 2.0f),
    Sample("ScanBeam", ScanBeam(), 0.5f, 0.9f),
    Sample("Spotlight", Spotlight(), 1.0f, 2.0f),
    Sample("Holofoil", Holofoil(), 1.0f, 3.0f),
    Sample("Splash", Splash(), 0.3f, 0.6f),
    Sample("PondRipples", PondRipples(), 2.0f, 4.0f),
    Sample("Underwater", Underwater(), 1.5f, 3.0f),
    Sample("TideWash", TideWash(), 0.8f, 1.6f),
    Sample("HeatHaze", HeatHaze(), 1.5f, 3.0f),
    Sample("FlutedGlass", FlutedGlass(), 1.5f, 3.0f),
    Sample("GlassBlocks", GlassBlocks(), 0.7f, 1.0f),
    Sample("CrackedGlass", CrackedGlass(), 0.6f, 1.5f),
    Sample("FrostedEdge", FrostedEdge(), 1.5f, 3.0f),
    Sample("GlassPress", GlassPress(), 1.0f, 2.0f),
    Sample("Jelly", Jelly(), 0.25f, 0.5f),
    Sample("MeltDown", MeltDown(), 0.8f, 1.1f),
    Sample("InkBloom", InkBloom(), 0.9f, 1.6f),
    Sample("LavaLamp", LavaLamp(), 2.0f, 5.0f),
    Sample("GravityWell", GravityWell(), 1.0f, 2.5f),
)

/** Dragged and wiped states, which no effect reaches on its own. Only the close-ups show them. */
private val draggedSamples = listOf(
    Sample(
        "LiquidLensDragged",
        LiquidLens(
            motion = LiquidMotion(
                squash = Offset(0.3f, 0f),
                tail = Offset(-90f, 0f),
                lobes = Offset(0.1f, 0.06f),
                quads = Offset(-0.03f, 0.05f),
            ),
        ),
        1.0f,
        2.5f,
    ),
    Sample(
        "BlobMergeDragged",
        BlobMerge(motion = LiquidMotion(squash = Offset(0.2f, 0.15f), tail = Offset(-260f, -150f))),
        2.4f,
        2.6f,
    ),
    Sample(
        "CondensationWiped",
        Condensation(
            clearSpots = listOf(
                ClearSpot(FxPoint.fraction(0.2f, 0.3f), 56.dp, FxPoint.fraction(0.8f, 0.4f), strength = 1f, age = 4f),
                ClearSpot(FxPoint.fraction(0.8f, 0.4f), 56.dp, FxPoint.fraction(0.4f, 0.7f), strength = 1f, age = 1.2f),
            ),
        ),
        3.0f,
        6.0f,
    ),
)

class EffectRenderTest {

    /** A liquid body pulled to a new place lags, stretches along the way, overshoots, and ends round and at rest. */
    @Test
    fun liquidBodyLagsOvershootsAndSettles() {
        val body = LiquidBody(Offset.Zero)
        val target = Offset(600f, 0f)
        var farthest = 0f
        var mostStretched = 0f
        repeat(6) { body.step(target, 1f / 60f, density = 2f) }
        assertTrue(body.position.x in 1f..599f, "after 100 ms the body should still be on its way: ${body.position}")
        repeat(240) {
            body.step(target, 1f / 60f, density = 2f)
            farthest = maxOf(farthest, body.position.x)
            mostStretched = maxOf(mostStretched, body.motion.squash.getDistance())
        }
        assertTrue(farthest > 605f, "the body should overshoot its target, but only reached $farthest")
        assertTrue(mostStretched > 0.05f, "the body should stretch while it moves, but only by $mostStretched")
        assertTrue(body.isSettled, "the body should be at rest after four seconds")
        assertEquals(600f, body.position.x, 1f)
        assertEquals(0f, body.motion.squash.getDistance(), 0.01f)
    }

    /** A wiped path is one stroke while the finger goes straight, starts another at a bend, and fogs over again. */
    @Test
    fun wipeTrailFollowsTheFingerAndRefogs() {
        val trail = WipeTrail(radius = 50.dp, clearFor = 1.seconds, refogIn = 1.seconds)
        for (x in 0..400 step 20) trail.wipe(Offset(x.toFloat(), 0f), density = 1f)
        assertEquals(1, trail.spots().size, "a straight wipe is one stroke")
        for (y in 20..400 step 20) trail.wipe(Offset(400f, y.toFloat()), density = 1f)
        assertEquals(2, trail.spots().size, "a bend starts a second stroke")
        trail.lift()
        repeat(15) { trail.step(0.1f) }
        val fading = trail.spots()
        assertTrue(fading.all { it.strength > 0f && it.strength < 1f }, "after 1.5 s the fog is on its way back")
        repeat(10) { trail.step(0.1f) }
        assertTrue(trail.spots().isEmpty(), "after 2.5 s the glass has fogged over")
    }

    /** The deformation of a dragged liquid body changes what it draws. */
    @Test
    fun liquidMotionChangesTheShape() {
        for (pair in draggedSamples.take(2)) {
            val shape = pair.effect as LiquidShape
            val still = render(shape.moved(shape.center, LiquidMotion.Rest), pair.t1)
            val moving = render(pair.effect, pair.t1)
            assertTrue(differs(still, moving), "${pair.name} looks the same as at rest")
        }
    }

    @Test
    fun everyShaderCompiles() {
        assertEquals(40, samples.size)
        for (sample in samples) {
            try {
                createPlatformShader(sample.effect.shader)
            } catch (e: Throwable) {
                throw AssertionError("${sample.name} does not compile: ${e.message}", e)
            }
        }
    }

    /**
     * Android throws when a uniform is set that the shader does not declare, or with the wrong number of
     * values, while Skia ignores it. This catches such a mismatch on every platform.
     */
    @Test
    fun uniformsMatchTheShaderDeclarations() {
        val declaration = Regex("""uniform\s+(float|float2|float3|float4)\s+(\w+)\s*;""")
        val common = setOf("uRes", "uDensity", "uTime", "uProgress", "uDuration", "uAmount", "uIntensity", "uBlur", "uBlurCover", "uChroma", "uLobes")
        for (sample in samples) {
            val declared = declaration.findAll(sample.effect.shader).associate { match ->
                match.groupValues[2] to (match.groupValues[1].removePrefix("float").toIntOrNull() ?: 1)
            }
            val written = HashMap<String, Int>()
            val recorder = object : PrismalUniforms {
                override val size = Size(1080f, 2400f)
                override val density = 2.75f
                override fun float(name: String, value: Float) { written[name] = 1 }
                override fun float2(name: String, x: Float, y: Float) { written[name] = 2 }
                override fun float3(name: String, x: Float, y: Float, z: Float) { written[name] = 3 }
                override fun float4(name: String, x: Float, y: Float, z: Float, w: Float) { written[name] = 4 }
            }
            with(sample.effect) { recorder.uniforms() }
            for ((name, count) in written) {
                assertEquals(declared[name], count, "${sample.name} sets $name with $count values")
            }
            val unset = declared.keys - written.keys - common
            assertTrue(unset.isEmpty(), "${sample.name} never sets $unset")
        }
    }

    @Test
    fun everyEffectChangesThePicture() {
        val plain = render(null, 0f)
        for (sample in samples) {
            val shot = render(sample.effect, sample.t1)
            assertTrue(differs(plain, shot), "${sample.name} drew nothing at ${sample.t1}s")
        }
    }

    @Test
    fun oneShotEffectsRemoveThemselves() {
        val state = PrismalFxState()
        val handle = state.play(TouchRipple())
        var nanos = 0L
        state.advance(nanos)
        repeat(100) {
            nanos += 16_000_000L
            state.advance(nanos)
        }
        assertFalse(handle.isActive)
        assertFalse(state.isRunning)
    }

    @Test
    fun sustainedEffectsFadeOutWhenStopped() {
        val state = PrismalFxState()
        val handle = state.play(AuroraEdge())
        var nanos = 0L
        state.advance(nanos)
        repeat(100) {
            nanos += 16_000_000L
            state.advance(nanos)
        }
        assertTrue(handle.isActive)
        handle.stop()
        repeat(100) {
            nanos += 16_000_000L
            state.advance(nanos)
        }
        assertFalse(handle.isActive)
    }

    @Test
    fun pausedEffectHoldsItsFrame() {
        val state = PrismalFxState()
        val handle = state.play(Vortex(), paused = true)
        handle.seek(0.5f)
        var nanos = 0L
        repeat(50) {
            nanos += 16_000_000L
            state.advance(nanos)
        }
        assertEquals(0.5f, handle.progress, 0.001f)
        assertTrue(handle.isActive)
    }

    /** Each effect has its own blur, so turning the blur up has to change what it draws. */
    @Test
    fun blurChangesEveryEffect() {
        for (sample in samples) {
            val sharp = render(sample.effect.withBlur(0.dp, 1f), sample.t1)
            val soft = render(sample.effect.withBlur(30.dp, 1f), sample.t1)
            assertTrue(differs(sharp, soft), "${sample.name} ignores its blur")
        }
    }

    /** Every effect has chromatic aberration, so changing it has to change what the effect draws. */
    @Test
    fun chromaticAberrationChangesEveryEffect() {
        val ignoring = samples.filter { sample ->
            val clean = render(sample.effect.withChromaticAberration(0f), sample.t1)
            val fringed = render(sample.effect.withChromaticAberration(1.5f), sample.t1)
            !differs(clean, fringed)
        }
        assertTrue(ignoring.isEmpty(), "These ignore their chromatic aberration: ${ignoring.map { it.name }}")
    }

    /** Writes three large frames of each effect named in -PfxOnly=Name,Name to build/fx-previews. */
    @Test
    fun writeCloseUps() {
        val only = System.getProperty("prismalfx.only").orEmpty().split(',').filter { it.isNotBlank() }
        if (only.isEmpty()) return
        val dir = File(System.getProperty("prismalfx.previewDir")).apply { mkdirs() }
        for (sample in (samples + draggedSamples).filter { it.name in only }) {
            val times = listOf(sample.t1, (sample.t1 + sample.t2) / 2f, sample.t2)
            val sheet = Surface.makeRasterN32Premul(CW * 3, CH)
            times.forEachIndexed { column, t ->
                val image = render(sample.effect, t, width = CW, height = CH, density = 2f)
                sheet.canvas.drawImageRect(image, Rect.makeXYWH(column * CW.toFloat(), 0f, CW.toFloat(), CH.toFloat()))
            }
            val data = sheet.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!
            File(dir, "closeup-${sample.name}.png").writeBytes(data.bytes)
        }
    }

    /** Writes sheets of every effect to build/fx-previews when run with -PfxPreviews=1. */
    @Test
    fun writePreviewSheets() {
        if (System.getProperty("prismalfx.previews").isNullOrEmpty()) return
        val dir = File(System.getProperty("prismalfx.previewDir")).apply { mkdirs() }
        val fallback = System.getProperty("prismalfx.previews") == "fallback"
        samples.chunked(4).forEachIndexed { index, group ->
            val sheet = Surface.makeRasterN32Premul(W * 4, H * 2)
            group.forEachIndexed { column, sample ->
                listOf(sample.t1, sample.t2).forEachIndexed { row, t ->
                    val image = render(sample.effect, t, fallback)
                    sheet.canvas.drawImageRect(
                        image,
                        Rect.makeXYWH(column * W.toFloat(), row * H.toFloat(), W.toFloat(), H.toFloat()),
                    )
                }
            }
            val data = sheet.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!
            val name = if (fallback) "fallback-${index + 1}.png" else "sheet-${index + 1}.png"
            File(dir, name).writeBytes(data.bytes)
        }
    }

    private fun render(
        effect: PrismalEffect?,
        seconds: Float,
        forceFallback: Boolean = false,
        width: Int = W,
        height: Int = H,
        density: Float = 1.5f,
    ): Image {
        val state = PrismalFxState()
        val scene = ImageComposeScene(width, height, Density(density)) {
            PrismalFxHost(state, Modifier.fillMaxSize(), forceFallback = forceFallback) { SampleScreen() }
        }
        try {
            scene.render(0L)
            if (effect != null) {
                val handle = state.play(effect, paused = true)
                handle.seekTo(seconds.toDouble().seconds)
            }
            scene.render(16_000_000L)
            return scene.render(32_000_000L)
        } finally {
            scene.close()
        }
    }

    private fun differs(a: Image, b: Image): Boolean {
        val pa = a.peekPixels()!!.buffer.bytes
        val pb = b.peekPixels()!!.buffer.bytes
        var changed = 0
        for (i in pa.indices) if (kotlin.math.abs(pa[i] - pb[i]) > 6) changed++
        return changed > 500
    }

    private companion object {
        const val W = 420
        const val H = 860
        const val CW = 600
        const val CH = 1230
    }
}

/** A stand-in home screen with strong colour and detail, so bending and fringing are easy to see. */
@Composable
private fun SampleScreen() {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF101A3A), Color(0xFF3A1B5C), Color(0xFF0E3B4A))))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BasicText("Prismal", style = TextStyle(Color.White, 34.sp, FontWeight.Bold))
        BasicText("Liquid glass effects", style = TextStyle(Color(0xFFB8C7FF), 16.sp))
        val tiles = listOf(
            Color(0xFFFF6B6B), Color(0xFFFFD166), Color(0xFF06D6A0), Color(0xFF4CC9F0),
            Color(0xFFF72585), Color(0xFF7209B7), Color(0xFF4361EE), Color(0xFFFF9F1C),
        )
        for (row in 0 until 4) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (column in 0 until 2) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(84.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(tiles[row * 2 + column])
                            .padding(12.dp),
                    ) {
                        BasicText(
                            "Tile ${row * 2 + column + 1}",
                            style = TextStyle(Color.White, 15.sp, FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
        BasicText(
            "The quick brown fox jumps over the lazy dog. 0123456789",
            style = TextStyle(Color.White, 13.sp),
        )
    }
}

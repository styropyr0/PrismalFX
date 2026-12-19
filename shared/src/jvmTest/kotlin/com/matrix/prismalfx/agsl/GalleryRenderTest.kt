package com.matrix.prismalfx.agsl

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** A fixed clock, so two renders differ only by what the test did. */
private val Noon = WallTime(hour = 9, minute = 41, weekday = 1, day = 9, month = 5)

@OptIn(ExperimentalComposeUiApi::class)
class GalleryRenderTest {

    /** The gallery composes and draws at a phone size. */
    @Test
    fun galleryRenders() {
        val scene = ImageComposeScene(W, H, Density(2.75f)) { Gallery(fixedTime = Noon) }
        try {
            scene.render(0L)
            val image = scene.render(16_000_000L)
            assertTrue(image.width == W && image.height == H)
            save(image, "gallery")
        } finally {
            scene.close()
        }
    }

    /** Touching the screen starts the Liquid Lens, and after a drag it comes to rest under the finger. */
    @Test
    fun draggingMovesTheLiquidLens() {
        val scene = ImageComposeScene(W, H, Density(2.75f)) { Gallery(initialDemo = 10, fixedTime = Noon) }
        try {
            var nanos = 0L
            fun frames(count: Int): Image {
                var image = scene.render(nanos)
                repeat(count) {
                    nanos += 16_000_000L
                    image = scene.render(nanos)
                }
                return image
            }
            val idle = frames(3)
            scene.sendPointerEvent(PointerEventType.Press, Offset(300f, 500f))
            val pressed = frames(60)
            assertTrue(changedIn(idle, pressed, 300, 500), "no lens under the finger")
            scene.sendPointerEvent(PointerEventType.Move, Offset(760f, 1000f))
            val dragged = frames(60)
            save(dragged, "gallery-lens")
            assertTrue(changedIn(idle, dragged, 760, 1000), "the lens did not follow the finger")
            assertFalse(changedIn(idle, dragged, 300, 500), "the lens stayed where it started")
            scene.sendPointerEvent(PointerEventType.Release, Offset(760f, 1000f))
        } finally {
            scene.close()
        }
    }

    /** True when the pictures differ inside a 120 px box around ([cx], [cy]). */
    private fun changedIn(a: Image, b: Image, cx: Int, cy: Int): Boolean {
        val pa = a.peekPixels()!!.buffer.bytes
        val pb = b.peekPixels()!!.buffer.bytes
        var changed = 0
        for (y in cy - 60 until cy + 60) {
            for (x in cx - 60 until cx + 60) {
                val i = (y * W + x) * 4
                for (c in 0 until 3) if (kotlin.math.abs(pa[i + c] - pb[i + c]) > 6) changed++
            }
        }
        return changed > 200
    }

    /** Keeps the picture when the tests run with -PgalleryPng=<folder>. */
    private fun save(image: Image, name: String) {
        val dir = System.getProperty("gallery.png")?.takeIf { it.isNotEmpty() } ?: return
        File(dir).mkdirs()
        File(dir, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    private companion object {
        const val W = 1080
        const val H = 2340
    }
}

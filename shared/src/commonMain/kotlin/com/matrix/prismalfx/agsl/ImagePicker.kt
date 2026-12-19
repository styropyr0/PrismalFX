package com.matrix.prismalfx.agsl

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * Returns a function that opens the platform's image chooser (the photo gallery on phones, a file
 * dialog on desktop and web). [onPicked] receives the chosen image; nothing is called on cancel.
 */
@Composable
expect fun rememberImagePicker(onPicked: (ImageBitmap) -> Unit): () -> Unit

/** Decodes an encoded image file (PNG, JPEG, WebP), or returns null when the bytes are not an image. */
internal fun decodeImage(bytes: ByteArray): ImageBitmap? =
    try {
        bytes.decodeToImageBitmap()
    } catch (e: Exception) {
        null
    }

package com.matrix.prismalfx.agsl

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ImageExtensions = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")

@Composable
actual fun rememberImagePicker(onPicked: (ImageBitmap) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onPicked)
    return remember {
        {
            scope.launch {
                // The dialog is modal and blocks its thread, so it runs off the UI thread.
                val image = withContext(Dispatchers.IO) {
                    val dialog = FileDialog(null as Frame?, "Choose a background image", FileDialog.LOAD)
                    dialog.setFilenameFilter { _, name -> name.substringAfterLast('.').lowercase() in ImageExtensions }
                    dialog.isVisible = true
                    val name = dialog.file
                    if (name == null) null else decodeImage(File(dialog.directory, name).readBytes())
                }
                if (image != null) callback(image)
            }
            Unit
        }
    }
}

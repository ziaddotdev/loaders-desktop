/*
 * LOADERS - the picture a row shows while a download is still running.
 *
 * Copyright (C) 2026 Ziad Yahya
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software
 * Foundation, either version 3 of the License, or (at your option) any later
 * version. This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more
 * details.
 */
package app.loaders.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.loaders.DownloadTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fetches the picture the site advertised for a task, in the background, so the
 * row has a real image while the file is still downloading. Never blocks the
 * download, and a failure just leaves the placeholder.
 *
 * This lives in the app rather than in the engine: the engine reports the address
 * it found and nothing else, which is what lets the CLI share that engine without
 * carrying a graphics stack.
 */
@Composable
fun rememberRemoteThumb(task: DownloadTask): ImageBitmap? {
    val address = task.thumbUrl.value
    var bitmap by remember(address) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(address) {
        if (address.isBlank()) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val client = java.net.http.HttpClient.newBuilder()
                    .followRedirects(java.net.http.HttpClient.Redirect.NORMAL)
                    .build()
                val request = java.net.http.HttpRequest.newBuilder(java.net.URI.create(address))
                    .header("User-Agent", "LOADERS-desktop")
                    .GET()
                    .build()
                val response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofByteArray())
                if (response.statusCode() in 200..299) {
                    org.jetbrains.skia.Image.makeFromEncoded(response.body()).toComposeImageBitmap()
                } else {
                    null
                }
            }.getOrNull()
        }
    }
    return bitmap
}

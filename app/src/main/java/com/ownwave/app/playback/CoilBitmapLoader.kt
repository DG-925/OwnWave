package com.ownwave.app.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.common.util.concurrent.ListenableFuture
import com.ownwave.app.data.ArtKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.guava.future

/** Lets the notification / lock screen show the same artwork as the app (embedded or online). */
@OptIn(UnstableApi::class)
class CoilBitmapLoader(private val context: Context) : BitmapLoader {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun supportsMimeType(mimeType: String): Boolean = true

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = scope.future {
        BitmapFactory.decodeByteArray(data, 0, data.size) ?: error("Could not decode image")
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> = scope.future {
        val model: Any = ArtUri.parse(uri) ?: uri
        val result = context.imageLoader.execute(
            ImageRequest.Builder(context).data(model).size(512).allowHardware(false).build()
        )
        ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap ?: error("No artwork")
    }
}

/** Encodes an [ArtKey] into the MediaItem's artworkUri so it can cross the session boundary. */
object ArtUri {
    fun build(key: ArtKey): Uri = Uri.Builder().scheme("ownwave").authority("art")
        .appendQueryParameter("id", key.albumId.toString())
        .appendQueryParameter("artist", key.artist)
        .appendQueryParameter("album", key.album)
        .appendQueryParameter("title", key.title)
        .apply { key.url?.let { appendQueryParameter("url", it) } }
        .build()

    fun parse(uri: Uri): ArtKey? {
        if (uri.scheme != "ownwave" || uri.authority != "art") return null
        return ArtKey(
            albumId = uri.getQueryParameter("id")?.toLongOrNull() ?: -1,
            artist = uri.getQueryParameter("artist").orEmpty(),
            album = uri.getQueryParameter("album").orEmpty(),
            title = uri.getQueryParameter("title").orEmpty(),
            url = uri.getQueryParameter("url"),
        )
    }
}

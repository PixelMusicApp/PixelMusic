package com.saurav.pixelmusic.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.graphics.createBitmap
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil3.BitmapImage
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.saurav.pixelmusic.data.preferences.UserPreferencesRepository
import com.saurav.pixelmusic.presentation.viewmodel.ConnectivityStateHolder
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CoilBitmapLoaderEntryPoint {
    fun connectivityStateHolder(): ConnectivityStateHolder
    fun userPreferencesRepository(): UserPreferencesRepository
}

@OptIn(UnstableApi::class)
class CoilBitmapLoader(private val context: Context, private val scope: CoroutineScope) : BitmapLoader {

    companion object {
        // Cap notification / MediaSession artwork to 512px so multi-megapixel covers never blow up IPC or heap
        private const val MAX_NOTIFICATION_ARTWORK_SIZE_PX = 512
    }

    private fun createFallbackBitmap(): Bitmap = createBitmap(64, 64)

    private fun Bitmap.copyIfNeeded(): Bitmap {
        if (isRecycled) return createFallbackBitmap()
        val needsCopy = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && config == Bitmap.Config.HARDWARE) || isMutable
        if (!needsCopy) return this
        return try {
            copy(Bitmap.Config.ARGB_8888, false) ?: createFallbackBitmap()
        } catch (_: Exception) {
            createFallbackBitmap()
        }
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                var sample = 1
                while (
                    bounds.outWidth / (sample * 2) >= MAX_NOTIFICATION_ARTWORK_SIZE_PX &&
                    bounds.outHeight / (sample * 2) >= MAX_NOTIFICATION_ARTWORK_SIZE_PX
                ) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, opts)
                val safe = if (bitmap == null) {
                    createFallbackBitmap()
                } else {
                    bitmap.copyIfNeeded().also { if (it !== bitmap) bitmap.recycle() }
                }
                future.set(safe)
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch(Dispatchers.IO) {
            try {
                val request = ImageRequest.Builder(context)
                    .data(uri)
                    .size(MAX_NOTIFICATION_ARTWORK_SIZE_PX, MAX_NOTIFICATION_ARTWORK_SIZE_PX)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    // Keep notification software bitmaps out of Coil's RAM cache so scrolling UI thumbnails stay warm
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()

                when (val result = context.imageLoader.execute(request)) {
                    is SuccessResult -> {
                        val raw = (result.image as? BitmapImage)?.bitmap ?: result.image.toBitmap()
                        val safe = raw.copyIfNeeded().also { if (it !== raw) raw.recycle() }
                        future.set(safe)
                    }
                    is ErrorResult -> {
                        future.set(createFallbackBitmap())
                    }
                }
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }
}

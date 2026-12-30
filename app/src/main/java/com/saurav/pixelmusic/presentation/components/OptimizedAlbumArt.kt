package com.saurav.pixelmusic.presentation.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.error
import coil3.size.Dimension
import coil3.size.Size
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.image.ArtworkSingleFlightInterceptor
import com.saurav.pixelmusic.data.preferences.AlbumArtQuality
import com.saurav.pixelmusic.utils.LocalArtworkUri

internal const val MaxSafeAlbumArtDimensionPx = 2048
internal val SafeOriginalAlbumArtSize = Size(MaxSafeAlbumArtDimensionPx, MaxSafeAlbumArtDimensionPx)

@OptIn(ExperimentalCoilApi::class, ExperimentalComposeUiApi::class)
@Composable
fun OptimizedAlbumArt(
    uri: Any?,
    title: String,
    modifier: Modifier = Modifier,
    targetSize: Size = SafeOriginalAlbumArtSize,
    albumArtQuality: AlbumArtQuality = AlbumArtQuality.HIGH,
    placeholderModel: Any? = null
) {
    val context = LocalContext.current
    val effectiveQuality = remember(uri, albumArtQuality) {
        albumArtQuality
    }

    val requestTargetSize = remember(targetSize, effectiveQuality) {
        val baseSize = safeAlbumArtTargetSize(targetSize)
        val maxSize = effectiveQuality.maxSize
        if (maxSize > 0) {
            val widthPx = (baseSize.width as? Dimension.Pixels)?.px ?: maxSize
            val heightPx = (baseSize.height as? Dimension.Pixels)?.px ?: maxSize
            val clampedW = if (widthPx > maxSize) maxSize else widthPx
            val clampedH = if (heightPx > maxSize) maxSize else heightPx
            Size(clampedW, clampedH)
        } else {
            baseSize
        }
    }
    val isStableLocalArtwork = remember(uri) {
        when (uri) {
            is String -> LocalArtworkUri.isLocalArtworkUri(uri)
            is Uri -> LocalArtworkUri.isLocalArtworkUri(uri)
            is ImageRequest -> {
                val data = uri.data
                (data as? String)?.let(LocalArtworkUri::isLocalArtworkUri) == true ||
                    LocalArtworkUri.isLocalArtworkUri(data as? Uri)
            }
            else -> false
        }
    }

    if (renderDirectAlbumArt(
            model = uri,
            title = title,
            modifier = modifier
        )
    ) {
        return
    }

    val optimizedUri = remember(uri, effectiveQuality) {
        if (uri is String) {
            com.saurav.pixelmusic.utils.ThumbnailUrlUtils.optimizeArtworkUrl(uri, effectiveQuality) ?: uri
        } else {
            uri
        }
    }

    val canonicalDiskKey = remember(optimizedUri, effectiveQuality) {
        if (optimizedUri is String) {
            com.saurav.pixelmusic.utils.ThumbnailUrlUtils.getCanonicalArtworkDiskCacheKey(optimizedUri, effectiveQuality) ?: optimizedUri
        } else {
            optimizedUri.toString()
        }
    }

    val memoryCacheKey = remember(canonicalDiskKey, requestTargetSize, effectiveQuality) {
        com.saurav.pixelmusic.utils.ThumbnailUrlUtils.getCanonicalMemoryCacheKey(
            canonicalDiskKey = canonicalDiskKey,
            targetSize = requestTargetSize,
            quality = effectiveQuality
        )
    }

    val placeholderMemoryCacheKey = remember(canonicalDiskKey, memoryCacheKey, optimizedUri, uri, effectiveQuality) {
        when (optimizedUri) {
            is ImageRequest -> optimizedUri.placeholderMemoryCacheKey?.key
                ?: optimizedUri.memoryCacheKey
                ?: canonicalDiskKey
            else -> {
                val hasHighInRam = context.imageLoader.memoryCache?.get(MemoryCache.Key(canonicalDiskKey)) != null
                if (!hasHighInRam && effectiveQuality != AlbumArtQuality.LOW && uri is String) {
                    val lowKey = com.saurav.pixelmusic.utils.ThumbnailUrlUtils.getCanonicalArtworkDiskCacheKey(uri, AlbumArtQuality.LOW)
                    if (!lowKey.isNullOrBlank()) lowKey else canonicalDiskKey
                } else {
                    canonicalDiskKey
                }
            }
        }
    }

    val requestModel = remember(context, optimizedUri, requestTargetSize, canonicalDiskKey, placeholderMemoryCacheKey) {
        when (optimizedUri) {
            is ImageRequest -> optimizedUri.newBuilder(context).apply {
                size(requestTargetSize)
                allowHardware(false)
                extras[ArtworkSingleFlightInterceptor.EXTRA_HIGH_RES] = true
                extras[ArtworkSingleFlightInterceptor.EXTRA_DECODER_REASON] = "optimized_album_art_sw"
                if (optimizedUri.diskCacheKey == null) {
                    diskCacheKey(canonicalDiskKey)
                }
                if (optimizedUri.memoryCacheKey == null) {
                    memoryCacheKey(memoryCacheKey)
                }
                placeholderMemoryCacheKey(placeholderMemoryCacheKey)
            }.build()
            else -> ImageRequest.Builder(context)
                .data(optimizedUri)
                .diskCacheKey(canonicalDiskKey)
                .memoryCacheKey(memoryCacheKey)
                .placeholderMemoryCacheKey(placeholderMemoryCacheKey)
                .crossfade(350)
                .error(R.drawable.ic_music_placeholder)
                .size(requestTargetSize)
                .allowHardware(false)
                .apply {
                    extras[ArtworkSingleFlightInterceptor.EXTRA_HIGH_RES] = true
                    extras[ArtworkSingleFlightInterceptor.EXTRA_DECODER_REASON] = "optimized_album_art_sw"
                }
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(if (isStableLocalArtwork) CachePolicy.DISABLED else CachePolicy.ENABLED)
                .build()
        }
    }

    var isLoaded by remember(requestModel.data) { mutableStateOf(false) }

    // Plain AsyncImage + ModulateAlpha avoids SubcomposeAsyncImage's extra subcomposition passes
    // and prevents offscreen render target allocations during sheet/pager transitions.
    Box(modifier = modifier) {
        if (!isLoaded) {
            if (placeholderModel != null) {
                AsyncImage(
                    model = placeholderModel,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                PlaceholderContent(title = title)
            }
        }
        AsyncImage(
            model = requestModel,
            contentDescription = "Album art of $title",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
            contentScale = ContentScale.Crop,
            onState = { state ->
                if (state is AsyncImagePainter.State.Success) {
                    isLoaded = true
                }
            }
        )
    }
}

@Composable
private fun PlaceholderContent(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_music_placeholder),
            contentDescription = "$title placeholder",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(96.dp),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                MaterialTheme.colorScheme.onSurfaceVariant
            ),
        )
    }
}

@Composable
private fun renderDirectAlbumArt(
    model: Any?,
    title: String,
    modifier: Modifier
): Boolean {
    return when (model) {
        is ImageRequest -> renderDirectAlbumArt(model.data, title, modifier)
        is ImageVector -> {
            Image(
                imageVector = model,
                contentDescription = "Album art of $title",
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxSize()
            )
            true
        }
        is Painter -> {
            Image(
                painter = model,
                contentDescription = "Album art of $title",
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxSize()
            )
            true
        }
        is ImageBitmap -> {
            Image(
                bitmap = model,
                contentDescription = "Album art of $title",
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxSize()
            )
            true
        }
        is Bitmap -> {
            Image(
                bitmap = model.asImageBitmap(),
                contentDescription = "Album art of $title",
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxSize()
            )
            true
        }
        else -> false
    }
}

internal fun safeAlbumArtTargetSize(targetSize: Size): Size {
    return if (targetSize == Size.ORIGINAL) {
        SafeOriginalAlbumArtSize
    } else {
        targetSize
    }
}

internal fun albumArtMemoryCacheKey(model: Any?, targetSize: Size): String? {
    val data = when (model) {
        is ImageRequest -> model.data
        else -> model
    } ?: return null

    val baseKey = when (data) {
        is String -> data.takeIf { it.isNotBlank() }
        is Uri -> data.toString().takeIf { it.isNotBlank() }
        else -> null
    } ?: return null

    if (targetSize == Size.ORIGINAL) return baseKey

    val width = (targetSize.width as? Dimension.Pixels)?.px
    val height = (targetSize.height as? Dimension.Pixels)?.px
    return if (width != null && height != null) {
        "${baseKey}_${width}x${height}"
    } else {
        "${baseKey}_${targetSize.width}x${targetSize.height}"
    }
}

package com.saurav.pixelmusic.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.size.Size as CoilSize
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.model.Song
import com.saurav.pixelmusic.data.preferences.CollageMotion
import com.saurav.pixelmusic.data.preferences.CollagePattern
import com.saurav.pixelmusic.data.preferences.CollageSpacing
import com.saurav.pixelmusic.presentation.components.collage.ExpressiveCollageFrame
import kotlinx.collections.immutable.ImmutableList

@Composable
fun AlbumArtCollage(
    songs: ImmutableList<Song>,
    modifier: Modifier = Modifier,
    height: Dp = 440.dp,
    padding: Dp = 0.dp,
    pattern: CollagePattern = CollagePattern.default,
    motion: CollageMotion = CollageMotion.default,
    spacing: CollageSpacing = CollageSpacing.default,
    onSongClick: (Song) -> Unit,
) {
    val songsToShow = remember(songs) {
        if (songs.isEmpty()) {
            emptyList()
        } else {
            (0 until 6).map { songs[it % songs.size] }
        }
    }

    if (songsToShow.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.rounded_music_note_24),
                contentDescription = null,
                modifier = Modifier.size(100.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
        }
        return
    }

    ExpressiveCollageFrame(
        pattern = pattern,
        motion = motion,
        spacing = spacing,
        height = height,
        padding = padding,
        modifier = modifier,
        onTileClick = { index ->
            songsToShow.getOrNull(index)?.let(onSongClick)
        }
    ) { index ->
        val song = songsToShow.getOrNull(index)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            if (song != null) {
                SmartImage(
                    model = song.albumArtUriString,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    targetSize = CoilSize(256, 256),
                    crossfadeDurationMillis = 0,
                    isThumbnail = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

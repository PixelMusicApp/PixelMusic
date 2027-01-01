@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)
package com.saurav.pixelmusic.presentation.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.saurav.pixelmusic.data.podcast.ItunesPodcastResult
import com.saurav.pixelmusic.data.podcast.PodcastRssRepository
import com.saurav.pixelmusic.data.podcast.RssPodcastEpisode
import com.saurav.pixelmusic.data.podcast.RssPodcastFeed
import com.saurav.pixelmusic.presentation.viewmodel.PlayerViewModel
import com.saurav.pixelmusic.ui.theme.GoogleSansRounded
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

@Composable
fun RssShowsCarousel(
    feeds: List<RssPodcastFeed>,
    onShowClick: (RssPodcastFeed) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(feeds, key = { _, feed -> "rss_show_${feed.feedUrl}" }) { _, feed ->
            val shape = remember { AbsoluteSmoothCornerShape(18.dp, 60) }
            Column(
                modifier = Modifier
                    .width(142.dp)
                    .clip(shape)
                    .clickable { onShowClick(feed) }
            ) {
                Box(
                    modifier = Modifier
                        .size(142.dp)
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    SmartImage(
                        model = feed.artworkUrl,
                        contentDescription = feed.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "RSS",
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = feed.title,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = feed.author.ifBlank { "${feed.episodes.size} episodes" },
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun RssShowDetailView(
    feed: RssPodcastFeed,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onUnsubscribe: () -> Unit,
    isRefreshing: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val nativeSongs = remember(feed) { feed.episodes.map { it.toNativeSong(feed) } }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = feed.title,
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh feed")
                        }
                    }
                    IconButton(onClick = onUnsubscribe) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Unsubscribe",
                            tint = colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = navBarBottom + MiniPlayerHeight + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "rss_show_header") {
                val artShape = remember { AbsoluteSmoothCornerShape(22.dp, 60) }
                Surface(
                    shape = AbsoluteSmoothCornerShape(24.dp, 60),
                    color = colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SmartImage(
                                model = feed.artworkUrl,
                                contentDescription = feed.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(artShape)
                                    .background(colorScheme.surfaceContainerHigh)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = feed.title,
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (feed.author.isNotBlank()) {
                                    Text(
                                        text = feed.author,
                                        fontFamily = GoogleSansRounded,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${feed.episodes.size} episodes · RSS",
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (feed.description.isNotBlank()) {
                            Text(
                                text = feed.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (nativeSongs.isNotEmpty()) {
                            Button(
                                onClick = {
                                    playerViewModel.showAndPlaySong(
                                        song = nativeSongs.first(),
                                        contextSongs = nativeSongs,
                                        queueName = feed.title
                                    )
                                },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Play Latest Episode",
                                    fontFamily = GoogleSansRounded,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            itemsIndexed(feed.episodes, key = { idx, ep -> "rss_ep_${idx}_${ep.id}" }) { index, episode ->
                RssEpisodeCard(
                    episode = episode,
                    fallbackArt = feed.artworkUrl,
                    onPlay = {
                        val song = nativeSongs.getOrNull(index) ?: episode.toNativeSong(feed)
                        playerViewModel.showAndPlaySong(
                            song = song,
                            contextSongs = nativeSongs,
                            queueName = feed.title
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun RssEpisodeCard(
    episode: RssPodcastEpisode,
    fallbackArt: String?,
    onPlay: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = remember { AbsoluteSmoothCornerShape(18.dp, 60) }
    val thumbShape = remember { AbsoluteSmoothCornerShape(12.dp, 60) }
    val metaLine = remember(episode.pubDate, episode.durationMs) {
        buildList {
            if (episode.pubDate.isNotBlank()) add(episode.pubDate)
            if (episode.durationMs > 0L) add(formatRssDuration(episode.durationMs))
        }.joinToString(" · ")
    }

    Surface(
        onClick = onPlay,
        shape = cardShape,
        color = colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmartImage(
                model = episode.imageUrl ?: fallbackArt,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(thumbShape)
                    .background(colorScheme.surfaceContainerHigh)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = episode.title,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        fontFamily = GoogleSansRounded,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.primary,
                        maxLines = 1
                    )
                }
                if (episode.description.isNotBlank()) {
                    Text(
                        text = episode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            FilledTonalIconButton(
                onClick = onPlay,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play episode",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun AddRssFeedBottomSheet(
    subscribedUrls: Set<String>,
    onDismiss: () -> Unit,
    onSubscribed: (RssPodcastFeed) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Search Podcasts, 1 = Paste RSS URL
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<ItunesPodcastResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    var rssUrlInput by remember { mutableStateOf("") }
    var busyFeedUrl by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val opmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyFeedUrl = "opml"
            statusMessage = "Importing OPML subscriptions…"
            isError = false
            val stream = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            if (stream == null) {
                isError = true
                statusMessage = "Couldn't open the selected OPML file."
                busyFeedUrl = null
                return@launch
            }
            val (added, failed) = stream.use { PodcastRssRepository.importOpml(context, it) }
            busyFeedUrl = null
            if (added > 0) {
                isError = false
                statusMessage = "Imported $added podcast${if (added == 1) "" else "s"}" +
                    if (failed > 0) " ($failed skipped)" else "."
            } else {
                isError = true
                statusMessage = "No playable RSS feeds were found in that OPML file."
            }
        }
    }

    LaunchedEffect(searchQuery, selectedMode) {
        if (selectedMode != 0) return@LaunchedEffect
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        delay(320L)
        isSearching = true
        searchResults = PodcastRssRepository.searchPodcasts(q)
        isSearching = false
    }

    fun subscribeUrl(url: String, openAfter: Boolean) {
        if (url.isBlank() || busyFeedUrl != null) return
        scope.launch {
            busyFeedUrl = url
            statusMessage = null
            isError = false
            val result = PodcastRssRepository.subscribe(context, url)
            busyFeedUrl = null
            result.onSuccess { feed ->
                isError = false
                statusMessage = "Added \"${feed.title}\" (${feed.episodes.size} episodes)"
                if (openAfter) {
                    onSubscribed(feed)
                }
            }.onFailure { err ->
                isError = true
                statusMessage = err.message ?: "Failed to load RSS feed"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Add Podcast RSS Feed",
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val modes = listOf("Search Podcasts", "Paste RSS URL")
                modes.forEachIndexed { idx, label ->
                    val selected = selectedMode == idx
                    Surface(
                        onClick = {
                            selectedMode = idx
                            statusMessage = null
                        },
                        shape = CircleShape,
                        color = if (selected) colorScheme.primary else colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = label,
                            fontFamily = GoogleSansRounded,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(vertical = 11.dp)
                                .wrapContentWidth(Alignment.CenterHorizontally)
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = selectedMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "rss_add_mode"
            ) { mode ->
                if (mode == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search any podcast (e.g. Huberman Lab)") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isSearching) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(searchResults, key = { idx, item -> "itunes_${idx}_${item.feedUrl}" }) { _, item ->
                                val alreadyAdded = subscribedUrls.any { it.equals(item.feedUrl, ignoreCase = true) }
                                val isAddingThis = busyFeedUrl == item.feedUrl
                                Surface(
                                    shape = AbsoluteSmoothCornerShape(16.dp, 60),
                                    color = colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SmartImage(
                                            model = item.artworkUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(AbsoluteSmoothCornerShape(12.dp, 60))
                                                .background(colorScheme.surfaceContainerHigh)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                fontFamily = GoogleSansRounded,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = listOfNotNull(
                                                    item.author.takeIf { it.isNotBlank() },
                                                    item.genre.takeIf { it.isNotBlank() }
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        FilledTonalIconButton(
                                            onClick = { if (!alreadyAdded) subscribeUrl(item.feedUrl, openAfter = false) },
                                            enabled = !alreadyAdded && busyFeedUrl == null,
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = if (alreadyAdded) colorScheme.secondaryContainer else colorScheme.primaryContainer,
                                                contentColor = if (alreadyAdded) colorScheme.onSecondaryContainer else colorScheme.onPrimaryContainer
                                            )
                                        ) {
                                            when {
                                                isAddingThis -> CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                alreadyAdded -> Icon(Icons.Rounded.Check, contentDescription = "Subscribed")
                                                else -> Icon(Icons.Rounded.Add, contentDescription = "Subscribe")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = rssUrlInput,
                            onValueChange = { rssUrlInput = it },
                            placeholder = { Text("https://feeds.example.com/podcast.xml") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    keyboardController?.hide()
                                    subscribeUrl(rssUrlInput, openAfter = true)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    keyboardController?.hide()
                                    subscribeUrl(rssUrlInput, openAfter = true)
                                },
                                enabled = rssUrlInput.isNotBlank() && busyFeedUrl == null,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (busyFeedUrl != null && busyFeedUrl != "opml") {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = colorScheme.onPrimary
                                    )
                                } else {
                                    Text(
                                        text = "Add Feed",
                                        fontFamily = GoogleSansRounded,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = { opmlLauncher.launch(arrayOf("text/xml", "application/xml", "text/x-opml", "*/*")) },
                                enabled = busyFeedUrl == null,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "Import OPML",
                                    fontFamily = GoogleSansRounded,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage!!,
                    fontFamily = GoogleSansRounded,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) colorScheme.error else colorScheme.primary
                )
            }
        }
    }
}

private fun formatRssDuration(durationMs: Long): String {
    val totalSec = durationMs / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 -> "${mins}m"
        else -> "${secs}s"
    }
}

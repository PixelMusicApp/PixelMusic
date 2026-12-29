package com.saurav.pixelmusic.ui.glancewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.saurav.pixelmusic.MainActivity
import com.saurav.pixelmusic.R
import com.saurav.pixelmusic.data.model.PlayerInfo
import com.saurav.pixelmusic.data.model.WidgetStudioConfig

private data class Scheme(
    val background: ColorProvider,
    val onBackground: ColorProvider,
    val accent: ColorProvider,
    val onAccent: ColorProvider,
    val container: ColorProvider,
    val onContainer: ColorProvider
)

private class Ui(
    val info: PlayerInfo,
    val context: Context,
    val config: WidgetStudioConfig,
    val colors: Scheme
) {
    val title: String = info.songTitle.ifEmpty { "PixelMusic" }
    val lyric: String = if (config.showLyrics) info.lyricLine else ""
    val subtitle: String = lyric.ifEmpty {
        info.artistName.ifEmpty { context.getString(R.string.widget_tap_to_open) }
    }
}

/** Material 3 Expressive widget engine that adapts proportionally across every launcher grid. */
open class ExpressiveWidget(
    private val defaultLayout: String = "HERO"
) : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PlayerInfoStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = androidx.glance.appwidget.GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val info = currentState<PlayerInfo>()
            GlanceTheme {
                val config = WidgetStudioStore.load(context, widgetId, defaultLayout)
                Content(Ui(info, context, config, scheme(info, config)))
            }
        }
    }

    @Composable
    private fun scheme(info: PlayerInfo, config: WidgetStudioConfig): Scheme {
        val fixed = StudioPalette.of(config.palette)
        val base = when {
            fixed != null -> Scheme(
                ColorProvider(Color(fixed.background)), ColorProvider(Color(fixed.onBackground)),
                ColorProvider(Color(fixed.accent)), ColorProvider(Color(fixed.onAccent)),
                ColorProvider(Color(fixed.container)), ColorProvider(Color(fixed.onContainer))
            )
            config.palette == "SYSTEM" -> Scheme(
                GlanceTheme.colors.surfaceVariant, GlanceTheme.colors.onSurfaceVariant,
                GlanceTheme.colors.primary, GlanceTheme.colors.onPrimary,
                GlanceTheme.colors.secondaryContainer, GlanceTheme.colors.onSecondaryContainer
            )
            config.palette == "ALBUM_SOFT" -> {
                val c = info.getWidgetColors()
                Scheme(
                    c.surface, c.onSurface,
                    c.playPauseBackground, c.playPauseIcon,
                    c.prevNextBackground, c.prevNextIcon
                )
            }
            else -> {
                val c = info.getWidgetColors()
                Scheme(
                    c.playPauseBackground, c.playPauseIcon,
                    c.surface, c.onSurface,
                    c.prevNextBackground, c.prevNextIcon
                )
            }
        }
        return if (config.transparent) base.copy(onBackground = ColorProvider(Color.White)) else base
    }

    @Composable
    private fun Content(ui: Ui) {
        val size = LocalSize.current
        val layout = ui.config.layout
        val isFloating = layout in floatingWidgetLayouts
        val selfRenderedBg = isFloating ||
            layout == "FULL_ART_SCRIM" ||
            layout == "MEDIA_WAVY" ||
            layout == "PROGRESS_PILL" ||
            layout == "PILL_BAR" ||
            layout == "COOKIE_BAR" ||
            layout == "EXPRESSIVE_OVAL" ||
            layout == "LYRICS_BLOBS"
        val usesDynamicBlobsCard = layout == "M3_PLAYER_CARD" ||
            layout == "SPLIT_STADIUM" ||
            layout == "COMPACT_DISC" ||
            layout == "WAVY_MINI" ||
            layout == "HERO" ||
            layout == "LYRICS"
        val rounded = ui.config.base == "ROUNDED" || ui.config.transparent || selfRenderedBg || usesDynamicBlobsCard
        val insetX = if (rounded) 0.dp else size.width * 0.07f
        val insetY = if (rounded) 0.dp else size.height * 0.07f
        val w = (size.width - insetX * 2).coerceAtLeast(64.dp)
        val h = (size.height - insetY * 2).coerceAtLeast(44.dp)
        val rootModifier = if (isFloating || ui.config.transparent) {
            GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())
        } else {
            GlanceModifier.fillMaxSize().cornerRadius(28.dp).clickable(actionStartActivity<MainActivity>())
        }
        Box(
            modifier = rootModifier,
            contentAlignment = Alignment.Center
        ) {
            if (!ui.config.transparent && !selfRenderedBg) {
                if (usesDynamicBlobsCard) {
                    val density = ui.context.resources.displayMetrics.density
                    val bw = (size.width.value * density).toInt().coerceIn(96, 560)
                    val bh = (size.height.value * density).toInt().coerceIn(96, 480)
                    val cornerPx = 28f * density
                    val blobsBg = renderLyricsBlobsBgBitmap(
                        widthPx = bw,
                        heightPx = bh,
                        bgColor = ui.colors.background.getColor(ui.context).toArgb(),
                        blobColorA = ui.colors.accent.getColor(ui.context).toArgb(),
                        blobColorB = ui.colors.container.getColor(ui.context).toArgb(),
                        cornerRadiusPx = cornerPx
                    )
                    Image(ImageProvider(blobsBg), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
                } else if (rounded) {
                    Shape(R.drawable.widget_expr_bg, ui.colors.background)
                } else {
                    val scale = minOf(ui.context.resources.displayMetrics.density, 400f / maxOf(size.width.value, size.height.value))
                    val bw = (size.width.value * scale).toInt().coerceAtLeast(1)
                    val bh = (size.height.value * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawPath(studioPath(ui.config.base, ui.config.base, 1f, bw.toFloat(), bh.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
                    Image(ImageProvider(bitmap), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds, colorFilter = ColorFilter.tint(ui.colors.background))
                }
            }
            Box(GlanceModifier.fillMaxSize().padding(horizontal = insetX, vertical = insetY), contentAlignment = Alignment.Center) {
                when (layout) {
                    "FLOATING_DISC" -> FloatingDisc(ui, w, h)
                    "COOKIE_ART" -> CookieArt(ui, w, h)
                    "GRID_2X2" -> Grid2x2(ui, w, h)
                    "DIAGONAL_SPLIT" -> DiagonalSplit(ui, w, h)
                    "FULL_ART_SCRIM" -> FullArtScrim(ui, w, h)
                    "WAVY_MINI" -> WavyMini(ui, w, h)
                    "PILL_COOKIES" -> PillCookies(ui, w, h)
                    "COMPACT_DISC" -> CompactDisc(ui, w, h)
                    "VINYL_WHEEL" -> VinylWheel(ui, w, h)
                    "PILL_BAR" -> PillBar(ui, w, h)
                    "PROGRESS_PILL" -> ProgressPill(ui, w, h)
                    "COOKIE_BAR" -> CookieBar(ui, w, h)
                    "EXPRESSIVE_OVAL" -> ExpressiveOval(ui, w, h)
                    "MEDIA_WAVY" -> MediaWavy(ui, w, h)
                    "SPLIT_STADIUM" -> SplitStadium(ui, w, h)
                    "M3_PLAYER_CARD" -> M3PlayerCard(ui, w, h)
                    "LYRICS_BLOBS" -> LyricsBlobs(ui, w, h)
                    else -> when {
                        h < 100.dp && w >= 180.dp -> Bar(ui, w, h)
                        w < 150.dp && h < 190.dp -> Tiny(ui, w, h)
                        w < 220.dp && h < 150.dp -> Tiny(ui, w, h)
                        w < 220.dp -> Tower(ui, w, h)
                        h < 180.dp -> Compact(ui, w, h)
                        layout == "LYRICS" -> LyricsFocus(ui, h)
                        layout == "BIG_TYPE" -> BigType(ui, h)
                        layout == "GIANT_PLAY" -> GiantPlay(ui)
                        layout == "SPOTLIGHT" -> Spotlight(ui, w, h)
                        layout in studioArtStyles -> ArtStyle(ui, w, h)
                        w >= 340.dp && w > h * 1.35f -> Wide(ui, w, h)
                        h >= 270.dp -> Hero(ui, w, h)
                        else -> Compact(ui, w, h)
                    }
                }
            }
        }
    }

    private fun progressFraction(info: PlayerInfo): Float =
        if (info.totalDurationMs > 0L) {
            (info.currentPositionMs.toFloat() / info.totalDurationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0.38f
        }

    @Composable
    private fun FloatingDisc(ui: Ui, w: Dp, h: Dp) {
        val side = minOf(w, h).coerceAtLeast(88.dp)
        val artSide = side * 0.94f
        val playSize = (side * 0.34f).coerceIn(36.dp, 64.dp)
        val nextSize = (side * 0.28f).coerceIn(32.dp, 52.dp)
        val density = ui.context.resources.displayMetrics.density
        val px = (artSide.value * density).toInt().coerceIn(112, 420)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, px)
        val borderedDisc = renderBorderedShapedArtBitmap(
            art = rawArt,
            shapeName = "CIRCLE",
            sizePx = px,
            borderColor = ui.colors.accent.getColor(ui.context).toArgb(),
            fallbackBgColor = ui.colors.background.getColor(ui.context).toArgb()
        )
        Box(modifier = GlanceModifier.size(side), contentAlignment = Alignment.Center) {
            Image(ImageProvider(borderedDisc), ui.context.getString(R.string.widget_album_art), GlanceModifier.size(artSide))
            Box(modifier = GlanceModifier.size(side).padding(4.dp), contentAlignment = Alignment.TopEnd) {
                ShapedButton(
                    modifier = GlanceModifier.size(nextSize),
                    shape = R.drawable.widget_bg_pill,
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = (nextSize * 0.48f).coerceIn(16.dp, 26.dp)
                )
            }
            Box(modifier = GlanceModifier.size(side).padding(4.dp), contentAlignment = Alignment.BottomStart) {
                PlayButton(ui, GlanceModifier.size(playSize), (playSize * 0.46f).coerceIn(18.dp, 30.dp))
            }
        }
    }

    @Composable
    private fun CookieArt(ui: Ui, w: Dp, h: Dp) {
        val side = minOf(w, h).coerceAtLeast(88.dp)
        val artSide = side * 0.94f
        val playSize = (side * 0.34f).coerceIn(36.dp, 62.dp)
        val pillH = (side * 0.24f).coerceIn(28.dp, 44.dp)
        val pillW = (side * 0.46f).coerceIn(58.dp, 92.dp)
        val density = ui.context.resources.displayMetrics.density
        val px = (artSide.value * density).toInt().coerceIn(112, 420)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, px)
        val borderedCookie = renderBorderedShapedArtBitmap(
            art = rawArt,
            shapeName = "COOKIE_9",
            sizePx = px,
            borderColor = ui.colors.accent.getColor(ui.context).toArgb(),
            fallbackBgColor = ui.colors.background.getColor(ui.context).toArgb()
        )
        Box(modifier = GlanceModifier.size(side), contentAlignment = Alignment.Center) {
            Image(ImageProvider(borderedCookie), ui.context.getString(R.string.widget_album_art), GlanceModifier.size(artSide))
            // Top-right overlapping Prev/Next pill
            Box(modifier = GlanceModifier.size(side).padding(4.dp), contentAlignment = Alignment.TopEnd) {
                Box(modifier = GlanceModifier.width(pillW).height(pillH), contentAlignment = Alignment.Center) {
                    Shape(R.drawable.widget_bg_pill, ui.colors.container)
                    Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = GlanceModifier.defaultWeight().fillMaxHeight().clickable(
                                actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.PREVIOUS))
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                ImageProvider(R.drawable.rounded_skip_previous_filled_24),
                                ui.context.getString(R.string.previous_track),
                                GlanceModifier.size((pillH * 0.56f).coerceIn(14.dp, 22.dp)),
                                colorFilter = ColorFilter.tint(ui.colors.onContainer)
                            )
                        }
                        Box(
                            modifier = GlanceModifier.defaultWeight().fillMaxHeight().clickable(
                                actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.NEXT))
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                ImageProvider(R.drawable.rounded_skip_next_filled_24),
                                ui.context.getString(R.string.next_track),
                                GlanceModifier.size((pillH * 0.56f).coerceIn(14.dp, 22.dp)),
                                colorFilter = ColorFilter.tint(ui.colors.onContainer)
                            )
                        }
                    }
                }
            }
            // Bottom-left overlapping circular Play button
            Box(modifier = GlanceModifier.size(side).padding(4.dp), contentAlignment = Alignment.BottomStart) {
                ShapedButton(
                    modifier = GlanceModifier.size(playSize),
                    shape = R.drawable.widget_bg_pill,
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = (playSize * 0.48f).coerceIn(18.dp, 28.dp)
                )
            }
        }
    }

    @Composable
    private fun Grid2x2(ui: Ui, w: Dp, h: Dp) {
        val side = minOf(w, h).coerceAtLeast(88.dp)
        val gap = (side * 0.06f).coerceIn(4.dp, 10.dp)
        val cell = ((side - gap * 3) / 2f).coerceAtLeast(36.dp)
        val density = ui.context.resources.displayMetrics.density
        val cellPx = (cell.value * density).toInt().coerceIn(64, 220)
        val art = shapedArtwork(ui.context, ui.info, "CIRCLE", cellPx)
        val containerArgb = ui.colors.container.getColor(ui.context).toArgb()
        val cookieBtn = renderScallopButtonBitmap(cellPx, "COOKIE", containerArgb)
        val iconSz = (cell * 0.42f).coerceIn(18.dp, 30.dp)
        Column(
            modifier = GlanceModifier.size(side).padding(gap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth().height(cell)) {
                Box(modifier = GlanceModifier.size(cell), contentAlignment = Alignment.Center) {
                    if (art != null) {
                        Image(ImageProvider(art), ui.context.getString(R.string.widget_album_art), GlanceModifier.fillMaxSize())
                    } else {
                        Image(ImageProvider(shapeMask("CIRCLE", cellPx)), null, GlanceModifier.fillMaxSize(), colorFilter = ColorFilter.tint(ui.colors.background))
                    }
                }
                Spacer(GlanceModifier.width(gap))
                ShapedButton(
                    modifier = GlanceModifier.size(cell),
                    shape = R.drawable.widget_bg_pill,
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = iconSz
                )
            }
            Spacer(GlanceModifier.height(gap))
            Row(modifier = GlanceModifier.fillMaxWidth().height(cell)) {
                Box(
                    modifier = GlanceModifier.size(cell).clickable(
                        actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.PREVIOUS))
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(ImageProvider(cookieBtn), null, GlanceModifier.fillMaxSize())
                    Image(ImageProvider(R.drawable.rounded_skip_previous_filled_24), ui.context.getString(R.string.previous_track), GlanceModifier.size(iconSz), colorFilter = ColorFilter.tint(ui.colors.onContainer))
                }
                Spacer(GlanceModifier.width(gap))
                Box(
                    modifier = GlanceModifier.size(cell).clickable(
                        actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.NEXT))
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(ImageProvider(cookieBtn), null, GlanceModifier.fillMaxSize())
                    Image(ImageProvider(R.drawable.rounded_skip_next_filled_24), ui.context.getString(R.string.next_track), GlanceModifier.size(iconSz), colorFilter = ColorFilter.tint(ui.colors.onContainer))
                }
            }
        }
    }

    @Composable
    private fun DiagonalSplit(ui: Ui, w: Dp, h: Dp) {
        val side = minOf(w, h).coerceAtLeast(88.dp)
        val density = ui.context.resources.displayMetrics.density
        val px = (side.value * density).toInt().coerceIn(96, 420)
        val cornerSide = (side * 0.46f).coerceAtLeast(42.dp)
        val cornerPx = (cornerSide.value * density).toInt().coerceIn(48, 200)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, px)
        val bgArgb = ui.colors.background.getColor(ui.context).toArgb()
        val containerArgb = ui.colors.container.getColor(ui.context).toArgb()
        val diagArt = renderDiagonalArtBitmap(rawArt, px, bgArgb)
        val topLeftWedge = renderDiagonalCornerButtonBitmap(cornerPx, true, containerArgb)
        val bottomRightWedge = renderDiagonalCornerButtonBitmap(cornerPx, false, containerArgb)
        val iconSz = (cornerSide * 0.34f).coerceIn(16.dp, 24.dp)

        Box(modifier = GlanceModifier.size(side), contentAlignment = Alignment.Center) {
            Box(
                modifier = GlanceModifier.size(side).clickable(
                    actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.PLAY_PAUSE))
                ),
                contentAlignment = Alignment.Center
            ) {
                Image(ImageProvider(diagArt), ui.context.getString(R.string.widget_album_art), GlanceModifier.size(side))
            }
            Box(modifier = GlanceModifier.size(side), contentAlignment = Alignment.TopStart) {
                Box(
                    modifier = GlanceModifier.size(cornerSide).clickable(
                        actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.PREVIOUS))
                    ),
                    contentAlignment = Alignment.TopStart
                ) {
                    Image(ImageProvider(topLeftWedge), null, GlanceModifier.size(cornerSide))
                    Box(modifier = GlanceModifier.padding(start = cornerSide * 0.18f, top = cornerSide * 0.18f)) {
                        Image(ImageProvider(R.drawable.rounded_skip_previous_filled_24), ui.context.getString(R.string.previous_track), GlanceModifier.size(iconSz), colorFilter = ColorFilter.tint(ui.colors.onContainer))
                    }
                }
            }
            Box(modifier = GlanceModifier.size(side), contentAlignment = Alignment.BottomEnd) {
                Box(
                    modifier = GlanceModifier.size(cornerSide).clickable(
                        actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.NEXT))
                    ),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Image(ImageProvider(bottomRightWedge), null, GlanceModifier.size(cornerSide))
                    Box(modifier = GlanceModifier.padding(end = cornerSide * 0.18f, bottom = cornerSide * 0.18f)) {
                        Image(ImageProvider(R.drawable.rounded_skip_next_filled_24), ui.context.getString(R.string.next_track), GlanceModifier.size(iconSz), colorFilter = ColorFilter.tint(ui.colors.onContainer))
                    }
                }
            }
        }
    }

    @Composable
    private fun AppIconBadge(
        ui: Ui,
        size: Dp = 36.dp,
        bgColor: ColorProvider = ui.colors.container,
        tintColor: ColorProvider = ui.colors.onContainer
    ) {
        val density = ui.context.resources.displayMetrics.density
        val px = (size.value * density).toInt().coerceIn(48, 160)
        val badgeBg = renderScallopButtonBitmap(px, "CIRCLE", bgColor.getColor(ui.context).toArgb())
        Box(modifier = GlanceModifier.size(size), contentAlignment = Alignment.Center) {
            Image(ImageProvider(badgeBg), null, GlanceModifier.fillMaxSize())
            Image(
                provider = ImageProvider(R.drawable.ic_launcher_monochrome),
                contentDescription = "PixelMusic",
                modifier = GlanceModifier.size(size),
                colorFilter = ColorFilter.tint(tintColor)
            )
        }
    }

    @Composable
    private fun MaterialShapeButton(
        ui: Ui,
        size: Dp,
        shapeName: String,
        background: ColorProvider,
        tint: ColorProvider,
        @DrawableRes icon: Int,
        description: String,
        action: String,
        iconSize: Dp
    ) {
        val density = ui.context.resources.displayMetrics.density
        val px = (size.value * density).toInt().coerceIn(48, 220)
        val bmp = renderScallopButtonBitmap(px, shapeName, background.getColor(ui.context).toArgb())
        Box(
            modifier = GlanceModifier.size(size).clickable(
                actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to action))
            ),
            contentAlignment = Alignment.Center
        ) {
            Image(ImageProvider(bmp), null, GlanceModifier.fillMaxSize())
            Image(
                provider = ImageProvider(icon),
                contentDescription = description,
                modifier = GlanceModifier.size(iconSize),
                colorFilter = ColorFilter.tint(tint)
            )
        }
    }

    @Composable
    private fun FullArtScrim(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val bw = (w.value * density).toInt().coerceIn(120, 520)
        val bh = (h.value * density).toInt().coerceIn(120, 520)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, maxOf(bw, bh))
        val scrimArgb = ui.colors.background.getColor(ui.context).toArgb()
        val bgBitmap = renderFullArtScrimBitmap(rawArt, bw, bh, 28f * density, scrimArgb)
        val white = ColorProvider(Color.White)
        val whiteSub = ColorProvider(Color.White.copy(alpha = 0.84f))
        val progress = progressFraction(ui.info)
        val barBitmap = renderLinearProgressBitmap(
            (bw * 0.86f).toInt().coerceAtLeast(80),
            (22 * density).toInt().coerceAtLeast(28),
            progress,
            android.graphics.Color.WHITE,
            android.graphics.Color.WHITE
        )
        val playSize = (minOf(w, h) * 0.27f).coerceIn(36.dp, 50.dp)
        val skipSize = (playSize * 0.80f).coerceIn(30.dp, 42.dp)
        val pad = (minOf(w, h) * 0.08f).coerceIn(10.dp, 16.dp)

        Box(modifier = GlanceModifier.fillMaxSize().cornerRadius(28.dp)) {
            Image(ImageProvider(bgBitmap), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
            Column(modifier = GlanceModifier.fillMaxSize().padding(pad)) {
                AppIconBadge(ui, size = 30.dp, bgColor = ui.colors.container, tintColor = ui.colors.onContainer)
                Spacer(GlanceModifier.defaultWeight())
                Label(ui.title, if (minOf(w, h) >= 165.dp) 15 else 13, white, FontWeight.Bold, 2)
                Label(ui.subtitle, if (minOf(w, h) >= 165.dp) 12 else 11, whiteSub, FontWeight.Normal, 1)
                Spacer(GlanceModifier.height(4.dp))
                Image(ImageProvider(barBitmap), null, GlanceModifier.fillMaxWidth().height(20.dp), ContentScale.FillBounds)
                Spacer(GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(GlanceModifier.defaultWeight())
                    MaterialShapeButton(
                        ui = ui,
                        size = skipSize,
                        shapeName = "SQUIRCLE",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = R.drawable.rounded_skip_previous_filled_24,
                        description = ui.context.getString(R.string.previous_track),
                        action = PlayerActions.PREVIOUS,
                        iconSize = (skipSize * 0.52f).coerceIn(16.dp, 22.dp)
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    MaterialShapeButton(
                        ui = ui,
                        size = playSize,
                        shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                        background = ui.colors.accent,
                        tint = ui.colors.onAccent,
                        icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                        description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                        action = PlayerActions.PLAY_PAUSE,
                        iconSize = (playSize * 0.48f).coerceIn(18.dp, 26.dp)
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    MaterialShapeButton(
                        ui = ui,
                        size = skipSize,
                        shapeName = "SQUIRCLE",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = R.drawable.rounded_skip_next_filled_24,
                        description = ui.context.getString(R.string.next_track),
                        action = PlayerActions.NEXT,
                        iconSize = (skipSize * 0.52f).coerceIn(16.dp, 22.dp)
                    )
                    Spacer(GlanceModifier.defaultWeight())
                }
            }
        }
    }

    @Composable
    private fun WavyMini(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val pad = (minOf(w, h) * 0.08f).coerceIn(8.dp, 14.dp)
        val artH = (h * 0.34f).coerceIn(40.dp, 76.dp)
        val artW = (w - pad * 2).coerceAtLeast(64.dp)
        val artPxW = (artW.value * density).toInt().coerceIn(80, 420)
        val artPxH = (artH.value * density).toInt().coerceIn(48, 220)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, maxOf(artPxW, artPxH))
        val containerArgb = ui.colors.container.getColor(ui.context).toArgb()
        val accentArgb = ui.colors.accent.getColor(ui.context).toArgb()
        val stadiumArt = renderStadiumArtBitmap(rawArt, artPxW, artPxH, containerArgb)
        val btnH = (h * 0.25f).coerceIn(34.dp, 48.dp)
        val skipH = (btnH * 0.84f).coerceAtLeast(30.dp)
        val barBitmap = renderLinearProgressBitmap(
            (artPxW * 0.95f).toInt().coerceAtLeast(80),
            (22 * density).toInt().coerceAtLeast(28),
            progressFraction(ui.info),
            accentArgb,
            ui.colors.onBackground.getColor(ui.context).toArgb()
        )
        val timeText = "${formatWidgetTime(ui.info.currentPositionMs)} / ${formatWidgetTime(ui.info.totalDurationMs)}"

        Column(
            modifier = GlanceModifier.fillMaxSize().padding(pad),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = GlanceModifier.fillMaxWidth().height(artH), contentAlignment = Alignment.Center) {
                Image(ImageProvider(stadiumArt), ui.context.getString(R.string.widget_album_art), GlanceModifier.fillMaxSize(), ContentScale.Crop)
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.CenterVertically) {
                MaterialShapeButton(
                    ui = ui,
                    size = skipH,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_previous_filled_24,
                    description = ui.context.getString(R.string.previous_track),
                    action = PlayerActions.PREVIOUS,
                    iconSize = 18.dp
                )
                Spacer(GlanceModifier.width(8.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = btnH,
                    shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = 20.dp
                )
                Spacer(GlanceModifier.width(8.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = skipH,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = 18.dp
                )
            }
            Spacer(GlanceModifier.defaultWeight())
            Image(ImageProvider(barBitmap), null, GlanceModifier.fillMaxWidth().height(20.dp), ContentScale.FillBounds)
            Spacer(GlanceModifier.height(2.dp))
            if (ui.info.totalDurationMs > 0L) {
                Label(timeText, 10, ui.colors.onBackground, FontWeight.Medium)
            } else {
                Label(ui.title, 11, ui.colors.onBackground, FontWeight.Bold)
            }
        }
    }

    /** New 2x2: Wide stadium art pill with Play overlay + two oversized Material You Cookie skip buttons. */
    @Composable
    private fun PillCookies(ui: Ui, w: Dp, h: Dp) {
        val side = minOf(w, h).coerceAtLeast(96.dp)
        val gap = (side * 0.06f).coerceIn(5.dp, 10.dp)
        val innerW = (side - gap * 2).coerceAtLeast(80.dp)
        val pillH = ((side - gap * 3) * 0.44f).coerceAtLeast(42.dp)
        val btnSide = ((innerW - gap) / 2f).coerceAtMost((side - gap * 3) * 0.54f).coerceAtLeast(42.dp)
        val density = ui.context.resources.displayMetrics.density
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, (innerW.value * density).toInt().coerceIn(96, 360))
        val stadiumArt = renderStadiumArtBitmap(
            rawArt,
            (innerW.value * density).toInt().coerceIn(96, 360),
            (pillH.value * density).toInt().coerceIn(48, 200),
            ui.colors.container.getColor(ui.context).toArgb()
        )
        val playSz = (pillH * 0.72f).coerceIn(32.dp, 46.dp)
        Column(
            modifier = GlanceModifier.size(side).padding(gap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = GlanceModifier.fillMaxWidth().height(pillH).clickable(
                    actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.PLAY_PAUSE))
                ),
                contentAlignment = Alignment.Center
            ) {
                Image(ImageProvider(stadiumArt), ui.context.getString(R.string.widget_album_art), GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
                MaterialShapeButton(
                    ui = ui,
                    size = playSz,
                    shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "CIRCLE",
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = (playSz * 0.52f).coerceIn(16.dp, 24.dp)
                )
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(GlanceModifier.defaultWeight())
                MaterialShapeButton(
                    ui = ui,
                    size = btnSide,
                    shapeName = "COOKIE_9",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_previous_filled_24,
                    description = ui.context.getString(R.string.previous_track),
                    action = PlayerActions.PREVIOUS,
                    iconSize = (btnSide * 0.42f).coerceIn(18.dp, 28.dp)
                )
                Spacer(GlanceModifier.width(gap))
                MaterialShapeButton(
                    ui = ui,
                    size = btnSide,
                    shapeName = "COOKIE_9",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = (btnSide * 0.42f).coerceIn(18.dp, 28.dp)
                )
                Spacer(GlanceModifier.defaultWeight())
            }
        }
    }

    /** New 2x2: Clean M3 card with circular art medallion, centered title/artist, and 3 Material You shaped buttons. */
    @Composable
    private fun CompactDisc(ui: Ui, w: Dp, h: Dp) {
        val side = minOf(w, h).coerceAtLeast(96.dp)
        val pad = (side * 0.08f).coerceIn(10.dp, 14.dp)
        val artSz = (side * 0.34f).coerceIn(44.dp, 64.dp)
        val density = ui.context.resources.displayMetrics.density
        val artPx = (artSz.value * density).toInt().coerceIn(72, 220)
        val art = shapedArtwork(ui.context, ui.info, "CIRCLE", artPx)
        val playSz = (side * 0.26f).coerceIn(36.dp, 48.dp)
        val skipSz = (playSz * 0.82f).coerceIn(30.dp, 40.dp)

        Column(
            modifier = GlanceModifier.fillMaxSize().padding(pad),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = GlanceModifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (art != null) {
                    Image(ImageProvider(art), ui.context.getString(R.string.widget_album_art), GlanceModifier.size(artSz))
                } else {
                    Box(modifier = GlanceModifier.size(artSz), contentAlignment = Alignment.Center) {
                        Shape(R.drawable.widget_bg_pill, ui.colors.container)
                        Image(ImageProvider(R.drawable.ic_launcher_monochrome), null, GlanceModifier.size(artSz * 0.82f), colorFilter = ColorFilter.tint(ui.colors.onContainer))
                    }
                }
                Box(modifier = GlanceModifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                    AppIconBadge(ui, size = 30.dp)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Label(ui.title, 13, ui.colors.onBackground, FontWeight.Bold)
            Label(ui.subtitle, 11, ui.colors.onBackground, FontWeight.Normal)
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.CenterVertically) {
                MaterialShapeButton(
                    ui = ui,
                    size = skipSz,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_previous_filled_24,
                    description = ui.context.getString(R.string.previous_track),
                    action = PlayerActions.PREVIOUS,
                    iconSize = 18.dp
                )
                Spacer(GlanceModifier.width(8.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = playSz,
                    shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = 20.dp
                )
                Spacer(GlanceModifier.width(8.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = skipSz,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = 18.dp
                )
            }
        }
    }

    /** New 2x2: Circular click-wheel disc with thick M3 progress ring around circular art + 4 shaped buttons. */
    @Composable
    private fun VinylWheel(ui: Ui, w: Dp, h: Dp) {
        val side = minOf(w, h).coerceAtLeast(96.dp)
        val density = ui.context.resources.displayMetrics.density
        val px = (side.value * density).toInt().coerceIn(120, 420)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, (px * 0.55f).toInt().coerceAtLeast(72))
        val wheelBmp = renderCircularProgressArtBitmap(
            art = rawArt,
            sizePx = px,
            progress = progressFraction(ui.info),
            ringBgColor = ui.colors.background.getColor(ui.context).toArgb(),
            accentColor = ui.colors.accent.getColor(ui.context).toArgb(),
            trackColor = ui.colors.container.getColor(ui.context).toArgb()
        )
        val btnSz = (side * 0.22f).coerceIn(28.dp, 40.dp)
        val edgePad = (side * 0.045f).coerceIn(4.dp, 8.dp)

        Box(modifier = GlanceModifier.size(side), contentAlignment = Alignment.Center) {
            Box(
                modifier = GlanceModifier.size(side).clickable(
                    actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.PLAY_PAUSE))
                ),
                contentAlignment = Alignment.Center
            ) {
                Image(ImageProvider(wheelBmp), ui.context.getString(R.string.widget_album_art), GlanceModifier.size(side))
            }
            Box(modifier = GlanceModifier.size(side).padding(top = edgePad), contentAlignment = Alignment.TopCenter) {
                MaterialShapeButton(
                    ui = ui,
                    size = (btnSz * 1.12f).coerceIn(32.dp, 44.dp),
                    shapeName = "COOKIE_9",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = if (ui.info.isFavorite) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24,
                    description = ui.context.getString(R.string.cd_favorite),
                    action = PlayerActions.FAVORITE,
                    iconSize = (btnSz * 0.56f).coerceIn(16.dp, 22.dp)
                )
            }
            Box(modifier = GlanceModifier.size(side).padding(bottom = edgePad), contentAlignment = Alignment.BottomCenter) {
                MaterialShapeButton(
                    ui = ui,
                    size = btnSz,
                    shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = (btnSz * 0.54f).coerceIn(15.dp, 22.dp)
                )
            }
            Box(modifier = GlanceModifier.size(side).padding(start = edgePad), contentAlignment = Alignment.CenterStart) {
                MaterialShapeButton(
                    ui = ui,
                    size = btnSz,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_previous_filled_24,
                    description = ui.context.getString(R.string.previous_track),
                    action = PlayerActions.PREVIOUS,
                    iconSize = (btnSz * 0.52f).coerceIn(14.dp, 20.dp)
                )
            }
            Box(modifier = GlanceModifier.size(side).padding(end = edgePad), contentAlignment = Alignment.CenterEnd) {
                MaterialShapeButton(
                    ui = ui,
                    size = btnSz,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = (btnSz * 0.52f).coerceIn(14.dp, 20.dp)
                )
            }
        }
    }

    @Composable
    private fun PillBar(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val pad = (h * 0.14f).coerceIn(6.dp, 12.dp)
        val innerH = (h - pad * 2).coerceAtLeast(32.dp)
        val btnSize = minOf(innerH, (w * 0.15f).coerceAtLeast(34.dp)).coerceIn(32.dp, 54.dp)
        val artW = (w - pad * 2 - btnSize * 3 - 26.dp).coerceAtLeast(56.dp)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, (maxOf(artW.value, innerH.value) * density).toInt().coerceIn(80, 360))
        val stadiumArt = renderStadiumArtBitmap(
            rawArt,
            (artW.value * density).toInt().coerceIn(64, 360),
            (innerH.value * density).toInt().coerceIn(48, 180),
            ui.colors.container.getColor(ui.context).toArgb()
        )
        Box(modifier = GlanceModifier.fillMaxSize()) {
            if (!ui.config.transparent) {
                Shape(R.drawable.widget_bg_pill, ui.colors.background)
            }
            Row(
                modifier = GlanceModifier.fillMaxSize().padding(horizontal = pad + 2.dp, vertical = pad),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    ImageProvider(stadiumArt),
                    ui.context.getString(R.string.widget_album_art),
                    GlanceModifier.width(artW).height(innerH),
                    ContentScale.FillBounds
                )
                Spacer(GlanceModifier.defaultWeight())
                MaterialShapeButton(
                    ui = ui,
                    size = btnSize,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_previous_filled_24,
                    description = ui.context.getString(R.string.previous_track),
                    action = PlayerActions.PREVIOUS,
                    iconSize = (btnSize * 0.46f).coerceIn(16.dp, 24.dp)
                )
                Spacer(GlanceModifier.width(6.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = btnSize,
                    shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = (btnSize * 0.48f).coerceIn(18.dp, 26.dp)
                )
                Spacer(GlanceModifier.width(6.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = btnSize,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = (btnSize * 0.46f).coerceIn(16.dp, 24.dp)
                )
            }
        }
    }

    @Composable
    private fun ProgressPill(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val bw = (w.value * density).toInt().coerceIn(120, 560)
        val bh = (h.value * density).toInt().coerceIn(48, 180)
        val bgBitmap = renderProgressPillBgBitmap(
            bw,
            bh,
            progressFraction(ui.info),
            ui.colors.container.getColor(ui.context).toArgb(),
            ui.colors.background.getColor(ui.context).toArgb()
        )
        val iconBadge = (h * 0.62f).coerceIn(36.dp, 50.dp)
        Box(
            modifier = GlanceModifier.fillMaxSize().clickable(
                actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.PLAY_PAUSE))
            )
        ) {
            if (!ui.config.transparent) {
                Image(ImageProvider(bgBitmap), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
            }
            Row(
                modifier = GlanceModifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MaterialShapeButton(
                    ui = ui,
                    size = iconBadge,
                    shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = (iconBadge * 0.5f).coerceIn(18.dp, 24.dp)
                )
                Spacer(GlanceModifier.width(12.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Label(ui.title, 15, ui.colors.onBackground, FontWeight.Bold)
                    Label(ui.subtitle, 12, ui.colors.onBackground, FontWeight.Medium)
                }
                Spacer(GlanceModifier.width(8.dp))
                AppIconBadge(ui, size = 34.dp, bgColor = ui.colors.background, tintColor = ui.colors.accent)
            }
        }
    }

    /** New 4x1: Sleek pill bar with circular art, title/artist, and Material You Cookie Play + Squircle skips. */
    @Composable
    private fun CookieBar(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val pad = (h * 0.14f).coerceIn(6.dp, 12.dp)
        val artSz = (h - pad * 2).coerceIn(36.dp, 56.dp)
        val artPx = (artSz.value * density).toInt().coerceIn(64, 180)
        val art = shapedArtwork(ui.context, ui.info, "CIRCLE", artPx)
        val playSz = (h * 0.68f).coerceIn(38.dp, 52.dp)
        val skipSz = (playSz * 0.78f).coerceIn(30.dp, 42.dp)

        Box(modifier = GlanceModifier.fillMaxSize()) {
            if (!ui.config.transparent) {
                Shape(R.drawable.widget_bg_pill, ui.colors.background)
            }
            Row(
                modifier = GlanceModifier.fillMaxSize().padding(horizontal = pad + 2.dp, vertical = pad),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (art != null) {
                    Image(ImageProvider(art), ui.context.getString(R.string.widget_album_art), GlanceModifier.size(artSz))
                } else {
                    AppIconBadge(ui, size = artSz)
                }
                Spacer(GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Label(ui.title, 14, ui.colors.onBackground, FontWeight.Bold)
                    Label(ui.subtitle, 11, ui.colors.onBackground, FontWeight.Normal)
                }
                Spacer(GlanceModifier.width(6.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = skipSz,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_previous_filled_24,
                    description = ui.context.getString(R.string.previous_track),
                    action = PlayerActions.PREVIOUS,
                    iconSize = 16.dp
                )
                Spacer(GlanceModifier.width(4.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = playSz,
                    shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = 20.dp
                )
                Spacer(GlanceModifier.width(4.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = skipSz,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = 16.dp
                )
            }
        }
    }

    /** New 4x1: Bold Material You capsule with giant centered Cookie Play flanked by Clover/Squircle skip containers. */
    @Composable
    private fun ExpressiveOval(ui: Ui, w: Dp, h: Dp) {
        val playSz = (h * 0.80f).coerceIn(44.dp, 64.dp)
        val skipSz = (h * 0.62f).coerceIn(36.dp, 50.dp)
        Box(modifier = GlanceModifier.fillMaxSize()) {
            if (!ui.config.transparent) {
                Shape(R.drawable.widget_bg_pill, ui.colors.background)
            }
            Row(
                modifier = GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconBadge(ui, size = 38.dp)
                Spacer(GlanceModifier.defaultWeight())
                MaterialShapeButton(
                    ui = ui,
                    size = skipSz,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_previous_filled_24,
                    description = ui.context.getString(R.string.previous_track),
                    action = PlayerActions.PREVIOUS,
                    iconSize = 22.dp
                )
                Spacer(GlanceModifier.width(10.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = playSz,
                    shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = 26.dp
                )
                Spacer(GlanceModifier.width(10.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = skipSz,
                    shapeName = "SQUIRCLE",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = 22.dp
                )
                Spacer(GlanceModifier.defaultWeight())
                MaterialShapeButton(
                    ui = ui,
                    size = 42.dp,
                    shapeName = "COOKIE_9",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = if (ui.info.isFavorite) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24,
                    description = ui.context.getString(R.string.cd_favorite),
                    action = PlayerActions.FAVORITE,
                    iconSize = 20.dp
                )
            }
        }
    }

    @Composable
    private fun MediaWavy(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val bw = (w.value * density).toInt().coerceIn(160, 560)
        val bh = (h.value * density).toInt().coerceIn(100, 420)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, maxOf(bw, bh))
        val bgBitmap = renderFullArtScrimBitmap(
            rawArt,
            bw,
            bh,
            28f * density,
            ui.colors.background.getColor(ui.context).toArgb()
        )
        val white = ColorProvider(Color.White)
        val whiteSub = ColorProvider(Color.White.copy(alpha = 0.86f))
        val playSize = (h * 0.34f).coerceIn(44.dp, 58.dp)
        val skipSize = 36.dp
        val pad = (minOf(w, h) * 0.085f).coerceIn(12.dp, 18.dp)
        val barW = (bw * 0.54f).toInt().coerceAtLeast(80)
        val barBitmap = renderLinearProgressBitmap(
            barW,
            (22 * density).toInt().coerceAtLeast(28),
            progressFraction(ui.info),
            android.graphics.Color.WHITE,
            android.graphics.Color.WHITE
        )

        Box(modifier = GlanceModifier.fillMaxSize().cornerRadius(28.dp)) {
            Image(ImageProvider(bgBitmap), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
            Column(modifier = GlanceModifier.fillMaxSize().padding(pad)) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AppIconBadge(ui, size = 34.dp, bgColor = ui.colors.container, tintColor = ui.colors.onContainer)
                    Spacer(GlanceModifier.defaultWeight())
                    MaterialShapeButton(
                        ui = ui,
                        size = 40.dp,
                        shapeName = "COOKIE_9",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = if (ui.info.isFavorite) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24,
                        description = ui.context.getString(R.string.cd_favorite),
                        action = PlayerActions.FAVORITE,
                        iconSize = 20.dp
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Label(ui.title, if (h >= 150.dp) 18 else 15, white, FontWeight.Bold)
                        Label(ui.subtitle, 13, whiteSub, FontWeight.Normal)
                    }
                    Spacer(GlanceModifier.width(10.dp))
                    MaterialShapeButton(
                        ui = ui,
                        size = playSize,
                        shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                        background = ui.colors.accent,
                        tint = ui.colors.onAccent,
                        icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                        description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                        action = PlayerActions.PLAY_PAUSE,
                        iconSize = (playSize * 0.48f).coerceIn(20.dp, 28.dp)
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MaterialShapeButton(
                        ui = ui,
                        size = skipSize,
                        shapeName = "SQUIRCLE",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = R.drawable.rounded_skip_previous_filled_24,
                        description = ui.context.getString(R.string.previous_track),
                        action = PlayerActions.PREVIOUS,
                        iconSize = 18.dp
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    if (w >= 240.dp && ui.info.totalDurationMs > 0L) {
                        Label(formatWidgetTime(ui.info.currentPositionMs), 10, whiteSub, FontWeight.Medium)
                        Spacer(GlanceModifier.width(6.dp))
                    }
                    Image(ImageProvider(barBitmap), null, GlanceModifier.defaultWeight().height(20.dp), ContentScale.FillBounds)
                    if (w >= 240.dp && ui.info.totalDurationMs > 0L) {
                        Spacer(GlanceModifier.width(6.dp))
                        Label(formatWidgetTime(ui.info.totalDurationMs), 10, whiteSub, FontWeight.Medium)
                    }
                    Spacer(GlanceModifier.width(6.dp))
                    MaterialShapeButton(
                        ui = ui,
                        size = skipSize,
                        shapeName = "SQUIRCLE",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = R.drawable.rounded_skip_next_filled_24,
                        description = ui.context.getString(R.string.next_track),
                        action = PlayerActions.NEXT,
                        iconSize = 18.dp
                    )
                }
            }
        }
    }

    @Composable
    private fun SplitStadium(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val pad = (minOf(w, h) * 0.09f).coerceIn(10.dp, 16.dp)
        val artW = (w * 0.34f).coerceIn(68.dp, 128.dp)
        val artH = (h - pad * 2).coerceAtLeast(64.dp)
        val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, (maxOf(artW.value, artH.value) * density).toInt().coerceIn(96, 420))
        val stadiumArt = renderStadiumArtBitmap(
            rawArt,
            (artW.value * density).toInt().coerceIn(64, 320),
            (artH.value * density).toInt().coerceIn(80, 380),
            ui.colors.container.getColor(ui.context).toArgb()
        )
        val btnSize = (h * 0.27f).coerceIn(34.dp, 48.dp)
        val skipSize = (btnSize * 0.86f).coerceAtLeast(30.dp)

        Row(
            modifier = GlanceModifier.fillMaxSize().padding(pad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                AppIconBadge(ui, size = 34.dp)
                Spacer(GlanceModifier.defaultWeight())
                Label(ui.title, if (h >= 150.dp) 16 else 14, ui.colors.onBackground, FontWeight.Bold)
                Label(ui.subtitle, 12, ui.colors.onBackground, FontWeight.Normal)
                Spacer(GlanceModifier.defaultWeight())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MaterialShapeButton(
                        ui = ui,
                        size = skipSize,
                        shapeName = "SQUIRCLE",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = R.drawable.rounded_skip_previous_filled_24,
                        description = ui.context.getString(R.string.previous_track),
                        action = PlayerActions.PREVIOUS,
                        iconSize = 18.dp
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    MaterialShapeButton(
                        ui = ui,
                        size = btnSize,
                        shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                        background = ui.colors.accent,
                        tint = ui.colors.onAccent,
                        icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                        description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                        action = PlayerActions.PLAY_PAUSE,
                        iconSize = 20.dp
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    MaterialShapeButton(
                        ui = ui,
                        size = skipSize,
                        shapeName = "SQUIRCLE",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = R.drawable.rounded_skip_next_filled_24,
                        description = ui.context.getString(R.string.next_track),
                        action = PlayerActions.NEXT,
                        iconSize = 18.dp
                    )
                }
            }
            Spacer(GlanceModifier.width(10.dp))
            Image(
                ImageProvider(stadiumArt),
                ui.context.getString(R.string.widget_album_art),
                GlanceModifier.width(artW).height(artH),
                ContentScale.FillBounds
            )
        }
    }

    /** New Dynamic 4x2+: Material You Expressive Player with Cookie skips, wide Pill Play, and thick M3 progress bar. */
    @Composable
    private fun M3PlayerCard(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val pad = (minOf(w, h) * 0.09f).coerceIn(12.dp, 18.dp)
        val cookieSz = (h * 0.30f).coerceIn(40.dp, 54.dp)
        val playW = (w * 0.34f).coerceIn(76.dp, 124.dp)
        val barBitmap = renderLinearProgressBitmap(
            ((w - pad * 2).value * density).toInt().coerceIn(96, 480),
            (22 * density).toInt().coerceAtLeast(28),
            progressFraction(ui.info),
            ui.colors.accent.getColor(ui.context).toArgb(),
            ui.colors.onBackground.getColor(ui.context).toArgb()
        )
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(pad),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppIconBadge(ui, size = 34.dp)
                Spacer(GlanceModifier.width(8.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Label(ui.title, 15, ui.colors.onBackground, FontWeight.Bold)
                    Label(ui.subtitle, 11, ui.colors.onBackground, FontWeight.Normal)
                }
                MaterialShapeButton(
                    ui = ui,
                    size = 40.dp,
                    shapeName = "COOKIE_9",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = if (ui.info.isFavorite) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24,
                    description = ui.context.getString(R.string.cd_favorite),
                    action = PlayerActions.FAVORITE,
                    iconSize = 20.dp
                )
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.CenterVertically) {
                MaterialShapeButton(
                    ui = ui,
                    size = cookieSz,
                    shapeName = "COOKIE_9",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_previous_filled_24,
                    description = ui.context.getString(R.string.previous_track),
                    action = PlayerActions.PREVIOUS,
                    iconSize = 20.dp
                )
                Spacer(GlanceModifier.width(10.dp))
                ShapedButton(
                    modifier = GlanceModifier.width(playW).height(cookieSz),
                    shape = R.drawable.widget_bg_pill,
                    background = ui.colors.accent,
                    tint = ui.colors.onAccent,
                    icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                    description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                    action = PlayerActions.PLAY_PAUSE,
                    iconSize = 24.dp
                )
                Spacer(GlanceModifier.width(10.dp))
                MaterialShapeButton(
                    ui = ui,
                    size = cookieSz,
                    shapeName = "COOKIE_9",
                    background = ui.colors.container,
                    tint = ui.colors.onContainer,
                    icon = R.drawable.rounded_skip_next_filled_24,
                    description = ui.context.getString(R.string.next_track),
                    action = PlayerActions.NEXT,
                    iconSize = 20.dp
                )
            }
            Spacer(GlanceModifier.defaultWeight())
            Image(ImageProvider(barBitmap), null, GlanceModifier.fillMaxWidth().height(21.dp), ContentScale.FillBounds)
        }
    }

    /** New Dynamic 4x2+: Expressive Lyrics card with soft corner Cookie blobs, live lyrics, and shaped controls. */
    @Composable
    private fun LyricsBlobs(ui: Ui, w: Dp, h: Dp) {
        val density = ui.context.resources.displayMetrics.density
        val bw = (w.value * density).toInt().coerceIn(140, 560)
        val bh = (h.value * density).toInt().coerceIn(110, 420)
        val bgBmp = renderLyricsBlobsBgBitmap(
            widthPx = bw,
            heightPx = bh,
            bgColor = ui.colors.background.getColor(ui.context).toArgb(),
            blobColorA = ui.colors.accent.getColor(ui.context).toArgb(),
            blobColorB = ui.colors.container.getColor(ui.context).toArgb(),
            cornerRadiusPx = 28f * density
        )
        val pad = (minOf(w, h) * 0.09f).coerceIn(12.dp, 18.dp)
        val ctrlSz = (h * 0.22f).coerceIn(30.dp, 40.dp)

        Box(modifier = GlanceModifier.fillMaxSize().cornerRadius(28.dp)) {
            if (!ui.config.transparent) {
                Image(ImageProvider(bgBmp), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
            }
            Column(
                modifier = GlanceModifier.fillMaxSize().padding(pad),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AppIconBadge(ui, size = 32.dp)
                    Spacer(GlanceModifier.width(8.dp))
                    Label(ui.title, 12, ui.colors.onBackground, FontWeight.Medium)
                    Spacer(GlanceModifier.defaultWeight())
                    MaterialShapeButton(
                        ui = ui,
                        size = ctrlSz,
                        shapeName = "SQUIRCLE",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = R.drawable.rounded_skip_previous_filled_24,
                        description = ui.context.getString(R.string.previous_track),
                        action = PlayerActions.PREVIOUS,
                        iconSize = 16.dp
                    )
                    Spacer(GlanceModifier.width(4.dp))
                    MaterialShapeButton(
                        ui = ui,
                        size = ctrlSz,
                        shapeName = if (ui.info.isPlaying) "SQUIRCLE" else "COOKIE_9",
                        background = ui.colors.accent,
                        tint = ui.colors.onAccent,
                        icon = if (ui.info.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
                        description = ui.context.getString(if (ui.info.isPlaying) R.string.cd_pause else R.string.cd_play),
                        action = PlayerActions.PLAY_PAUSE,
                        iconSize = 18.dp
                    )
                    Spacer(GlanceModifier.width(4.dp))
                    MaterialShapeButton(
                        ui = ui,
                        size = ctrlSz,
                        shapeName = "SQUIRCLE",
                        background = ui.colors.container,
                        tint = ui.colors.onContainer,
                        icon = R.drawable.rounded_skip_next_filled_24,
                        description = ui.context.getString(R.string.next_track),
                        action = PlayerActions.NEXT,
                        iconSize = 16.dp
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                Label(
                    ui.lyric.ifEmpty { ui.title },
                    if (h >= 170.dp) 19 else 16,
                    ui.colors.onBackground,
                    FontWeight.Bold,
                    2
                )
                if (ui.info.nextLyricLine.isNotEmpty()) {
                    Spacer(GlanceModifier.height(2.dp))
                    Label(ui.info.nextLyricLine, 12, ui.colors.onBackground, FontWeight.Normal, 1)
                } else {
                    Label(ui.info.artistName, 12, ui.colors.onBackground, FontWeight.Normal, 1)
                }
                Spacer(GlanceModifier.defaultWeight())
            }
        }
    }

    @Composable
    private fun WidgetArt(ui: Ui, size: Dp) {
        if (ui.config.layout in studioArtStyles) {
            val px = (size.value * ui.context.resources.displayMetrics.density).toInt().coerceIn(64, 400)
            val accentArgb = ui.colors.accent.getColor(ui.context).toArgb()
            val progress = if (ui.info.totalDurationMs > 0L) {
                (ui.info.currentPositionMs.toFloat() / ui.info.totalDurationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val progressBucket = (progress * 50f).toInt()
            val rawArt = loadSquareWidgetArtwork(ui.context, ui.info, px)
            val bitmap = if (rawArt != null) {
                val artKey = when {
                    ui.info.albumArtBitmapData != null -> AlbumArtBitmapCache.getKey(ui.info.albumArtBitmapData)
                    ui.info.albumArtUri != null -> ui.info.albumArtUri
                    else -> "local_fallback"
                }
                val cacheKey = "style:${ui.config.layout}:$artKey:$accentArgb:$px:$progressBucket"
                AlbumArtBitmapCache.getBitmap(cacheKey) ?: studioStyleArt(
                    style = ui.config.layout,
                    art = rawArt,
                    accent = accentArgb,
                    px = px,
                    progress = progress
                ).also { AlbumArtBitmapCache.putBitmap(cacheKey, it) }
            } else {
                // Never cache the missing-art fallback so real artwork appears as soon as it's ready
                studioStyleArt(
                    style = ui.config.layout,
                    art = null,
                    accent = accentArgb,
                    px = px,
                    progress = progress
                )
            }
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = ui.context.getString(R.string.widget_album_art),
                modifier = GlanceModifier.size(size)
            )
        } else {
            Art(ui, size)
        }
    }

    @Composable
    private fun Tiny(ui: Ui, w: Dp, h: Dp) {
        if (ui.config.layout == "GIANT_PLAY") {
            Box(modifier = GlanceModifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                PlayButton(ui, GlanceModifier.fillMaxSize(), 40.dp)
            }
            return
        }
        val art = (minOf(w, h) - 12.dp).coerceAtLeast(48.dp)
        Box(modifier = GlanceModifier.size(art), contentAlignment = Alignment.BottomEnd) {
            WidgetArt(ui, art)
            PlayButton(ui, GlanceModifier.size(if (art >= 100.dp) 48.dp else 36.dp), 24.dp)
        }
    }

    @Composable
    private fun Bar(ui: Ui, w: Dp, h: Dp) {
        val art = minOf(h - 12.dp, 72.dp).coerceAtLeast(36.dp)
        val button = minOf(h - 12.dp, 56.dp).coerceAtLeast(36.dp)
        Row(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetArt(ui, art)
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                when (ui.config.layout) {
                    "LYRICS" -> {
                        Label(ui.lyric.ifEmpty { ui.title }, 14, ui.colors.onBackground, FontWeight.Bold)
                        if (h >= 56.dp) Label(ui.title, 11, ui.colors.onBackground, FontWeight.Medium)
                    }
                    "BIG_TYPE" -> {
                        Label(ui.title, 17, ui.colors.onBackground, FontWeight.Bold)
                    }
                    else -> {
                        Label(ui.title, 14, ui.colors.onBackground, FontWeight.Bold)
                        if (h >= 56.dp) Label(ui.subtitle, 12, ui.colors.onBackground, FontWeight.Medium)
                    }
                }
            }
            val playMod = if (ui.config.layout == "GIANT_PLAY") GlanceModifier.width(82.dp).height(button) else GlanceModifier.size(button)
            PlayButton(ui, playMod, 24.dp)
            if (w >= 270.dp && ui.config.layout != "GIANT_PLAY") {
                Spacer(GlanceModifier.width(4.dp))
                NextButton(ui, GlanceModifier.width(44.dp).height(button))
            }
        }
    }

    @Composable
    private fun Tower(ui: Ui, w: Dp, h: Dp) {
        when (ui.config.layout) {
            "GIANT_PLAY" -> {
                Column(modifier = GlanceModifier.fillMaxSize().padding(12.dp)) {
                    Label(ui.title, 16, ui.colors.onBackground, FontWeight.Bold)
                    Label(ui.subtitle, 12, ui.colors.onBackground, FontWeight.Medium)
                    Spacer(GlanceModifier.height(8.dp))
                    PlayButton(ui, GlanceModifier.fillMaxWidth().defaultWeight(), 48.dp)
                }
            }
            "LYRICS" -> {
                Column(modifier = GlanceModifier.fillMaxSize().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Art(ui, 36.dp)
                        Spacer(GlanceModifier.width(8.dp))
                        Label(ui.title, 13, ui.colors.onBackground, FontWeight.Bold)
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    Label(ui.lyric.ifEmpty { ui.subtitle }, 18, ui.colors.onBackground, FontWeight.Bold, 3)
                    Spacer(GlanceModifier.defaultWeight())
                    PlayButton(ui, GlanceModifier.fillMaxWidth().height(48.dp), 26.dp)
                }
            }
            "BIG_TYPE" -> {
                Column(modifier = GlanceModifier.fillMaxSize().padding(12.dp)) {
                    Art(ui, 40.dp)
                    Spacer(GlanceModifier.defaultWeight())
                    Label(ui.title, 24, ui.colors.onBackground, FontWeight.Bold, 2)
                    Label(ui.subtitle, 12, ui.colors.onBackground, FontWeight.Medium)
                    Spacer(GlanceModifier.defaultWeight())
                    PlayButton(ui, GlanceModifier.fillMaxWidth().height(48.dp), 26.dp)
                }
            }
            else -> {
                val art = minOf(w - 24.dp, h - 132.dp).coerceAtLeast(48.dp)
                Column(
                    modifier = GlanceModifier.fillMaxSize().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    WidgetArt(ui, art)
                    Spacer(GlanceModifier.defaultWeight())
                    Label(ui.title, 15, ui.colors.onBackground, FontWeight.Bold)
                    Label(ui.subtitle, 12, ui.colors.onBackground, FontWeight.Medium, if (h >= 260.dp) 3 else 1)
                    Spacer(GlanceModifier.defaultWeight())
                    PlayButton(ui, GlanceModifier.fillMaxWidth().height(52.dp), 28.dp)
                }
            }
        }
    }

    @Composable
    private fun Compact(ui: Ui, w: Dp, h: Dp) {
        when (ui.config.layout) {
            "GIANT_PLAY" -> {
                Row(
                    modifier = GlanceModifier.fillMaxSize().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Label(ui.title, 18, ui.colors.onBackground, FontWeight.Bold, 2)
                        Label(ui.subtitle, 12, ui.colors.onBackground, FontWeight.Medium)
                    }
                    Spacer(GlanceModifier.width(12.dp))
                    PlayButton(ui, GlanceModifier.width((w * 0.42f).coerceAtLeast(96.dp)).fillMaxHeight(), 44.dp)
                }
            }
            "LYRICS" -> {
                Column(modifier = GlanceModifier.fillMaxSize().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Art(ui, 34.dp)
                        Spacer(GlanceModifier.width(8.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Label(ui.title, 13, ui.colors.onBackground, FontWeight.Bold)
                            Label(ui.info.artistName, 11, ui.colors.onBackground, FontWeight.Medium)
                        }
                        PlayButton(ui, GlanceModifier.size(40.dp), 22.dp)
                        Spacer(GlanceModifier.width(4.dp))
                        NextButton(ui, GlanceModifier.size(40.dp))
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    Label(ui.lyric.ifEmpty { "♪ ${ui.title}" }, 18, ui.colors.onBackground, FontWeight.Bold, 2)
                }
            }
            "BIG_TYPE" -> {
                Row(
                    modifier = GlanceModifier.fillMaxSize().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Label(ui.title, 26, ui.colors.onBackground, FontWeight.Bold, 2)
                        Label(ui.subtitle, 13, ui.colors.onBackground, FontWeight.Medium)
                    }
                    Spacer(GlanceModifier.width(10.dp))
                    PlayButton(ui, GlanceModifier.size(56.dp), 28.dp)
                    Spacer(GlanceModifier.width(6.dp))
                    NextButton(ui, GlanceModifier.width(44.dp).height(56.dp))
                }
            }
            else -> {
                val art = minOf(h - 24.dp, w * 0.4f).coerceAtLeast(48.dp)
                Row(
                    modifier = GlanceModifier.fillMaxSize().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetArt(ui, art)
                    Spacer(GlanceModifier.width(12.dp))
                    Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                        Label(ui.title, 17, ui.colors.onBackground, FontWeight.Bold)
                        Label(ui.subtitle, 13, ui.colors.onBackground, FontWeight.Medium, if (h >= 160.dp) 2 else 1)
                        Spacer(GlanceModifier.defaultWeight())
                        Row(modifier = GlanceModifier.fillMaxWidth().height(if (h >= 160.dp) 60.dp else 46.dp)) {
                            PlayButton(ui, GlanceModifier.defaultWeight().fillMaxHeight(), 30.dp)
                            Spacer(GlanceModifier.width(6.dp))
                            NextButton(ui, GlanceModifier.width(52.dp).fillMaxHeight())
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Wide(ui: Ui, w: Dp, h: Dp) {
        val art = minOf(h - 32.dp, w * 0.42f)
        Row(
            modifier = GlanceModifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Art(ui, art)
            Spacer(GlanceModifier.width(16.dp))
            Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                Label(ui.title, 22, ui.colors.onBackground, FontWeight.Bold)
                Label(ui.info.artistName, 14, ui.colors.onBackground, FontWeight.Medium)
                Spacer(GlanceModifier.defaultWeight())
                if (ui.lyric.isNotEmpty()) {
                    Label(ui.lyric, 18, ui.colors.onBackground, FontWeight.Bold, 2)
                    Spacer(GlanceModifier.defaultWeight())
                }
                Controls(ui, 56.dp)
            }
        }
    }

    @Composable
    private fun Hero(ui: Ui, w: Dp, h: Dp) {
        val art = minOf(h - 198.dp, w - 124.dp)
        Column(modifier = GlanceModifier.fillMaxSize().padding(20.dp)) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Art(ui, art)
                Spacer(GlanceModifier.defaultWeight())
                FavoriteButton(ui, GlanceModifier.size(64.dp))
            }
            Spacer(GlanceModifier.defaultWeight())
            Label(ui.title, 28, ui.colors.onBackground, FontWeight.Bold)
            Label(ui.subtitle, 16, ui.colors.onBackground, FontWeight.Medium)
            Spacer(GlanceModifier.defaultWeight())
            Controls(ui, 76.dp)
        }
    }

    @Composable
    private fun LyricsFocus(ui: Ui, h: Dp) {
        Column(modifier = GlanceModifier.fillMaxSize().padding(18.dp)) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Art(ui, 48.dp)
                Spacer(GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Label(ui.title, 15, ui.colors.onBackground, FontWeight.Bold)
                    Label(ui.info.artistName, 12, ui.colors.onBackground, FontWeight.Medium)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Label(
                ui.lyric.ifEmpty { "♪" },
                if (h >= 270.dp) 26 else 20,
                ui.colors.onBackground,
                FontWeight.Bold,
                if (h >= 270.dp) 3 else 2
            )
            if (h >= 250.dp && ui.config.showLyrics) {
                Label(ui.info.nextLyricLine, 15, ui.colors.onBackground, FontWeight.Normal, 2)
            }
            Spacer(GlanceModifier.defaultWeight())
            Controls(ui, if (h >= 270.dp) 64.dp else 48.dp)
        }
    }

    @Composable
    private fun BigType(ui: Ui, h: Dp) {
        Column(modifier = GlanceModifier.fillMaxSize().padding(20.dp)) {
            if (h >= 250.dp) {
                Art(ui, 56.dp)
            }
            Spacer(GlanceModifier.defaultWeight())
            Label(ui.title, if (h >= 270.dp) 44 else 30, ui.colors.onBackground, FontWeight.Bold, 2)
            Label(ui.subtitle, 15, ui.colors.onBackground, FontWeight.Medium)
            Spacer(GlanceModifier.defaultWeight())
            Controls(ui, if (h >= 270.dp) 60.dp else 48.dp)
        }
    }

    @Composable
    private fun ArtStyle(ui: Ui, w: Dp, h: Dp) {
        val size = minOf(w - 32.dp, h - 150.dp).coerceAtLeast(48.dp)
        Column(modifier = GlanceModifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            WidgetArt(ui, size)
            Spacer(GlanceModifier.defaultWeight())
            Label(ui.title, 17, ui.colors.onBackground, FontWeight.Bold)
            Label(ui.subtitle, 12, ui.colors.onBackground, FontWeight.Medium)
            Spacer(GlanceModifier.defaultWeight())
            Controls(ui, 52.dp)
        }
    }

    @Composable
    private fun GiantPlay(ui: Ui) {
        Column(modifier = GlanceModifier.fillMaxSize().padding(16.dp)) {
            Label(ui.title, 20, ui.colors.onBackground, FontWeight.Bold)
            Label(ui.subtitle, 13, ui.colors.onBackground, FontWeight.Medium)
            Spacer(GlanceModifier.height(10.dp))
            PlayButton(ui, GlanceModifier.fillMaxWidth().defaultWeight(), 72.dp)
        }
    }

    @Composable
    private fun Spotlight(ui: Ui, w: Dp, h: Dp) {
        Column(modifier = GlanceModifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Art(ui, minOf(w - 48.dp, h - 150.dp).coerceAtLeast(48.dp))
            Spacer(GlanceModifier.defaultWeight())
            Label(ui.title, 18, ui.colors.onBackground, FontWeight.Bold)
            Spacer(GlanceModifier.defaultWeight())
            Controls(ui, 56.dp)
        }
    }

    @Composable
    private fun Label(text: String, size: Int, color: ColorProvider, weight: FontWeight, lines: Int = 1) {
        Text(
            text = text,
            style = TextStyle(fontSize = size.sp, fontWeight = weight, color = color),
            maxLines = lines
        )
    }

    @Composable
    private fun Controls(ui: Ui, height: Dp) {
        Row(modifier = GlanceModifier.fillMaxWidth().height(height)) {
            ShapedButton(
                modifier = GlanceModifier.width(60.dp).fillMaxHeight(),
                shape = R.drawable.widget_expr_prev,
                background = ui.colors.container,
                tint = ui.colors.onContainer,
                icon = R.drawable.rounded_skip_previous_filled_24,
                description = ui.context.getString(R.string.previous_track),
                action = PlayerActions.PREVIOUS,
                iconSize = 28.dp
            )
            Spacer(GlanceModifier.width(6.dp))
            PlayButton(ui, GlanceModifier.defaultWeight().fillMaxHeight(), 36.dp)
            Spacer(GlanceModifier.width(6.dp))
            NextButton(ui, GlanceModifier.width(60.dp).fillMaxHeight())
        }
    }

    @Composable
    private fun NextButton(ui: Ui, modifier: GlanceModifier) {
        ShapedButton(
            modifier = modifier,
            shape = R.drawable.widget_expr_next,
            background = ui.colors.container,
            tint = ui.colors.onContainer,
            icon = R.drawable.rounded_skip_next_filled_24,
            description = ui.context.getString(R.string.next_track),
            action = PlayerActions.NEXT,
            iconSize = 26.dp
        )
    }

    @Composable
    private fun FavoriteButton(ui: Ui, modifier: GlanceModifier) {
        val density = ui.context.resources.displayMetrics.density
        val cookieBg = renderScallopButtonBitmap((64 * density).toInt().coerceIn(64, 192), "COOKIE_9", ui.colors.container.getColor(ui.context).toArgb())
        Box(
            modifier = modifier.clickable(
                actionRunCallback<PlayerControlActionCallback>(actionParametersOf(PlayerActions.key to PlayerActions.FAVORITE))
            ),
            contentAlignment = Alignment.Center
        ) {
            Image(ImageProvider(cookieBg), null, GlanceModifier.fillMaxSize())
            Image(
                provider = ImageProvider(if (ui.info.isFavorite) R.drawable.round_favorite_24 else R.drawable.rounded_favorite_24),
                contentDescription = ui.context.getString(R.string.cd_favorite),
                modifier = GlanceModifier.size(30.dp),
                colorFilter = ColorFilter.tint(ui.colors.onContainer)
            )
        }
    }

    @Composable
    private fun PlayButton(ui: Ui, modifier: GlanceModifier, iconSize: Dp) {
        val playing = ui.info.isPlaying
        ShapedButton(
            modifier = modifier,
            shape = if (playing) R.drawable.widget_expr_play_playing else R.drawable.widget_expr_play_paused,
            background = ui.colors.accent,
            tint = ui.colors.onAccent,
            icon = if (playing) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24,
            description = ui.context.getString(if (playing) R.string.cd_pause else R.string.cd_play),
            action = PlayerActions.PLAY_PAUSE,
            iconSize = iconSize
        )
    }

    @Composable
    private fun Shape(@DrawableRes shape: Int, color: ColorProvider) {
        Image(
            provider = ImageProvider(shape),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
            colorFilter = ColorFilter.tint(color)
        )
    }

    @Composable
    private fun ShapedButton(
        modifier: GlanceModifier,
        @DrawableRes shape: Int,
        background: ColorProvider,
        tint: ColorProvider,
        @DrawableRes icon: Int,
        description: String,
        action: String,
        iconSize: Dp
    ) {
        Box(
            modifier = modifier.clickable(
                actionRunCallback<PlayerControlActionCallback>(
                    actionParametersOf(PlayerActions.key to action)
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Shape(shape, background)
            Image(
                provider = ImageProvider(icon),
                contentDescription = description,
                modifier = GlanceModifier.size(iconSize),
                colorFilter = ColorFilter.tint(tint)
            )
        }
    }

    @Composable
    private fun Art(ui: Ui, size: Dp) {
        val px = (size.value * ui.context.resources.displayMetrics.density).toInt().coerceIn(64, 480)
        val art = shapedArtwork(ui.context, ui.info, ui.config.shape, px)
        Box(modifier = GlanceModifier.size(size), contentAlignment = Alignment.Center) {
            if (art != null) {
                Image(
                    provider = ImageProvider(art),
                    contentDescription = ui.context.getString(R.string.widget_album_art),
                    modifier = GlanceModifier.fillMaxSize()
                )
            } else {
                Image(
                    provider = ImageProvider(shapeMask(ui.config.shape, px)),
                    contentDescription = ui.context.getString(R.string.widget_album_art_placeholder),
                    modifier = GlanceModifier.fillMaxSize(),
                    colorFilter = ColorFilter.tint(ui.colors.container)
                )
                Image(
                    provider = ImageProvider(R.drawable.ic_launcher_monochrome),
                    contentDescription = null,
                    modifier = GlanceModifier.size(size * 0.72f),
                    colorFilter = ColorFilter.tint(ui.colors.onContainer)
                )
            }
        }
    }
}

private fun shapeMask(shape: String, px: Int): Bitmap {
    val output = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    Canvas(output).drawPath(studioArtPath(shape, px), paint)
    return output
}

private fun decodeLatestPersistedWidgetArt(context: Context, px: Int): Bitmap? {
    val latestFile = context.filesDir.listFiles { f ->
        f.name.startsWith("widget_art_") && f.name.endsWith(".jpg") && f.length() > 0L
    }?.maxByOrNull { it.lastModified() } ?: return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(latestFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= px) sample *= 2
        BitmapFactory.decodeFile(
            latestFile.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }.getOrNull()
}

private fun loadSquareWidgetArtwork(context: Context, info: PlayerInfo, px: Int): Bitmap? {
    val data = info.albumArtBitmapData
    val source = runCatching {
        if (data != null && data.isNotEmpty()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            var sample = 1
            while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= px) sample *= 2
            BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
        } else {
            info.albumArtUri?.let { decodeWidgetAlbumArtBitmap(context, it, px, px) }
                ?: if (info.songTitle.isNotEmpty()) decodeLatestPersistedWidgetArt(context, px) else null
        }
    }.getOrNull() ?: return null
    return centerCropAndRoundBitmap(source, px, px, 0f)
}

private fun shapedArtwork(context: Context, info: PlayerInfo, shape: String, px: Int): Bitmap? {
    val data = info.albumArtBitmapData
    val key = when {
        data != null -> "$shape:${AlbumArtBitmapCache.getKey(data)}_$px"
        info.albumArtUri != null -> "$shape:${info.albumArtUri}_$px"
        else -> null
    }
    if (key != null) {
        AlbumArtBitmapCache.getBitmap(key)?.let { return it }
    }

    val square = loadSquareWidgetArtwork(context, info, px) ?: return null
    val output = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    Canvas(output).drawPath(studioArtPath(shape, px), paint)
    if (key != null) {
        AlbumArtBitmapCache.putBitmap(key, output)
    }
    return output
}

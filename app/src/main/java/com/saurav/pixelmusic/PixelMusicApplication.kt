package com.saurav.pixelmusic

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Build
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.ExistingWorkPolicy
import com.saurav.pixelmusic.data.preferences.UserPreferencesRepository
import com.saurav.pixelmusic.data.repository.ArtistImageRepository
import com.saurav.pixelmusic.presentation.viewmodel.LibraryStateHolder
import com.saurav.pixelmusic.presentation.viewmodel.ThemeStateHolder
import com.saurav.pixelmusic.utils.AlbumArtCacheManager
import com.saurav.pixelmusic.utils.AlbumArtUtils
import com.saurav.pixelmusic.utils.CrashHandler
import com.saurav.pixelmusic.utils.AppLocaleManager
import com.saurav.pixelmusic.utils.PixelLogger
import com.saurav.pixelmusic.utils.PixelHttpLoggingInterceptor
import com.saurav.pixelmusic.utils.MediaItemBuilder
import com.saurav.pixelmusic.utils.MediaMetadataRetrieverPool
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import com.saurav.pixelmusic.edition.EditionHooks
import com.saurav.pixelmusic.utils.UpdateWorker




@HiltAndroidApp
class PixelMusicApplication : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var imageLoader: dagger.Lazy<ImageLoader>

    @Inject
    lateinit var localArtworkCoilFetcherFactory: dagger.Lazy<com.saurav.pixelmusic.data.image.LocalArtworkCoilFetcher.Factory>

    @Inject
    lateinit var themeStateHolder: dagger.Lazy<ThemeStateHolder>

    @Inject
    lateinit var artistImageRepository: dagger.Lazy<ArtistImageRepository>

    @Inject
    lateinit var libraryStateHolder: dagger.Lazy<LibraryStateHolder>

    @Inject
    lateinit var userPreferencesRepository: dagger.Lazy<UserPreferencesRepository>

    @Inject
    lateinit var editionHooks: dagger.Lazy<EditionHooks>

    @Inject
    lateinit var thumbnailPrefetcher: dagger.Lazy<com.saurav.pixelmusic.data.image.ThumbnailPrefetcher>

    @Inject
    lateinit var autoBackupManager: dagger.Lazy<com.saurav.pixelmusic.data.backup.AutoBackupManager>

    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // AÑADE EL COMPANION OBJECT
    companion object {
        const val NOTIFICATION_CHANNEL_ID = "pixelmusic_music_channel"
    }

    private val appLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            libraryStateHolder.get().restoreAfterTrimIfNeeded()
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(base))
    }

override fun onCreate() {
    super.onCreate()

    // Unconditional — prints even if PixelLogger.init somehow fails.
    android.util.Log.e("PM-BOOT", "Application.onCreate entered")

    // 1. Init the logger sink FIRST (before anything else may log)
    PixelLogger.init(this)
    com.saurav.pixelmusic.data.remote.lyrics_providers.spotify.SpotifySecrets.init(this)
    startupScope.launch {
        runCatching { com.saurav.pixelmusic.utils.InAppUpdater.init(this@PixelMusicApplication) }
    }

    // Install app-scoped Compose MotionDurationScale before any Activity creates a Recomposer
    com.saurav.pixelmusic.utils.AppAnimationManager.install(this)

    // Keep PixelMusic's "Remove animations" preference synced to AppAnimationManager
    startupScope.launch {
        try {
            userPreferencesRepository.get().removeAnimationsEnabledFlow.collect { enabled ->
                com.saurav.pixelmusic.utils.AppAnimationManager.setAppRemoveAnimations(enabled)
            }
        } catch (t: Throwable) {
            android.util.Log.e("PM-BOOT", "removeAnimations collector crashed", t)
        }
    }

    // Auto-enable Remove animations on low-end / older devices if user hasn't overridden it
    startupScope.launch {
        com.saurav.pixelmusic.utils.AppAnimationManager.evaluateInitialAutoEnable(
            context = this@PixelMusicApplication,
            userPreferencesRepository = userPreferencesRepository.get()
        )
    }

// 2. Observe the verbose-logging toggle and drive PixelLogger
startupScope.launch {
    try {
        userPreferencesRepository.get().verboseLoggingEnabledFlow.collect { enabled ->
            PixelLogger.setEnabled(enabled)
        }
    } catch (t: Throwable) {
        android.util.Log.e("PM-BOOT", "verboseLogging collector crashed", t)
    }
}

// 3. Keep live DNS-over-HTTPS and Proxy settings synced across all OkHttp clients
startupScope.launch {
    try {
        userPreferencesRepository.get().networkProxySettingsFlow.collect { proxySettings ->
            com.saurav.pixelmusic.data.network.NetworkProxyConfig.settings = proxySettings
        }
    } catch (t: Throwable) {
        android.util.Log.e("PM-BOOT", "networkProxySettings collector crashed", t)
    }
}

    MediaItemBuilder.initialize(this)

    // Defer Live Wallpaper init & PackageManager IPC until well after the launch splash settles.
    startupScope.launch {
        com.saurav.pixelmusic.presentation.screens.LaunchGate.awaitIntro()
        kotlinx.coroutines.delay(4_000L)
        runCatching {
            com.saurav.pixelmusic.data.service.wallpaper.MusicLiveWallpaperStateHolder.initialize(this@PixelMusicApplication)
        }
        runCatching {
            packageManager.setComponentEnabledSetting(
                android.content.ComponentName(
                    this@PixelMusicApplication,
                    com.saurav.pixelmusic.data.service.wallpaper.MusicLiveWallpaperService::class.java
                ),
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                } else {
                    android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                },
                android.content.pm.PackageManager.DONT_KILL_APP
            )
        }
    }

    val smartImageEntryPoint = dagger.hilt.android.EntryPointAccessors.fromApplication(
        this,
        com.saurav.pixelmusic.presentation.components.SmartImageEntryPoint::class.java
    )
    smartImageEntryPoint.connectivityStateHolder().initialize()
    com.saurav.pixelmusic.presentation.components.SmartImageCache.initialize(
        smartImageEntryPoint.connectivityStateHolder(),
        smartImageEntryPoint.userPreferencesRepository()
    )

        val hooks = editionHooks.get()
        com.saurav.pixelmusic.edition.EditionHooksRegistry.instance = hooks
        hooks.onAppCreate(this, startupScope, userPreferencesRepository.get())

        // Defer automatic persistent backup observer until well after the launch splash settles
        startupScope.launch {
            com.saurav.pixelmusic.presentation.screens.LaunchGate.awaitIntro()
            kotlinx.coroutines.delay(7_000L)
            runCatching { autoBackupManager.get().startObserving(startupScope) }
        }

        // Benchmark variant intentionally restarts/kills app process during tests.
        // Avoid persisting those events as user-facing crash reports.
        if (BuildConfig.BUILD_TYPE != "benchmark") {
            CrashHandler.install(this)
        }

        Timber.uprootAll()
        Timber.plant(ReleaseTree())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "PixelMusic Music Playback",
                NotificationManager.IMPORTANCE_LOW
            )
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(appLifecycleObserver)

        // Prewarm top local library rows well after launch splash so startup frames stay stutter-free
        startupScope.launch {
            com.saurav.pixelmusic.presentation.screens.LaunchGate.awaitIntro()
            kotlinx.coroutines.delay(16_000L)
            runCatching {
                val songs = libraryStateHolder.get().allSongs.first { it.isNotEmpty() }
                thumbnailPrefetcher.get().prefetchUrls(
                    songs.take(10).map { it.albumArtUriString },
                    maxCount = 8,
                    bucket = com.saurav.pixelmusic.utils.ThumbnailUrlUtils.ArtworkBucket.LIST_COMPACT
                )
            }
        }

        // DNS pre-warming (API + streaming + artwork CDNs)
        startupScope.launch {
            listOf(
                "music.youtube.com",
                "googlevideo.com",
                "lh3.googleusercontent.com",
                "yt3.googleusercontent.com",
                "i.ytimg.com"
            ).forEach { host ->
                runCatching { java.net.InetAddress.getAllByName(host) }
            }
        }

        // Preload CJK + emoji system fallback fonts off the main thread so first scroll never stalls ~6ms
        startupScope.launch(Dispatchers.Default) {
            runCatching { android.graphics.Paint().measureText("あ漢한😀") }
        }

        startupScope.launch {
            com.saurav.pixelmusic.presentation.screens.LaunchGate.awaitIntro()
            kotlinx.coroutines.delay(9_000L)
            AlbumArtUtils.migrateLegacyCacheLocation(this@PixelMusicApplication)
            val savedLimit = runCatching {
                userPreferencesRepository.get().albumArtCacheLimitMbFlow.first()
            }.getOrNull()
            if (savedLimit != null) {
                AlbumArtCacheManager.configuredCacheLimitMb = savedLimit.toLong()
            }
        }

        // Schedule the daily update checker well after launch splash to avoid WorkManager SQLite init during startup
        startupScope.launch {
            com.saurav.pixelmusic.presentation.screens.LaunchGate.awaitIntro()
            kotlinx.coroutines.delay(14_000L)
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val updateRequest = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
                    .setConstraints(constraints)
                    .build()

                WorkManager.getInstance(this@PixelMusicApplication).enqueueUniquePeriodicWork(
                    "PixelMusicUpdateCheck",
                    ExistingPeriodicWorkPolicy.KEEP,
                    updateRequest
                )
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return imageLoader.get()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        trimUiMemory(level)
    }

    /**
     * Central UI-only memory cleanup invoked when the app UI hides or system memory is low.
     * Clears blur caches, glass backdrops, image memory cache, and idle UI buffers without
     * ever touching audio playback or DSP output.
     */
    @Suppress("DEPRECATION")
    private fun trimUiMemory(level: Int) {
        val isUiHidden = level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        val isCritical = level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
            (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL && level < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        val isMemoryPressure = isCritical ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
            (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && level < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)

        val memCache = imageLoader.get().memoryCache
        val beforeKb = (memCache?.size ?: 0) / 1024
        val cacheAction = when {
            isCritical -> {
                // Real LMKD pressure: clear image RAM cache to protect audio playback.
                memCache?.clear()
                "CLEAR"
            }
            isMemoryPressure -> {
                // Trim only half so the active screen's thumbnails stay warm when returning from background.
                memCache?.trimToSize(memCache.size / 2L)
                "TRIM_HALF"
            }
            isUiHidden -> {
                // Brief background switch: preserve Coil's RAM cache for instant 0ms resume.
                "KEEP"
            }
            else -> "NONE"
        }
        val afterKb = (memCache?.size ?: 0) / 1024
        android.util.Log.i(
            com.saurav.pixelmusic.data.image.ArtworkSingleFlightInterceptor.LOG_TAG,
            "CACHE_TRIM | level=$level action=$cacheAction memKb=$beforeKb->$afterKb"
        )

        if (isMemoryPressure) {
            themeStateHolder.get().trimMemory(level)
        }

        if (isUiHidden || isMemoryPressure) {
            // Transient blur layers can always be rebuilt cheaply on resume.
            com.saurav.pixelmusic.ui.blur.GlassBackdropRegistry.discardAll()
            com.saurav.pixelmusic.ui.blur.BlurEffectCache.clear()
        }

        if (isMemoryPressure) {
            artistImageRepository.get().clearCache()
            MediaMetadataRetrieverPool.clear()
        }

        libraryStateHolder.get().trimMemory(level)
    }

    // 3. Sobrescribe el método para proveer la configuración de WorkManager
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

}

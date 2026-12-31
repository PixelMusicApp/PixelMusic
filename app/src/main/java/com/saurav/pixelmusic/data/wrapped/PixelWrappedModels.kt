package com.saurav.pixelmusic.data.wrapped

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class WrappedCadence(val storageKey: String, val label: String) {
    YEARLY("YEARLY", "Yearly"),
    MONTHLY("MONTHLY", "Monthly");

    companion object {
        fun fromStorage(value: String?): WrappedCadence =
            entries.firstOrNull { it.storageKey.equals(value, ignoreCase = true) } ?: YEARLY
    }
}

enum class WrappedColorSource(val storageKey: String, val label: String) {
    APP_THEME("APP_THEME", "App theme"),
    TOP_SONG_ARTWORK("TOP_SONG_ARTWORK", "Top song artwork");

    companion object {
        fun fromStorage(value: String?): WrappedColorSource =
            entries.firstOrNull { it.storageKey.equals(value, ignoreCase = true) } ?: APP_THEME
    }
}

enum class WrappedHomeCardMode(val storageKey: String, val label: String) {
    OFF("OFF", "Off"),
    WHEN_READY("WHEN_READY", "When ready"),
    ALWAYS("ALWAYS", "Always");

    companion object {
        fun fromStorage(value: String?): WrappedHomeCardMode =
            entries.firstOrNull { it.storageKey.equals(value, ignoreCase = true) } ?: ALWAYS
    }
}

enum class WrappedStatsCardMode(val storageKey: String, val label: String) {
    WHEN_READY("WHEN_READY", "When ready"),
    ALWAYS("ALWAYS", "Always");

    companion object {
        fun fromStorage(value: String?): WrappedStatsCardMode =
            entries.firstOrNull { it.storageKey.equals(value, ignoreCase = true) } ?: ALWAYS
    }
}

enum class WrappedStoryKind(
    val key: String,
    val title: String,
    val isCore: Boolean = false
) {
    INTRO("intro", "Intro", isCore = true),
    MINUTES("minutes", "Minutes listened"),
    TOP_SONG("top_song", "Top song"),
    TOP_SONGS("top_songs", "Top songs"),
    TOP_ARTISTS("top_artists", "Top artists"),
    TOP_ALBUMS("top_albums", "Top albums"),
    GENRES("genres", "Genres"),
    CLOCK("clock", "Listening clock"),
    HABITS("habits", "Habits"),
    DISCOVERY("discovery", "Discovery"),
    OBSESSION("obsession", "Obsession"),
    PERSONALITY("personality", "Personality"),
    SUMMARY("summary", "Summary", isCore = true);

    companion object {
        val toggleable: List<WrappedStoryKind> = entries.filter { !it.isCore }
    }
}

enum class WrappedPersonality(
    val title: String,
    val tagline: String,
    val description: String
) {
    LOYALIST(
        title = "The Loyalist",
        tagline = "Devoted to the classics",
        description = "When you find an artist or album you love, you stick with it and know every note by heart."
    ),
    EXPLORER(
        title = "The Explorer",
        tagline = "Always chasing new sound",
        description = "You constantly branch out to fresh tracks and artists, keeping your queue full of discoveries."
    ),
    ON_REPEAT(
        title = "On Repeat",
        tagline = "Looping the favorites",
        description = "When a song hits just right, once is never enough—you run it back again and again."
    ),
    NIGHT_OWL(
        title = "Night Owl",
        tagline = "Peak vibes after dark",
        description = "Most of your listening happens late at night when the world slows down and music takes over."
    ),
    EARLY_BIRD(
        title = "Early Bird",
        tagline = "Soundtracking sunrise",
        description = "You kick off the day with music, building momentum long before noon."
    ),
    MARATHONER(
        title = "The Marathoner",
        tagline = "Built for long sessions",
        description = "You don't just dip in for a track—you settle into deep, uninterrupted listening runs."
    ),
    ECLECTIC(
        title = "The Eclectic",
        tagline = "Genre hopper",
        description = "Your taste refuses to stay in one box, spanning moods, eras, and styles effortlessly."
    ),
    DAILY_RITUAL(
        title = "Daily Ritual",
        tagline = "Consistency is your superpower",
        description = "Music is woven into your everyday routine—you show up day after day."
    ),
    ALL_ROUNDER(
        title = "The All-Rounder",
        tagline = "Balanced in every way",
        description = "A smooth blend of comfort favorites, fresh discoveries, and well-paced sessions."
    )
}

data class WrappedPeriod(
    val id: String,
    val label: String,
    val shortLabel: String,
    val cadence: WrappedCadence,
    val year: Int,
    val month: Int? = null,
    val isInProgress: Boolean = false
) {
    val isBaking: Boolean
        get() = isInProgress

    fun unlockDateLabel(): String = when (cadence) {
        WrappedCadence.MONTHLY -> {
            val nextMonth = YearMonth.of(year, (month ?: 1).coerceIn(1, 12)).plusMonths(1)
            val shortMonth = nextMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
            "Ready $shortMonth 1"
        }
        WrappedCadence.YEARLY -> "Ready Jan 1, ${year + 1}"
    }

    fun daysUntilUnlock(today: LocalDate = LocalDate.now()): Int {
        val unlockDate = when (cadence) {
            WrappedCadence.MONTHLY -> YearMonth.of(year, (month ?: 1).coerceIn(1, 12)).plusMonths(1).atDay(1)
            WrappedCadence.YEARLY -> LocalDate.of(year + 1, 1, 1)
        }
        return ChronoUnit.DAYS.between(today, unlockDate).toInt().coerceAtLeast(1)
    }

    fun bakingProgress(today: LocalDate = LocalDate.now()): Float = when (cadence) {
        WrappedCadence.MONTHLY -> {
            val targetYm = YearMonth.of(year, (month ?: 1).coerceIn(1, 12))
            val currentYm = YearMonth.from(today)
            when {
                currentYm.isBefore(targetYm) -> 0.04f
                currentYm.isAfter(targetYm) -> 1f
                else -> (today.dayOfMonth.toFloat() / today.lengthOfMonth().toFloat()).coerceIn(0.05f, 0.98f)
            }
        }
        WrappedCadence.YEARLY -> {
            when {
                today.year < year -> 0.04f
                today.year > year -> 1f
                else -> (today.dayOfYear.toFloat() / today.lengthOfYear().toFloat()).coerceIn(0.05f, 0.98f)
            }
        }
    }
    companion object {
        fun yearly(year: Int, currentYear: Int = LocalDate.now().year): WrappedPeriod = WrappedPeriod(
            id = year.toString(),
            label = year.toString(),
            shortLabel = year.toString(),
            cadence = WrappedCadence.YEARLY,
            year = year,
            month = null,
            isInProgress = year == currentYear
        )

        fun monthly(yearMonth: YearMonth, currentMonth: YearMonth = YearMonth.now()): WrappedPeriod {
            val monthName = yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
            val shortName = yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
            return WrappedPeriod(
                id = String.format(Locale.US, "%04d-%02d", yearMonth.year, yearMonth.monthValue),
                label = "$monthName ${yearMonth.year}",
                shortLabel = "$shortName ${yearMonth.year}",
                cadence = WrappedCadence.MONTHLY,
                year = yearMonth.year,
                month = yearMonth.monthValue,
                isInProgress = yearMonth == currentMonth
            )
        }

        fun parseOrDefault(periodId: String?, fallbackYear: Int = LocalDate.now().year): WrappedPeriod {
            val clean = periodId?.trim().orEmpty()
            if (clean.matches(Regex("""^\d{4}-\d{2}$"""))) {
                val parsed = runCatching { YearMonth.parse(clean) }.getOrNull()
                if (parsed != null) return monthly(parsed)
            }
            val parsedYear = clean.toIntOrNull()?.takeIf { it > 2000 } ?: fallbackYear
            return yearly(parsedYear)
        }
    }
}

data class WrappedTeaser(
    val period: WrappedPeriod,
    val minutes: Long,
    val activeDays: Int,
    val uniqueSongs: Int,
    val playCount: Int = 0,
    val topSongTitle: String? = null,
    val topArtistName: String? = null,
    val topGenreName: String? = null,
    val coverUris: List<String> = emptyList(),
    val isReady: Boolean = false
)

data class WrappedSettings(
    val cadence: WrappedCadence = WrappedCadence.YEARLY,
    val autoAdvance: Boolean = false,
    val colorSource: WrappedColorSource = WrappedColorSource.APP_THEME,
    val disabledStories: Set<String> = emptySet(),
    val playMusic: Boolean = true,
    val homeCardMode: WrappedHomeCardMode = WrappedHomeCardMode.ALWAYS,
    val statsCardMode: WrappedStatsCardMode = WrappedStatsCardMode.ALWAYS,
    val seenRecapIds: Set<String> = emptySet()
) {
    fun isStoryEnabled(kind: WrappedStoryKind): Boolean =
        kind.isCore || kind.key !in disabledStories
}

enum class WrappedFontStyle(
    val widthAxis: Float,
    val weightAxis: Int,
    val roundAxis: Float,
    val sizeScale: Float,
    val trackingEm: Float,
    val isItalic: Boolean = false
) {
    BUBBLE(widthAxis = 125f, weightAxis = 900, roundAxis = 100f, sizeScale = 1.0f, trackingEm = 0.01f),
    TOWER(widthAxis = 62f, weightAxis = 880, roundAxis = 20f, sizeScale = 1.18f, trackingEm = -0.01f),
    WIDE(widthAxis = 148f, weightAxis = 760, roundAxis = 25f, sizeScale = 0.90f, trackingEm = 0.02f),
    SCRIPT(widthAxis = 92f, weightAxis = 560, roundAxis = 80f, sizeScale = 0.92f, trackingEm = 0.03f, isItalic = true),
    HAIRLINE(widthAxis = 104f, weightAxis = 260, roundAxis = 0f, sizeScale = 1.04f, trackingEm = 0.01f),
    SLANT(widthAxis = 112f, weightAxis = 900, roundAxis = 40f, sizeScale = 0.96f, trackingEm = 0.02f, isItalic = true),
    CONTRAST(widthAxis = 100f, weightAxis = 700, roundAxis = 10f, sizeScale = 0.98f, trackingEm = 0.01f),
    SOFT(widthAxis = 80f, weightAxis = 640, roundAxis = 100f, sizeScale = 1.04f, trackingEm = 0.01f);

    companion object {
        fun forPeriod(period: WrappedPeriod): WrappedFontStyle {
            val idx = if (period.cadence == WrappedCadence.MONTHLY && period.month != null) {
                (period.year * 12 + period.month - 1).coerceAtLeast(0)
            } else {
                period.year.coerceAtLeast(0)
            }
            return entries[idx % entries.size]
        }
    }
}

data class WrappedEditionBadge(
    val editionLabel: String,
    val sourceCaption: String,
    val subtitleName: String,
    val isCloudBacked: Boolean,
    val accentTag: String
)

package com.saurav.pixelmusic.data.preferences

enum class CollagePattern(
    val storageKey: String,
    val label: String
) {
    FLUID_BLOB("fluid_blob", "Fluid Blob"),
    CLASSIC("cosmic_swirl", "Classic"),
    COOKIE_GARDEN("cookie_garden", "Cookie Garden"),
    ORBIT("orbit", "Orbit"),
    PYRAMID("pyramid", "Pyramid"),
    PLAYGROUND("playground", "Playground"),
    CASCADE("cascade", "Cascade"),
    GALLERY("gallery", "Gallery"),
    CONFETTI("confetti", "Confetti"),
    SHAPESHIFT("shapeshift", "Shapeshift"),
    FLUX("flux", "Flux"),
    SEESAW("seesaw", "Seesaw");

    fun next(): CollagePattern {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        val default: CollagePattern = FLUID_BLOB

        fun fromStorageKey(value: String?): CollagePattern {
            if (value.isNullOrBlank()) return default
            return entries.firstOrNull {
                it.storageKey.equals(value, ignoreCase = true) ||
                    it.name.equals(value, ignoreCase = true)
            } ?: default
        }
    }
}

enum class CollageMotion(
    val storageKey: String,
    val label: String,
    val speedMultiplier: Float
) {
    STILL("still", "Still", 0f),
    GENTLE("gentle", "Gentle", 1.0f),
    LIVELY("lively", "Lively", 2.6f);

    companion object {
        val default: CollageMotion = GENTLE

        fun fromStorageKey(value: String?): CollageMotion {
            if (value.isNullOrBlank()) return default
            return entries.firstOrNull {
                it.storageKey.equals(value, ignoreCase = true) ||
                    it.name.equals(value, ignoreCase = true)
            } ?: default
        }
    }
}

enum class CollageSpacing(
    val storageKey: String,
    val label: String,
    val scaleFactor: Float
) {
    SNUG("snug", "Snug", 1.0f),
    BALANCED("balanced", "Balanced", 0.93f),
    AIRY("airy", "Airy", 0.85f);

    companion object {
        val default: CollageSpacing = BALANCED

        fun fromStorageKey(value: String?): CollageSpacing {
            if (value.isNullOrBlank()) return default
            return entries.firstOrNull {
                it.storageKey.equals(value, ignoreCase = true) ||
                    it.name.equals(value, ignoreCase = true)
            } ?: default
        }
    }
}

package com.saurav.pixelmusic.ui.motion

import androidx.compose.runtime.mutableStateOf

enum class MotionGroup(val title: String, val default: MotionCurve, val bounces: Boolean = true) {
    SHEETS("Sheets", MotionCurve(isSpring = true, seconds = 0.42f, bounce = 0.05f)),
    PLAYER("Player", MotionCurve(isSpring = true, seconds = 0.46f), bounces = false),
    PAGES("Pages", MotionCurve(isSpring = true, seconds = 0.4f, bounce = 0.05f)),
    BARS("Bars", MotionCurve(isSpring = true, seconds = 0.38f, bounce = 0.05f)),
    TABS("Tabs", MotionCurve(isSpring = true, seconds = 0.4f, bounce = 0.08f)),
    TAPS("Taps", MotionCurve(isSpring = true, seconds = 0.3f, bounce = 0.12f)),
    FADES("Fades", MotionCurve(isSpring = false, seconds = 0.35f), bounces = false),
    ;

    fun safe(curve: MotionCurve): MotionCurve =
        if (bounces) curve else curve.copy(bounce = 0f, y1 = curve.y1.coerceIn(0f, 1f), y2 = curve.y2.coerceIn(0f, 1f))
}

object MotionCurves {
    private val states = MotionGroup.entries.map { mutableStateOf(it.default) }

    operator fun get(group: MotionGroup): MotionCurve = states[group.ordinal].value

    fun load(saved: String?) {
        val changed = decode(saved)
        MotionGroup.entries.forEach { states[it.ordinal].value = changed[it] ?: it.default }
    }

    fun decode(saved: String?): Map<MotionGroup, MotionCurve> = saved.orEmpty().split(';').mapNotNull { entry ->
        if (entry.isBlank()) return@mapNotNull null
        val group = MotionGroup.entries.firstOrNull { it.name == entry.substringBefore('=') } ?: return@mapNotNull null
        MotionCurve.decode(entry.substringAfter('='))?.let { group to group.safe(it) }
    }.toMap()

    fun encode(curves: Map<MotionGroup, MotionCurve>): String = curves
        .filter { (group, curve) -> curve != group.default }
        .map { (group, curve) -> "${group.name}=${curve.encode()}" }
        .joinToString(";")
}

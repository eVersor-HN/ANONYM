package io.github.eversorhn.anonym.service

import io.github.eversorhn.anonym.data.model.RebootRuleConfig
import io.github.eversorhn.anonym.data.model.ToggleMode
import io.github.eversorhn.anonym.data.model.ToggleRuleConfig
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pure, anchor-based phase/countdown math shared by [AutomationService] and the Home UI's live
 * countdown. Never trusts cumulative elapsed delay() time — always recomputes from wall-clock
 * `now` against a fixed anchor, so a single overshoot (Doze slack, process suspension) never
 * compounds across cycles.
 */
object RuleScheduler {

    data class TogglePhase(val shouldBeOn: Boolean, val millisUntilNextTransition: Long)

    fun computeTogglePhase(config: ToggleRuleConfig, now: Long): TogglePhase? {
        if (!config.enabled) return null
        return when (config.mode) {
            ToggleMode.ALWAYS_ON -> TogglePhase(true, Long.MAX_VALUE)
            ToggleMode.ALWAYS_OFF -> TogglePhase(false, Long.MAX_VALUE)
            ToggleMode.UNMANAGED -> null
            ToggleMode.SCHEDULED -> computeScheduledPhase(config, now)
            ToggleMode.CYCLICAL -> {
                val anchor = config.cycleAnchorEpochMillis ?: now
                val cycleMs = config.cycleInterval.toMillis().coerceAtLeast(1L)
                val activeMs = config.activeDuration.toMillis().coerceIn(0L, cycleMs)
                val elapsed = ((now - anchor) % cycleMs + cycleMs) % cycleMs

                val activePhaseStart = if (config.startOn) 0L else (cycleMs - activeMs)
                val activePhaseEnd = activePhaseStart + activeMs
                val shouldBeOn = elapsed >= activePhaseStart && elapsed < activePhaseEnd

                val nextTransitionAt = when {
                    shouldBeOn -> activePhaseEnd
                    elapsed < activePhaseStart -> activePhaseStart
                    else -> cycleMs + activePhaseStart
                }
                TogglePhase(shouldBeOn, (nextTransitionAt - elapsed).coerceAtLeast(0L))
            }
        }
    }

    /** One concrete occurrence of the scheduled window: epoch-millis, [startMs] inclusive, [endMs] exclusive. */
    private data class WindowOccurrence(val startMs: Long, val endMs: Long)

    /**
     * SCHEDULED mode: a daily clock-time window [scheduleStartMinute, scheduleEndMinute) on the
     * weekdays in [scheduleDaysMask] (bit0=Mon…bit6=Sun), evaluated in the device's local time.
     *
     * A window whose start is later than its end (e.g. 22:00 → 06:00) wraps past midnight: it is
     * active from start until 24:00 and then from 00:00 until end on the following calendar day.
     * The weekday that must be selected is the day the window STARTS, so a Fri 22:00 → 06:00 window
     * with only Friday ticked is active Fri 22:00 through Sat 06:00. `start == end` is an invalid
     * (empty) window, as is an empty day mask — both mean "never inside the window".
     *
     * Inside the window the target is [scheduleOnDuringWindow]; outside it is the opposite. State
     * only ever flips at a window edge, so the next transition is the earliest edge after [now] —
     * which, for a wrap-around window, may be the end edge of an occurrence that began yesterday.
     */
    fun computeScheduledPhase(config: ToggleRuleConfig, now: Long): TogglePhase {
        val zone = ZoneId.systemDefault()
        val startMin = config.scheduleStartMinute.coerceIn(0, 1440)
        val endMin = config.scheduleEndMinute.coerceIn(0, 1440)
        val days = config.scheduleDaysMask
        val validWindow = startMin != endMin && days != 0
        val wraps = startMin > endMin

        // The occurrence that begins on [date], or null when that weekday is not selected.
        fun occurrenceStartingOn(date: LocalDate): WindowOccurrence? {
            val dayBit = 1 shl (date.dayOfWeek.value - 1) // Monday.value == 1 -> bit0
            if (days and dayBit == 0) return null
            val startMs = date.atStartOfDay(zone).plusMinutes(startMin.toLong()).toInstant().toEpochMilli()
            val endDate = if (wraps) date.plusDays(1) else date
            val endMs = endDate.atStartOfDay(zone).plusMinutes(endMin.toLong()).toInstant().toEpochMilli()
            return WindowOccurrence(startMs, endMs)
        }

        var inWindow = false
        var nextEdge = Long.MAX_VALUE
        if (validWindow) {
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            // d = -1: a wrap-around occurrence that started yesterday may still be running / still
            // has its end edge ahead of us. d = 7: a full week later, so a single selected weekday
            // whose edges have already passed today is still found.
            for (d in -1..7) {
                val occurrence = occurrenceStartingOn(today.plusDays(d.toLong())) ?: continue
                if (now >= occurrence.startMs && now < occurrence.endMs) inWindow = true
                if (occurrence.startMs > now) nextEdge = minOf(nextEdge, occurrence.startMs)
                if (occurrence.endMs > now) nextEdge = minOf(nextEdge, occurrence.endMs)
            }
        }

        val onNow = if (config.scheduleOnDuringWindow) inWindow else !inWindow
        val millisUntil = if (nextEdge == Long.MAX_VALUE) Long.MAX_VALUE else (nextEdge - now)
        return TogglePhase(onNow, millisUntil)
    }

    fun millisUntilReboot(config: RebootRuleConfig, now: Long): Long {
        val last = config.lastRebootEpochMillis ?: now
        val intervalMs = config.interval.toMillis().coerceAtLeast(1L)
        val elapsed = (now - last).coerceAtLeast(0L)
        return (intervalMs - elapsed).coerceAtLeast(0L)
    }

    fun isRebootDue(config: RebootRuleConfig, now: Long): Boolean =
        config.enabled && millisUntilReboot(config, now) <= 0L
}

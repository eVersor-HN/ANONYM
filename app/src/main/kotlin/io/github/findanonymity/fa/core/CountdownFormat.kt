package io.github.findanonymity.fa.core

import android.content.Context
import io.github.findanonymity.fa.R
import java.util.concurrent.TimeUnit

/**
 * Single source of truth for rendering a "time until next transition" countdown, shared by the
 * foreground-service notification and the Home screen so both always agree.
 */
object CountdownFormat {

    /**
     * [Long.MAX_VALUE] (no upcoming transition) renders as "-"; one day or more renders as
     * `<days>d HH:MM:SS` via [R.string.countdown_with_days]; otherwise plain `HH:MM:SS`.
     */
    fun format(context: Context, millis: Long): String {
        if (millis == Long.MAX_VALUE) return "-"
        val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(millis.coerceAtLeast(0L))
        val days = totalSeconds / 86_400
        val h = (totalSeconds % 86_400) / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        val clock = "%02d:%02d:%02d".format(h, m, s)
        return if (days > 0) context.getString(R.string.countdown_with_days, days, clock) else clock
    }
}

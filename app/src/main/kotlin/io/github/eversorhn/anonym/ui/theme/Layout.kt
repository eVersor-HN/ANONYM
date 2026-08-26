package io.github.eversorhn.anonym.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The layout rules the whole app measures itself against, in one place.
 *
 * Everything here is expressed in dp, so a value keeps roughly the same physical size on a 1080p
 * and a 1440p panel — Android converts with `px = dp × density`. Nothing in ANONYM is positioned in
 * pixels or at fixed coordinates; screens are built from rows, columns and constraints, and the
 * numbers below are the few thresholds where the arrangement itself is allowed to change.
 *
 * These are deliberately compared against the *container's* measured size (via `BoxWithConstraints`)
 * rather than the window size class. The container is what the content actually gets, so the same
 * rules keep working in split-screen, in a freeform window and on a folded/unfolded inner display,
 * where the window class alone would mislead.
 */
object AnonymLayout {

    /** A single column of prose or form fields stops being comfortable to scan past this width. */
    val ContentMaxWidth = 640.dp

    /**
     * The dashboard is a grid rather than one column, so it may use more width — but not without
     * limit, or a tablet turns it into a wall of very wide rows.
     */
    val DashboardMaxWidth = 1000.dp

    /**
     * Below this height the dashboard tightens its spacing and drops the section heading so it
     * still fits without scrolling. Phone landscape lands here too, which is intended.
     */
    val CompactHeight = 760.dp

    /**
     * A rule card needs at least this much width before a second column earns its place; below it
     * the grid collapses to one column on its own.
     */
    val MinCardWidth = 340.dp
}

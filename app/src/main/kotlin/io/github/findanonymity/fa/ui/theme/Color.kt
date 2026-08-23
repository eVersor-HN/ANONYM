package io.github.findanonymity.fa.ui.theme

import androidx.compose.ui.graphics.Color

// Monochrome corpo palette: a neutral greyscale ramp on true black, where hierarchy is carried by
// lightness alone. Colour is not decoration here — it is reserved for the two states greyscale
// cannot express safely, caution and danger, so that when something turns amber or red it means
// exactly that and nothing else on screen competes with it.

val CorpoVoid = Color(0xFF000000)          // background — true black for OLED
val CorpoSurface = Color(0xFF0A0A0A)       // near-black: top bar, inset rule chips
val CorpoSurfaceRaised = Color(0xFF151515) // elevated panels (visible against pure black)
val CorpoSteel = Color(0xFF2E2E2E)         // borders / dividers

// The three lightness steps below are the whole hierarchy, so they must stay clearly apart:
// bright = needs attention, mid = normal/healthy, and CorpoTextSecondary = inactive. Move one
// closer to another and "connected" stops being distinguishable from "disabled".
val CorpoAccent = Color(0xFFF2F2F2)        // primary accent — active, enabled, "ON", card titles
val CorpoAccentMuted = Color(0xFFC4C4C4)   // secondary — connected, quiet, normal state
val CorpoWarn = Color(0xFFE8A33D)          // caution: experimental, bypassed, no backend
val CorpoDanger = Color(0xFFE5484D)        // danger: armed, leaking, destructive

val CorpoTextPrimary = Color(0xFFECECEC)   // neutral near-white
val CorpoTextSecondary = Color(0xFF8A8A8A) // muted grey

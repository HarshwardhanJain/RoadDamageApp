package com.example.roaddamageapp.ui.theme

import androidx.compose.ui.graphics.Color

// ── GeoLynk Light Theme Palette ──────────────────────────────────────────────
//
// Logo identity: cream/ivory background + pure-black marks → no hue in the logo
// Brand accent: deep teal — geo/earth, professional, distinctive from gov-blue
//
// Cream background  #F9F6EE  ← directly from logo
// Near-black text   #1A1A1A  ← matches logo marks
// Deep teal accent  #0D7A6B  ← primary interactive color

// Primary brand — deep teal
// Named BrandBlue intentionally so all existing screen references stay unchanged
val BrandBlue      = Color(0xFF0D7A6B)   // deep teal — buttons, FAB, active tabs
val BrandBlueLight = Color(0xFFDEF2EF)   // soft teal tint — chips, badges, containers

// Backgrounds
val CreamBackground = Color(0xFFF9F6EE)  // GeoLynk logo background
val SurfaceWhite    = Color(0xFFFFFFFF)  // pure white — cards, sheets

// Text
val TextPrimary   = Color.Black          // pure black — main text
val TextSecondary = Color(0xFF6B7280)    // warm gray  — secondary / hint text

// Borders & dividers
val FieldBorder  = Color(0xFFE2DDD5)     // warm-toned border on cream

// Status colors
val StatusSuccess = Color(0xFF16A34A)
val StatusWarning = Color(0xFFD97706)
val StatusError   = Color(0xFFDC2626)

// ── Unused legacy placeholder colors (kept for compiler compatibility) ────────
val Purple80     = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80       = Color(0xFFEFB8C8)
val Purple40     = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40       = Color(0xFF7D5260)

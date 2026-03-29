package com.example.roaddamageapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ── GeoLynk Light Color Scheme ────────────────────────────────────────────────
//
// Background : CreamBackground  #F9F6EE  (logo identity)
// Surface    : SurfaceWhite     #FFFFFF  (cards, bottom sheet)
// Primary    : BrandBlue/Teal   #0D7A6B  (buttons, FAB, active state)
// Text       : TextPrimary      #1A1A1A  (near-black, matches logo)

private val GeoLynkLightScheme = lightColorScheme(
    // Brand
    primary             = BrandBlue,            // #0D7A6B deep teal
    onPrimary           = Color.White,
    primaryContainer    = BrandBlueLight,        // #DEF2EF soft teal tint
    onPrimaryContainer  = Color(0xFF003731),

    // Secondary — muted teal
    secondary           = Color(0xFF4A7A6E),
    onSecondary         = Color.White,
    secondaryContainer  = Color(0xFFCCEAE4),
    onSecondaryContainer = Color(0xFF002019),

    // Tertiary — warm olive/sage (map/geo accent)
    tertiary            = Color(0xFF5B6B4A),
    onTertiary          = Color.White,
    tertiaryContainer   = Color(0xFFDCECC8),
    onTertiaryContainer = Color(0xFF1A2B0D),

    // Backgrounds
    background          = CreamBackground,       // #F9F6EE — cream, logo identity
    onBackground        = TextPrimary,           // #1A1A1A

    // Surface (cards, bottom sheet, nav bar)
    surface             = SurfaceWhite,          // #FFFFFF
    onSurface           = TextPrimary,           // #1A1A1A
    surfaceVariant      = Color(0xFFECE8E0),     // warm light gray for chip/badge bg
    onSurfaceVariant    = TextSecondary,         // #6B7280

    // Outline
    outline             = FieldBorder,           // #E2DDD5 warm border
    outlineVariant      = Color(0xFFEAE5DD),

    // Error
    error               = StatusError,           // #DC2626
    onError             = Color.White,
    errorContainer      = Color(0xFFFFEDED),
    onErrorContainer    = Color(0xFF7F0000),

    // Inverse (used by snackbars, tooltips)
    inverseSurface      = Color(0xFF1A1A1A),
    inverseOnSurface    = CreamBackground,
    inversePrimary      = Color(0xFF7FD5C8),     // lighter teal on dark bg
)

@Composable
fun RoadDamageAppTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GeoLynkLightScheme,
        typography = Typography,
        content = content
    )
}

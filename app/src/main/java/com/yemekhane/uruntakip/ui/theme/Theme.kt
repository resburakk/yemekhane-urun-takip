package com.yemekhane.uruntakip.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.data.Durum

val Turuncu = Color(0xFFFF7F00)
val TuruncuKoyu = Color(0xFFD95F00)
val Yesil = Color(0xFF2E9E4F)
val YesilAcik = Color(0xFFE3F5E8)
val Kirmizi = Color(0xFFD93025)
val Sari = Color(0xFFE0A000)
val Gri = Color(0xFF8A8A8A)

private val Acik = lightColorScheme(
    primary = Turuncu,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE8D4),
    onPrimaryContainer = Color(0xFF5A2A00),
    secondary = Yesil,
    onSecondary = Color.White,
    secondaryContainer = YesilAcik,
    onSecondaryContainer = Color(0xFF0D3B1C),
    tertiary = Yesil,
    onTertiary = Color.White,
    tertiaryContainer = YesilAcik,
    onTertiaryContainer = Color(0xFF0D3B1C),
    background = Color.White,
    onBackground = Color(0xFF1B1C1A),
    surface = Color.White,
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFF4F4F1),
    onSurfaceVariant = Color(0xFF5A5C57),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAF8),
    surfaceContainer = Color(0xFFF5F5F2),
    surfaceContainerHigh = Color(0xFFF0F0EC),
    surfaceContainerHighest = Color(0xFFEAEAE6),
    outline = Color(0xFFD5D6D0),
    outlineVariant = Color(0xFFE8E8E3),
    error = Kirmizi,
)

private val Koyu = darkColorScheme(
    primary = Color(0xFFFF9A3D),
    onPrimary = Color(0xFF3A1A00),
    primaryContainer = Color(0xFF5A2E00),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFF6CC487),
    onSecondary = Color(0xFF00391A),
    secondaryContainer = Color(0xFF1C4D2C),
    onSecondaryContainer = Color(0xFFC5EFD1),
    tertiary = Color(0xFF6CC487),
    onTertiary = Color(0xFF00391A),
    tertiaryContainer = Color(0xFF1C4D2C),
    onTertiaryContainer = Color(0xFFC5EFD1),
    background = Color(0xFF121412),
    onBackground = Color(0xFFE6E8E3),
    surface = Color(0xFF121412),
    onSurface = Color(0xFFE6E8E3),
    surfaceVariant = Color(0xFF1F221F),
    onSurfaceVariant = Color(0xFFB6BAB3),
    surfaceContainerLowest = Color(0xFF0D0F0D),
    surfaceContainerLow = Color(0xFF181A18),
    surfaceContainer = Color(0xFF1C1F1C),
    surfaceContainerHigh = Color(0xFF262926),
    surfaceContainerHighest = Color(0xFF313431),
    outline = Color(0xFF454A44),
    outlineVariant = Color(0xFF313431),
)

private val Sekiller = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun UrunTakipTheme(tema: Int, content: @Composable () -> Unit) {
    val koyu = when (tema) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (koyu) Koyu else Acik, shapes = Sekiller, content = content)
}

/** Duruma göre renk. */
fun durumRengi(d: Durum): Color = when (d) {
    Durum.GECTI -> Kirmizi
    Durum.BUGUN, Durum.SON3 -> TuruncuKoyu
    Durum.YAKLASIYOR -> Sari
    Durum.UYGUN -> Yesil
    Durum.TARIHSIZ -> Gri
}

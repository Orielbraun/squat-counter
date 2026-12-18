package com.squats.counter.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.squats.counter.data.Settings

class Palette(val id: String, val name: String, val swatch: Color, val light: ColorScheme, val dark: ColorScheme)

private fun build(
    dark: Boolean, primary: Long, onPrimary: Long, container: Long, onContainer: Long,
    background: Long, card: Long, onBackground: Long, muted: Long, outline: Long,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val p = Color(primary)
    val bg = Color(background)
    val c = Color(card)
    val on = Color(onBackground)
    val o = Color(outline)
    return base.copy(
        primary = p, onPrimary = Color(onPrimary),
        primaryContainer = Color(container), onPrimaryContainer = Color(onContainer),
        secondary = p, onSecondary = Color(onPrimary),
        secondaryContainer = Color(container), onSecondaryContainer = Color(onContainer),
        tertiary = p, onTertiary = Color(onPrimary),
        tertiaryContainer = Color(container), onTertiaryContainer = Color(onContainer),
        background = bg, onBackground = on,
        surface = bg, onSurface = on,
        surfaceVariant = c, onSurfaceVariant = Color(muted),
        surfaceTint = p,
        surfaceBright = bg, surfaceDim = c,
        surfaceContainerLowest = bg, surfaceContainerLow = c, surfaceContainer = c,
        surfaceContainerHigh = c, surfaceContainerHighest = c,
        outline = o, outlineVariant = o.copy(alpha = 0.45f),
        inverseSurface = on, inverseOnSurface = bg, inversePrimary = Color(container),
    )
}

object Palettes {
    val all = listOf(
        Palette(
            "lime", "ליים", Color(0xFFCBE86A),
            build(false, 0xFF3F5A00, 0xFFFFFFFF, 0xFFCBE86A, 0xFF1B2600, 0xFFF7FBEA, 0xFFEAF3CC, 0xFF1B2600, 0xFF4F5B33, 0xFF889E42),
            build(true, 0xFFCBE86A, 0xFF1B2600, 0xFF3B4F17, 0xFFE6F5B4, 0xFF151A0B, 0xFF222B12, 0xFFEEF2E0, 0xFFBFC3B7, 0xFF6D7A52),
        ),
        Palette(
            "ocean", "אוקיינוס", Color(0xFF2E8BD0),
            build(false, 0xFF00639B, 0xFFFFFFFF, 0xFFCDE5FF, 0xFF001D32, 0xFFF6FAFE, 0xFFE3EEF7, 0xFF0E1D2A, 0xFF41515F, 0xFF7C8D9C),
            build(true, 0xFF94CCFF, 0xFF003352, 0xFF004A75, 0xFFCDE5FF, 0xFF0D1620, 0xFF172430, 0xFFE1EAF2, 0xFFB0BDC9, 0xFF5D6D7B),
        ),
        Palette(
            "sunset", "שקיעה", Color(0xFFE5673F),
            build(false, 0xFFA8381C, 0xFFFFFFFF, 0xFFFFDBD0, 0xFF3B0A00, 0xFFFFF8F5, 0xFFFCEAE3, 0xFF2B1712, 0xFF6B4C43, 0xFFA1847A),
            build(true, 0xFFFFB59F, 0xFF5E1600, 0xFF842510, 0xFFFFDBD0, 0xFF1D110D, 0xFF2B1C17, 0xFFF6E4DE, 0xFFD7C0B8, 0xFF8A6F66),
        ),
        Palette(
            "grape", "סגול", Color(0xFF7B5CD6),
            build(false, 0xFF6A4BC4, 0xFFFFFFFF, 0xFFE7DEFF, 0xFF22005D, 0xFFFCF8FF, 0xFFEEE8F7, 0xFF1D1A24, 0xFF4E4860, 0xFF857E96),
            build(true, 0xFFCDBDFF, 0xFF370C8F, 0xFF5131AA, 0xFFE7DEFF, 0xFF15121C, 0xFF221E2A, 0xFFE7E0EE, 0xFFC9C2D6, 0xFF7A738A),
        ),
        Palette(
            "rose", "ורוד", Color(0xFFE0578A),
            build(false, 0xFFA2325E, 0xFFFFFFFF, 0xFFFFD9E3, 0xFF3E001C, 0xFFFFF8F8, 0xFFFBE8EC, 0xFF2A1519, 0xFF6A4C53, 0xFFA0828A),
            build(true, 0xFFFFB1C6, 0xFF620B33, 0xFF821B48, 0xFFFFD9E3, 0xFF1C1113, 0xFF2B1C20, 0xFFF4E1E5, 0xFFD6BFC5, 0xFF8A6F76),
        ),
        Palette(
            "mono", "שחור־לבן", Color(0xFF3A3A3A),
            build(false, 0xFF1F1F1F, 0xFFFFFFFF, 0xFFE2E2E2, 0xFF1F1F1F, 0xFFFAFAFA, 0xFFEEEEEE, 0xFF1A1A1A, 0xFF5C5C5C, 0xFF9A9A9A),
            build(true, 0xFFF0F0F0, 0xFF1A1A1A, 0xFF3A3A3A, 0xFFF0F0F0, 0xFF121212, 0xFF1F1F1F, 0xFFEDEDED, 0xFFB5B5B5, 0xFF6A6A6A),
        ),
    )

    const val DYNAMIC = "dynamic"
    val dynamicAvailable: Boolean get() = Build.VERSION.SDK_INT >= 31

    fun find(id: String): Palette = all.firstOrNull { it.id == id } ?: all[0]
}

@Composable
fun isDark(s: Settings): Boolean = when (s.mode) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun AppTheme(s: Settings, content: @Composable () -> Unit) {
    val dark = isDark(s)
    val context = LocalContext.current
    val scheme = if (s.theme == Palettes.DYNAMIC && Palettes.dynamicAvailable) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        Palettes.find(s.theme).let { if (dark) it.dark else it.light }
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

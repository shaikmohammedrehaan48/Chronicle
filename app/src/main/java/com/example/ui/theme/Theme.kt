package com.example.ui.theme

import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalChronicleStyle = compositionLocalOf {
    ThemeTemplate.COZY_PAPER.toSpec().tokens
}

val LocalThemeTemplate = compositionLocalOf {
    ThemeTemplate.COZY_PAPER
}

object ChronicleTheme {
    val style: ChronicleStyleTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalChronicleStyle.current

    val template: ThemeTemplate
        @Composable
        @ReadOnlyComposable
        get() = LocalThemeTemplate.current
}

/**
 * Zero-overhead theme provider: passes an immutable remembered ColorScheme directly to
 * MaterialTheme so normal scrolling, tapping, and typing never trigger root-level
 * color animation recompositions.
 */
@Composable
fun ChronicleTheme(
    template: ThemeTemplate = ThemeTemplate.COZY_PAPER,
    content: @Composable () -> Unit
) {
    val spec = remember(template) { template.toSpec() }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !spec.tokens.isDark
                controller.isAppearanceLightNavigationBars = !spec.tokens.isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalChronicleStyle provides spec.tokens,
        LocalThemeTemplate provides template
    ) {
        MaterialTheme(
            colorScheme = spec.colorScheme,
            typography = spec.typography,
            shapes = spec.shapes,
            content = content
        )
    }
}

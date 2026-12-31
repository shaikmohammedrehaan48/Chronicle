package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class MoodThemeSpec(
    val template: ThemeTemplate,
    val colorScheme: ColorScheme,
    val typography: Typography,
    val shapes: Shapes,
    val tokens: ChronicleStyleTokens
)

object MoodThemeRegistry {
    private val cache: MutableMap<ThemeTemplate, MoodThemeSpec> = mutableMapOf()

    fun get(template: ThemeTemplate): MoodThemeSpec =
        cache.getOrPut(template) { template.buildSpec() }
}

fun ThemeTemplate.toSpec(): MoodThemeSpec = MoodThemeRegistry.get(this)

private fun ThemeTemplate.buildSpec(): MoodThemeSpec = when (this) {
    ThemeTemplate.GEN_Z -> MoodThemeSpec(
        template = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF6D28D9), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFEDE4FF), onPrimaryContainer = Color(0xFF2E1065),
            secondary = Color(0xFFBE185D), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFFE0EC), onSecondaryContainer = Color(0xFF5D0829),
            tertiary = Color(0xFF4D7C0F), onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFE9FAD0), onTertiaryContainer = Color(0xFF233800),
            background = Color(0xFFFAF6FF), onBackground = Color(0xFF1E1630),
            surface = Color(0xFFFAF6FF), onSurface = Color(0xFF1E1630),
            surfaceVariant = Color(0xFFF0E8FA), onSurfaceVariant = Color(0xFF5E5278),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF7F1FF),
            surfaceContainer = Color(0xFFF1E9FC), surfaceContainerHigh = Color(0xFFE9DDF8),
            outline = Color(0xFFD4C5EC), outlineVariant = Color(0xFFE6DCF5),
            error = Color(0xFFBE123C)
        ),
        typography = buildChronicleTypography(FredokaFont, PlusJakartaSansFont),
        shapes = Shapes(RoundedCornerShape(12.dp), RoundedCornerShape(20.dp), RoundedCornerShape(28.dp)),
        tokens = ChronicleStyleTokens(
            cardCorner = 22.dp, chipCorner = 999.dp, useHairlineBorder = false, isDark = false,
            glyphs = EntryGlyphPalette(Color(0xFF6D28D9), Color(0xFF047857), Color(0xFFBE185D), Color(0xFF15803D), Color(0xFFBE123C), Color(0xFF9A5B00)),
            swatchColors = listOf(Color(0xFFFAF6FF), Color(0xFF6D28D9), Color(0xFFBE185D), Color(0xFF4D7C0F))
        )
    )

    ThemeTemplate.OFFICE -> MoodThemeSpec(
        template = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF111111), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFEBEBEB), onPrimaryContainer = Color(0xFF111111),
            secondary = Color(0xFF424242), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFF2F2F2), onSecondaryContainer = Color(0xFF1E1E1E),
            tertiary = Color(0xFF52525B), onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFF3F4F6), onTertiaryContainer = Color(0xFF111827),
            background = Color(0xFFFFFFFF), onBackground = Color(0xFF111111),
            surface = Color(0xFFFFFFFF), onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFF5F5F5), onSurfaceVariant = Color(0xFF595959),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFAFAFA),
            surfaceContainer = Color(0xFFF4F4F4), surfaceContainerHigh = Color(0xFFEDEDED),
            outline = Color(0xFFBDBDBD), outlineVariant = Color(0xFFE4E4E7),
            error = Color(0xFFB91C1C)
        ),
        typography = buildChronicleTypography(InterFont, InterFont),
        shapes = Shapes(RoundedCornerShape(4.dp), RoundedCornerShape(8.dp), RoundedCornerShape(12.dp)),
        tokens = ChronicleStyleTokens(
            cardCorner = 8.dp, chipCorner = 6.dp, useHairlineBorder = true, isDark = false,
            glyphs = EntryGlyphPalette(Color(0xFF171717), Color(0xFF404040), Color(0xFF525252), Color(0xFF171717), Color(0xFF5C5C5C), Color(0xFF111111)),
            swatchColors = listOf(Color(0xFFFFFFFF), Color(0xFFE4E4E7), Color(0xFF525252), Color(0xFF111111))
        )
    )

    ThemeTemplate.COZY_PAPER -> MoodThemeSpec(
        template = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF9E482A), onPrimary = Color(0xFFFFFBF7),
            primaryContainer = Color(0xFFF6DFD3), onPrimaryContainer = Color(0xFF4A1F10),
            secondary = Color(0xFF6F5643), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFEDE2D5), onSecondaryContainer = Color(0xFF332319),
            tertiary = Color(0xFF3B694B), onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFDCEBE0), onTertiaryContainer = Color(0xFF173121),
            background = Color(0xFFFBF5EB), onBackground = Color(0xFF2B211C),
            surface = Color(0xFFFBF5EB), onSurface = Color(0xFF2B211C),
            surfaceVariant = Color(0xFFF1E8D9), onSurfaceVariant = Color(0xFF5C4C42),
            surfaceContainerLowest = Color(0xFFFFFDF9), surfaceContainerLow = Color(0xFFF8F1E5),
            surfaceContainer = Color(0xFFF3EADC), surfaceContainerHigh = Color(0xFFECE0CE),
            outline = Color(0xFFCBBBA5), outlineVariant = Color(0xFFE5DAC8),
            error = Color(0xFFA62D2D)
        ),
        typography = buildChronicleTypography(LoraFont, PlusJakartaSansFont),
        shapes = Shapes(RoundedCornerShape(10.dp), RoundedCornerShape(16.dp), RoundedCornerShape(24.dp)),
        tokens = ChronicleStyleTokens(
            cardCorner = 16.dp, chipCorner = 12.dp, useHairlineBorder = true, isDark = false,
            glyphs = EntryGlyphPalette(Color(0xFF9E482A), Color(0xFF3B694B), Color(0xFF8B3E5A), Color(0xFF2F6B43), Color(0xFFA62D2D), Color(0xFF8D5A0B)),
            swatchColors = listOf(Color(0xFFFBF5EB), Color(0xFF9E482A), Color(0xFF6F5643), Color(0xFF3B694B))
        )
    )

    ThemeTemplate.MIDNIGHT -> MoodThemeSpec(
        template = this,
        colorScheme = darkColorScheme(
            primary = Color(0xFF3DD6C6), onPrimary = Color(0xFF00211D),
            primaryContainer = Color(0xFF0D332F), onPrimaryContainer = Color(0xFF9EF5EC),
            secondary = Color(0xFFA0B3C6), onSecondary = Color(0xFF0B141D),
            secondaryContainer = Color(0xFF1A222B), onSecondaryContainer = Color(0xFFD5E3F0),
            tertiary = Color(0xFF95A8FF), onTertiary = Color(0xFF0D153F),
            tertiaryContainer = Color(0xFF1C2344), onTertiaryContainer = Color(0xFFDCE3FF),
            background = Color(0xFF000000), onBackground = Color(0xFFF2F5F7),
            surface = Color(0xFF000000), onSurface = Color(0xFFF2F5F7),
            surfaceVariant = Color(0xFF14181D), onSurfaceVariant = Color(0xFF96A2AE),
            surfaceContainerLowest = Color(0xFF090B0D), surfaceContainerLow = Color(0xFF0E1115),
            surfaceContainer = Color(0xFF13171C), surfaceContainerHigh = Color(0xFF1B2027),
            outline = Color(0xFF2D353F), outlineVariant = Color(0xFF1F252D),
            error = Color(0xFFFF6B81)
        ),
        typography = buildChronicleTypography(JetBrainsMonoFont, InterFont),
        shapes = Shapes(RoundedCornerShape(6.dp), RoundedCornerShape(10.dp), RoundedCornerShape(16.dp)),
        tokens = ChronicleStyleTokens(
            cardCorner = 12.dp, chipCorner = 8.dp, useHairlineBorder = true, isDark = true,
            glyphs = EntryGlyphPalette(Color(0xFF3DD6C6), Color(0xFF6EE7B7), Color(0xFF95A8FF), Color(0xFF4ADE80), Color(0xFFFF7A8A), Color(0xFFFBBF24)),
            swatchColors = listOf(Color(0xFF000000), Color(0xFF1B2027), Color(0xFF3DD6C6), Color(0xFF95A8FF))
        )
    )

    ThemeTemplate.SOFT_SAGE -> MoodThemeSpec(
        template = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF3B6148), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD6E8DA), onPrimaryContainer = Color(0xFF132A1B),
            secondary = Color(0xFF566858), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE3ECE3), onSecondaryContainer = Color(0xFF233225),
            tertiary = Color(0xFF7F5E34), onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFF3E6D3), onTertiaryContainer = Color(0xFF3D2B14),
            background = Color(0xFFF1F6F0), onBackground = Color(0xFF1A2D22),
            surface = Color(0xFFF1F6F0), onSurface = Color(0xFF1A2D22),
            surfaceVariant = Color(0xFFE3EDE2), onSurfaceVariant = Color(0xFF465B4E),
            surfaceContainerLowest = Color(0xFFFAFDF9), surfaceContainerLow = Color(0xFFEEF4EC),
            surfaceContainer = Color(0xFFE5EEE3), surfaceContainerHigh = Color(0xFFDCE7DA),
            outline = Color(0xFFB3C7B6), outlineVariant = Color(0xFFD5E2D6),
            error = Color(0xFFA23B3B)
        ),
        typography = buildChronicleTypography(PlusJakartaSansFont, PlusJakartaSansFont),
        shapes = Shapes(RoundedCornerShape(12.dp), RoundedCornerShape(20.dp), RoundedCornerShape(28.dp)),
        tokens = ChronicleStyleTokens(
            cardCorner = 20.dp, chipCorner = 999.dp, useHairlineBorder = false, isDark = false,
            glyphs = EntryGlyphPalette(Color(0xFF3B6148), Color(0xFF256B5D), Color(0xFF7F5E34), Color(0xFF246D3E), Color(0xFFA23B3B), Color(0xFF865912)),
            swatchColors = listOf(Color(0xFFF1F6F0), Color(0xFF3B6148), Color(0xFF91B398), Color(0xFF7F5E34))
        )
    )

    ThemeTemplate.RETRO_SYNTH -> MoodThemeSpec(
        template = this,
        colorScheme = darkColorScheme(
            primary = Color(0xFFFFB347), onPrimary = Color(0xFF2B1600),
            primaryContainer = Color(0xFF4A2B14), onPrimaryContainer = Color(0xFFFFDFB0),
            secondary = Color(0xFFF26D9D), onSecondary = Color(0xFF33061B),
            secondaryContainer = Color(0xFF4B1E38), onSecondaryContainer = Color(0xFFFFD6E5),
            tertiary = Color(0xFF7BE0D6), onTertiary = Color(0xFF002623),
            tertiaryContainer = Color(0xFF193C44), onTertiaryContainer = Color(0xFFC4FAF4),
            background = Color(0xFF190E24), onBackground = Color(0xFFF7EEF9),
            surface = Color(0xFF190E24), onSurface = Color(0xFFF7EEF9),
            surfaceVariant = Color(0xFF2A193A), onSurfaceVariant = Color(0xFFBFA8CC),
            surfaceContainerLowest = Color(0xFF140A1E), surfaceContainerLow = Color(0xFF21132F),
            surfaceContainer = Color(0xFF2A193B), surfaceContainerHigh = Color(0xFF35214A),
            outline = Color(0xFF56396F), outlineVariant = Color(0xFF3C264F),
            error = Color(0xFFFF6B85)
        ),
        typography = buildChronicleTypography(SpaceGroteskFont, InterFont),
        shapes = Shapes(RoundedCornerShape(8.dp), RoundedCornerShape(14.dp), RoundedCornerShape(20.dp)),
        tokens = ChronicleStyleTokens(
            cardCorner = 14.dp, chipCorner = 10.dp, useHairlineBorder = true, isDark = true,
            glyphs = EntryGlyphPalette(Color(0xFFFFB347), Color(0xFF7BE0D6), Color(0xFFF26D9D), Color(0xFF69E09E), Color(0xFFFF7892), Color(0xFFFFC95C)),
            swatchColors = listOf(Color(0xFF190E24), Color(0xFF35214A), Color(0xFFFFB347), Color(0xFFF26D9D))
        )
    )

    ThemeTemplate.SKY_MINIMAL -> MoodThemeSpec(
        template = this,
        colorScheme = lightColorScheme(
            primary = Color(0xFF155BC2), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD9EAFF), onPrimaryContainer = Color(0xFF0A2E66),
            secondary = Color(0xFF495E73), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE3EEF9), onSecondaryContainer = Color(0xFF1C3044),
            tertiary = Color(0xFF0B7080), onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFD0F0F5), onTertiaryContainer = Color(0xFF053841),
            background = Color(0xFFF3F8FD), onBackground = Color(0xFF16283B),
            surface = Color(0xFFF3F8FD), onSurface = Color(0xFF16283B),
            surfaceVariant = Color(0xFFE5EFF9), onSurfaceVariant = Color(0xFF495E73),
            surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF0F6FC),
            surfaceContainer = Color(0xFFE6F0FA), surfaceContainerHigh = Color(0xFFDBE7F5),
            outline = Color(0xFFBCCEE0), outlineVariant = Color(0xFFD8E4F0),
            error = Color(0xFFB83232)
        ),
        typography = buildChronicleTypography(InterFont, PlusJakartaSansFont),
        shapes = Shapes(RoundedCornerShape(10.dp), RoundedCornerShape(14.dp), RoundedCornerShape(22.dp)),
        tokens = ChronicleStyleTokens(
            cardCorner = 14.dp, chipCorner = 10.dp, useHairlineBorder = true, isDark = false,
            glyphs = EntryGlyphPalette(Color(0xFF155BC2), Color(0xFF0B7080), Color(0xFF654AB8), Color(0xFF13704B), Color(0xFFB83232), Color(0xFF965608)),
            swatchColors = listOf(Color(0xFFF3F8FD), Color(0xFF155BC2), Color(0xFF0B7080), Color(0xFF495E73))
        )
    )
}

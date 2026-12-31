package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.example.R

val FredokaFont = FontFamily(Font(R.font.fredoka, FontWeight.Normal))
val PlusJakartaSansFont = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val InterFont = FontFamily(Font(R.font.inter, FontWeight.Normal))
val LoraFont = FontFamily(Font(R.font.lora, FontWeight.Normal))
val JetBrainsMonoFont = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val SpaceGroteskFont = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))

@Immutable
data class EntryGlyphPalette(
    val note: Color,
    val task: Color,
    val memory: Color,
    val moneyIn: Color,
    val moneyOut: Color,
    val reminder: Color
)

@Immutable
data class ChronicleStyleTokens(
    val cardCorner: Dp,
    val chipCorner: Dp,
    val useHairlineBorder: Boolean,
    val isDark: Boolean,
    val glyphs: EntryGlyphPalette,
    val swatchColors: List<Color>
)

enum class ThemeTemplate(
    val id: String,
    val displayName: String,
    val tagline: String,
    val personalityTag: String
) {
    GEN_Z("GEN_Z", "Gen Z Pop", "Playful, bright & expressive", "Colorful"),
    OFFICE("OFFICE", "Office Minimal", "Crisp black & white clarity", "Minimal"),
    COZY_PAPER("COZY_PAPER", "Cozy Paper", "Warm cream & literary serif", "Journal"),
    MIDNIGHT("MIDNIGHT", "Midnight Focus", "AMOLED dark & sleek mono", "Dark"),
    SOFT_SAGE("SOFT_SAGE", "Soft Sage", "Calm botanical greens", "Calm"),
    RETRO_SYNTH("RETRO_SYNTH", "Retro Synth", "Nostalgic amber & deep plum", "Retro"),
    SKY_MINIMAL("SKY_MINIMAL", "Sky Minimal", "Airy slate & crisp azure", "Airy");

    companion object {
        fun fromId(id: String): ThemeTemplate =
            entries.firstOrNull { it.id == id } ?: COZY_PAPER
    }
}

internal fun buildChronicleTypography(displayFont: FontFamily, bodyFont: FontFamily): Typography = Typography(
    displaySmall = TextStyle(fontFamily = displayFont, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = displayFont, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.25).sp),
    headlineSmall = TextStyle(fontFamily = displayFont, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = displayFont, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 15.sp),
    labelSmall = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.Medium, fontSize = 10.5.sp, lineHeight = 13.sp)
)

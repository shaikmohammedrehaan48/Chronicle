package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable

/**
 * Switchable launcher icon presets backed by <activity-alias> entries in AndroidManifest.xml.
 * Target alias uses the manifest namespace (`com.example.*`) while ComponentName package
 * uses `context.packageName` (the applicationId).
 */
@Immutable
enum class AppIconOption(
    val id: String,
    val displayName: String,
    val aliasClassName: String,
    val bgColorHex: Long,
    val primaryGlyphHex: Long,
    val accentHex: Long,
    val subtleRingHex: Long
) {
    EMBER(
        id = "EMBER",
        displayName = "Ember",
        aliasClassName = "LauncherEmber",
        bgColorHex = 0xFF1F1916,
        primaryGlyphHex = 0xFFFBF5EB,
        accentHex = 0xFFD96B43,
        subtleRingHex = 0xFF6B564B
    ),
    OBSIDIAN(
        id = "OBSIDIAN",
        displayName = "Obsidian",
        aliasClassName = "LauncherObsidian",
        bgColorHex = 0xFF0A0D12,
        primaryGlyphHex = 0xFFF2F5F7,
        accentHex = 0xFF3DD6C6,
        subtleRingHex = 0xFF3E4C5E
    ),
    VIOLET(
        id = "VIOLET",
        displayName = "Violet",
        aliasClassName = "LauncherViolet",
        bgColorHex = 0xFF24113E,
        primaryGlyphHex = 0xFFFAF6FF,
        accentHex = 0xFFFF5C9A,
        subtleRingHex = 0xFF684299
    ),
    BOTANICAL(
        id = "BOTANICAL",
        displayName = "Botanical",
        aliasClassName = "LauncherBotanical",
        bgColorHex = 0xFF152820,
        primaryGlyphHex = 0xFFF1F6F0,
        accentHex = 0xFF6FD096,
        subtleRingHex = 0xFF3F6B57
    ),
    MONO(
        id = "MONO",
        displayName = "Mono",
        aliasClassName = "LauncherMono",
        bgColorHex = 0xFFFAFAFA,
        primaryGlyphHex = 0xFF111111,
        accentHex = 0xFF525252,
        subtleRingHex = 0xFFB4B4BC
    );

    companion object {
        private const val MANIFEST_NAMESPACE = "com.example"

        fun fromId(id: String): AppIconOption =
            entries.firstOrNull { it.id == id } ?: EMBER

        /**
         * Enables the newly chosen alias BEFORE disabling previous ones so the app
         * never temporarily disappears from the launcher.
         */
        fun apply(context: Context, option: AppIconOption): Boolean = runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val target = ComponentName(pkg, "$MANIFEST_NAMESPACE.${option.aliasClassName}")

            pm.setComponentEnabledSetting(
                target,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            entries.forEach { other ->
                if (other != option) {
                    val comp = ComponentName(pkg, "$MANIFEST_NAMESPACE.${other.aliasClassName}")
                    pm.setComponentEnabledSetting(
                        comp,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            true
        }.getOrDefault(false)
    }
}

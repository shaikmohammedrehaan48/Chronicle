package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AppPreferences
import com.example.ui.theme.MoodThemeRegistry
import com.example.ui.theme.ThemeTemplate
import com.example.util.DateUtils

@Composable
fun ThemesScreen(
    activeTemplate: ThemeTemplate,
    preferences: AppPreferences,
    isPinEnabled: Boolean,
    isBackupBusy: Boolean = false,
    onSelectTemplate: (ThemeTemplate) -> Unit,
    onToggleMondayStart: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleHidePreview: (Boolean) -> Unit = {},
    onOpenPinSettings: () -> Unit,
    onExportZip: (() -> java.io.OutputStream) -> Unit = {},
    onImportZip: (() -> java.io.InputStream) -> Unit = {},
    onExportJson: ((String) -> Unit) -> Unit,
    onExportCsv: ((String) -> Unit) -> Unit,
    onImportJson: (() -> String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportJson { content ->
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open output stream")
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportCsv { content ->
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open output stream")
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportJson {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: error("Cannot read backup file")
            }
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportZip {
                context.contentResolver.openOutputStream(uri) ?: error("Cannot open output stream")
            }
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportZip {
                context.contentResolver.openInputStream(uri) ?: error("Cannot read ZIP archive")
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
    ) {
        item(key = "header") {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                Text(
                    text = stringResource(R.string.themes_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.themes_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }

        items(
            items = ThemeTemplate.entries,
            key = { it.id },
            contentType = { "theme_row" }
        ) { template ->
            MoodThemeRow(
                template = template,
                isSelected = template == activeTemplate,
                onClick = { onSelectTemplate(template) }
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "prefs_title") {
            Text(
                text = stringResource(R.string.prefs_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 4.dp)
            )
        }

        item(key = "pref_monday") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleMondayStart(!preferences.weekStartsOnMonday) }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pref_monday_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.pref_monday_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.weekStartsOnMonday,
                    onCheckedChange = onToggleMondayStart,
                    modifier = Modifier.testTag("week_start_switch")
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "pref_haptics") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleHaptics(!preferences.hapticsEnabled) }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pref_haptics_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.pref_haptics_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.hapticsEnabled,
                    onCheckedChange = onToggleHaptics,
                    modifier = Modifier.testTag("haptics_switch")
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "privacy_lock_title") {
            Text(
                text = stringResource(R.string.privacy_lock_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 4.dp)
            )
        }

        item(key = "privacy_pin_lock") {
            BackupActionRow(
                icon = Icons.Outlined.Lock,
                title = stringResource(R.string.app_lock_title),
                subtitle = stringResource(
                    if (isPinEnabled) R.string.app_lock_enabled_subtitle
                    else R.string.app_lock_disabled_subtitle
                ),
                testTag = "pin_lock_settings_row",
                onClick = onOpenPinSettings
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "privacy_hide_preview") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleHidePreview(!preferences.hideScreenPreview) }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pref_hide_preview_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.pref_hide_preview_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.hideScreenPreview,
                    onCheckedChange = onToggleHidePreview,
                    modifier = Modifier.testTag("hide_preview_switch")
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "backup_title") {
            Text(
                text = stringResource(R.string.backup_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 4.dp)
            )
            if (isBackupBusy) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                )
            }
        }

        item(key = "backup_export_zip") {
            BackupActionRow(
                icon = Icons.Outlined.CloudUpload,
                title = stringResource(R.string.backup_export_zip_title),
                subtitle = stringResource(R.string.backup_export_zip_subtitle),
                testTag = "export_zip_button",
                enabled = !isBackupBusy,
                onClick = {
                    val today = DateUtils.isoDateLabel(DateUtils.todayEpochDay())
                    exportZipLauncher.launch("chronicle-full-backup-$today.zip")
                }
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "backup_import_zip") {
            BackupActionRow(
                icon = Icons.Outlined.CloudDownload,
                title = stringResource(R.string.backup_import_zip_title),
                subtitle = stringResource(R.string.backup_import_zip_subtitle),
                testTag = "import_zip_button",
                enabled = !isBackupBusy,
                onClick = {
                    importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                }
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "backup_export_json") {
            BackupActionRow(
                icon = Icons.Outlined.CloudUpload,
                title = stringResource(R.string.backup_export_json_title),
                subtitle = stringResource(R.string.backup_export_json_subtitle),
                testTag = "export_json_button",
                enabled = !isBackupBusy,
                onClick = {
                    val today = DateUtils.isoDateLabel(DateUtils.todayEpochDay())
                    exportJsonLauncher.launch("chronicle-backup-$today.json")
                }
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "backup_import_json") {
            BackupActionRow(
                icon = Icons.Outlined.CloudDownload,
                title = stringResource(R.string.backup_import_json_title),
                subtitle = stringResource(R.string.backup_import_json_subtitle),
                testTag = "import_json_button",
                enabled = !isBackupBusy,
                onClick = {
                    importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                }
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "backup_export_csv") {
            BackupActionRow(
                icon = Icons.Outlined.TableChart,
                title = stringResource(R.string.backup_export_csv_title),
                subtitle = stringResource(R.string.backup_export_csv_subtitle),
                testTag = "export_csv_button",
                enabled = !isBackupBusy,
                onClick = {
                    val today = DateUtils.isoDateLabel(DateUtils.todayEpochDay())
                    exportCsvLauncher.launch("chronicle-entries-$today.csv")
                }
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        item(key = "privacy") {
            Text(
                text = stringResource(R.string.privacy_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
            )
        }
    }
}

@Composable
private fun BackupActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MoodThemeRow(
    template: ThemeTemplate,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val spec = remember(template) { MoodThemeRegistry.get(template) }
    val bgColor = spec.colorScheme.background
    val accent = spec.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.background
            )
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag("theme_card_${template.id.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
                .border(1.dp, spec.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Aa",
                style = spec.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = template.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = template.personalityTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = template.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            spec.tokens.swatchColors.take(3).forEach { swatch ->
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.width(2.dp))

        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected theme",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

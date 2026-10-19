package com.origaminotes.app.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.origaminotes.app.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.data.CompletedPlacement
import com.origaminotes.app.ui.MAX_LIST_PREVIEW_ITEMS
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.app.ui.theme.OrigamiAccents

@Composable
fun SettingsScreen(
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    confirmLinkOpen: Boolean,
    onResetLinkConfirm: () -> Unit,
    completedTaskPlacement: CompletedPlacement,
    onCompletedTaskPlacementChange: (CompletedPlacement) -> Unit,
    completedListPlacement: CompletedPlacement,
    onCompletedListPlacementChange: (CompletedPlacement) -> Unit,
    listPreviewItems: Int,
    onListPreviewItemsChange: (Int) -> Unit,
    onExport: (Context, Uri) -> Unit,
    onImport: (Context, Uri) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExport(context, uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImport(context, uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        // ── Top bar ─────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                "Settings",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // ── Appearance ───────────────────────────────────────────────────────────
        SettingsSectionLabel("APPEARANCE")

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Theme",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThemeChip(
                        label = "Dark",
                        icon = Icons.Default.DarkMode,
                        selected = isDarkTheme,
                        onClick = { onThemeChange(true) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeChip(
                        label = "Light",
                        icon = Icons.Default.LightMode,
                        selected = !isDarkTheme,
                        onClick = { onThemeChange(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // ── Lists preferences ────────────────────────────────────────────────────
        SettingsSectionLabel("LISTS PREFERENCES")

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column {
                PlacementSetting(
                    title = "Done tasks",
                    subtitle = "Where a ticked task goes on a Task board",
                    selected = completedTaskPlacement,
                    onSelect = onCompletedTaskPlacementChange
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                )
                PlacementSetting(
                    title = "Done list items",
                    subtitle = "Where a ticked item goes in a List",
                    selected = completedListPlacement,
                    onSelect = onCompletedListPlacementChange
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                )
                PreviewItemsSetting(selected = listPreviewItems, onSelect = onListPreviewItemsChange)
            }
        }

        Spacer(Modifier.height(24.dp))

        // ── Links ────────────────────────────────────────────────────────────────
        SettingsSectionLabel("LINKS")

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            SettingsActionRow(
                icon = Icons.Default.Link,
                title = "Confirm before opening links",
                subtitle = if (confirmLinkOpen) {
                    "Currently asking every time"
                } else {
                    "Turned off — tap to start asking again"
                },
                iconTint = if (confirmLinkOpen) OrigamiAccents.ink else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onResetLinkConfirm
            )
        }

        Spacer(Modifier.height(24.dp))

        // ── Data ─────────────────────────────────────────────────────────────────
        SettingsSectionLabel("DATA")

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column {
                SettingsActionRow(
                    icon = Icons.Default.Upload,
                    title = "Export notes",
                    subtitle = "Save all notes and folders to a JSON backup file",
                    iconTint = OrigamiAccents.ink,
                    onClick = { exportLauncher.launch("oxynotes_backup.json") }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                )
                SettingsActionRow(
                    icon = Icons.Default.Download,
                    title = "Import notes",
                    subtitle = "Restore from a previously exported backup file",
                    iconTint = OrigamiAccents.ink,
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        Text(
            text = "Version: ${stringResource(R.string.app_version)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))
    }
}

/** How many items a list or task card shows on the main screen, with the pinned exception spelled out. */
@Composable
private fun PreviewItemsSetting(selected: Int, onSelect: (Int) -> Unit) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("Preview items", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(
            "How many items a List or Task card shows on the main screen — a List in its own order, a Task board by importance",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..MAX_LIST_PREVIEW_ITEMS).forEach { count ->
                ThemeChip(
                    label = count.toString(),
                    icon = null,
                    selected = count == selected,
                    onClick = { onSelect(count) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Pinned notes follow their own size instead: Square fits about two items, Wide one, Tall and Full as many as their room allows.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Both placement rows are the same control twice, so they are one composable used twice. */
@Composable
private fun PlacementSetting(
    title: String,
    subtitle: String,
    selected: CompletedPlacement,
    onSelect: (CompletedPlacement) -> Unit
) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompletedPlacement.entries.forEach { option ->
                ThemeChip(
                    label = option.label,
                    icon = null,
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(label: String) {
    Text(
        label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
    )
}

@Composable
private fun ThemeChip(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg     = if (selected) OxygenAccent else MaterialTheme.colorScheme.surfaceVariant
    val fg     = if (selected) OrigamiAccents.onAccent else MaterialTheme.colorScheme.onSurfaceVariant
    val border = if (selected) OxygenAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(18.dp))
            }
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = fg)
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

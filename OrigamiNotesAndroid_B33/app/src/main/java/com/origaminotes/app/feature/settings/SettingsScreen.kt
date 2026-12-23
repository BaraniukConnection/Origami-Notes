package com.origaminotes.app.feature.settings

import java.time.LocalDate
import com.origaminotes.core.model.MediaMode
import com.origaminotes.app.files.MediaFolder
import com.origaminotes.app.files.CreateFile
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.filled.Folder
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.R
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.data.AppSettings
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.DarkStyle

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onNavigateBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()
    val app = LocalContext.current.applicationContext

    val exportLauncher = rememberLauncherForActivityResult(
        contract = CreateFile()
    ) { uri -> if (uri != null) viewModel.exportTo(app, uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importFrom(app, uri) }

    // The choice that asked for a folder: it takes effect once there is one.
    var modeForFolder by rememberSaveable { mutableStateOf(MediaMode.COPY) }
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { tree -> if (tree != null) viewModel.setMediaFolder(app, tree, modeForFolder) }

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
            Text("Settings", style = OxygenType.screenTitle, color = MaterialTheme.colorScheme.onBackground)
        }

        // ── Appearance ───────────────────────────────────────────────────────────
        SettingsSectionLabel("APPEARANCE")

        SettingsCard {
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
                        selected = settings.darkTheme,
                        onClick = { viewModel.setDarkTheme(true) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeChip(
                        label = "Light",
                        icon = Icons.Default.LightMode,
                        selected = !settings.darkTheme,
                        onClick = { viewModel.setDarkTheme(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
                // The dark theme's grounds: only while it is on, so the light theme stays one choice.
                AnimatedVisibility(visible = settings.darkTheme) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Dark style",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DarkStyle.entries.forEach { style ->
                                ThemeChip(
                                    label = style.label,
                                    icon = null,
                                    selected = settings.darkStyle == style,
                                    onClick = { viewModel.setDarkStyle(style) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // ── Lists preferences ────────────────────────────────────────────────────
        SettingsSectionLabel("LISTS PREFERENCES")

        SettingsCard {
            Column {
                PlacementSetting(
                    title = "Done tasks",
                    subtitle = "Where a ticked task goes on a Task board",
                    selected = settings.completedTaskPlacement,
                    onSelect = viewModel::setCompletedTaskPlacement
                )
                SettingsDivider()
                PlacementSetting(
                    title = "Done list items",
                    subtitle = "Where a ticked item goes in a List",
                    selected = settings.completedListPlacement,
                    onSelect = viewModel::setCompletedListPlacement
                )
                SettingsDivider()
                PreviewItemsSetting(selected = settings.listPreviewItems, onSelect = viewModel::setListPreviewItems)
            }
        }

        Spacer(Modifier.height(24.dp))

        // ── Links ────────────────────────────────────────────────────────────────
        SettingsSectionLabel("LINKS")

        SettingsCard {
            SettingsActionRow(
                icon = Icons.Default.Link,
                title = "Confirm before opening links",
                subtitle = if (settings.confirmLinkOpen) {
                    "Currently asking every time"
                } else {
                    "Turned off — tap to start asking again"
                },
                iconTint = if (settings.confirmLinkOpen) OrigamiAccents.ink else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = viewModel::resetLinkConfirm
            )
        }

        Spacer(Modifier.height(24.dp))

        // ── Media ────────────────────────────────────────────────────────────────
        SettingsSectionLabel("MEDIA")

        SettingsCard {
            Column {
                MediaSetting(
                    selected = settings.mediaMode,
                    onSelect = { mode ->
                        if (mode == MediaMode.KEEP || settings.mediaFolder != null) viewModel.setMediaMode(mode)
                        else { modeForFolder = mode; folderLauncher.launch(MediaFolder.Documents) }
                    }
                )
                val folder = settings.mediaFolder
                if (folder != null && settings.mediaMode != MediaMode.KEEP) {
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Default.Folder,
                        title = "Media folder",
                        subtitle = MediaFolder.label(Uri.parse(folder)) + " — tap to choose another place",
                        iconTint = OrigamiAccents.ink,
                        onClick = { modeForFolder = settings.mediaMode; folderLauncher.launch(MediaFolder.Documents) }
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // ── Data ─────────────────────────────────────────────────────────────────
        SettingsSectionLabel("DATA")

        SettingsCard {
            Column {
                SettingsActionRow(
                    icon = Icons.Default.Upload,
                    title = "Export notes",
                    subtitle = viewModel.busy ?: "Save all notes, folders and media to one .oaf file",
                    iconTint = OrigamiAccents.ink,
                    onClick = { exportLauncher.launch(CreateFile.Request("OrigamiNotes ${LocalDate.now()}.oaf", CreateFile.BYTES)) }
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Default.Download,
                    title = "Import notes",
                    subtitle = "Open an .oaf file, or a JSON backup from an earlier version",
                    iconTint = OrigamiAccents.ink,
                    onClick = { importLauncher.launch(arrayOf("*/*")) }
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
            (1..AppSettings.MAX_LIST_PREVIEW_ITEMS).forEach { count ->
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

/** What happens to a photo, video or sound put in a note, with the chosen way spelled out. */
@Composable
private fun MediaSetting(selected: MediaMode, onSelect: (MediaMode) -> Unit) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("Media in notes", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(selected.detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MediaMode.entries.forEach { mode ->
                ThemeChip(
                    label = mode.label,
                    icon = null,
                    selected = mode == selected,
                    onClick = { onSelect(mode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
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

/** The rounded panel each group of settings sits in. */
@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        content = content
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = OrigamiAccents.colors.line
    )
}

@Composable
private fun SettingsSectionLabel(label: String) {
    Text(
        label,
        style = OxygenType.overline,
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
    // A choice among a few (Vision Chip): the chosen one green, bold and with a check — on light
    // grounds the green alone differs from an idle chip by less than 3:1.
    val c = OrigamiAccents.colors
    val shape = RoundedCornerShape(12.dp)
    val fg = if (selected) c.onAccent else c.inkMuted
    val shownIcon = if (selected) Icons.Default.Check else icon

    Box(
        modifier = modifier
            .clip(shape)
            .then(if (selected) Modifier else Modifier.border(1.dp, c.line, shape))
            .background(if (selected) c.accent else c.surfaceVariant)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (shownIcon != null) Icon(shownIcon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(
                label,
                style = OxygenType.label.copy(fontSize = 14.sp),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = fg
            )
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

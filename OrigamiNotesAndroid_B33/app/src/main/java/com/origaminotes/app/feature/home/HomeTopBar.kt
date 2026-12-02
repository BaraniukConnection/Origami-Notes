package com.origaminotes.app.feature.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.origaminotes.app.ui.common.collectFullPressAsState
import com.origaminotes.app.ui.theme.OrigamiMotion
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import com.origaminotes.app.ui.common.OxygenDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.model.Folder
import com.origaminotes.core.model.NoteSortMode

/**
 * Search, the folder chips and Settings. On the Dashboard the chips are the way around the
 * folders: the current level in the first row, the open folder's sub-folders in the second, next
 * to the sort control. On Branches the tree itself does that job, so only the buttons remain.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeTopBar(
    folders: List<Folder>,
    selectedFolder: Folder?,
    onFolderSelect: (Folder?) -> Unit,
    searchQuery: String,
    isSearchActive: Boolean,
    onSearchToggle: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    tab: HomeTab,
    sortMode: NoteSortMode,
    onSortModeChange: (NoteSortMode) -> Unit,
    onSettingsClick: () -> Unit,
    /** A folder chip was long-pressed: the folder menu opens on it. */
    onFolderLongPress: (folder: Folder, anchor: Offset, bounds: Rect) -> Unit
) {
    val currentLevelFolders = remember(folders, selectedFolder) {
        folders.filter { it.parentId == selectedFolder?.parentId }.sortedBy { it.sortOrder }
    }
    val childFolders = remember(folders, selectedFolder) {
        if (selectedFolder != null) folders.filter { it.parentId == selectedFolder.id }.sortedBy { it.sortOrder }
        else emptyList()
    }
    val parentFolder = remember(folders, selectedFolder) {
        folders.firstOrNull { it.id == selectedFolder?.parentId }
    }
    // Home is a sibling of the root folders, so its chip only shows at their level.
    val showHomeChip = selectedFolder?.parentId == null
    val onDashboard = tab == HomeTab.DASHBOARD

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        if (isSearchActive) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RoundBarButton(Icons.Default.Close, onClick = onSearchToggle, tint = MaterialTheme.colorScheme.onSurface)
                TextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = { Text("Search all notes…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = OrigamiAccents.ink) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor   = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContainerColor  = MaterialTheme.colorScheme.surfaceVariant,
                        focusedIndicatorColor   = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(28.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RoundBarButton(Icons.Default.Search, onClick = onSearchToggle)
                if (onDashboard && selectedFolder != null) {
                    RoundBarButton(Icons.AutoMirrored.Filled.ArrowBack, onClick = { onFolderSelect(parentFolder) })
                }

                if (onDashboard) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        if (showHomeChip) {
                            item {
                                FolderChip(
                                    label = "Home",
                                    selected = selectedFolder == null,
                                    onClick = { onFolderSelect(null) }
                                )
                            }
                        }
                        items(currentLevelFolders, key = { it.id }) { folder ->
                            FolderChip(
                                label = folder.name,
                                selected = selectedFolder?.id == folder.id,
                                onClick = { onFolderSelect(folder) },
                                onLongPress = { anchor, bounds -> onFolderLongPress(folder, anchor, bounds) }
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                RoundBarButton(Icons.Default.Settings, onClick = onSettingsClick)
            }

            // Child chips and the sort control share one row: on their own each would cost a
            // full line, and the pair of them was eating too much of the screen.
            if (onDashboard) {
                val hasChildren = childFolders.isNotEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasChildren) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            items(childFolders, key = { it.id }) { child ->
                                FolderChip(
                                    label = child.name, selected = false, onClick = { onFolderSelect(child) },
                                    onLongPress = { anchor, bounds -> onFolderLongPress(child, anchor, bounds) }
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    SortSelector(
                        sortMode = sortMode,
                        onSortModeChange = onSortModeChange,
                        compact = hasChildren
                    )
                }
            }
        }
    }
}

/** The round buttons at either end of the bar. */
@Composable
private fun RoundBarButton(icon: ImageVector, onClick: () -> Unit, tint: Color = OrigamiAccents.ink) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/**
 * A folder chip (Vision Chip): idle `surface-variant` / `ink-muted`; selected `accent` /
 * `on-accent`, bold, with a leading check — on light grounds the green fill alone differs from
 * an idle chip by less than 3:1.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    /** Home has no menu, so no long press. */
    onLongPress: ((anchor: Offset, bounds: Rect) -> Unit)? = null
) {
    val c = OrigamiAccents.colors
    val haptics = LocalHapticFeedback.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    // Pressed, a chip does what the island's tab pills do: it widens a little and squares off,
    // on the same springs, and a quick tap plays the whole of it.
    val motion = OrigamiMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectFullPressAsState()
    val corner by animateDpAsState(
        if (pressed) ChipPressedCorner else ChipCorner,
        if (pressed) motion.spatialFast() else motion.spatial(),
        label = "chipCorner"
    )
    val sidePadding by animateDpAsState(if (pressed) 18.dp else 14.dp, motion.livelyFast(), label = "chipWidth")
    val shape = RoundedCornerShape(corner)
    Row(
        modifier = Modifier
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .clip(shape)
            .background(if (selected) c.accent else c.surfaceVariant, shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongPress?.let { open ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        open(bounds.center, bounds)
                    }
                }
            )
            .padding(horizontal = sidePadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (selected) Icon(Icons.Default.Check, null, tint = c.onAccent, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            color = if (selected) c.onAccent else c.inkMuted,
            style = OxygenType.label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

/** A chip at rest is a full pill (its height is 36); pressed, it squares to `radius-md`. */
private val ChipCorner = 18.dp
private val ChipPressedCorner = 10.dp

/**
 * Sort control living under the Settings button.
 *
 * [compact] collapses it to a filter icon — used when child-folder chips share the row, so the
 * two together cost one line instead of two.
 */
@Composable
private fun SortSelector(
    sortMode: NoteSortMode,
    onSortModeChange: (NoteSortMode) -> Unit,
    compact: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "sortChevron"
    )

    // Wraps the control tightly so the menu drops directly beneath it rather than
    // beneath a full-width parent.
    Box {
        if (compact) {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            ) {
                Icon(
                    Icons.Default.FilterList,
                    contentDescription = "Sorted by ${sortMode.label}",
                    tint = OrigamiAccents.ink,
                    modifier = Modifier.size(19.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Sorted by ",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                Text(
                    text = sortMode.label,
                    color = OrigamiAccents.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = "Change sort order",
                    tint = OrigamiAccents.ink,
                    modifier = Modifier.size(18.dp).rotate(chevronAngle)
                )
            }
        }

        OxygenDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            NoteSortMode.entries.forEach { mode ->
                val isCurrent = mode == sortMode
                DropdownMenuItem(
                    text = {
                        Text(
                            mode.label,
                            color = if (isCurrent) OrigamiAccents.ink else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (isCurrent) {
                        { Icon(Icons.Default.Check, null, tint = OrigamiAccents.ink, modifier = Modifier.size(18.dp)) }
                    } else null,
                    onClick = { onSortModeChange(mode); expanded = false }
                )
            }
        }
    }
}

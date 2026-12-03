package com.origaminotes.app.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.origaminotes.app.ui.common.Fill
import com.origaminotes.app.ui.common.pane
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Widgets
import com.origaminotes.app.feature.editor.blocks.InsertKind
import com.origaminotes.app.ui.common.OxygenDropdownMenu
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.ui.theme.MarkColors
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent

/** Text sizes offered by the toolbar's size menu. */
enum class EditorTextSize(val label: String, val sp: Int) {
    SMALL("Small", 13),
    NORMAL("Normal", 16),
    LARGE("Large", 20),
    HUGE("Huge", 26)
}

/**
 * Which formatting marks are active for the current selection / insertion point.
 * Held by the editor screen so the toolbar itself stays stateless.
 */
data class EditorFormatState(
    val size: EditorTextSize = EditorTextSize.NORMAL,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val textColor: Color? = null,
    val highlightColor: Color? = null
)


/** The user's colours (`mark-*`), shared by the text-color and highlight pickers. */
private val FormatPalette = MarkColors

/**
 * The formatting island, floating above the keyboard: the text tools on a solid `surface` pill in
 * the theme's own colour (light in light, dark in dark — Vision 2 SourApple, no glass), and Insert
 * on a green disc at the right end.
 *
 * The pill scrolls sideways: the text tools do not fit across a phone at a comfortable touch
 * size, and shrinking them below 40dp would break the minimum tap target.
 */
@Composable
fun EditorToolbar(
    state: EditorFormatState,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrikethrough: () -> Unit,
    onPickSize: (EditorTextSize) -> Unit,
    onPickTextColor: (Color?) -> Unit,
    onPickHighlight: (Color?) -> Unit,
    onLinkNote: () -> Unit,
    onLinkWeb: () -> Unit,
    /** One of the Insert menu's kinds was picked. */
    onInsert: (InsertKind) -> Unit,
    modifier: Modifier = Modifier
) {
    var sizeMenuOpen by remember { mutableStateOf(false) }
    var textColorMenuOpen by remember { mutableStateOf(false) }
    var highlightMenuOpen by remember { mutableStateOf(false) }
    var insertMenuOpen by remember { mutableStateOf(false) }

    // Two pieces, as the Home island is: the text tools in a `surface` pill that scrolls inside
    // itself, and Insert on its own green disc at the right end.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
    Row(
        modifier = Modifier
            .weight(1f)
            .height(IslandHeight)
            .pane(Fill.surface, CircleShape)
            .clip(CircleShape)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        // Wide enough that the active-state rounded square never touches its neighbour.
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // ── Size ────────────────────────────────────────────────────────────
        Box {
            ToolbarButton(
                icon = Icons.Default.FormatSize,
                label = "Text size (${state.size.label})",
                active = state.size != EditorTextSize.NORMAL,
                onClick = { sizeMenuOpen = true }
            )
            OxygenDropdownMenu(
                expanded = sizeMenuOpen,
                onDismissRequest = { sizeMenuOpen = false }
            ) {
                EditorTextSize.entries.forEach { size ->
                    val isCurrent = size == state.size
                    DropdownMenuItem(
                        text = {
                            Text(
                                size.label,
                                fontSize = size.sp.sp,
                                color = if (isCurrent) OrigamiAccents.colors.accentInk else OrigamiAccents.colors.ink,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = { onPickSize(size); sizeMenuOpen = false }
                    )
                }
            }
        }

        ToolbarDivider()

        // ── Character styles ────────────────────────────────────────────────
        ToolbarButton(Icons.Default.FormatBold, "Bold", state.bold, onClick = onToggleBold)
        ToolbarButton(Icons.Default.FormatItalic, "Italic", state.italic, onClick = onToggleItalic)
        ToolbarButton(Icons.Default.FormatUnderlined, "Underline", state.underline, onClick = onToggleUnderline)
        ToolbarButton(Icons.Default.FormatStrikethrough, "Strikethrough", state.strikethrough, onClick = onToggleStrikethrough)

        ToolbarDivider()

        // ── Colors: text and highlight are separate pickers ─────────────────
        Box {
            ToolbarButton(
                icon = Icons.Default.FormatColorText,
                label = "Text color",
                active = state.textColor != null,
                swatch = state.textColor,
                onClick = { textColorMenuOpen = true }
            )
            ColorPickerMenu(
                expanded = textColorMenuOpen,
                selected = state.textColor,
                onDismiss = { textColorMenuOpen = false },
                onPick = { onPickTextColor(it); textColorMenuOpen = false }
            )
        }
        Box {
            ToolbarButton(
                icon = Icons.Default.FormatColorFill,
                label = "Highlight color",
                active = state.highlightColor != null,
                swatch = state.highlightColor,
                onClick = { highlightMenuOpen = true }
            )
            ColorPickerMenu(
                expanded = highlightMenuOpen,
                selected = state.highlightColor,
                onDismiss = { highlightMenuOpen = false },
                onPick = { onPickHighlight(it); highlightMenuOpen = false }
            )
        }

        ToolbarDivider()

        // ── Insert ──────────────────────────────────────────────────────────
        ToolbarButton(Icons.Default.AddLink, "Link to note", false, onClick = onLinkNote)
        ToolbarButton(Icons.Default.Language, "Link to web page", false, onClick = onLinkWeb)
    }

        // ── Insert, the right end ───────────────────────────────────────────
        Box {
            Box(
                modifier = Modifier
                    .size(IslandHeight)
                    .pane(Fill.accent, CircleShape)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = { insertMenuOpen = true }),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Widgets, contentDescription = "Insert", tint = OrigamiAccents.onAccent, modifier = Modifier.size(24.dp))
            }
            OxygenDropdownMenu(expanded = insertMenuOpen, onDismissRequest = { insertMenuOpen = false }) {
                InsertKind.entries.forEach { kind ->
                    DropdownMenuItem(
                        text = { Text(kind.label) },
                        leadingIcon = { Icon(kind.icon, contentDescription = null, tint = OrigamiAccents.ink) },
                        onClick = { insertMenuOpen = false; onInsert(kind) }
                    )
                }
            }
        }
    }
}

/** The island's height: the tools' pill and the Insert disc. */
private val IslandHeight = 54.dp

@Composable
private fun ToolbarButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    swatch: Color? = null,
    onClick: () -> Unit
) {
    val c = OrigamiAccents.colors
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(42.dp)
            .background(
                color = if (active) c.accentSoft else Color.Transparent,
                shape = RoundedCornerShape(10.dp) // radius-sm
            )
    ) {
        Box(contentAlignment = Alignment.BottomCenter) {
            // On the `surface` island: `ink` idle, `accent-ink` on `accent-soft` when on — the icon
            // changes as well as the fill, so the state never rests on the fill alone.
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) c.accentInk else c.ink,
                modifier = Modifier.size(21.dp)
            )
            // A chosen colour shows as a bar under the icon, not as the icon's tint: several
            // mark colours (slate, purple) would not read on the strip.
            if (swatch != null) {
                Box(
                    Modifier
                        .offset(y = 5.dp)
                        .size(width = 18.dp, height = 3.dp)
                        .background(swatch, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(22.dp)
            .background(OrigamiAccents.colors.line)
    )
}

@Composable
private fun BoxScope.ColorPickerMenu(
    expanded: Boolean,
    selected: Color?,
    onDismiss: () -> Unit,
    onPick: (Color?) -> Unit
) {
    OxygenDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = {
                Text(
                    "None",
                    color = OrigamiAccents.colors.ink,
                    fontWeight = if (selected == null) FontWeight.SemiBold else FontWeight.Normal
                )
            },
            onClick = { onPick(null) }
        )
        // Three rows of three keep the menu compact instead of nine stacked items.
        FormatPalette.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(if (color == selected) 30.dp else 26.dp)
                            .background(color, CircleShape)
                    ) {
                        IconButton(onClick = { onPick(color) }, modifier = Modifier.size(30.dp)) {}
                    }
                }
            }
        }
    }
}

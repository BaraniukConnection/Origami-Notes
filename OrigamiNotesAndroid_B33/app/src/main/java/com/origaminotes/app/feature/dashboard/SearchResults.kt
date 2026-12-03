package com.origaminotes.app.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.origaminotes.app.ui.theme.BottomBarInset
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenType
import com.origaminotes.core.logic.SearchHit
import com.origaminotes.core.model.CompletedPlacement
import com.origaminotes.core.model.Note

/**
 * What a search finds across the whole app: one column of note cards, each under the folder it
 * lives in ("Food > Home", or Home), so a result says where it is before it is opened.
 */
@Composable
fun SearchResults(
    hits: List<SearchHit>,
    onNoteClick: (Long) -> Unit,
    onContextMenu: (note: Note, anchor: Offset, bounds: Rect) -> Unit,
    previewItems: Int,
    taskPlacement: CompletedPlacement,
    listPlacement: CompletedPlacement
) {
    if (hits.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
            Text(
                "Nothing found",
                color = OrigamiAccents.colors.inkMuted,
                style = OxygenType.body,
                textAlign = TextAlign.Center
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = BottomBarInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(hits, key = { it.note.id }) { hit ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FolderPath(hit.folderPath)
                NoteCard(
                    note = hit.note,
                    onClick = { onNoteClick(hit.note.id) },
                    onLongPress = { anchor, bounds -> onContextMenu(hit.note, anchor, bounds) },
                    modifier = Modifier.fillMaxWidth(),
                    previewItems = previewItems,
                    taskPlacement = taskPlacement,
                    listPlacement = listPlacement
                )
            }
        }
    }
}

@Composable
private fun FolderPath(path: String?) {
    val muted = OrigamiAccents.colors.inkMuted
    Row(
        modifier = Modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            if (path == null) Icons.Default.Home else Icons.Default.Folder,
            contentDescription = null,
            tint = OrigamiAccents.ink,
            modifier = Modifier.size(14.dp)
        )
        Text(
            path ?: "Home",
            color = muted,
            style = OxygenType.caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

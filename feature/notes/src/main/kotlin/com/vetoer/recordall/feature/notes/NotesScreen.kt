package com.vetoer.recordall.feature.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vetoer.recordall.core.data.NoteRepository
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.ui.theme.LocalRecordColors

private sealed interface NoteEditorTarget {
    data object Add : NoteEditorTarget
    data class Edit(val note: NoteUi) : NoteEditorTarget
}

@Composable
fun NotesRoute(
    noteRepository: NoteRepository,
    recordRepository: RecordRepository,
    modifier: Modifier = Modifier
) {
    val viewModel: NotesViewModel = viewModel(
        factory = NotesViewModel.factory(noteRepository, recordRepository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var editorTarget by remember { mutableStateOf<NoteEditorTarget?>(null) }

    NotesScreen(
        uiState = uiState,
        onAddNote = { editorTarget = NoteEditorTarget.Add },
        onEditNote = { editorTarget = NoteEditorTarget.Edit(it) },
        onTogglePin = { note -> viewModel.togglePin(note.id, !note.pinned) },
        onDeleteNote = { viewModel.deleteNote(it.id) },
        modifier = modifier
    )

    editorTarget?.let { target ->
        val editing = (target as? NoteEditorTarget.Edit)?.note
        NoteEditorDialog(
            title = if (editing == null) "新建笔记" else "编辑笔记",
            confirmLabel = "保存",
            linkableItems = uiState.linkableItems,
            initialTitle = editing?.title.orEmpty(),
            initialBody = editing?.body.orEmpty(),
            initialLinkedItemId = editing?.linkedItemId,
            initialPinned = editing?.pinned ?: false,
            onDismiss = { editorTarget = null },
            onConfirm = { noteTitle, body, linkedItemId, pinned ->
                editorTarget = null
                if (editing == null) {
                    viewModel.addNote(noteTitle, body, linkedItemId, pinned)
                } else {
                    viewModel.updateNote(editing.id, noteTitle, body, linkedItemId, pinned)
                }
            }
        )
    }
}

@Composable
fun NotesScreen(
    uiState: NotesUiState,
    onAddNote: () -> Unit,
    onEditNote: (NoteUi) -> Unit,
    onTogglePin: (NoteUi) -> Unit,
    onDeleteNote: (NoteUi) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = uiState.notes.filter { note ->
        val q = searchQuery.trim()
        q.isBlank() ||
            note.title.contains(q, ignoreCase = true) ||
            note.body.contains(q, ignoreCase = true)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddNote,
                containerColor = LocalRecordColors.current.AccentPrimary,
                contentColor = LocalRecordColors.current.SurfaceBase,
                modifier = Modifier.semantics { contentDescription = "新建笔记" }
            ) {
                Text(text = "+", style = MaterialTheme.typography.headlineSmall)
            }
        },
        containerColor = LocalRecordColors.current.SurfaceCanvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalRecordColors.current.SurfaceCanvas)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 88.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(text = "搜索笔记") }
                )
            }

            when {
                uiState.isLoading && filtered.isEmpty() -> {
                    item { EmptyNotesMessage(title = "正在载入", body = "本地笔记马上就来。") }
                }

                filtered.isEmpty() -> {
                    item {
                        EmptyNotesMessage(
                            title = if (uiState.notes.isEmpty()) "还没有笔记" else "暂无匹配笔记",
                            body = if (uiState.notes.isEmpty()) "点右下角写第一条笔记。" else "换个关键词试试。"
                        )
                    }
                }

                else -> {
                    items(filtered, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            onClick = { onEditNote(note) },
                            onTogglePin = { onTogglePin(note) },
                            onEdit = { onEditNote(note) },
                            onDelete = { onDeleteNote(note) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteCard(
    note: NoteUi,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            ),
        color = LocalRecordColors.current.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(modifier = Modifier.padding(14.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.pinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "已置顶",
                            tint = LocalRecordColors.current.AccentAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = note.title.ifBlank { "(无标题)" },
                        color = LocalRecordColors.current.InkPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (note.body.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = note.body,
                        color = LocalRecordColors.current.InkSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3
                    )
                }
                note.linkedItemName?.let { name ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = LocalRecordColors.current.InkTertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = name,
                            color = LocalRecordColors.current.InkTertiary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "更多操作"
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (note.pinned) "取消置顶" else "置顶") },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("编辑") },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("删除") },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    title: String,
    confirmLabel: String,
    linkableItems: List<LinkItemUi>,
    initialTitle: String,
    initialBody: String,
    initialLinkedItemId: String?,
    initialPinned: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (title: String, body: String, linkedItemId: String?, pinned: Boolean) -> Unit
) {
    var noteTitle by remember { mutableStateOf(initialTitle) }
    var body by remember { mutableStateOf(initialBody) }
    var linkedItemId by remember { mutableStateOf(initialLinkedItemId) }
    var pinned by remember { mutableStateOf(initialPinned) }
    var linkMenuExpanded by remember { mutableStateOf(false) }

    val linkedName = linkableItems.firstOrNull { it.id == linkedItemId }?.name ?: "无关联"
    val canSave = noteTitle.isNotBlank() || body.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    label = { Text(text = "标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(text = "正文") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "关联事项",
                    color = LocalRecordColors.current.InkSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
                Box {
                    OutlinedButton(
                        onClick = { linkMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = linkedName)
                    }
                    DropdownMenu(
                        expanded = linkMenuExpanded,
                        onDismissRequest = { linkMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("无关联") },
                            onClick = {
                                linkedItemId = null
                                linkMenuExpanded = false
                            }
                        )
                        linkableItems.forEach { linkItem ->
                            DropdownMenuItem(
                                text = { Text(linkItem.name) },
                                onClick = {
                                    linkedItemId = linkItem.id
                                    linkMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "置顶",
                        color = LocalRecordColors.current.InkPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = { onConfirm(noteTitle, body, linkedItemId, pinned) }
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        }
    )
}

@Composable
private fun EmptyNotesMessage(
    title: String,
    body: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = LocalRecordColors.current.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = LocalRecordColors.current.InkPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                color = LocalRecordColors.current.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

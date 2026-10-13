package com.vetoer.recordall.feature.records

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vetoer.recordall.core.data.NoteRepository
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.ui.component.ItemOverviewRow
import com.vetoer.recordall.core.ui.component.RecordDialog
import com.vetoer.recordall.core.ui.component.RecordDialogIconTile
import com.vetoer.recordall.core.ui.component.RecordDialogSectionLabel
import com.vetoer.recordall.core.ui.component.RecordDialogSelectButton
import com.vetoer.recordall.core.ui.component.RecordDialogSwitchRow
import com.vetoer.recordall.core.ui.component.RecordDialogTextField
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.core.ui.theme.RecordAllTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private sealed interface ItemEditorTarget {
    data object Add : ItemEditorTarget
    data class Edit(val item: RecordItemUi) : ItemEditorTarget
}

private sealed interface EventEditorTarget {
    data class Add(val item: RecordItemUi) : EventEditorTarget
    data class Edit(val item: RecordItemUi, val event: EventRecordUi) : EventEditorTarget
}

private object RecordsRoutes {
    const val LIST = "list"
    const val ARCHIVED = "archived"
    const val DETAIL = "detail"
    const val ARG_ITEM_ID = "itemId"
}

/**
 * 记录首页及其内部页面。
 *
 * @param header 显示在摘要卡片和搜索框之间的插槽(例如用车卡片),内容需自带与下方的间距;
 * 参数是把反馈文案显示到记录页 snackbar 的回调。记录模块不需要知道插槽里是什么。
 */
@Composable
fun RecordsRoute(
    recordRepository: RecordRepository,
    noteRepository: NoteRepository,
    modifier: Modifier = Modifier,
    header: @Composable (showMessage: (String) -> Unit) -> Unit = {}
) {
    val viewModel: RecordsViewModel = viewModel(
        factory = RecordsViewModel.factory(recordRepository, noteRepository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val archivedItems by remember { viewModel.observeArchivedItems() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    var itemEditorTarget by remember { mutableStateOf<ItemEditorTarget?>(null) }
    var showQuickRecordDialog by remember { mutableStateOf(false) }
    var eventEditorTarget by remember { mutableStateOf<EventEditorTarget?>(null) }
    var eventPendingDelete by remember { mutableStateOf<EventRecordUi?>(null) }
    var itemPendingDelete by remember { mutableStateOf<RecordItemUi?>(null) }
    var itemDeleteResetRequest by remember { mutableStateOf(0) }

    fun showRecordFeedback(item: RecordItemUi, occurredDate: LocalDate = uiState.today) {
        scope.launch {
            snackbarHostState.showSnackbar("已记录 ${item.name} · ${formatMonthDay(occurredDate)}")
        }
    }

    NavHost(
        navController = navController,
        startDestination = RecordsRoutes.LIST,
        modifier = modifier
    ) {
        composable(RecordsRoutes.LIST) {
            RecordsScreen(
                uiState = uiState,
                archivedCount = archivedItems.size,
                snackbarHostState = snackbarHostState,
                onAddItem = { itemEditorTarget = ItemEditorTarget.Add },
                onQuickRecordRequested = { showQuickRecordDialog = true },
                onOpenItem = { id -> navController.navigate("${RecordsRoutes.DETAIL}/$id") },
                onOpenArchived = { navController.navigate(RecordsRoutes.ARCHIVED) },
                onSortModeChange = viewModel::setSortMode,
                onRecordItem = { item ->
                    viewModel.recordItem(item.id)
                    showRecordFeedback(item)
                },
                onDeleteItem = { item -> itemPendingDelete = item },
                itemDeleteResetRequest = itemDeleteResetRequest,
                header = {
                    header { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
                }
            )
        }

        composable(RecordsRoutes.ARCHIVED) {
            ArchivedScreen(
                items = archivedItems,
                snackbarHostState = snackbarHostState,
                onBack = { navController.popBackStack() },
                onOpenItem = { id -> navController.navigate("${RecordsRoutes.DETAIL}/$id") }
            )
        }

        composable(
            route = "${RecordsRoutes.DETAIL}/{${RecordsRoutes.ARG_ITEM_ID}}",
            arguments = listOf(navArgument(RecordsRoutes.ARG_ITEM_ID) { type = NavType.StringType })
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getString(RecordsRoutes.ARG_ITEM_ID)
            val selectedItem = itemId?.let { id ->
                uiState.items.firstOrNull { it.id == id }
                    ?: archivedItems.firstOrNull { it.id == id }
            }
            if (selectedItem == null) {
                LaunchedEffect(itemId) { navController.popBackStack() }
            } else {
                val selectedIsArchived = archivedItems.any { it.id == selectedItem.id }
                val detail by remember(selectedItem.id) {
                    viewModel.observeItemDetail(selectedItem.id)
                }.collectAsStateWithLifecycle(initialValue = RecordDetailUi())

                RecordDetailScreen(
                    item = selectedItem,
                    detail = detail,
                    isArchived = selectedIsArchived,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onRecordItem = { eventEditorTarget = EventEditorTarget.Add(selectedItem) },
                    onEditItem = { itemEditorTarget = ItemEditorTarget.Edit(selectedItem) },
                    onToggleArchive = {
                        viewModel.setItemArchived(selectedItem.id, archived = !selectedIsArchived)
                        val message = if (selectedIsArchived) "已取消归档 ${selectedItem.name}" else "已归档 ${selectedItem.name}"
                        navController.popBackStack()
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    },
                    onEditEvent = { event -> eventEditorTarget = EventEditorTarget.Edit(selectedItem, event) },
                    onDeleteEvent = { event -> eventPendingDelete = event }
                )
            }
        }
    }

    itemEditorTarget?.let { target ->
        val editing = (target as? ItemEditorTarget.Edit)?.item
        ItemEditorDialog(
            title = if (editing == null) "新增事项" else "编辑事项",
            confirmLabel = if (editing == null) "保存事项" else "保存修改",
            initialName = editing?.name.orEmpty(),
            initialColorKey = editing?.colorKey ?: AccentColorChoices.first(),
            initialIconKey = editing?.iconKey,
            initialDescription = editing?.description.orEmpty(),
            initialReminderDays = editing?.reminderThresholdDays,
            onDismiss = { itemEditorTarget = null },
            onConfirm = { name, colorKey, iconKey, description, reminderDays ->
                itemEditorTarget = null
                if (editing == null) {
                    viewModel.addItem(name, colorKey, iconKey, description, reminderDays)
                    scope.launch { snackbarHostState.showSnackbar("已新增 $name") }
                } else {
                    viewModel.updateItem(editing.id, name, colorKey, iconKey, description, reminderDays)
                    scope.launch { snackbarHostState.showSnackbar("已更新 $name") }
                }
            }
        )
    }

    if (showQuickRecordDialog) {
        QuickRecordDialog(
            items = uiState.items,
            onDismiss = { showQuickRecordDialog = false },
            onRecordItem = { item ->
                showQuickRecordDialog = false
                viewModel.recordItem(item.id)
                showRecordFeedback(item)
            }
        )
    }

    eventEditorTarget?.let { target ->
        val item = when (target) {
            is EventEditorTarget.Add -> target.item
            is EventEditorTarget.Edit -> target.item
        }
        val editingEvent = (target as? EventEditorTarget.Edit)?.event
        EventEditorDialog(
            title = if (editingEvent == null) "记录 ${item.name}" else "编辑记录",
            confirmLabel = if (editingEvent == null) "保存记录" else "保存修改",
            initialDate = editingEvent?.occurredDate ?: uiState.today,
            initialNote = editingEvent?.note.orEmpty(),
            onDismiss = { eventEditorTarget = null },
            onConfirm = { occurredDate, note ->
                eventEditorTarget = null
                if (editingEvent == null) {
                    viewModel.recordItem(item.id, occurredDate, note)
                    showRecordFeedback(item, occurredDate)
                } else {
                    viewModel.updateEvent(editingEvent.id, occurredDate, note)
                    scope.launch {
                        snackbarHostState.showSnackbar("已更新 ${formatMonthDay(occurredDate)} 的记录")
                    }
                }
            }
        )
    }

    eventPendingDelete?.let { event ->
        ConfirmDeleteEventDialog(
            event = event,
            onDismiss = { eventPendingDelete = null },
            onConfirm = {
                eventPendingDelete = null
                viewModel.deleteEvent(event.id)
                scope.launch {
                    snackbarHostState.showSnackbar("已删除 ${formatMonthDay(event.occurredDate)} 的记录")
                }
            }
        )
    }

    itemPendingDelete?.let { item ->
        ConfirmDeleteItemDialog(
            item = item,
            onDismiss = {
                itemPendingDelete = null
                itemDeleteResetRequest += 1
            },
            onConfirm = {
                itemPendingDelete = null
                viewModel.deleteItem(item.id)
                scope.launch {
                    snackbarHostState.showSnackbar("已删除 ${item.name}")
                }
            }
        )
    }
}

@Composable
fun RecordsScreen(
    uiState: RecordsUiState,
    archivedCount: Int,
    snackbarHostState: SnackbarHostState,
    onAddItem: () -> Unit,
    onQuickRecordRequested: () -> Unit,
    onOpenItem: (String) -> Unit,
    onOpenArchived: () -> Unit,
    onSortModeChange: (RecordSortMode) -> Unit,
    onRecordItem: (RecordItemUi) -> Unit,
    onDeleteItem: (RecordItemUi) -> Unit,
    itemDeleteResetRequest: Int,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredItems = uiState.items.filter { item ->
        searchQuery.isBlank() || item.name.contains(searchQuery.trim(), ignoreCase = true)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddItem,
                containerColor = LocalRecordColors.current.AccentPrimary,
                contentColor = LocalRecordColors.current.SurfaceBase,
                modifier = Modifier.semantics { contentDescription = "新增事项" }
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
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SummaryTile(
                            label = "本月记录",
                            value = uiState.thisMonthRecordCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryTile(
                            label = "需要关注",
                            value = uiState.attentionCount.toString(),
                            accent = LocalRecordColors.current.AccentCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    header()
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(text = "搜索事项") }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SortMenu(
                            current = uiState.sortMode,
                            onSelect = onSortModeChange
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (archivedCount > 0) {
                            TextButton(onClick = onOpenArchived) {
                                Icon(
                                    imageVector = Icons.Filled.Archive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "归档 ($archivedCount)")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onQuickRecordRequested,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "快速记录一次")
                    }
                }
            }

            when {
                uiState.isLoading && filteredItems.isEmpty() -> {
                    item { LoadingRecordsMessage() }
                }

                filteredItems.isEmpty() -> {
                    item { EmptyRecordsMessage() }
                }

                else -> {
                    items(filteredItems, key = { it.id }) { item ->
                        DismissibleItemOverviewRow(
                            item = item,
                            onOpenItem = onOpenItem,
                            onRecordItem = onRecordItem,
                            onDeleteItem = onDeleteItem,
                            resetRequest = itemDeleteResetRequest
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchivedScreen(
    items: List<RecordItemUi>,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Column {
                    TextButton(onClick = onBack) { Text(text = "返回") }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "已归档事项",
                        color = LocalRecordColors.current.InkPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (items.isEmpty()) {
                item {
                    EmptyRecordsMessage(title = "暂无归档", body = "在事项详情里可以归档不再跟踪的事项。")
                }
            } else {
                items(items, key = { it.id }) { item ->
                    ItemOverviewRow(
                        name = item.name,
                        lastSummary = item.lastSummary,
                        daysSinceLast = item.daysSinceLast,
                        attentionRequired = false,
                        accentColor = colorForKey(item.colorKey),
                        icon = iconForKey(item.iconKey),
                        onClick = { onOpenItem(item.id) },
                        onQuickRecord = {},
                        showQuickRecord = false
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordDetailScreen(
    item: RecordItemUi,
    detail: RecordDetailUi,
    isArchived: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRecordItem: () -> Unit,
    onEditItem: () -> Unit,
    onToggleArchive: () -> Unit,
    onEditEvent: (EventRecordUi) -> Unit,
    onDeleteEvent: (EventRecordUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val events = detail.events
    val averageInterval = detail.averageIntervalDays
    val longestInterval = detail.longestIntervalDays

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onBack) { Text(text = "返回") }
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = onEditItem) { Text(text = "编辑") }
                        TextButton(onClick = onToggleArchive) {
                            Text(text = if (isArchived) "取消归档" else "归档")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        iconForKey(item.iconKey)?.let { icon ->
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = colorForKey(item.colorKey),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = item.name,
                            color = LocalRecordColors.current.InkPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    item.description?.let { description ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = description,
                            color = LocalRecordColors.current.InkSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        text = when (item.daysSinceLast) {
                            null -> "还没有记录"
                            0L -> "今天已记录"
                            else -> "${item.daysSinceLast} 天前"
                        },
                        color = if (item.attentionRequired) {
                            LocalRecordColors.current.AccentCoral
                        } else {
                            LocalRecordColors.current.InkSecondary
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onRecordItem,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "补录记录")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryTile(
                        label = "总次数",
                        value = detail.totalCount.toString(),
                        accent = colorForKey(item.colorKey),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryTile(
                        label = "平均间隔",
                        value = averageInterval?.let { "${it.toInt()}天" } ?: "-",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SummaryTile(
                    label = "最长间隔",
                    value = longestInterval?.let { "$it 天" } ?: "-",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (detail.linkedNotes.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            text = "关联笔记",
                            color = LocalRecordColors.current.InkPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        detail.linkedNotes.forEach { noteTitle ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                color = LocalRecordColors.current.SurfaceBase,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = noteTitle,
                                    modifier = Modifier.padding(12.dp),
                                    color = LocalRecordColors.current.InkPrimary,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "历史",
                    color = LocalRecordColors.current.InkPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (events.isEmpty()) {
                item {
                    EmptyRecordsMessage(title = "暂无历史", body = "点上方按钮记录一次。")
                }
            } else {
                items(events, key = { it.id }) { event ->
                    EventTimelineRow(
                        event = event,
                        accentColor = colorForKey(item.colorKey),
                        onEditEvent = { onEditEvent(event) },
                        onDeleteEvent = { onDeleteEvent(event) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DismissibleItemOverviewRow(
    item: RecordItemUi,
    onOpenItem: (String) -> Unit,
    onRecordItem: (RecordItemUi) -> Unit,
    onDeleteItem: (RecordItemUi) -> Unit,
    resetRequest: Int,
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            onDeleteItem(item)
        }
    }

    LaunchedEffect(resetRequest) {
        if (resetRequest > 0 && dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.reset()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(LocalRecordColors.current.AccentCoral.copy(alpha = 0.18f))
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = LocalRecordColors.current.AccentCoral,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "删除",
                        color = LocalRecordColors.current.AccentCoral,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    ) {
        ItemOverviewRow(
            name = item.name,
            lastSummary = item.lastSummary,
            daysSinceLast = item.daysSinceLast,
            attentionRequired = item.attentionRequired,
            accentColor = colorForKey(item.colorKey),
            icon = iconForKey(item.iconKey),
            onClick = { onOpenItem(item.id) },
            onQuickRecord = { onRecordItem(item) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EventTimelineRow(
    event: EventRecordUi,
    accentColor: Color,
    onEditEvent: () -> Unit,
    onDeleteEvent: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onEditEvent,
                onLongClick = { menuExpanded = true }
            ),
        color = LocalRecordColors.current.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatFullDate(event.occurredDate),
                    color = LocalRecordColors.current.InkPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                event.note?.let { note ->
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = note,
                        color = LocalRecordColors.current.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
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
                        text = { Text("编辑") },
                        onClick = {
                            menuExpanded = false
                            onEditEvent()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("删除") },
                        onClick = {
                            menuExpanded = false
                            onDeleteEvent()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SortMenu(
    current: RecordSortMode,
    onSelect: (RecordSortMode) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "排序: ${current.label}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RecordSortMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label) },
                    onClick = {
                        onSelect(mode)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventEditorDialog(
    title: String,
    confirmLabel: String,
    initialDate: LocalDate,
    initialNote: String,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, String) -> Unit
) {
    var selectedDate by remember { mutableStateOf(initialDate) }
    var note by remember { mutableStateOf(initialNote) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.toEpochDay() * MILLIS_PER_DAY
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        selectedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                    }
                    showDatePicker = false
                }) { Text(text = "确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(text = "取消") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    RecordDialog(
        title = title,
        confirmLabel = confirmLabel,
        onDismiss = onDismiss,
        onConfirm = { onConfirm(selectedDate, note) }
    ) {
        RecordDialogSelectButton(
            value = formatFullDate(selectedDate),
            label = "日期",
            onClick = { showDatePicker = true },
            leadingContent = {
                RecordDialogIconTile(text = "日")
            }
        )
        RecordDialogTextField(
            value = note,
            onValueChange = { note = it },
            label = "备注",
            minLines = 4
        )
    }
}

@Composable
private fun ConfirmDeleteEventDialog(
    event: EventRecordUi,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "删除记录") },
        text = {
            Text(
                text = "删除 ${formatFullDate(event.occurredDate)} 的记录后，统计会同步更新。"
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(text = "删除") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        }
    )
}

@Composable
private fun ConfirmDeleteItemDialog(
    item: RecordItemUi,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "删除事项") },
        text = {
            Text(
                text = "删除「${item.name}」后，相关历史记录和统计会同步更新。"
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(text = "删除") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        }
    )
}

@Composable
private fun QuickRecordDialog(
    items: List<RecordItemUi>,
    onDismiss: () -> Unit,
    onRecordItem: (RecordItemUi) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "快速记录") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRecordItem(item) },
                        color = LocalRecordColors.current.SurfaceSubtle,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(colorForKey(item.colorKey))
                            )
                            Spacer(modifier = Modifier.size(12.dp))
                            Column {
                                Text(
                                    text = item.name,
                                    color = LocalRecordColors.current.InkPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = item.lastSummary,
                                    color = LocalRecordColors.current.InkSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        }
    )
}

@Composable
private fun ItemEditorDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialColorKey: String,
    initialIconKey: String?,
    initialDescription: String,
    initialReminderDays: Int?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorKey: String, iconKey: String?, description: String, reminderDays: Int?) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedColorKey by remember { mutableStateOf(initialColorKey) }
    var selectedIconKey by remember { mutableStateOf(initialIconKey) }
    var description by remember { mutableStateOf(initialDescription) }
    var reminderEnabled by remember { mutableStateOf(initialReminderDays != null) }
    var reminderDaysText by remember { mutableStateOf(initialReminderDays?.toString() ?: "30") }

    val trimmedName = name.trim()
    val reminderDays = reminderDaysText.trim().toIntOrNull()
    val reminderValid = !reminderEnabled || (reminderDays != null && reminderDays > 0)

    RecordDialog(
        title = title,
        confirmLabel = confirmLabel,
        confirmEnabled = trimmedName.isNotBlank() && reminderValid,
        onDismiss = onDismiss,
        onConfirm = {
            onConfirm(
                trimmedName,
                selectedColorKey,
                selectedIconKey,
                description,
                if (reminderEnabled) reminderDays else null
            )
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RecordDialogTextField(
                value = name,
                onValueChange = { name = it },
                label = "事项名称",
                placeholder = "例如：更换滤芯",
                singleLine = true
            )

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                RecordDialogSectionLabel(text = "颜色")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccentColorChoices.forEach { colorKey ->
                        val selected = colorKey == selectedColorKey
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(colorForKey(colorKey))
                                .border(
                                    border = BorderStroke(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) {
                                            LocalRecordColors.current.InkPrimary
                                        } else {
                                            LocalRecordColors.current.LineSubtle
                                        }
                                    ),
                                    shape = CircleShape
                                )
                                .clickable { selectedColorKey = colorKey }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                RecordDialogSectionLabel(text = "图标")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconPickerChip(
                        selected = selectedIconKey == null,
                        accentColor = colorForKey(selectedColorKey),
                        onClick = { selectedIconKey = null }
                    )
                    IconChoices.forEach { choice ->
                        IconPickerChip(
                            icon = choice.icon,
                            selected = choice.key == selectedIconKey,
                            accentColor = colorForKey(selectedColorKey),
                            onClick = { selectedIconKey = choice.key }
                        )
                    }
                }
            }

            RecordDialogTextField(
                value = description,
                onValueChange = { description = it },
                label = "描述（可选）",
                placeholder = "补充这个事项的说明",
                minLines = 3
            )

            RecordDialogSwitchRow(
                label = "未记录提醒",
                checked = reminderEnabled,
                onCheckedChange = { reminderEnabled = it },
                leadingContent = {
                    RecordDialogIconTile(text = "醒")
                }
            )
            if (reminderEnabled) {
                RecordDialogTextField(
                    value = reminderDaysText,
                    onValueChange = { reminderDaysText = it.filter(Char::isDigit) },
                    label = "未记录天数",
                    placeholder = "例如：30",
                    singleLine = true,
                    isError = !reminderValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        Text(
                            text = if (reminderValid) {
                                "超过该天数未记录时提醒"
                            } else {
                                "请输入大于 0 的天数"
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun IconPickerChip(
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (selected) accentColor.copy(alpha = 0.16f) else LocalRecordColors.current.SurfaceSubtle)
            .border(
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accentColor else LocalRecordColors.current.LineSubtle
                ),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (icon == null) {
            Text(
                text = "无",
                color = LocalRecordColors.current.InkSecondary,
                style = MaterialTheme.typography.labelMedium
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else LocalRecordColors.current.InkSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LoadingRecordsMessage() {
    EmptyRecordsMessage(title = "正在载入", body = "本地记录马上就来。")
}

@Composable
private fun EmptyRecordsMessage(
    title: String = "暂无匹配事项",
    body: String = "可以换个关键词，或点右下角新增。"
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

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = LocalRecordColors.current.InkPrimary
) {
    Surface(
        modifier = modifier,
        color = LocalRecordColors.current.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                color = accent,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = LocalRecordColors.current.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private const val MILLIS_PER_DAY = 86_400_000L

private fun formatMonthDay(date: LocalDate): String {
    return "${date.monthValue}月${date.dayOfMonth}日"
}

private fun formatFullDate(date: LocalDate): String {
    return "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
}

@Preview
@Composable
private fun RecordsScreenPreview() {
    RecordAllTheme {
        RecordsScreen(
            uiState = RecordsUiState(
                today = LocalDate.of(2026, 6, 9),
                headerDate = "6月9日 周二",
                thisMonthRecordCount = 12,
                attentionCount = 1,
                items = listOf(
                    RecordItemUi(
                        id = "haircut",
                        name = "理发",
                        lastSummary = "上次 5月3日 · 30天提醒",
                        daysSinceLast = 36,
                        attentionRequired = true,
                        colorKey = "coral",
                        iconKey = "content_cut",
                        eventCount = 2
                    ),
                    RecordItemUi(
                        id = "tennis",
                        name = "打网球",
                        lastSummary = "上次 6月3日 · 有笔记",
                        daysSinceLast = 5,
                        attentionRequired = false,
                        colorKey = "leaf",
                        iconKey = "sports_tennis",
                        eventCount = 3
                    )
                )
            ),
            archivedCount = 1,
            snackbarHostState = SnackbarHostState(),
            onAddItem = {},
            onQuickRecordRequested = {},
            onOpenItem = {},
            onOpenArchived = {},
            onSortModeChange = {},
            onRecordItem = {},
            onDeleteItem = {},
            itemDeleteResetRequest = 0
        )
    }
}

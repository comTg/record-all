package com.vetoer.recordall.feature.records

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.ui.component.ItemOverviewRow
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import com.vetoer.recordall.core.ui.theme.RecordAllTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun RecordsRoute(
    recordRepository: RecordRepository,
    modifier: Modifier = Modifier
) {
    val viewModel: RecordsViewModel = viewModel(
        factory = RecordsViewModel.factory(recordRepository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedItemId by remember { mutableStateOf<String?>(null) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var showQuickRecordDialog by remember { mutableStateOf(false) }
    var eventDialogItem by remember { mutableStateOf<RecordItemUi?>(null) }
    var eventPendingDelete by remember { mutableStateOf<EventRecordUi?>(null) }

    fun showRecordFeedback(item: RecordItemUi, occurredDate: LocalDate = uiState.today) {
        scope.launch {
            snackbarHostState.showSnackbar("已记录 ${item.name} · ${formatMonthDay(occurredDate)}")
        }
    }

    val selectedItem = selectedItemId?.let { id ->
        uiState.items.firstOrNull { it.id == id }
    }

    if (selectedItem != null) {
        val events by remember(selectedItem.id) {
            viewModel.observeEventsForItem(selectedItem.id)
        }.collectAsStateWithLifecycle(initialValue = emptyList())

        RecordDetailScreen(
            item = selectedItem,
            events = events,
            snackbarHostState = snackbarHostState,
            onBack = { selectedItemId = null },
            onRecordItem = { eventDialogItem = selectedItem },
            onDeleteEvent = { event -> eventPendingDelete = event },
            modifier = modifier
        )
    } else {
        RecordsScreen(
            uiState = uiState,
            snackbarHostState = snackbarHostState,
            onAddItem = { showAddItemDialog = true },
            onQuickRecordRequested = { showQuickRecordDialog = true },
            onOpenItem = { selectedItemId = it },
            onRecordItem = { item ->
                viewModel.recordItem(item.id)
                showRecordFeedback(item)
            },
            modifier = modifier
        )
    }

    if (showAddItemDialog) {
        AddItemDialog(
            onDismiss = { showAddItemDialog = false },
            onConfirm = { name, colorKey ->
                showAddItemDialog = false
                viewModel.addItem(name = name, colorKey = colorKey)
                scope.launch {
                    snackbarHostState.showSnackbar("已新增 $name")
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

    eventDialogItem?.let { item ->
        RecordEventDialog(
            item = item,
            today = uiState.today,
            onDismiss = { eventDialogItem = null },
            onConfirm = { occurredDate, note ->
                eventDialogItem = null
                viewModel.recordItem(
                    itemId = item.id,
                    occurredDate = occurredDate,
                    note = note
                )
                showRecordFeedback(item, occurredDate)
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
}

@Composable
fun RecordsScreen(
    uiState: RecordsUiState,
    snackbarHostState: SnackbarHostState,
    onAddItem: () -> Unit,
    onQuickRecordRequested: () -> Unit,
    onOpenItem: (String) -> Unit,
    onRecordItem: (RecordItemUi) -> Unit,
    modifier: Modifier = Modifier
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
                containerColor = RecordAllColors.AccentPrimary,
                contentColor = RecordAllColors.SurfaceBase
            ) {
                Text(text = "+", style = MaterialTheme.typography.headlineSmall)
            }
        },
        containerColor = RecordAllColors.SurfaceCanvas
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(RecordAllColors.SurfaceCanvas)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 88.dp)
        ) {
            item {
                Column {
                    Text(
                        text = uiState.headerDate,
                        color = RecordAllColors.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "记录",
                        color = RecordAllColors.InkPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))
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
                            accent = RecordAllColors.AccentCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(text = "搜索事项") }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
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
                        ItemOverviewRow(
                            name = item.name,
                            lastSummary = item.lastSummary,
                            daysSinceLast = item.daysSinceLast,
                            attentionRequired = item.attentionRequired,
                            accentColor = colorForKey(item.colorKey),
                            onClick = { onOpenItem(item.id) },
                            onQuickRecord = { onRecordItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordDetailScreen(
    item: RecordItemUi,
    events: List<EventRecordUi>,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRecordItem: () -> Unit,
    onDeleteEvent: (EventRecordUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val averageInterval = averageIntervalDays(events)
    val longestInterval = longestIntervalDays(events)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = RecordAllColors.SurfaceCanvas
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(RecordAllColors.SurfaceCanvas)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Column {
                    TextButton(onClick = onBack) {
                        Text(text = "返回")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = item.name,
                        color = RecordAllColors.InkPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (item.daysSinceLast) {
                            null -> "还没有记录"
                            0L -> "今天已记录"
                            else -> "${item.daysSinceLast} 天前"
                        },
                        color = if (item.attentionRequired) {
                            RecordAllColors.AccentCoral
                        } else {
                            RecordAllColors.InkSecondary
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
                        value = item.eventCount.toString(),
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

            item {
                Text(
                    text = "历史",
                    color = RecordAllColors.InkPrimary,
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
                        onDeleteEvent = { onDeleteEvent(event) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EventTimelineRow(
    event: EventRecordUi,
    accentColor: Color,
    onDeleteEvent: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = RecordAllColors.SurfaceBase,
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
                    color = RecordAllColors.InkPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                event.note?.let { note ->
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = note,
                        color = RecordAllColors.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            TextButton(onClick = onDeleteEvent) {
                Text(text = "删除")
            }
        }
    }
}

@Composable
private fun RecordEventDialog(
    item: RecordItemUi,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, String?) -> Unit
) {
    var dateText by remember { mutableStateOf(today.toString()) }
    var note by remember { mutableStateOf("") }
    val parsedDate = remember(dateText) {
        runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
    }
    val dateError = dateText.isNotBlank() && parsedDate == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "记录 ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text(text = "日期") },
                    singleLine = true,
                    isError = dateError,
                    supportingText = {
                        if (dateError) {
                            Text(text = "使用 2026-06-09 格式")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(text = "备注") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsedDate != null,
                onClick = {
                    parsedDate?.let { confirmedDate ->
                        onConfirm(confirmedDate, note)
                    }
                }
            ) {
                Text(text = "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
        }
    )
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
            TextButton(onClick = onConfirm) {
                Text(text = "删除")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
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
                        color = RecordAllColors.SurfaceSubtle,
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
                                    color = RecordAllColors.InkPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = item.lastSummary,
                                    color = RecordAllColors.InkSecondary,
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
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
        }
    )
}

@Composable
private fun AddItemDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedColorKey by remember { mutableStateOf(AccentColorChoices.first().key) }
    val trimmedName = name.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "新增事项") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(text = "事项名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "颜色",
                    color = RecordAllColors.InkSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccentColorChoices.forEach { choice ->
                        val selected = choice.key == selectedColorKey
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(choice.color)
                                .border(
                                    border = BorderStroke(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) {
                                            RecordAllColors.InkPrimary
                                        } else {
                                            RecordAllColors.LineSubtle
                                        }
                                    ),
                                    shape = CircleShape
                                )
                                .clickable { selectedColorKey = choice.key }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = trimmedName.isNotBlank(),
                onClick = { onConfirm(trimmedName, selectedColorKey) }
            ) {
                Text(text = "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
        }
    )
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
        color = RecordAllColors.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = RecordAllColors.InkPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                color = RecordAllColors.InkSecondary,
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
    accent: Color = RecordAllColors.InkPrimary
) {
    Surface(
        modifier = modifier,
        color = RecordAllColors.SurfaceBase,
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
                color = RecordAllColors.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private data class AccentColorChoice(
    val key: String,
    val color: Color
)

private val AccentColorChoices = listOf(
    AccentColorChoice("leaf", RecordAllColors.AccentPrimary),
    AccentColorChoice("blue", RecordAllColors.AccentBlue),
    AccentColorChoice("coral", RecordAllColors.AccentCoral),
    AccentColorChoice("amber", RecordAllColors.AccentAmber),
    AccentColorChoice("violet", RecordAllColors.AccentViolet)
)

private fun colorForKey(colorKey: String?): Color {
    return AccentColorChoices.firstOrNull { it.key == colorKey }?.color
        ?: RecordAllColors.AccentPrimary
}

private fun averageIntervalDays(events: List<EventRecordUi>): Double? {
    val intervals = sortedIntervals(events)
    return intervals.takeIf { it.isNotEmpty() }?.average()
}

private fun longestIntervalDays(events: List<EventRecordUi>): Long? {
    return sortedIntervals(events).maxOrNull()
}

private fun sortedIntervals(events: List<EventRecordUi>): List<Long> {
    return events
        .sortedBy { it.occurredDate }
        .zipWithNext()
        .map { (previous, next) ->
            ChronoUnit.DAYS.between(previous.occurredDate, next.occurredDate)
        }
}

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
                        eventCount = 2
                    ),
                    RecordItemUi(
                        id = "tennis",
                        name = "打网球",
                        lastSummary = "上次 6月3日 · 有笔记",
                        daysSinceLast = 5,
                        attentionRequired = false,
                        colorKey = "leaf",
                        eventCount = 3
                    )
                )
            ),
            snackbarHostState = SnackbarHostState(),
            onAddItem = {},
            onQuickRecordRequested = {},
            onOpenItem = {},
            onRecordItem = {}
        )
    }
}

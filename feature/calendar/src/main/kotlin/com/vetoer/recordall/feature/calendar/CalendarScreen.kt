package com.vetoer.recordall.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.core.ui.theme.accentColorForKey
import java.time.LocalDate

private val WeekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun CalendarRoute(
    recordRepository: RecordRepository,
    modifier: Modifier = Modifier
) {
    val viewModel: CalendarViewModel = viewModel(
        factory = CalendarViewModel.factory(recordRepository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CalendarScreen(
        uiState = uiState,
        onPreviousMonth = viewModel::showPreviousMonth,
        onNextMonth = viewModel::showNextMonth,
        onSelectDate = viewModel::selectDate,
        onFilterChange = viewModel::setFilter,
        modifier = modifier
    )
}

@Composable
fun CalendarScreen(
    uiState: CalendarUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onFilterChange: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousMonth) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "上个月")
                    }
                    Text(
                        text = uiState.monthLabel,
                        color = LocalRecordColors.current.InkPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onNextMonth) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "下个月")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    FilterMenu(
                        filterItems = uiState.filterItems,
                        selectedItemId = uiState.filterItemId,
                        onFilterChange = onFilterChange
                    )
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = LocalRecordColors.current.SurfaceBase,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            WeekdayLabels.forEach { label ->
                                Text(
                                    text = label,
                                    modifier = Modifier.weight(1f),
                                    color = LocalRecordColors.current.InkTertiary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        uiState.weeks.forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                week.forEach { day ->
                                    DayCell(
                                        day = day,
                                        selected = day.date == uiState.selectedDate,
                                        onClick = { onSelectDate(day.date) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = uiState.selectedDate?.let { "${it.monthValue}月${it.dayOfMonth}日 的记录" }
                        ?: "选择日期查看记录",
                    color = LocalRecordColors.current.InkPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (uiState.selectedDayEvents.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = LocalRecordColors.current.SurfaceBase,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "这一天还没有记录。",
                            modifier = Modifier.padding(16.dp),
                            color = LocalRecordColors.current.InkSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(uiState.selectedDayEvents, key = { it.id }) { event ->
                    DayEventRow(event = event)
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: CalendarDayUi,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> LocalRecordColors.current.AccentPrimary.copy(alpha = 0.16f)
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (day.isToday) 1.dp else 0.dp,
                color = if (day.isToday) LocalRecordColors.current.AccentPrimary else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = day.date.dayOfMonth.toString(),
                color = when {
                    !day.inMonth -> LocalRecordColors.current.InkTertiary.copy(alpha = 0.5f)
                    day.isToday -> LocalRecordColors.current.AccentPrimary
                    else -> LocalRecordColors.current.InkPrimary
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                day.dotColorKeys.forEach { colorKey ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accentColorForKey(colorKey))
                    )
                }
            }
        }
    }
}

@Composable
private fun DayEventRow(
    event: CalendarEventUi,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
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
                    .background(accentColorForKey(event.colorKey))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.itemName,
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
        }
    }
}

@Composable
private fun FilterMenu(
    filterItems: List<CalendarFilterItem>,
    selectedItemId: String?,
    onFilterChange: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val label = filterItems.firstOrNull { it.id == selectedItemId }?.name ?: "全部"
    Box {
        TextButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Filled.FilterList,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = label)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("全部") },
                onClick = {
                    onFilterChange(null)
                    expanded = false
                }
            )
            filterItems.forEach { filterItem ->
                DropdownMenuItem(
                    text = { Text(filterItem.name) },
                    onClick = {
                        onFilterChange(filterItem.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

package com.nafis.calories.ui.history

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nafis.calories.domain.model.DailyTargetCalculator
import com.nafis.calories.domain.model.MealEntry
import com.nafis.calories.ui.components.AnalysisStateLabel
import com.nafis.calories.ui.components.MealThumbnail
import com.nafis.calories.utils.NutritionFormatter
import com.nafis.calories.ui.theme.DangerColor
import com.nafis.calories.ui.theme.Primary
import com.nafis.calories.ui.theme.PrimaryAccent
import com.nafis.calories.ui.theme.Spacing
import com.nafis.calories.utils.DailyTotals
import com.nafis.calories.utils.DateFormat
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onHistoryItemClick: ((MealEntry, ByteArray?) -> Unit)? = null,
    dailyTargetKcal: Double = DailyTargetCalculator.DEFAULT_ENERGY_KCAL
) {
    val histories by viewModel.entries.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    val historiesByDay = remember(histories) {
        histories.groupBy { DailyTotals.startOfDay(it.timestamp) }
    }

    val weeklyTotals = remember(histories) {
        DailyTotals.lastDays(histories.map { it.timestamp to (it.energyKcal ?: 0.0) })
    }

    val avgKcal = remember(weeklyTotals) {
        if (weeklyTotals.isNotEmpty()) {
            weeklyTotals.map { it.energyKcal }.average().roundToInt()
        } else {
            0
        }
    }

    var pendingDeleteHistory by remember { mutableStateOf<MealEntry?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = Spacing.screenHorizontal)
    ) {
        Spacer(modifier = Modifier.height(Spacing.screenTop))

        Text(
            text = "Riwayat Asupan",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Konsistensi 7 Hari Terakhir",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Rata-rata $avgKcal kkal",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    val maxTarget = dailyTargetKcal.coerceAtLeast(1.0)

                    weeklyTotals.forEachIndexed { idx, dayTotal ->
                        val isToday = idx == weeklyTotals.size - 1
                        val dayLabel = if (isToday) "Hari Ini" else DateFormat.shortWeekday(dayTotal.dayStartMillis)

                        val energyKcal = dayTotal.energyKcal
                        val fraction = (energyKcal / maxTarget).coerceIn(0.0, 1.25)
                        val barHeight = (58.dp * fraction.toFloat()).coerceAtLeast(8.dp)

                        val barColor = when {
                            energyKcal > maxTarget -> DangerColor
                            isToday -> PrimaryAccent
                            else -> Primary
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeight)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(barColor)
                            )
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (histories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada riwayat asupan tersimpan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = Spacing.screenBottom)
            ) {
                historiesByDay.forEach { (startOfDay, dayItems) ->
                    item {
                        Text(
                            text = DateFormat.fullDate(startOfDay),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    items(dayItems, key = { it.id }) { history ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        val bmp = viewModel.loadImage(history)
                                        onHistoryItemClick?.invoke(history, bmp)
                                    }
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 1.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MealThumbnail(
                                    entry = history,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = history.mealName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${DateFormat.time(history.timestamp)} • K ${(history.carbohydrateG ?: 0.0).toInt()}g • P ${(history.proteinG ?: 0.0).toInt()}g • L ${(history.fatG ?: 0.0).toInt()}g" +
                                            history.sugarG?.let { " • Gula ${NutritionFormatter.formatMacro(it)}g" }.orEmpty() +
                                            history.freeSugarsG?.let { " (bebas ${NutritionFormatter.formatMacro(it)}g)" }.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    AnalysisStateLabel(history.analysisState, modifier = Modifier.padding(top = 4.dp))
                                }

                                Text(
                                    text = "${(history.energyKcal ?: 0.0).toInt()} kkal",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                IconButton(
                                    onClick = { pendingDeleteHistory = history },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Hapus",
                                        tint = DangerColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        pendingDeleteHistory?.let { historyToDelete ->
            AlertDialog(
                onDismissRequest = { pendingDeleteHistory = null },
                title = { Text("Hapus Catatan") },
                text = { Text("Apakah Anda yakin ingin menghapus '${historyToDelete.mealName}' dari riwayat?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.delete(historyToDelete)
                            pendingDeleteHistory = null
                        }
                    ) {
                        Text("Hapus", color = DangerColor)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteHistory = null }) {
                        Text("Batal")
                    }
                }
            )
        }
    }
}
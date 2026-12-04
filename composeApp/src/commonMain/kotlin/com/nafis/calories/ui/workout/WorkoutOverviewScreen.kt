package com.nafis.calories.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.WorkoutDaySummary
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.model.WorkoutStatus
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.ui.theme.HeroCardAccent
import com.nafis.calories.ui.theme.HeroCardBackground
import com.nafis.calories.ui.theme.HeroCardMuted
import com.nafis.calories.ui.theme.HeroCardText
import com.nafis.calories.ui.theme.Primary
import com.nafis.calories.ui.theme.Spacing
import com.nafis.calories.utils.DateFormat

@Composable
fun WorkoutOverviewScreen(
    state: WorkoutUiState,
    onSelect: (WorkoutType) -> Unit,
    onOpenLive: () -> Unit,
    onOpenSession: (WorkoutSession) -> Unit,
    onRefreshSuggestions: () -> Unit,
    onSelectSuggestionMinutes: (Int) -> Unit,
    onStartSuggestion: (String) -> Unit
) {
    val (outdoor, indoor) = state.types.partition { it.tracking.usesGps }

    LaunchedEffect(Unit) { onRefreshSuggestions() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenHorizontal)
    ) {
        Spacer(modifier = Modifier.height(Spacing.screenTop))
        Text(
            text = "Olahraga",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Catat aktivitas dan perkiraan kalori yang terbakar",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        TodayHeroCard(state.today)
        Spacer(modifier = Modifier.height(16.dp))

        val active = state.activeWorkout
        if (active != null) {
            ActiveSessionResumeCard(workout = active, onClick = onOpenLive)
            Spacer(modifier = Modifier.height(24.dp))
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            WorkoutSuggestionSection(
                suggestions = state.suggestions,
                isAvailable = { state.typeOf(it) != null },
                onSelectMinutes = onSelectSuggestionMinutes,
                onStart = onStartSuggestion,
                onRetry = onRefreshSuggestions
            )
            Spacer(modifier = Modifier.height(24.dp))
        }

        if (outdoor.isNotEmpty()) {
            SectionTitle("Luar ruangan · GPS")
            TypeGrid(outdoor, onSelect)
            Spacer(modifier = Modifier.height(20.dp))
        }
        if (indoor.isNotEmpty()) {
            SectionTitle("Dalam ruangan & lainnya")
            TypeGrid(indoor, onSelect)
            Spacer(modifier = Modifier.height(24.dp))
        }

        SectionTitle("Riwayat")
        if (state.history.isEmpty()) {
            Text(
                text = "Belum ada sesi olahraga tersimpan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.history.forEach { session ->
                    SessionRow(session, onClick = { onOpenSession(session) })
                }
            }
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun TodayHeroCard(today: WorkoutDaySummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = HeroCardBackground)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Hari ini", style = MaterialTheme.typography.labelMedium, color = HeroCardMuted)
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "± ${WorkoutFormat.kcal(today.burnedKcal)}",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HeroCardAccent
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "kkal terbakar",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HeroCardText,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                HeroStat(value = "${today.activeMinutes}", label = "menit aktif")
                HeroStat(value = "${today.sessionCount}", label = "sesi")
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Dicatat terpisah, tidak menambah jatah makan harian.",
                style = MaterialTheme.typography.labelSmall,
                color = HeroCardMuted
            )
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = HeroCardText)
        Text(label, style = MaterialTheme.typography.labelSmall, color = HeroCardMuted)
    }
}

@Composable
private fun ActiveSessionResumeCard(workout: ActiveWorkout, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = HeroCardBackground,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WorkoutIconBadge(
                workout.type.key,
                size = 40,
                tint = HeroCardAccent,
                background = Color.White.copy(alpha = 0.08f)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(if (workout.status == WorkoutStatus.RUNNING) Primary else HeroCardAccent, CircleShape)
                    )
                    Text(
                        text = "${workout.type.name} · ${WorkoutFormat.status(workout)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = HeroCardText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = buildList {
                        add(WorkoutFormat.clock(workout.durationS))
                        workout.distanceM?.let { add(WorkoutFormat.distance(it)) }
                        add("${WorkoutFormat.kcal(workout.activeKcal)} kkal")
                    }.joinToString(" · ") + " · Ketuk untuk buka",
                    style = MaterialTheme.typography.labelSmall,
                    color = HeroCardMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Buka sesi",
                tint = HeroCardText
            )
        }
    }
}

@Composable
private fun TypeGrid(types: List<WorkoutType>, onSelect: (WorkoutType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        types.chunked(2).forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { type ->
                    WorkoutTypeTile(
                        type,
                        onClick = { onSelect(type) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SessionRow(session: WorkoutSession, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WorkoutIconBadge(session.workoutType, size = 40)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.workoutName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${DateFormat.shortWeekday(session.startedAt)}, ${DateFormat.time(session.startedAt)} · " +
                        buildList {
                            add(WorkoutFormat.duration(session.displayDurationS))
                            session.metrics.distanceM?.let { add(WorkoutFormat.distance(it)) }
                        }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = WorkoutFormat.kcal(session.activeKcal),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = WorkoutAccent
                )
                Text("kkal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
package com.nafis.calories.ui.scan

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nafis.calories.ui.components.SecondaryButton
import com.nafis.calories.ui.components.rememberImageBitmap
import com.nafis.calories.ui.theme.CameraColors
import com.nafis.calories.ui.theme.CaloriesTheme
import com.nafis.calories.ui.theme.Spacing
import kotlinx.coroutines.delay

private val AnalysisSteps = listOf(
    "Mengenali makanan",
    "Memperkirakan porsi",
    "Menghitung kalori & gizi"
)
private val StepDelaysMs = listOf(1_800L, 2_400L)

private enum class StepStatus { DONE, ACTIVE, PENDING }

@Composable
fun AnalyzingScreen(capturedImage: ByteArray, onCancel: () -> Unit) {
    val bitmap = rememberImageBitmap(capturedImage)
    var activeStep by remember(capturedImage) { mutableIntStateOf(0) }
    LaunchedEffect(capturedImage) {
        StepDelaysMs.forEach { pause ->
            delay(pause)
            activeStep++
        }
    }

    CaloriesTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CameraColors.Background)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Foto makanan yang sedang dianalisis",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CameraColors.Scrim.copy(alpha = 0.35f))
            )
            ScanSweep(modifier = Modifier.fillMaxSize())

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .verticalScrim(top = true)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(360.dp)
                    .verticalScrim(top = false)
            )

            GlassIconButton(
                icon = Icons.Filled.Close,
                contentDescription = "Batalkan analisis",
                onClick = onCancel,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(Spacing.componentLarge)
            )

            AnalysisPanel(
                activeStep = activeStep,
                onCancel = onCancel,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(Spacing.componentLarge)
            )
        }
    }
}

@Composable
private fun AnalysisPanel(activeStep: Int, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = CameraColors.Panel
    ) {
        Column(modifier = Modifier.padding(Spacing.sectionLarge)) {
            Text(
                text = "Menganalisis makanan",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CameraColors.Content
            )
            Spacer(modifier = Modifier.height(Spacing.componentExtraTiny))
            Text(
                text = "Biasanya hanya butuh beberapa detik",
                style = MaterialTheme.typography.bodyMedium,
                color = CameraColors.ContentMuted
            )
            Spacer(modifier = Modifier.height(Spacing.sectionMedium))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape),
                color = CameraColors.Accent,
                trackColor = CameraColors.Glass
            )
            Spacer(modifier = Modifier.height(Spacing.sectionMedium))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.componentMedium)) {
                AnalysisSteps.forEachIndexed { index, label ->
                    val status = when {
                        index < activeStep -> StepStatus.DONE
                        index == activeStep -> StepStatus.ACTIVE
                        else -> StepStatus.PENDING
                    }
                    AnalysisStepRow(label = label, status = status)
                }
            }
            Spacer(modifier = Modifier.height(Spacing.sectionLarge))
            SecondaryButton(text = "Batalkan", onClick = onCancel)
        }
    }
}

@Composable
private fun AnalysisStepRow(label: String, status: StepStatus) {
    val textColor by animateColorAsState(
        if (status == StepStatus.PENDING) CameraColors.ContentMuted.copy(alpha = 0.5f) else CameraColors.Content
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.componentMedium)
    ) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when (status) {
                StepStatus.DONE -> Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(CameraColors.Accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = CameraColors.OnAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                StepStatus.ACTIVE -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = CameraColors.Accent,
                    strokeWidth = 2.5.dp
                )
                StepStatus.PENDING -> Box(
                    modifier = Modifier
                        .size(20.dp)
                        .border(2.dp, CameraColors.GlassBorder, CircleShape)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (status == StepStatus.ACTIVE) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor
        )
    }
}
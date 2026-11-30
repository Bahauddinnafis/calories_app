package com.nafis.calories.ui.scan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nafis.calories.ui.theme.CameraColors
import com.nafis.calories.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class ScanMode(val label: String) {
    AUTO("Otomatis"),
    MANUAL("Manual")
}

enum class HintTone { TIP, ACTIVE, WARNING }

private val ShutterSize = 80.dp
private val FocusRingSize = 64.dp

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    active: Boolean = false,
    enabled: Boolean = true
) {
    val container by animateColorAsState(if (active) CameraColors.Content else CameraColors.Glass)
    val content by animateColorAsState(if (active) CameraColors.Scrim else CameraColors.Content)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(container)
            .border(1.dp, CameraColors.GlassBorder, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun ShutterButton(
    mode: ScanMode,
    isScanning: Boolean,
    isCapturing: Boolean,
    progress: Float,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (isPressed) 0.9f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    val innerSize by animateDpAsState(if (isScanning) 30.dp else 64.dp, spring(stiffness = Spring.StiffnessMediumLow))
    val innerCorner by animateDpAsState(if (isScanning) 8.dp else 32.dp)
    val innerColor by animateColorAsState(
        when {
            isScanning -> CameraColors.Content
            mode == ScanMode.AUTO -> CameraColors.Accent
            else -> CameraColors.Content
        }
    )
    val description = when {
        isScanning -> "Hentikan pemindaian"
        mode == ScanMode.AUTO -> "Mulai pindai otomatis"
        else -> "Ambil foto"
    }

    Box(
        modifier = modifier
            .size(ShutterSize)
            .scale(pressScale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            drawCircle(
                color = CameraColors.Content.copy(alpha = if (enabled) 0.9f else 0.35f),
                radius = size.minDimension / 2 - stroke / 2,
                style = Stroke(width = stroke)
            )
            if (isScanning && progress > 0f) {
                drawArc(
                    color = CameraColors.Accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerCorner))
                .background(innerColor.copy(alpha = if (enabled) 1f else 0.4f)),
            contentAlignment = Alignment.Center
        ) {
            when {
                isCapturing -> CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = CameraColors.OnAccent,
                    strokeWidth = 2.5.dp
                )
                mode == ScanMode.AUTO && !isScanning -> Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = CameraColors.OnAccent,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
fun ModeSwitch(
    selected: ScanMode,
    onSelect: (ScanMode) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(CameraColors.Glass)
            .border(1.dp, CameraColors.GlassBorder, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ScanMode.entries.forEach { mode ->
            val isSelected = mode == selected
            val container by animateColorAsState(if (isSelected) CameraColors.Content else Color.Transparent)
            val content by animateColorAsState(if (isSelected) CameraColors.Scrim else CameraColors.ContentMuted)
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(container)
                    .clickable(enabled = enabled && !isSelected, role = Role.Tab) { onSelect(mode) }
                    .padding(horizontal = Spacing.componentLarge),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = content.copy(alpha = if (enabled || isSelected) 1f else 0.5f)
                )
            }
        }
    }
}

@Composable
fun HintChip(
    text: String,
    tone: HintTone,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Lightbulb,
    onClick: (() -> Unit)? = null
) {
    val accent by animateColorAsState(
        when (tone) {
            HintTone.TIP -> CameraColors.ContentMuted
            HintTone.ACTIVE -> CameraColors.Accent
            HintTone.WARNING -> CameraColors.Warning
        }
    )
    Surface(
        modifier = modifier.then(if (onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier),
        shape = CircleShape,
        color = CameraColors.Panel,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.componentLarge, vertical = Spacing.componentSmall + 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.componentSmall)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            AnimatedContent(
                targetState = text,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }
            ) { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = CameraColors.Content,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

@Composable
fun ZoomSelector(
    zoomRatio: Float,
    maxZoomRatio: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = ZoomPresets.filter { it <= maxZoomRatio + 0.01f }
    if (presets.size < 2) return
    val active = presets.minBy { kotlin.math.abs(it - zoomRatio) }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(CameraColors.Glass)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { preset ->
            val isActive = preset == active
            val size by animateDpAsState(if (isActive) 40.dp else 32.dp)
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(if (isActive) CameraColors.Scrim.copy(alpha = 0.7f) else Color.Transparent)
                    .clickable(role = Role.Button) { onSelect(preset) }
                    .semantics { contentDescription = "Zoom ${formatZoom(preset)}" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatZoom(if (isActive) zoomRatio else preset),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) CameraColors.Accent else CameraColors.Content
                )
            }
        }
    }
}

private val ZoomPresets = listOf(1f, 2f, 3f)

private fun formatZoom(ratio: Float): String {
    val tenths = (ratio * 10).roundToInt()
    val whole = tenths / 10
    val fraction = tenths % 10
    return if (fraction == 0) "${whole}×" else "$whole,$fraction×"
}

@Composable
fun ViewfinderFrame(
    isScanning: Boolean,
    secondsLeft: Int,
    modifier: Modifier = Modifier
) {
    val frameColor by animateColorAsState(if (isScanning) CameraColors.Accent else CameraColors.Frame)
    val frameScale by animateFloatAsState(if (isScanning) 0.96f else 1f, spring(stiffness = Spring.StiffnessLow))
    Box(
        modifier = modifier.graphicsLayer {
            scaleX = frameScale
            scaleY = frameScale
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) { drawCornerBrackets(frameColor) }
        if (isScanning) {
            ScanSweep(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .clip(RoundedCornerShape(22.dp))
            )
            CountdownBadge(secondsLeft = secondsLeft)
        }
    }
}

@Composable
private fun CountdownBadge(secondsLeft: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(
            targetState = secondsLeft,
            transitionSpec = {
                (scaleIn(initialScale = 1.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut())
            }
        ) { seconds ->
            Text(
                text = seconds.toString(),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = CameraColors.Content
            )
        }
        Surface(shape = CircleShape, color = CameraColors.Scrim.copy(alpha = 0.6f)) {
            Text(
                text = "Memindai…",
                modifier = Modifier.padding(horizontal = Spacing.componentMedium, vertical = Spacing.componentExtraTiny),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = CameraColors.Accent
            )
        }
    }
}

@Composable
fun ScanSweep(modifier: Modifier = Modifier, color: Color = CameraColors.Accent) {
    val transition = rememberInfiniteTransition()
    val position by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Reverse)
    )
    Canvas(modifier = modifier) {
        val bandHeight = size.height * 0.22f
        val lineY = size.height * position
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, color.copy(alpha = 0.28f), Color.Transparent),
                startY = lineY - bandHeight,
                endY = lineY + bandHeight
            ),
            topLeft = Offset(0f, lineY - bandHeight),
            size = Size(size.width, bandHeight * 2)
        )
        drawLine(
            color = color,
            start = Offset(0f, lineY),
            end = Offset(size.width, lineY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCornerBrackets(color: Color) {
    val stroke = 4.dp.toPx()
    val arm = size.minDimension * 0.16f
    val radius = 24.dp.toPx()
    val inset = stroke / 2
    val left = inset
    val top = inset
    val right = size.width - inset
    val bottom = size.height - inset
    val path = Path().apply {
        moveTo(left, top + arm)
        lineTo(left, top + radius)
        quadraticTo(left, top, left + radius, top)
        lineTo(left + arm, top)

        moveTo(right - arm, top)
        lineTo(right - radius, top)
        quadraticTo(right, top, right, top + radius)
        lineTo(right, top + arm)

        moveTo(right, bottom - arm)
        lineTo(right, bottom - radius)
        quadraticTo(right, bottom, right - radius, bottom)
        lineTo(right - arm, bottom)

        moveTo(left + arm, bottom)
        lineTo(left + radius, bottom)
        quadraticTo(left, bottom, left, bottom - radius)
        lineTo(left, bottom - arm)
    }
    drawPath(path = path, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    drawRoundRect(
        color = color.copy(alpha = 0.12f),
        topLeft = Offset(left, top),
        size = Size(right - left, bottom - top),
        cornerRadius = CornerRadius(radius),
        style = Stroke(width = 1.dp.toPx())
    )
}

@Composable
fun FocusIndicator(point: Offset, trigger: Int) {
    val scale = remember(trigger) { Animatable(1.4f) }
    val alpha = remember(trigger) { Animatable(1f) }
    LaunchedEffect(trigger) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        delay(700)
        alpha.animateTo(0f, tween(300))
    }
    val radiusPx = with(LocalDensity.current) { FocusRingSize.toPx() / 2 }
    Box(
        modifier = Modifier
            .offset { IntOffset((point.x - radiusPx).roundToInt(), (point.y - radiusPx).roundToInt()) }
            .size(FocusRingSize)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            }
            .border(2.dp, CameraColors.Accent, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(CameraColors.Accent)
        )
    }
}

fun Modifier.verticalScrim(top: Boolean): Modifier = background(
    Brush.verticalGradient(
        colors = if (top) {
            listOf(CameraColors.Scrim.copy(alpha = 0.75f), Color.Transparent)
        } else {
            listOf(Color.Transparent, CameraColors.Scrim.copy(alpha = 0.85f))
        }
    )
)

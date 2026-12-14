package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConcernLevel
import com.example.ui.theme.LocalAugurColors
import com.example.ui.theme.TabularNumberLarge
import com.example.ui.theme.TabularNumberSmall

/**
 * Renders the Augur Shield-Eye brand mark directly from the adaptive launcher icon vector layers
 * so Splash, Sign-In, and Home share the exact same razor-sharp mark at any size.
 */
@Composable
fun AugurBrandLogo(
    size: Dp = 64.dp,
    cornerRadius: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, LocalAugurColors.current.cardBorder.copy(alpha = 0.5f))
    ) {
        Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_background),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "Augur shield and eye emblem",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .matchParentSize()
                    .scale(1.18f)
            )
        }
    }
}

@Composable
fun concernColorPair(level: ConcernLevel): Pair<Color, Color> {
    val c = LocalAugurColors.current
    return when (level) {
        ConcernLevel.NONE -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
        ConcernLevel.LOW -> c.riskLow to c.riskLowContainer
        ConcernLevel.MODERATE -> c.riskModerate to c.riskModerateContainer
        ConcernLevel.HIGH -> c.riskHigh to c.riskHighContainer
        ConcernLevel.PROFESSIONAL_REVIEW -> c.riskProfessional to c.riskProfessionalContainer
    }
}

@Composable
fun ConcernBadge(
    level: ConcernLevel,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = concernColorPair(level)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(100.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = level.label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    contentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(100.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AugurCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    val borderColor = LocalAugurColors.current.cardBorder
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(1.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            content()
        }
    } else {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(1.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            content()
        }
    }
}

/**
 * Animated semicircle concern gauge for Agreement Reports.
 */
@Composable
fun AnimatedConcernGauge(
    level: ConcernLevel,
    modifier: Modifier = Modifier
) {
    val targetFraction = when (level) {
        ConcernLevel.NONE -> 0.08f
        ConcernLevel.LOW -> 0.25f
        ConcernLevel.MODERATE -> 0.52f
        ConcernLevel.HIGH -> 0.78f
        ConcernLevel.PROFESSIONAL_REVIEW -> 0.96f
    }
    val progress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "concernGauge"
    )
    val (activeColor, _) = concernColorPair(level)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier.size(width = 160.dp, height = 96.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 14.dp.toPx()
            val arcDiameter = size.width - strokeWidth
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
            val arcSize = Size(arcDiameter, arcDiameter)

            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = 180f,
                sweepAngle = 180f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when (level) {
                    ConcernLevel.NONE -> "—"
                    ConcernLevel.LOW -> "LOW"
                    ConcernLevel.MODERATE -> "MOD"
                    ConcernLevel.HIGH -> "HIGH"
                    ConcernLevel.PROFESSIONAL_REVIEW -> "REVIEW"
                },
                style = TabularNumberLarge,
                color = activeColor
            )
            Text(
                text = "Concern Level",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Circular countdown ring for Warranties.
 */
@Composable
fun WarrantyCountdownRing(
    daysRemaining: Int?,
    totalDays: Int,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val c = LocalAugurColors.current
    val fraction = when {
        daysRemaining == null -> 0f
        daysRemaining <= 0 -> 0f
        totalDays <= 0 -> 0.5f
        else -> (daysRemaining.toFloat() / totalDays.toFloat()).coerceIn(0.05f, 1f)
    }
    val ringColor = when {
        daysRemaining == null -> MaterialTheme.colorScheme.outline
        daysRemaining <= 0 -> c.riskProfessional
        daysRemaining <= 30 -> c.riskHigh
        daysRemaining <= 90 -> c.riskModerate
        else -> c.safe
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 6.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when {
                    daysRemaining == null -> "?"
                    daysRemaining <= 0 -> "Exp"
                    daysRemaining > 999 -> "${daysRemaining / 365}y"
                    else -> "${daysRemaining}d"
                },
                style = TabularNumberSmall,
                fontWeight = FontWeight.Bold,
                color = ringColor
            )
        }
    }
}

/**
 * Horizontal proportional spend breakdown bar chart built cleanly with Compose Canvas.
 */
@Composable
fun SpendCategoryBarChart(
    items: List<Pair<String, Double>>,
    currency: String,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val maxVal = items.maxOf { it.second }.coerceAtLeast(1.0)
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        LocalAugurColors.current.safe,
        LocalAugurColors.current.riskModerate,
        MaterialTheme.colorScheme.tertiary,
        LocalAugurColors.current.riskHigh
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.take(5).forEachIndexed { idx, (label, amount) ->
            val barColor = palette[idx % palette.size]
            val ratio = (amount / maxVal).toFloat().coerceIn(0.04f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = com.example.core.DateUtils.formatCurrency(amount, currency),
                        style = TabularNumberSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val track = MaterialTheme.colorScheme.surfaceVariant
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(100.dp))
                ) {
                    drawRect(color = track, size = size)
                    drawRect(
                        color = barColor,
                        size = Size(width = size.width * ratio, height = size.height)
                    )
                }
            }
        }
    }
}

@Composable
fun ScanningPulseBanner(
    stageLabel: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "scanPulse")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sweep"
    )
    val augurColors = LocalAugurColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stageLabel.ifBlank { "Processing document with Augur AI..." },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(100.dp))
            ) {
                drawRect(color = augurColors.cardBorder.copy(alpha = 0.4f))
                val beamWidth = size.width * 0.42f
                val left = (size.width - beamWidth) * sweep
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, augurColors.safe, Color.Transparent),
                        startX = left,
                        endX = left + beamWidth
                    ),
                    topLeft = Offset(left, 0f),
                    size = Size(beamWidth, size.height)
                )
            }
        }
    }
}

@Composable
fun DisclaimerBanner(
    text: String = "Preliminary AI assessment only — not legal advice. Always verify terms or consult a qualified advocate before signing.",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "Disclaimer",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    AugurCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(4.dp))
                action()
            }
        }
    }
}

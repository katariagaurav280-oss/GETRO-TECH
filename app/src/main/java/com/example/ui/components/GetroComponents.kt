package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TeamRole
import com.example.ui.theme.GetroAmber
import com.example.ui.theme.GetroAmberDim
import com.example.ui.theme.GetroBorder
import com.example.ui.theme.GetroCobalt
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroCyanDim
import com.example.ui.theme.GetroObsidian
import com.example.ui.theme.GetroSurface
import com.example.ui.theme.GetroSurfaceElevated
import com.example.ui.theme.GetroTextMuted
import com.example.ui.theme.GetroTextSecondary

/**
 * Nothing-inspired dot-matrix & blueprint background for Getro Tech's inner-architecture aesthetic.
 * Cached via drawWithCache + batched drawPoints so initial frames never stall SurfaceSyncGroup.
 */
fun Modifier.innerArchitectureGrid(): Modifier = this.drawWithCache {
    val spacing = 24.dp.toPx()
    val dotStrokeWidth = 2.2.dp.toPx()
    val dotColor = Color(0xFF1A2A42).copy(alpha = 0.55f)
    val lineColor = Color(0xFF1E3A5F).copy(alpha = 0.25f)

    val dots = ArrayList<Offset>()
    var x = spacing / 2f
    while (x < size.width) {
        var y = spacing / 2f
        while (y < size.height) {
            dots.add(Offset(x, y))
            y += spacing
        }
        x += spacing
    }

    val majorStep = spacing * 4f
    val verticalLines = ArrayList<Offset>()
    var gx = majorStep
    while (gx < size.width) {
        verticalLines.add(Offset(gx, 0f))
        verticalLines.add(Offset(gx, size.height))
        gx += majorStep
    }

    onDrawBehind {
        drawRect(color = GetroObsidian)
        if (verticalLines.isNotEmpty()) {
            drawPoints(
                points = verticalLines,
                pointMode = PointMode.Lines,
                color = lineColor,
                strokeWidth = 0.8f
            )
        }
        if (dots.isNotEmpty()) {
            drawPoints(
                points = dots,
                pointMode = PointMode.Points,
                color = dotColor,
                strokeWidth = dotStrokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun GetroCard(
    modifier: Modifier = Modifier,
    borderColor: Color = GetroBorder,
    containerColor: Color = GetroSurface,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp
    ) {
        content()
    }
}

@Composable
fun RoleBadge(role: TeamRole, modifier: Modifier = Modifier) {
    val (bg, fg, border) = when (role) {
        TeamRole.OWNER -> Triple(GetroCyanDim, GetroCyan, GetroCyan.copy(alpha = 0.6f))
        TeamRole.CO_LEADER -> Triple(GetroAmberDim, GetroAmber, GetroAmber.copy(alpha = 0.55f))
        TeamRole.MEMBER -> Triple(GetroSurfaceElevated, GetroTextSecondary, GetroBorder)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = role.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun TechHeaderBar(
    title: String,
    subtitle: String,
    role: TeamRole,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(GetroCyan)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                RoleBadge(role = role)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = GetroTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun TechEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier
) {
    GetroCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        borderColor = GetroBorder.copy(alpha = 0.8f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GetroCobalt.copy(alpha = 0.35f))
                    .border(1.dp, GetroCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = GetroCyan,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = GetroTextSecondary
            )
        }
    }
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    accent: Color = GetroCyan,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GetroSurfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = GetroTextMuted,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1
        )
    }
}

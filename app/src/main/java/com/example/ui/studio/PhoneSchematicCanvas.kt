package com.example.ui.studio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.InnerComponent
import com.example.data.PhoneDesign
import com.example.data.StudioSection
import com.example.ui.theme.GetroAmber
import com.example.ui.theme.GetroCobalt
import com.example.ui.theme.GetroCyan
import com.example.ui.theme.GetroEmerald
import kotlin.math.min

private data class ComponentHitBox(val component: InnerComponent, val rect: Rect)

@Composable
fun PhoneSchematicCanvas(
    design: PhoneDesign,
    section: StudioSection,
    selectedComponent: InnerComponent,
    onSelectComponent: (InnerComponent) -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "glyph_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1700, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    var hitBoxes by remember { mutableStateOf<List<ComponentHitBox>>(emptyList()) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(section) {
                detectTapGestures { tap ->
                    if (section == StudioSection.INNERWARE) {
                        hitBoxes.firstOrNull { it.rect.contains(tap) }?.let {
                            onSelectComponent(it.component)
                        }
                    }
                }
            }
    ) {
        if (size.width <= 10f || size.height <= 10f) return@Canvas
        val phoneW = min(size.width * 0.56f, size.height * 0.48f)
        val phoneH = phoneW * 2.02f
        val left = (size.width - phoneW) / 2f
        val top = (size.height - phoneH) / 2f
        val phoneRect = Rect(left, top, left + phoneW, top + phoneH)
        val frameCorner = when {
            design.frameEdge.contains("Micro-Curved") -> phoneW * 0.16f
            design.frameEdge.contains("Bumper") -> phoneW * 0.10f
            else -> phoneW * 0.13f
        }

        // Ambient radial glow behind device
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(GetroCyan.copy(alpha = 0.18f * pulse), Color.Transparent),
                center = center,
                radius = phoneH * 0.62f
            ),
            radius = phoneH * 0.62f,
            center = center
        )

        // Side buttons
        val btnColor = frameColorFor(design)
        drawRoundRect(
            color = btnColor,
            topLeft = Offset(phoneRect.right + 1f, top + phoneH * 0.24f),
            size = Size(5f, phoneH * 0.10f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawRoundRect(
            color = btnColor,
            topLeft = Offset(phoneRect.left - 6f, top + phoneH * 0.20f),
            size = Size(5f, phoneH * 0.08f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawRoundRect(
            color = btnColor,
            topLeft = Offset(phoneRect.left - 6f, top + phoneH * 0.30f),
            size = Size(5f, phoneH * 0.08f),
            cornerRadius = CornerRadius(3f, 3f)
        )

        // Outer metallic chassis
        drawRoundRect(
            color = bodyColorFor(design),
            topLeft = phoneRect.topLeft,
            size = phoneRect.size,
            cornerRadius = CornerRadius(frameCorner, frameCorner)
        )
        drawRoundRect(
            color = btnColor,
            topLeft = phoneRect.topLeft,
            size = phoneRect.size,
            cornerRadius = CornerRadius(frameCorner, frameCorner),
            style = Stroke(width = if (design.frameEdge.contains("Bumper")) 8f else 5f)
        )

        when (section) {
            StudioSection.HARDWARE -> drawHardwareBack(phoneRect, frameCorner, design, pulse)
            StudioSection.DISPLAY -> drawDisplayFront(phoneRect, frameCorner, design, pulse)
            StudioSection.INNERWARE -> {
                hitBoxes = drawInnerwareBlueprint(phoneRect, frameCorner, design, selectedComponent, pulse)
            }
        }
    }
}

private fun bodyColorFor(design: PhoneDesign): Color = when {
    design.colorway.contains("Arctic") -> Color(0xFF1E2633)
    design.colorway.contains("Cobalt") -> Color(0xFF0A1B38)
    design.colorway.contains("Carbon") -> Color(0xFF0B0D11)
    else -> Color(0xFF090F1A)
}

private fun frameColorFor(design: PhoneDesign): Color = when {
    design.chassisMaterial.contains("Titanium") -> Color(0xFF7D95B5)
    design.chassisMaterial.contains("Aluminum") -> Color(0xFF547299)
    design.chassisMaterial.contains("Carbon") -> Color(0xFF33435C)
    else -> Color(0xFF1AA3FF).copy(alpha = 0.7f)
}

private fun DrawScope.drawHardwareBack(
    rect: Rect,
    corner: Float,
    design: PhoneDesign,
    pulse: Float
) {
    val w = rect.width
    val h = rect.height
    val inset = w * 0.045f

    // Rear glass / transparent shell sheen
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.06f), Color.Transparent, GetroCyan.copy(alpha = 0.07f)),
            start = rect.topLeft,
            end = rect.bottomRight
        ),
        topLeft = Offset(rect.left + inset, rect.top + inset),
        size = Size(w - inset * 2, h - inset * 2),
        cornerRadius = CornerRadius(corner * 0.85f, corner * 0.85f)
    )

    // Subtle screw points (Nothing industrial vibe)
    val screwColor = Color(0xFF5B7394)
    val screwOffsets = listOf(
        Offset(rect.left + w * 0.14f, rect.top + h * 0.08f),
        Offset(rect.right - w * 0.14f, rect.top + h * 0.08f),
        Offset(rect.left + w * 0.14f, rect.bottom - h * 0.08f),
        Offset(rect.right - w * 0.14f, rect.bottom - h * 0.08f),
        Offset(rect.left + w * 0.14f, rect.center.y),
        Offset(rect.right - w * 0.14f, rect.center.y),
    )
    screwOffsets.forEach {
        drawCircle(screwColor, radius = 3.2f, center = it)
        drawCircle(Color(0xFF05070B), radius = 1.4f, center = it)
    }

    // Camera Island
    val camW = w * 0.40f
    val camH = h * 0.20f
    val camLeft = rect.left + w * 0.11f
    val camTop = rect.top + h * 0.065f
    drawRoundRect(
        color = Color(0xFF101929),
        topLeft = Offset(camLeft, camTop),
        size = Size(camW, camH),
        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
    )
    drawRoundRect(
        color = GetroCyan.copy(alpha = 0.45f),
        topLeft = Offset(camLeft, camTop),
        size = Size(camW, camH),
        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
        style = Stroke(2f)
    )
    val lensCount = when {
        design.cameras.contains("Quad") -> 4
        design.cameras.contains("Triple") -> 3
        design.cameras.contains("Single") -> 1
        else -> 2
    }
    val lensR = w * 0.062f
    val lensPositions = when (lensCount) {
        1 -> listOf(Offset(camLeft + camW * 0.5f, camTop + camH * 0.5f))
        2 -> listOf(
            Offset(camLeft + camW * 0.36f, camTop + camH * 0.30f),
            Offset(camLeft + camW * 0.36f, camTop + camH * 0.70f)
        )
        3 -> listOf(
            Offset(camLeft + camW * 0.33f, camTop + camH * 0.29f),
            Offset(camLeft + camW * 0.33f, camTop + camH * 0.71f),
            Offset(camLeft + camW * 0.70f, camTop + camH * 0.50f)
        )
        else -> listOf(
            Offset(camLeft + camW * 0.31f, camTop + camH * 0.30f),
            Offset(camLeft + camW * 0.31f, camTop + camH * 0.70f),
            Offset(camLeft + camW * 0.70f, camTop + camH * 0.30f),
            Offset(camLeft + camW * 0.70f, camTop + camH * 0.70f)
        )
    }
    lensPositions.forEach { lp ->
        drawCircle(Color(0xFF04070D), radius = lensR, center = lp)
        drawCircle(GetroCobalt, radius = lensR, center = lp, style = Stroke(2.5f))
        drawCircle(GetroCyan.copy(alpha = 0.5f), radius = lensR * 0.45f, center = lp)
    }

    // Center wireless charging coil outline
    val coilRadius = w * 0.25f
    drawCircle(
        color = Color(0xFF283B59),
        radius = coilRadius,
        center = Offset(rect.center.x, rect.top + h * 0.53f),
        style = Stroke(width = 4f)
    )
    drawCircle(
        color = Color(0xFF1D2C44),
        radius = coilRadius * 0.82f,
        center = Offset(rect.center.x, rect.top + h * 0.53f),
        style = Stroke(width = 2f)
    )

    // Nothing-inspired Glyph LED strips
    if (!design.glyphPattern.contains("Off")) {
        val glyphColor = GetroCyan.copy(alpha = 0.65f + 0.35f * pulse)
        val glowColor = GetroCyan.copy(alpha = 0.22f * pulse)
        when {
            design.glyphPattern.contains("Tri-Segment") -> {
                // C-arc around coil + diagonal flash + bottom bar
                drawArc(
                    color = glowColor,
                    startAngle = 120f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(rect.center.x - coilRadius - 10f, rect.top + h * 0.53f - coilRadius - 10f),
                    size = Size((coilRadius + 10f) * 2, (coilRadius + 10f) * 2),
                    style = Stroke(12f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = glyphColor,
                    startAngle = 120f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(rect.center.x - coilRadius - 10f, rect.top + h * 0.53f - coilRadius - 10f),
                    size = Size((coilRadius + 10f) * 2, (coilRadius + 10f) * 2),
                    style = Stroke(4.5f, cap = StrokeCap.Round)
                )
                drawLine(
                    color = glyphColor,
                    start = Offset(rect.right - w * 0.28f, rect.top + h * 0.14f),
                    end = Offset(rect.right - w * 0.13f, rect.top + h * 0.26f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = glyphColor,
                    start = Offset(rect.center.x, rect.top + h * 0.72f),
                    end = Offset(rect.center.x, rect.top + h * 0.86f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }
            design.glyphPattern.contains("Minimal") -> {
                drawArc(
                    color = glyphColor,
                    startAngle = 210f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(rect.center.x - coilRadius, rect.top + h * 0.53f - coilRadius),
                    size = Size(coilRadius * 2, coilRadius * 2),
                    style = Stroke(5f, cap = StrokeCap.Round)
                )
            }
            else -> {
                // Matrix dot strip
                for (i in 0..7) {
                    val dy = rect.top + h * 0.34f + i * (h * 0.055f)
                    drawCircle(
                        color = glyphColor.copy(alpha = if (i % 2 == 0) pulse else 0.35f),
                        radius = 4f,
                        center = Offset(rect.right - w * 0.18f, dy)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDisplayFront(
    rect: Rect,
    corner: Float,
    design: PhoneDesign,
    pulse: Float
) {
    val w = rect.width
    val h = rect.height
    val bezel = when {
        design.bezelStyle.contains("Ultra-Slim") -> w * 0.032f
        design.bezelStyle.contains("Rugged") -> w * 0.072f
        else -> w * 0.048f
    }

    val screenLeft = rect.left + bezel
    val screenTop = rect.top + bezel
    val screenW = w - bezel * 2
    val screenH = h - bezel * 2

    // Display panel glass
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF0A1D3B), Color(0xFF060B14), Color(0xFF081426))
        ),
        topLeft = Offset(screenLeft, screenTop),
        size = Size(screenW, screenH),
        cornerRadius = CornerRadius(corner - bezel * 0.5f, corner - bezel * 0.5f)
    )

    // Subtle futuristic dot wave screen preview
    val lineColor = GetroCyan.copy(alpha = 0.25f + 0.15f * pulse)
    for (row in 1..6) {
        val y = screenTop + screenH * (0.28f + row * 0.09f)
        drawLine(
            color = lineColor.copy(alpha = 0.15f),
            start = Offset(screenLeft + 18f, y),
            end = Offset(screenLeft + screenW - 18f, y),
            strokeWidth = 1f
        )
    }
    // Lockscreen geometric ring widget
    drawCircle(
        color = GetroCyan.copy(alpha = 0.55f),
        radius = screenW * 0.22f,
        center = Offset(rect.center.x, screenTop + screenH * 0.36f),
        style = Stroke(width = 3f)
    )
    drawCircle(
        color = GetroEmerald.copy(alpha = 0.6f * pulse),
        radius = screenW * 0.06f,
        center = Offset(rect.center.x, screenTop + screenH * 0.86f),
        style = Stroke(width = 2.5f)
    )

    // Bottom gesture pill
    drawRoundRect(
        color = Color.White.copy(alpha = 0.5f),
        topLeft = Offset(rect.center.x - screenW * 0.18f, screenTop + screenH - 14f),
        size = Size(screenW * 0.36f, 4f),
        cornerRadius = CornerRadius(3f, 3f)
    )

    // Cutout style
    when {
        design.cutoutStyle.contains("Punch-Hole") -> {
            drawCircle(
                color = Color.Black,
                radius = w * 0.032f,
                center = Offset(rect.center.x, screenTop + w * 0.07f)
            )
            drawCircle(
                color = GetroCyan.copy(alpha = 0.45f),
                radius = w * 0.032f,
                center = Offset(rect.center.x, screenTop + w * 0.07f),
                style = Stroke(1.5f)
            )
        }
        design.cutoutStyle.contains("Pill") -> {
            val pillW = w * 0.26f
            val pillH = w * 0.065f
            drawRoundRect(
                color = Color.Black,
                topLeft = Offset(rect.center.x - pillW / 2f, screenTop + w * 0.042f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
            )
            drawCircle(
                color = GetroCyan.copy(alpha = 0.4f),
                radius = pillH * 0.22f,
                center = Offset(rect.center.x + pillW * 0.26f, screenTop + w * 0.042f + pillH / 2f)
            )
        }
        design.cutoutStyle.contains("Tear-Drop") -> {
            drawCircle(
                color = Color.Black,
                radius = w * 0.04f,
                center = Offset(rect.center.x, screenTop + w * 0.035f)
            )
        }
        else -> {
            // Under-display dashed ring
            drawCircle(
                color = GetroCyan.copy(alpha = 0.3f * pulse),
                radius = w * 0.028f,
                center = Offset(rect.center.x, screenTop + w * 0.07f),
                style = Stroke(1.5f)
            )
        }
    }
}

private fun DrawScope.drawInnerwareBlueprint(
    rect: Rect,
    corner: Float,
    design: PhoneDesign,
    selected: InnerComponent,
    pulse: Float
): List<ComponentHitBox> {
    val w = rect.width
    val h = rect.height
    val inset = w * 0.055f

    // PCB substrate base color from Motherboard option
    val pcbBase = when {
        design.motherboard.contains("Matte Black") -> Color(0xFF0A0D12)
        design.motherboard.contains("Gold") -> Color(0xFF1D1A12)
        design.motherboard.contains("Cyan") -> Color(0xFF091B26)
        else -> Color(0xFF0A1B36)
    }

    drawRoundRect(
        color = pcbBase,
        topLeft = Offset(rect.left + inset, rect.top + inset),
        size = Size(w - inset * 2, h - inset * 2),
        cornerRadius = CornerRadius(corner * 0.8f, corner * 0.8f)
    )

    // Trace lines
    val traceColor = if (design.motherboard.contains("Gold")) Color(0xFFD4A742).copy(alpha = 0.28f)
    else GetroCyan.copy(alpha = 0.24f)
    for (i in 1..6) {
        val x = rect.left + w * (0.14f + i * 0.11f)
        drawLine(traceColor, Offset(x, rect.top + inset * 1.6f), Offset(x, rect.bottom - inset * 1.6f), 1.3f)
    }

    // Define clickable hitboxes for ALL 10 Inner-ware components
    val boxes = listOf(
        ComponentHitBox(InnerComponent.CAMERAS, Rect(rect.left + w * 0.09f, rect.top + h * 0.05f, rect.left + w * 0.48f, rect.top + h * 0.22f)),
        ComponentHitBox(InnerComponent.SENSORS, Rect(rect.left + w * 0.52f, rect.top + h * 0.05f, rect.left + w * 0.91f, rect.top + h * 0.14f)),
        ComponentHitBox(InnerComponent.MOTHERBOARD, Rect(rect.left + w * 0.09f, rect.top + h * 0.23f, rect.left + w * 0.91f, rect.top + h * 0.45f)),
        ComponentHitBox(InnerComponent.PROCESSOR, Rect(rect.left + w * 0.13f, rect.top + h * 0.26f, rect.left + w * 0.47f, rect.top + h * 0.40f)),
        ComponentHitBox(InnerComponent.RAM, Rect(rect.left + w * 0.52f, rect.top + h * 0.26f, rect.left + w * 0.87f, rect.top + h * 0.33f)),
        ComponentHitBox(InnerComponent.STORAGE, Rect(rect.left + w * 0.52f, rect.top + h * 0.35f, rect.left + w * 0.87f, rect.top + h * 0.42f)),
        ComponentHitBox(InnerComponent.COOLING, Rect(rect.left + w * 0.10f, rect.top + h * 0.46f, rect.left + w * 0.90f, rect.top + h * 0.54f)),
        ComponentHitBox(InnerComponent.BATTERY, Rect(rect.left + w * 0.12f, rect.top + h * 0.55f, rect.left + w * 0.88f, rect.top + h * 0.82f)),
        ComponentHitBox(InnerComponent.SPEAKERS, Rect(rect.left + w * 0.10f, rect.top + h * 0.84f, rect.left + w * 0.44f, rect.top + h * 0.93f)),
        ComponentHitBox(InnerComponent.CONNECTORS, Rect(rect.left + w * 0.48f, rect.top + h * 0.84f, rect.left + w * 0.90f, rect.top + h * 0.93f)),
    )

    // Render each module with clear color semantics
    boxes.forEach { box ->
        val isSel = box.component == selected
        val fill = when (box.component) {
            InnerComponent.CAMERAS -> Color(0xFF15253F)
            InnerComponent.SENSORS -> Color(0xFF102A36)
            InnerComponent.MOTHERBOARD -> Color.Transparent
            InnerComponent.PROCESSOR -> Color(0xFF13335C)
            InnerComponent.RAM -> Color(0xFF163D38)
            InnerComponent.STORAGE -> Color(0xFF2B2242)
            InnerComponent.COOLING -> Color(0xFF3E2616)
            InnerComponent.BATTERY -> Color(0xFF0E291F)
            InnerComponent.SPEAKERS -> Color(0xFF262B38)
            InnerComponent.CONNECTORS -> Color(0xFF1A2842)
        }
        val accent = when (box.component) {
            InnerComponent.COOLING -> GetroAmber
            InnerComponent.BATTERY -> GetroEmerald
            else -> GetroCyan
        }
        if (fill != Color.Transparent) {
            drawRoundRect(
                color = fill.copy(alpha = if (isSel) 0.95f else 0.78f),
                topLeft = box.rect.topLeft,
                size = box.rect.size,
                cornerRadius = CornerRadius(10f, 10f)
            )
        }
        drawRoundRect(
            color = if (isSel) accent.copy(alpha = 0.7f + 0.3f * pulse) else accent.copy(alpha = 0.38f),
            topLeft = box.rect.topLeft,
            size = box.rect.size,
            cornerRadius = CornerRadius(10f, 10f),
            style = Stroke(width = if (isSel) 4.5f else 1.8f)
        )

        // Internal detail icons per component
        when (box.component) {
            InnerComponent.CAMERAS -> {
                val r = box.rect.height * 0.25f
                drawCircle(GetroCyan.copy(alpha = 0.5f), r, Offset(box.rect.left + box.rect.width * 0.32f, box.rect.center.y), style = Stroke(2.5f))
                drawCircle(GetroCyan.copy(alpha = 0.5f), r, Offset(box.rect.left + box.rect.width * 0.70f, box.rect.center.y), style = Stroke(2.5f))
            }
            InnerComponent.BATTERY -> {
                // Cell bars
                drawLine(GetroEmerald.copy(alpha = 0.45f), Offset(box.rect.left + 14f, box.rect.center.y), Offset(box.rect.right - 14f, box.rect.center.y), 2.5f)
                drawRect(
                    color = GetroEmerald.copy(alpha = 0.20f),
                    topLeft = Offset(box.rect.left + 16f, box.rect.top + 16f),
                    size = Size(box.rect.width - 32f, box.rect.height * 0.32f)
                )
            }
            InnerComponent.PROCESSOR -> {
                // Die pins
                drawRoundRect(
                    color = GetroCyan.copy(alpha = 0.45f),
                    topLeft = Offset(box.rect.center.x - 16f, box.rect.center.y - 16f),
                    size = Size(32f, 32f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            InnerComponent.COOLING -> {
                // Heatpipe waves
                drawLine(GetroAmber.copy(alpha = 0.7f), Offset(box.rect.left + 12f, box.rect.center.y - 4f), Offset(box.rect.right - 12f, box.rect.center.y - 4f), 3f, StrokeCap.Round)
                drawLine(GetroAmber.copy(alpha = 0.7f), Offset(box.rect.left + 12f, box.rect.center.y + 4f), Offset(box.rect.right - 12f, box.rect.center.y + 4f), 3f, StrokeCap.Round)
            }
            else -> Unit
        }
    }

    // Reverse order so smaller inner chips (Processor/RAM/Storage) win tap hit-tests over Motherboard
    return boxes.sortedBy { it.rect.width * it.rect.height }
}

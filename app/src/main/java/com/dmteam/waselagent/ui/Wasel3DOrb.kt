package com.dmteam.waselagent.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dmteam.waselagent.core.OrbStatus
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Wasel3DOrb(
    status: OrbStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 210.dp
) {
    val targetPrimary = when (status) {
        OrbStatus.IDLE -> Color(0xFF00D4FF)
        OrbStatus.LISTENING -> Color(0xFF00F5FF)
        OrbStatus.THINKING -> Color(0xFF9D4EDD)
        OrbStatus.ACTING -> Color(0xFF00F5A0)
        OrbStatus.NEEDS_CONFIRMATION -> Color(0xFFFFB703)
        OrbStatus.ERROR -> Color(0xFFFF3B5C)
    }
    val targetSecondary = when (status) {
        OrbStatus.IDLE -> Color(0xFF3A0CA3)
        OrbStatus.LISTENING -> Color(0xFF4361EE)
        OrbStatus.THINKING -> Color(0xFF00BBF9)
        OrbStatus.ACTING -> Color(0xFF00D9F5)
        OrbStatus.NEEDS_CONFIRMATION -> Color(0xFFFB8500)
        OrbStatus.ERROR -> Color(0xFF9B2226)
    }

    val primary by animateColorAsState(targetPrimary, tween(450), label = "primary")
    val secondary by animateColorAsState(targetSecondary, tween(450), label = "secondary")

    val inf = rememberInfiniteTransition(label = "orb3d")
    val spinDuration = when (status) {
        OrbStatus.THINKING -> 2200
        OrbStatus.ACTING -> 1800
        OrbStatus.LISTENING -> 3200
        else -> 6500
    }
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(spinDuration, easing = LinearEasing)),
        label = "angle"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            tween(if (status == OrbStatus.LISTENING) 900 else 1800, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = (this.size.minDimension / 2f) * 0.56f * pulse

            // Ambient outer halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 1.9f
                ),
                radius = r * 1.9f,
                center = Offset(cx, cy)
            )

            // Back half of 3D orbital rings
            rotate(degrees = angle * 0.6f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = primary.copy(alpha = 0.28f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.48f, cy - r * 0.42f),
                    size = Size(r * 2.96f, r * 0.84f),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }
            rotate(degrees = -angle * 0.45f + 58f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = secondary.copy(alpha = 0.30f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.38f, cy - r * 0.36f),
                    size = Size(r * 2.76f, r * 0.72f),
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
            }

            // 3D volumetric glass-plasma sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        primary.copy(alpha = 0.95f),
                        secondary.copy(alpha = 0.90f),
                        Color(0xFF040712)
                    ),
                    center = Offset(cx - r * 0.28f, cy - r * 0.30f),
                    radius = r * 1.35f
                ),
                radius = r,
                center = Offset(cx, cy)
            )

            // Specular curved highlight for realistic 3D depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx - r * 0.34f, cy - r * 0.36f),
                    radius = r * 0.52f
                ),
                radius = r * 0.46f,
                center = Offset(cx - r * 0.30f, cy - r * 0.32f)
            )

            // Front glowing orbital rings
            rotate(degrees = angle * 0.6f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = primary.copy(alpha = 0.92f),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.48f, cy - r * 0.42f),
                    size = Size(r * 2.96f, r * 0.84f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }
            rotate(degrees = -angle * 0.45f + 58f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = Color.White.copy(alpha = 0.65f),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.38f, cy - r * 0.36f),
                    size = Size(r * 2.76f, r * 0.72f),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }

            // Orbiting energy node (satellite)
            val rad = Math.toRadians(angle.toDouble())
            val sx = cx + (r * 1.48f * cos(rad)).toFloat()
            val sy = cy + (r * 0.42f * sin(rad)).toFloat()
            drawCircle(color = Color.White, radius = 8f, center = Offset(sx, sy))
            drawCircle(color = primary.copy(alpha = 0.5f), radius = 16f, center = Offset(sx, sy))
        }
    }
}

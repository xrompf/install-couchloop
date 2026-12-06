package com.example

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun SquigglyLinearProgressIndicator(
  progress: Float,
  modifier: Modifier = Modifier,
  activeColor: Color,
  trackColor: Color,
  strokeWidth: Dp = 4.dp,
  amplitude: Dp = 3.5.dp,
  wavelength: Dp = 28.dp,
  gap: Dp = 8.dp,
) {
  val clampedProgress = progress.coerceIn(0f, 1f)
  val infiniteTransition = rememberInfiniteTransition(label = "squiggly_wave")
  val phase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "wave_phase",
    )

  val wavePath = remember { Path() }

  Canvas(modifier = modifier.height(amplitude * 2 + strokeWidth + 4.dp)) {
    val strokePx = strokeWidth.toPx()
    val halfStroke = strokePx / 2f
    val ampPx = amplitude.toPx()
    val waveLenPx = wavelength.toPx().coerceAtLeast(1f)
    val gapPx = gap.toPx()
    val centerY = size.height / 2f

    val startX = halfStroke
    val endX = (size.width - halfStroke).coerceAtLeast(startX)
    val totalSpan = (endX - startX).coerceAtLeast(0f)
    val activeEndX = startX + totalSpan * clampedProgress

    if (activeEndX > startX) {
      wavePath.reset()
      val twoPiOverLambda = (2.0 * PI / waveLenPx).toFloat()
      val firstY = centerY + ampPx * sin(-phase)
      wavePath.moveTo(startX, firstY)

      val step = 2.5f
      var x = startX + step
      while (x < activeEndX) {
        val y = centerY + ampPx * sin((x - startX) * twoPiOverLambda - phase)
        wavePath.lineTo(x, y)
        x += step
      }
      val endY = centerY + ampPx * sin((activeEndX - startX) * twoPiOverLambda - phase)
      wavePath.lineTo(activeEndX, endY)

      drawPath(
        path = wavePath,
        color = activeColor,
        style =
          Stroke(
            width = strokePx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
      )
    }

    val trackStartX = if (activeEndX > startX) activeEndX + gapPx else startX
    if (trackStartX < endX) {
      drawLine(
        color = trackColor,
        start = Offset(trackStartX, centerY),
        end = Offset(endX, centerY),
        strokeWidth = strokePx,
        cap = StrokeCap.Round,
      )
    }

    if (clampedProgress < 0.99f && totalSpan > strokePx) {
      drawCircle(
        color = activeColor,
        radius = halfStroke,
        center = Offset(endX, centerY),
      )
    }
  }
}

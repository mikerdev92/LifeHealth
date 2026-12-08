package com.health.lifeplus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics

@Composable
fun Glyph(
    name: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.clearAndSetSemantics {}) {
        when (name) {
            "water" -> drawDrop(tint)
            "coffee" -> drawCup(tint)
            "cigarettes" -> drawCigarette(tint)
            "steps" -> drawFootprints(tint)
            "sleep", "moon" -> drawMoon(tint)
            "reading" -> drawBook(tint)
            "settings" -> drawGear(tint)
            "home" -> drawHome(tint)
            "stats" -> drawBars(tint)
            "spark" -> drawSpark(tint)
            "person" -> drawPerson(tint)
            "plus" -> drawPlus(tint)
            "minus" -> drawMinus(tint)
            "chevron" -> drawChevron(tint)
            "calendar" -> drawCalendar(tint)
            "note" -> drawNote(tint)
            "leaf" -> drawLeaf(tint)
            "close" -> drawClose(tint)
            "meal" -> drawPlate(tint)
            "event" -> drawRing(tint)
            "care" -> drawHeart(tint)
            else -> drawCircle(color = tint, radius = size.minDimension * 0.28f)
        }
    }
}

private fun DrawScope.line(widthFraction: Float = 0.085f) = Stroke(
    width = size.minDimension * widthFraction,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round,
)

private fun DrawScope.drawDrop(tint: Color) {
    val cx = size.width / 2f
    val path = Path().apply {
        moveTo(cx, size.height * 0.06f)
        cubicTo(
            size.width * 0.98f, size.height * 0.40f,
            size.width * 0.80f, size.height * 0.96f,
            cx, size.height * 0.96f,
        )
        cubicTo(
            size.width * 0.20f, size.height * 0.96f,
            size.width * 0.02f, size.height * 0.40f,
            cx, size.height * 0.06f,
        )
        close()
    }
    drawPath(path, tint, style = line(0.09f))
}

private fun DrawScope.drawCup(tint: Color) {
    val stroke = line(0.075f)
    drawArc(
        color = tint,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(size.width * 0.28f, size.height * 0.02f),
        size = Size(size.width * 0.16f, size.height * 0.24f),
        style = stroke,
    )
    drawArc(
        color = tint,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(size.width * 0.50f, size.height * 0.02f),
        size = Size(size.width * 0.16f, size.height * 0.24f),
        style = stroke,
    )
    val body = Path().apply {
        moveTo(size.width * 0.16f, size.height * 0.40f)
        lineTo(size.width * 0.26f, size.height * 0.78f)
        quadraticTo(size.width * 0.32f, size.height * 0.92f, size.width * 0.50f, size.height * 0.92f)
        quadraticTo(size.width * 0.68f, size.height * 0.92f, size.width * 0.74f, size.height * 0.78f)
        lineTo(size.width * 0.84f, size.height * 0.40f)
    }
    drawPath(body, tint, style = stroke)
    drawLine(
        tint,
        Offset(size.width * 0.16f, size.height * 0.40f),
        Offset(size.width * 0.84f, size.height * 0.40f),
        stroke.width,
        StrokeCap.Round,
    )
    drawArc(
        color = tint,
        startAngle = -80f,
        sweepAngle = 200f,
        useCenter = false,
        topLeft = Offset(size.width * 0.66f, size.height * 0.46f),
        size = Size(size.width * 0.26f, size.height * 0.32f),
        style = stroke,
    )
}

private fun DrawScope.drawCigarette(tint: Color) {
    val stroke = line(0.075f)
    drawArc(
        color = tint,
        startAngle = 200f,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(size.width * 0.02f, size.height * 0.08f),
        size = Size(size.width * 0.22f, size.height * 0.28f),
        style = stroke,
    )
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.10f, size.height * 0.40f),
        size = Size(size.width * 0.78f, size.height * 0.26f),
        cornerRadius = CornerRadius(size.minDimension * 0.08f),
        style = stroke,
    )
    drawLine(
        tint,
        Offset(size.width * 0.68f, size.height * 0.40f),
        Offset(size.width * 0.68f, size.height * 0.66f),
        stroke.width,
        StrokeCap.Round,
    )
}

private fun DrawScope.drawFootprints(tint: Color) {
    val stroke = line(0.07f)
    drawOval(
        color = tint,
        topLeft = Offset(size.width * 0.14f, size.height * 0.42f),
        size = Size(size.width * 0.30f, size.height * 0.46f),
        style = stroke,
    )
    drawCircle(tint, size.minDimension * 0.055f, Offset(size.width * 0.20f, size.height * 0.34f), style = stroke)
    drawCircle(tint, size.minDimension * 0.05f, Offset(size.width * 0.34f, size.height * 0.28f), style = stroke)
    drawOval(
        color = tint,
        topLeft = Offset(size.width * 0.52f, size.height * 0.16f),
        size = Size(size.width * 0.28f, size.height * 0.42f),
        style = stroke,
    )
    drawCircle(tint, size.minDimension * 0.05f, Offset(size.width * 0.58f, size.height * 0.12f), style = stroke)
    drawCircle(tint, size.minDimension * 0.045f, Offset(size.width * 0.72f, size.height * 0.10f), style = stroke)
}

private fun DrawScope.drawMoon(tint: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.70f, size.height * 0.12f)
        cubicTo(
            size.width * 0.12f, size.height * 0.18f,
            size.width * 0.12f, size.height * 0.82f,
            size.width * 0.70f, size.height * 0.88f,
        )
        cubicTo(
            size.width * 0.36f, size.height * 0.70f,
            size.width * 0.36f, size.height * 0.30f,
            size.width * 0.70f, size.height * 0.12f,
        )
        close()
    }
    drawPath(path, tint)
}

private fun DrawScope.drawBook(tint: Color) {
    val stroke = line(0.075f)
    val radius = CornerRadius(size.minDimension * 0.08f)
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.10f, size.height * 0.18f),
        size = Size(size.width * 0.38f, size.height * 0.64f),
        cornerRadius = radius,
        style = stroke,
    )
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.52f, size.height * 0.18f),
        size = Size(size.width * 0.38f, size.height * 0.64f),
        cornerRadius = radius,
        style = stroke,
    )
}

private fun DrawScope.drawGear(tint: Color) {
    val center = Offset(size.width / 2f, size.height / 2f)
    drawCircle(tint, size.minDimension * 0.22f, center, style = Stroke(size.minDimension * 0.08f))
    repeat(8) { index ->
        rotate(index * 45f, center) {
            drawLine(
                color = tint,
                start = Offset(center.x, center.y - size.minDimension * 0.28f),
                end = Offset(center.x, center.y - size.minDimension * 0.46f),
                strokeWidth = size.minDimension * 0.1f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawHome(tint: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.5f, size.height * 0.12f)
        lineTo(size.width * 0.12f, size.height * 0.46f)
        lineTo(size.width * 0.28f, size.height * 0.46f)
        lineTo(size.width * 0.28f, size.height * 0.86f)
        lineTo(size.width * 0.72f, size.height * 0.86f)
        lineTo(size.width * 0.72f, size.height * 0.46f)
        lineTo(size.width * 0.88f, size.height * 0.46f)
        close()
    }
    drawPath(path, tint)
}

private fun DrawScope.drawBars(tint: Color) {
    val radius = CornerRadius(size.minDimension * 0.08f)
    drawRoundRect(tint, Offset(size.width * 0.12f, size.height * 0.52f), Size(size.width * 0.18f, size.height * 0.34f), radius)
    drawRoundRect(tint, Offset(size.width * 0.41f, size.height * 0.28f), Size(size.width * 0.18f, size.height * 0.58f), radius)
    drawRoundRect(tint, Offset(size.width * 0.70f, size.height * 0.14f), Size(size.width * 0.18f, size.height * 0.72f), radius)
}

private fun DrawScope.drawSpark(tint: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.5f, 0f)
        lineTo(size.width * 0.62f, size.height * 0.38f)
        lineTo(size.width, size.height * 0.5f)
        lineTo(size.width * 0.62f, size.height * 0.62f)
        lineTo(size.width * 0.5f, size.height)
        lineTo(size.width * 0.38f, size.height * 0.62f)
        lineTo(0f, size.height * 0.5f)
        lineTo(size.width * 0.38f, size.height * 0.38f)
        close()
    }
    drawPath(path, tint)
}

private fun DrawScope.drawPerson(tint: Color) {
    drawCircle(tint, size.minDimension * 0.16f, Offset(size.width / 2f, size.height * 0.28f))
    drawArc(
        color = tint,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(size.width * 0.16f, size.height * 0.48f),
        size = Size(size.width * 0.68f, size.height * 0.7f),
        style = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawPlus(tint: Color) {
    val stroke = size.minDimension * 0.12f
    drawLine(tint, Offset(size.width * 0.2f, size.height / 2f), Offset(size.width * 0.8f, size.height / 2f), stroke, StrokeCap.Round)
    drawLine(tint, Offset(size.width / 2f, size.height * 0.2f), Offset(size.width / 2f, size.height * 0.8f), stroke, StrokeCap.Round)
}

private fun DrawScope.drawMinus(tint: Color) {
    drawLine(
        tint,
        Offset(size.width * 0.22f, size.height / 2f),
        Offset(size.width * 0.78f, size.height / 2f),
        size.minDimension * 0.12f,
        StrokeCap.Round,
    )
}

private fun DrawScope.drawChevron(tint: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.62f, size.height * 0.18f)
        lineTo(size.width * 0.34f, size.height * 0.5f)
        lineTo(size.width * 0.62f, size.height * 0.82f)
    }
    drawPath(path, tint, style = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round))
}

private fun DrawScope.drawCalendar(tint: Color) {
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.14f, size.height * 0.22f),
        size = Size(size.width * 0.72f, size.height * 0.62f),
        cornerRadius = CornerRadius(size.minDimension * 0.1f),
        style = Stroke(width = size.minDimension * 0.08f),
    )
    drawLine(tint, Offset(size.width * 0.14f, size.height * 0.42f), Offset(size.width * 0.86f, size.height * 0.42f), size.minDimension * 0.08f)
    drawLine(tint, Offset(size.width * 0.32f, size.height * 0.12f), Offset(size.width * 0.32f, size.height * 0.32f), size.minDimension * 0.08f, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.68f, size.height * 0.12f), Offset(size.width * 0.68f, size.height * 0.32f), size.minDimension * 0.08f, StrokeCap.Round)
}

private fun DrawScope.drawNote(tint: Color) {
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.18f, size.height * 0.12f),
        size = Size(size.width * 0.64f, size.height * 0.76f),
        cornerRadius = CornerRadius(size.minDimension * 0.1f),
        style = Stroke(width = size.minDimension * 0.08f),
    )
    drawLine(tint, Offset(size.width * 0.32f, size.height * 0.38f), Offset(size.width * 0.68f, size.height * 0.38f), size.minDimension * 0.07f, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.32f, size.height * 0.54f), Offset(size.width * 0.68f, size.height * 0.54f), size.minDimension * 0.07f, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.32f, size.height * 0.70f), Offset(size.width * 0.54f, size.height * 0.70f), size.minDimension * 0.07f, StrokeCap.Round)
}

private fun DrawScope.drawLeaf(tint: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.5f, size.height * 0.92f)
        quadraticTo(size.width * 0.02f, size.height * 0.48f, size.width * 0.5f, size.height * 0.08f)
        quadraticTo(size.width * 0.98f, size.height * 0.48f, size.width * 0.5f, size.height * 0.92f)
        close()
    }
    drawPath(path, tint)
    drawLine(
        color = tint.copy(alpha = 0.45f),
        start = Offset(size.width * 0.5f, size.height * 0.22f),
        end = Offset(size.width * 0.5f, size.height * 0.82f),
        strokeWidth = size.minDimension * 0.06f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawClose(tint: Color) {
    val stroke = size.minDimension * 0.1f
    drawLine(tint, Offset(size.width * 0.28f, size.height * 0.28f), Offset(size.width * 0.72f, size.height * 0.72f), stroke, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.72f, size.height * 0.28f), Offset(size.width * 0.28f, size.height * 0.72f), stroke, StrokeCap.Round)
}

private fun DrawScope.drawPlate(tint: Color) {
    drawCircle(tint, size.minDimension * 0.34f, style = Stroke(size.minDimension * 0.08f))
    drawCircle(tint, size.minDimension * 0.08f)
}

private fun DrawScope.drawRing(tint: Color) {
    drawCircle(tint, size.minDimension * 0.28f, style = Stroke(size.minDimension * 0.1f))
}

private fun DrawScope.drawHeart(tint: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.5f, size.height * 0.84f)
        cubicTo(size.width * 0.02f, size.height * 0.52f, size.width * 0.16f, size.height * 0.12f, size.width * 0.5f, size.height * 0.36f)
        cubicTo(size.width * 0.84f, size.height * 0.12f, size.width * 0.98f, size.height * 0.52f, size.width * 0.5f, size.height * 0.84f)
        close()
    }
    drawPath(path, tint)
}

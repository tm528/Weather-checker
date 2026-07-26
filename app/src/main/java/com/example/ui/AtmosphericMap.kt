package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import androidx.compose.ui.graphics.drawscope.Fill
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin

enum class AtmosphericLayer {
    WIND_STREAMS,
    RAIN_RADAR,
    BAROMETRIC_PRESSURE
}

// Particle representation for the Wind streamlines simulation
private class WindStreamline(
    var startX: Float,
    var startY: Float,
    var length: Float,
    var speedMultiplier: Float,
    var opacity: Float,
    var width: Float
)

@OptIn(ExperimentalTextApi::class)
@Composable
fun AtmosphericMap(
    latitude: Double,
    longitude: Double,
    windSpeed: Double, // in km/h
    windDirection: Double, // in degrees (0 is North, clockwise)
    precipitation: Double, // rain sum in mm
    pressure: Double, // in hPa
    activeLayer: AtmosphericLayer,
    simulationSpeed: Float, // 1x, 2x, 4x
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    // Interactive panning offset
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    // Interactive pinch-to-zoom scale
    var zoomScale by remember { mutableStateOf(1.0f) }

    // Double tap or click to reset map state
    val resetMap: () -> Unit = {
        panOffset = Offset.Zero
        zoomScale = 1.0f
    }

    // Transformable state for multi-touch pinch to zoom
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        zoomScale = (zoomScale * zoomChange).coerceIn(0.5f, 4.0f)
        panOffset += offsetChange
    }

    // Animation tickers for live radar sweeps, pulsations, and streamlines
    val infiniteTransition = rememberInfiniteTransition(label = "AtmosphericAnimation")
    
    // Rotating radar angle
    val radarSweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "RadarSweep"
    )

    // Pulsating radar wave radius fraction
    val pulseFraction by infiniteTransition.animateFloat(
        initialValue = 0.1f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "RadarPulse"
    )

    // Shifting offset representing flowing fronts
    val frontShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "FrontShift"
    )

    // Streamlines data structure holder
    val streamlines = remember { mutableStateListOf<WindStreamline>() }
    
    // Initialize particles once
    LaunchedEffect(Unit) {
        for (i in 0..45) {
            streamlines.add(
                WindStreamline(
                    startX = (0..1000).random().toFloat(),
                    startY = (0..1000).random().toFloat(),
                    length = (40..120).random().toFloat(),
                    speedMultiplier = (0.5f + (0..10).random() / 10f),
                    opacity = (0.2f + (0..8).random() / 10f),
                    width = (1.5f + (0..3).random() / 1.5f)
                )
            )
        }
    }

    // Physics update frame loop ticking at 60 FPS
    val speedRad = Math.toRadians(windDirection - 90.0) // Rotate coordinate system so 0 is North
    val cosDir = cos(speedRad).toFloat()
    val sinDir = sin(speedRad).toFloat()
    val baseVelocity = (windSpeed.toFloat() / 10f).coerceIn(1.5f, 15f)

    LaunchedEffect(windSpeed, windDirection, simulationSpeed) {
        var lastTime = System.nanoTime()
        while (isActive) {
            val currentTime = System.nanoTime()
            val deltaTime = (currentTime - lastTime) / 1_000_000_000f
            lastTime = currentTime

            val actualSpeed = baseVelocity * simulationSpeed * 30f * deltaTime

            streamlines.forEach { line ->
                // Move particle based on velocity vector
                line.startX += cosDir * actualSpeed * line.speedMultiplier
                line.startY += sinDir * actualSpeed * line.speedMultiplier

                // Boundary collision reset
                if (line.startX < -200f || line.startX > 1200f || line.startY < -200f || line.startY > 1200f) {
                    val side = (0..3).random()
                    when (side) {
                        0 -> { // Reset to left
                            line.startX = -50f
                            line.startY = (0..1000).random().toFloat()
                        }
                        1 -> { // Reset to right
                            line.startX = 1050f
                            line.startY = (0..1000).random().toFloat()
                        }
                        2 -> { // Reset to top
                            line.startX = (0..1000).random().toFloat()
                            line.startY = -50f
                        }
                        else -> { // Reset to bottom
                            line.startX = (0..1000).random().toFloat()
                            line.startY = 1050f
                        }
                    }
                    line.length = (40..120).random().toFloat()
                    line.opacity = (0.2f + (0..8).random() / 10f)
                }
            }
            // Trigger recomposition
            kotlinx.coroutines.delay(16)
        }
    }

    Box(
        modifier = modifier
            .background(AtmosphereBackground)
            .transformable(state = transformState)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    panOffset += dragAmount
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val center = Offset(width / 2f, height / 2f)

            // 1. Draw stylized meteorological grid coordinate system (Background)
            drawRect(color = Color(0xFF04060C))

            // Lat/Lon concentric atmospheric scanning circles
            for (r in 1..4) {
                val radius = (r * 120f) * zoomScale
                drawCircle(
                    color = Color(0x1A00D2FF),
                    radius = radius,
                    center = center + panOffset,
                    style = Stroke(width = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
                )
                // Draw coordinate ring labels
                val ringLabelOffset = center + panOffset + Offset(0f, -radius - 4f)
                if (ringLabelOffset.y in 0f..height) {
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "${r * 10}0 km",
                        topLeft = ringLabelOffset + Offset(4f, 0f),
                        style = TextStyle(color = Color(0x3300D2FF), fontSize = 10.sp)
                    )
                }
            }

            // Grid crosshairs lines
            val lineStroke = Stroke(width = 1f)
            val crossHairX = center.x + panOffset.x
            val crossHairY = center.y + panOffset.y

            drawLine(
                color = Color(0x2600D2FF),
                start = Offset(0f, crossHairY),
                end = Offset(width, crossHairY),
                strokeWidth = 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 15f), 0f)
            )
            drawLine(
                color = Color(0x2600D2FF),
                start = Offset(crossHairX, 0f),
                end = Offset(crossHairX, height),
                strokeWidth = 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 15f), 0f)
            )

            // Draw coordinate text markers
            drawText(
                textMeasurer = textMeasurer,
                text = String.format("LAT: %.4f° %s", kotlin.math.abs(latitude), if (latitude >= 0) "N" else "S"),
                topLeft = Offset(20f, 20f),
                style = TextStyle(color = Color(0xCC00D2FF), fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            )
            drawText(
                textMeasurer = textMeasurer,
                text = String.format("LON: %.4f° %s", kotlin.math.abs(longitude), if (longitude >= 0) "E" else "W"),
                topLeft = Offset(20f, 40f),
                style = TextStyle(color = Color(0xCC00D2FF), fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            )

            // 2. Draw Simulated Continental / Landmass Outline (centered on current selected coordinates)
            // We draw custom stylized contour shapes mimicking coastlines and terrain blocks for high-graphics feel
            val landPath = Path().apply {
                val start = center + panOffset + Offset(-250f, -100f) * zoomScale
                moveTo(start.x, start.y)
                quadraticTo(
                    (center.x + panOffset.x - 50f * zoomScale), (center.y + panOffset.y - 280f * zoomScale),
                    (center.x + panOffset.x + 150f * zoomScale), (center.y + panOffset.y - 120f * zoomScale)
                )
                quadraticTo(
                    (center.x + panOffset.x + 350f * zoomScale), (center.y + panOffset.y + 50f * zoomScale),
                    (center.x + panOffset.x + 120f * zoomScale), (center.y + panOffset.y + 220f * zoomScale)
                )
                quadraticTo(
                    (center.x + panOffset.x - 80f * zoomScale), (center.y + panOffset.y + 350f * zoomScale),
                    (center.x + panOffset.x - 220f * zoomScale), (center.y + panOffset.y + 120f * zoomScale)
                )
                close()
            }
            // Draw landmass shade
            drawPath(
                path = landPath,
                color = Color(0xFF0F1A2F),
                style = Fill
            )
            // Draw coastline glow border
            drawPath(
                path = landPath,
                color = Color(0x4000D2FF),
                style = Stroke(width = 2f * zoomScale)
            )

            // Secondary island contours
            val islandPath = Path().apply {
                val start = center + panOffset + Offset(220f, -220f) * zoomScale
                moveTo(start.x, start.y)
                quadraticTo(
                    (center.x + panOffset.x + 280f * zoomScale), (center.y + panOffset.y - 250f * zoomScale),
                    (center.x + panOffset.x + 320f * zoomScale), (center.y + panOffset.y - 180f * zoomScale)
                )
                quadraticTo(
                    (center.x + panOffset.x + 250f * zoomScale), (center.y + panOffset.y - 120f * zoomScale),
                    (center.x + panOffset.x + 180f * zoomScale), (center.y + panOffset.y - 170f * zoomScale)
                )
                close()
            }
            drawPath(path = islandPath, color = Color(0xFF0F1A2F), style = Fill)
            drawPath(path = islandPath, color = Color(0x3300D2FF), style = Stroke(width = 1.5f * zoomScale))


            // 3. Render ACTIVE ATMOSPHERIC LAYER (Wind flow, rain radar, or pressure fronts)
            when (activeLayer) {
                AtmosphericLayer.WIND_STREAMS -> {
                    // Draw flowing particle streamline bezier curves
                    streamlines.forEach { line ->
                        // Scale start and length relative to center of map
                        val mappedStart = Offset(
                            (line.startX - 500f) * zoomScale + center.x + panOffset.x,
                            (line.startY - 500f) * zoomScale + center.y + panOffset.y
                        )
                        val endOffset = Offset(
                            cosDir * line.length * zoomScale,
                            sinDir * line.length * zoomScale
                        )
                        val mappedEnd = mappedStart + endOffset

                        // Draw streamlined vectors with fading path gradient representing air flows
                        val gradientBrush = Brush.linearGradient(
                            colors = listOf(
                                AtmospherePrimary.copy(alpha = 0f),
                                AtmosphereSecondary.copy(alpha = line.opacity * 0.8f),
                                AtmospherePrimary.copy(alpha = line.opacity)
                            ),
                            start = mappedStart,
                            end = mappedEnd
                        )

                        drawLine(
                            brush = gradientBrush,
                            start = mappedStart,
                            end = mappedEnd,
                            strokeWidth = line.width * zoomScale,
                            cap = StrokeCap.Round
                        )

                        // Draw small directional arrow pointer at wind vector tips
                        if (line.opacity > 0.6f && windSpeed > 5.0) {
                            drawCircle(
                                color = AtmosphereSecondary.copy(alpha = line.opacity),
                                radius = 2.5f * zoomScale,
                                center = mappedEnd
                            )
                        }
                    }
                }

                AtmosphericLayer.RAIN_RADAR -> {
                    // Draw rain precipitation fronts as swirling colored thermal contours
                    val radarCenter = center + panOffset + Offset(-80f, 60f) * zoomScale
                    val radarRadius = (160f * pulseFraction + (precipitation.toFloat() * 10f)) * zoomScale

                    // Draw multiple transparent expanding waves showing radar echoes
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                AtmosphereSecondary.copy(alpha = 0.5f),
                                AtmospherePrimary.copy(alpha = 0.2f),
                                Color.Transparent
                            ),
                            center = radarCenter,
                            radius = radarRadius
                        ),
                        radius = radarRadius,
                        center = radarCenter
                    )

                    // Draw core thunderstorm storm center
                    drawCircle(
                        color = Color(0xFFF72585).copy(alpha = 0.4f),
                        radius = 35f * zoomScale,
                        center = radarCenter
                    )
                    drawCircle(
                        color = Color(0xFFFF9F1C),
                        radius = 6f * zoomScale,
                        center = radarCenter
                    )

                    // Moving cell fronts (squall line)
                    val squallPath = Path().apply {
                        val origin = center + panOffset + Offset(-400f + frontShift * 2f, -300f) * zoomScale
                        moveTo(origin.x, origin.y)
                        quadraticTo(
                            (center.x + panOffset.x - 150f + frontShift * 2f) * zoomScale, (center.y + panOffset.y + 10f) * zoomScale,
                            (center.x + panOffset.x - 300f + frontShift * 2f) * zoomScale, (center.y + panOffset.y + 450f) * zoomScale
                        )
                    }

                    drawPath(
                        path = squallPath,
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, AtmospherePrimary, AtmosphereSecondary, Color.Transparent)
                        ),
                        style = Stroke(width = 8f * zoomScale, cap = StrokeCap.Round)
                    )

                    // Annotate cell front
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "PRECIPITATION CELLS (RAIN: ${precipitation}mm)",
                        topLeft = center + panOffset + Offset(-150f, -220f) * zoomScale,
                        style = TextStyle(color = AtmosphereSecondary, fontSize = 9.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    )
                }

                AtmosphericLayer.BAROMETRIC_PRESSURE -> {
                    // Draw concentric pressure isobars labeled with H / L pressure values
                    val highPressureCenter = center + panOffset + Offset(150f, -120f) * zoomScale
                    val lowPressureCenter = center + panOffset + Offset(-180f, 180f) * zoomScale

                    // 1. High Pressure System (Anti-cyclone lines swirling clockwise)
                    for (i in 1..3) {
                        val hRadiusX = (i * 70f + pulseFraction * 15f) * zoomScale
                        val hRadiusY = (i * 45f + pulseFraction * 10f) * zoomScale

                        drawOval(
                            color = Color(0xFF00D2FF).copy(alpha = 0.5f / i),
                            topLeft = Offset(highPressureCenter.x - hRadiusX, highPressureCenter.y - hRadiusY),
                            size = Size(hRadiusX * 2, hRadiusY * 2),
                            style = Stroke(width = 1.5f * zoomScale)
                        )

                        if (i == 2) {
                            drawText(
                                textMeasurer = textMeasurer,
                                text = "1024 hPa",
                                topLeft = Offset(highPressureCenter.x - 25f * zoomScale, highPressureCenter.y + hRadiusY - 14f),
                                style = TextStyle(color = Color(0x9900D2FF), fontSize = 8.sp)
                            )
                        }
                    }
                    drawCircle(
                        color = Color(0xFF00D2FF),
                        radius = 12f * zoomScale,
                        center = highPressureCenter
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "H",
                        topLeft = highPressureCenter + Offset(-4f * zoomScale, -8f * zoomScale),
                        style = TextStyle(color = Color.Black, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Black)
                    )

                    // 2. Low Pressure System (Cyclone lines swirling counter-clockwise)
                    for (i in 1..4) {
                        val lRadiusX = (i * 55f - pulseFraction * 12f).coerceAtLeast(10f) * zoomScale
                        val lRadiusY = (i * 55f - pulseFraction * 12f).coerceAtLeast(10f) * zoomScale

                        drawCircle(
                            color = Color(0xFFFF5D73).copy(alpha = 0.6f / i),
                            radius = lRadiusX,
                            center = lowPressureCenter,
                            style = Stroke(width = 1.5f * zoomScale)
                        )

                        if (i == 3) {
                            drawText(
                                textMeasurer = textMeasurer,
                                text = "994 hPa",
                                topLeft = lowPressureCenter + Offset(-20f * zoomScale, -lRadiusX - 12f),
                                style = TextStyle(color = Color(0x99FF5D73), fontSize = 8.sp)
                            )
                        }
                    }
                    drawCircle(
                        color = Color(0xFFFF5D73),
                        radius = 12f * zoomScale,
                        center = lowPressureCenter
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "L",
                        topLeft = lowPressureCenter + Offset(-4f * zoomScale, -8f * zoomScale),
                        style = TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Black)
                    )

                    // Connecting Warm/Cold Front lines
                    val frontPath = Path().apply {
                        moveTo(lowPressureCenter.x, lowPressureCenter.y)
                        quadraticTo(
                            (lowPressureCenter.x + highPressureCenter.x) / 2f, (lowPressureCenter.y + 100f * zoomScale),
                            highPressureCenter.x, highPressureCenter.y
                        )
                    }
                    drawPath(
                        path = frontPath,
                        color = AtmosphereAccent.copy(alpha = 0.4f),
                        style = Stroke(
                            width = 3f * zoomScale,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 10f), frontShift)
                        )
                    )

                    drawText(
                        textMeasurer = textMeasurer,
                        text = "BAROMETRIC PRESSURE SYSTEMS (AIR: ${pressure} hPa)",
                        topLeft = center + panOffset + Offset(-220f, 260f) * zoomScale,
                        style = TextStyle(color = Color(0xFFFF5D73), fontSize = 9.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    )
                }
            }

            // 4. Draw HUD Compass Rose Overlay (Top-Right corner)
            val compassCenter = Offset(width - 60f, 70f)
            val compassRadius = 35f

            // Background ring
            drawCircle(
                color = Color(0x4000D2FF),
                radius = compassRadius,
                center = compassCenter,
                style = Stroke(width = 1.5f)
            )

            // Dynamic pointer pointing to active windDirection
            val compassRad = Math.toRadians(windDirection - 90.0)
            val pointerLen = compassRadius - 8f
            val pointerTip = compassCenter + Offset(cos(compassRad).toFloat() * pointerLen, sin(compassRad).toFloat() * pointerLen)
            val pointerTailLeft = compassCenter + Offset(cos(compassRad + Math.PI*0.8).toFloat() * 10f, sin(compassRad + Math.PI*0.8).toFloat() * 10f)
            val pointerTailRight = compassCenter + Offset(cos(compassRad - Math.PI*0.8).toFloat() * 10f, sin(compassRad - Math.PI*0.8).toFloat() * 10f)

            // Draw arrow
            val arrowPath = Path().apply {
                moveTo(pointerTip.x, pointerTip.y)
                lineTo(pointerTailLeft.x, pointerTailLeft.y)
                lineTo(compassCenter.x, compassCenter.y)
                lineTo(pointerTailRight.x, pointerTailRight.y)
                close()
            }
            drawPath(path = arrowPath, color = AtmosphereSecondary)

            // Directions indicators
            drawText(textMeasurer, "N", compassCenter + Offset(-4f, -compassRadius - 13f), TextStyle(color = Color.White, fontSize = 8.sp))
            drawText(textMeasurer, "S", compassCenter + Offset(-3f, compassRadius + 2f), TextStyle(color = Color.White, fontSize = 8.sp))
            drawText(textMeasurer, "W", compassCenter + Offset(-compassRadius - 10f, -6f), TextStyle(color = Color.White, fontSize = 8.sp))
            drawText(textMeasurer, "E", compassCenter + Offset(compassRadius + 4f, -6f), TextStyle(color = Color.White, fontSize = 8.sp))


            // 5. Draw active rotating radar scanner sweep line
            val sweepRad = Math.toRadians(radarSweepAngle.toDouble())
            val sweepLineEnd = center + panOffset + Offset(
                cos(sweepRad).toFloat() * 600f * zoomScale,
                sin(sweepRad).toFloat() * 600f * zoomScale
            )
            drawLine(
                color = Color(0x1200D2FF),
                start = center + panOffset,
                end = sweepLineEnd,
                strokeWidth = 2.5f
            )

            // Highlight scanner sweep segment
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, Color(0x0A00D2FF), Color(0x2B00D2FF), Color.Transparent),
                    center = center + panOffset
                ),
                radius = 350f * zoomScale,
                center = center + panOffset
            )

            // Draw center coordinate pin
            drawCircle(
                color = AtmospherePrimary,
                radius = 5f,
                center = center + panOffset
            )
            drawCircle(
                color = Color.White,
                radius = 2f,
                center = center + panOffset
            )
        }

        // HUD overlay control buttons (Zoom, Recenter, Scale indicators)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .width(50.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FloatingActionButton(
                onClick = { zoomScale = (zoomScale * 1.25f).coerceAtMost(4.0f) },
                containerColor = AtmosphereSurface.copy(alpha = 0.85f),
                contentColor = AtmospherePrimary,
                modifier = Modifier.size(42.dp),
                elevation = FloatingActionButtonDefaults.elevation(0.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Zoom In", modifier = Modifier.size(20.dp))
            }

            FloatingActionButton(
                onClick = { zoomScale = (zoomScale / 1.25f).coerceAtLeast(0.5f) },
                containerColor = AtmosphereSurface.copy(alpha = 0.85f),
                contentColor = AtmospherePrimary,
                modifier = Modifier.size(42.dp),
                elevation = FloatingActionButtonDefaults.elevation(0.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Zoom Out", modifier = Modifier.size(20.dp))
            }

            FloatingActionButton(
                onClick = resetMap,
                containerColor = AtmosphereSurface.copy(alpha = 0.85f),
                contentColor = AtmosphereSecondary,
                modifier = Modifier.size(42.dp),
                elevation = FloatingActionButtonDefaults.elevation(0.dp)
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Recenter", modifier = Modifier.size(18.dp))
            }
        }

        // Map calibration indicator
        Card(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = AtmosphereSurface.copy(alpha = 0.85f)),
            shape = MaterialTheme.shapes.small
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(AtmosphereSecondary, shape = androidx.compose.foundation.shape.CircleShape)
                )
                Text(
                    text = String.format("SIM FLOW: %.1fx | ZOOM: %.1f%s", simulationSpeed, zoomScale, "x"),
                    color = AtmosphereOnSurfaceVariant,
                    fontSize = 10.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                )
            }
        }
    }
}

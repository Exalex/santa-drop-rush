package com.picoapp.santadroprush.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object HoloPalette {
    val Cyan = Color(0xFF42F8E8)
    val CyanDim = Color(0x8824A8B8)
    val Gold = Color(0xFFFFD65A)
    val GoldWarm = Color(0xFFFFA834)
    val Crimson = Color(0xFFFF3B5C)
    val Violet = Color(0xFFB57CFF)
    val Emerald = Color(0xFF56F2A8)
    val TextBright = Color(0xFFF6FBFF)
    val TextSub = Color(0xFFAED3E8)
}

/**
 * Android API 35 AGSL shader producing a chamfered Sci-Fi / Xianxia Star-Array holographic panel:
 * - Strict premultiplied alpha output (`half4(rgb * a, a)`) so cut corners stay 100% transparent.
 * - Subtle animated scanlines, celestial diamond/star-grid micro-lattice, Fresnel inner glow,
 *   and sweeping luminous rim light that shifts from Aurora Cyan to Solar Gold during FEVER.
 */
private const val HOLO_PANEL_AGSL = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float uFever;
    uniform float uChamfer;

    float sdChamferBox(float2 p, float2 b, float c) {
        float2 q = abs(p) - b;
        float boxDist = max(q.x, q.y);
        float diagDist = (q.x + q.y + c) * 0.70710678;
        return max(boxDist, diagDist);
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = uResolution * 0.5;
        float2 p = fragCoord - halfSize;
        float2 b = max(halfSize - float2(4.0, 4.0), float2(8.0, 8.0));
        float d = sdChamferBox(p, b, uChamfer);

        // Soft anti-aliased edge mask
        float inside = 1.0 - smoothstep(-1.5, 1.5, d);
        if (inside <= 0.001) {
            return half4(0.0, 0.0, 0.0, 0.0);
        }

        float2 uv = fragCoord / max(uResolution, float2(1.0, 1.0));

        // Base deep obsidian-indigo holographic glass (shifts warm bronze-gold in Fever)
        float3 baseNormal = mix(float3(0.025, 0.065, 0.145), float3(0.055, 0.095, 0.195), uv.y);
        float3 baseFever  = mix(float3(0.145, 0.075, 0.020), float3(0.210, 0.115, 0.028), uv.y);
        float3 col = mix(baseNormal, baseFever, uFever);

        // Accent color: Aurora Cyan -> Solar Gold
        float3 accent = mix(float3(0.24, 0.96, 0.90), float3(1.0, 0.84, 0.34), uFever);
        float3 accent2 = mix(float3(1.0, 0.84, 0.34), float3(1.0, 0.32, 0.42), uFever);

        // Subtle horizontal holographic scanlines + gentle downward sweep beam
        float scan = 0.5 + 0.5 * sin(fragCoord.y * 0.58 - uTime * 4.2);
        col += accent * (0.028 * scan);

        float sweepY = fract(uTime * 0.16);
        float sweepBand = exp(-pow((uv.y - sweepY) * 10.0, 2.0));
        col += accent * (0.095 * sweepBand);

        // Faint star-compass geometric diamond lattice
        float2 gridP = fract(fragCoord / 36.0) - 0.5;
        float lattice = smoothstep(0.045, 0.0, abs(abs(gridP.x) + abs(gridP.y) - 0.46));
        col += accent * (0.045 * lattice);

        // Luminous Fresnel border + rotating perimeter glint
        float edgeDist = abs(d);
        float rimCore = exp(-edgeDist * 0.42);
        float rimGlow = exp(-edgeDist * 0.065);
        float ang = atan(p.y, p.x);
        float glint = 0.55 + 0.45 * sin(ang * 2.0 - uTime * 2.4);
        float3 rimCol = mix(accent, accent2, 0.35 + 0.35 * sin(ang + uTime * 1.4));
        col += rimCol * (0.18 * rimGlow + 0.95 * rimCore * glint);

        float alpha = clamp((0.68 + 0.16 * rimGlow + 0.16 * rimCore) * inside, 0.0, 0.94);
        // Premultiplied alpha (mandatory for clean transparent AttachmentPanels in PICO 6.3!)
        return half4(col * alpha, alpha);
    }
"""

/**
 * Localized animation clock read ONLY inside draw phases (`drawWithCache`/`Canvas`)
 * so Compose never recomposes the stage tree every frame.
 */
@Composable
fun rememberHoloClock(): State<Float> {
    val timeState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startNs = withFrameNanos { it }
        while (true) {
            withFrameNanos { nowNs ->
                timeState.floatValue = ((nowNs - startNs) / 1_000_000_000.0).toFloat()
            }
        }
    }
    return timeState
}

/**
 * Sci-Fi Tactical / Xianxia Star-Array chamfered holographic panel powered by Android API 35 AGSL
 * + glowing corner brackets and celestial micro-ticks. Zero grey card boxes!
 */
@Composable
fun HoloTacticalPanel(
    modifier: Modifier = Modifier,
    isFever: Boolean = false,
    chamferDp: Dp = 24.dp,
    contentPaddingHorizontal: Dp = 24.dp,
    contentPaddingVertical: Dp = 20.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val clock = rememberHoloClock()
    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(HOLO_PANEL_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val accent = if (isFever) HoloPalette.Gold else HoloPalette.Cyan
    val secondary = if (isFever) HoloPalette.Crimson else HoloPalette.Gold

    Box(
        modifier = modifier
            .background(Color.Transparent)
            .drawWithCache {
                val chamferPx = chamferDp.toPx()
                val brush = shader?.let { ShaderBrush(it) }
                onDrawBehind {
                    val t = clock.value
                    if (shader != null && brush != null) {
                        shader.setFloatUniform("uResolution", size.width, size.height)
                        shader.setFloatUniform("uTime", t)
                        shader.setFloatUniform("uFever", if (isFever) 1f else 0f)
                        shader.setFloatUniform("uChamfer", chamferPx)
                        drawRect(brush = brush)
                    } else {
                        // Safe non-AGSL fallback chamfer path
                        val path = chamferRectPath(size, chamferPx)
                        drawPath(path, color = Color(0xB808142B))
                        drawPath(path, color = accent, style = Stroke(width = 2.5f))
                    }

                    // Crisp glowing tactical corner brackets & top/bottom celestial reticle ticks
                    drawTacticalBrackets(
                        size = size,
                        chamfer = chamferPx,
                        accent = accent,
                        secondary = secondary,
                    )
                }
            }
            .padding(horizontal = contentPaddingHorizontal, vertical = contentPaddingVertical),
        content = content,
    )
}

private fun chamferRectPath(size: Size, c: Float): Path {
    val w = size.width - 4f
    val h = size.height - 4f
    val x0 = 4f
    val y0 = 4f
    return Path().apply {
        moveTo(x0 + c, y0)
        lineTo(w - c, y0)
        lineTo(w, y0 + c)
        lineTo(w, h - c)
        lineTo(w - c, h)
        lineTo(x0 + c, h)
        lineTo(x0, h - c)
        lineTo(x0, y0 + c)
        close()
    }
}

private fun DrawScope.drawTacticalBrackets(
    size: Size,
    chamfer: Float,
    accent: Color,
    secondary: Color,
) {
    val pad = 5f
    val w = size.width - pad
    val h = size.height - pad
    val seg = chamfer * 1.15f

    // Glowing diagonal chamfer corner accents
    val bracketStroke = Stroke(width = 3.2f, cap = StrokeCap.Round)
    val corners = listOf(
        Path().apply {
            moveTo(pad, pad + chamfer + seg * 0.45f)
            lineTo(pad, pad + chamfer)
            lineTo(pad + chamfer, pad)
            lineTo(pad + chamfer + seg * 0.55f, pad)
        },
        Path().apply {
            moveTo(w - chamfer - seg * 0.55f, pad)
            lineTo(w - chamfer, pad)
            lineTo(w, pad + chamfer)
            lineTo(w, pad + chamfer + seg * 0.45f)
        },
        Path().apply {
            moveTo(w, h - chamfer - seg * 0.45f)
            lineTo(w, h - chamfer)
            lineTo(w - chamfer, h)
            lineTo(w - chamfer - seg * 0.55f, h)
        },
        Path().apply {
            moveTo(pad + chamfer + seg * 0.55f, h)
            lineTo(pad + chamfer, h)
            lineTo(pad, h - chamfer)
            lineTo(pad, h - chamfer - seg * 0.45f)
        },
    )
    for (p in corners) {
        drawPath(p, color = secondary.copy(alpha = 0.92f), style = bracketStroke)
    }

    // Center-top & center-bottom celestial telemetry diamonds
    val cx = size.width * 0.5f
    val diamond = 6.5f
    for (cy in listOf(pad, h)) {
        val dPath = Path().apply {
            moveTo(cx, cy - diamond)
            lineTo(cx + diamond * 1.5f, cy)
            lineTo(cx, cy + diamond)
            lineTo(cx - diamond * 1.5f, cy)
            close()
        }
        drawPath(dPath, color = accent)
    }
}

/**
 * Circular radial telemetry gauge for Countdown Timer and FEVER Star-Array charge.
 */
@Composable
fun HoloArcGauge(
    progress: Float,
    centerValue: String,
    caption: String,
    accent: Color,
    sizeDp: Dp = 116.dp,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val strokeW = 9f
            val inset = 12f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Outer dashed celestial compass ring
            drawCircle(
                color = accent.copy(alpha = 0.25f),
                radius = size.minDimension * 0.48f,
                style = Stroke(
                    width = 1.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)),
                ),
            )
            // Background track
            drawArc(
                color = Color(0x33FFFFFF),
                startAngle = -225f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
            // Glowing halo arc
            if (clamped > 0.005f) {
                drawArc(
                    color = accent.copy(alpha = 0.30f),
                    startAngle = -225f,
                    sweepAngle = 270f * clamped,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW * 2.1f, cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(accent, HoloPalette.Gold, accent),
                    ),
                    startAngle = -225f,
                    sweepAngle = 270f * clamped,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
            )
            Text(
                text = caption,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = HoloPalette.TextSub,
            )
        }
    }
}

/**
 * Xianxia Star-Compass Rotating Energy Orb primary CTA — replaces flat e-commerce rectangular buttons!
 * Exposes exact semantics + clickable target so hand pinch, controller ray, and `pico-cli interact`
 * can click it reliably.
 */
@Composable
fun StarCompassActionOrb(
    title: String,
    subtitle: String,
    accent: Color = HoloPalette.Gold,
    coreAccent: Color = HoloPalette.Crimson,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clock = rememberHoloClock()
    Box(
        modifier = modifier
            .size(width = 430.dp, height = 104.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = title
                role = Role.Button
            }
            .clickable(onClick = onClick)
            .drawWithCache {
                onDrawBehind {
                    val t = clock.value
                    val w = size.width
                    val h = size.height
                    val cy = h * 0.5f
                    val orbR = h * 0.44f
                    val orbCenter = Offset(orbR + 12f, cy)

                    // Chamfered luminous energy pill backing
                    val path = chamferRectPath(size, 22f)
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                coreAccent.copy(alpha = 0.84f),
                                Color(0xCC24143D),
                                accent.copy(alpha = 0.36f),
                            ),
                        ),
                    )
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(listOf(accent, HoloPalette.Cyan, accent)),
                        style = Stroke(width = 2.8f),
                    )

                    // Rotating Xianxia Star-Compass astrolabe orb on left
                    rotate(degrees = (t * 42f) % 360f, pivot = orbCenter) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(accent, HoloPalette.Cyan, Color.Transparent, accent),
                                center = orbCenter,
                            ),
                            radius = orbR,
                            center = orbCenter,
                            style = Stroke(width = 3.5f),
                        )
                        // 8-point celestial star spokes
                        for (i in 0 until 8) {
                            val a = (i * 45.0) * PI / 180.0
                            val inner = orbR * 0.42f
                            val outer = orbR * 0.88f
                            drawLine(
                                color = accent.copy(alpha = 0.85f),
                                start = Offset(
                                    orbCenter.x + (cos(a) * inner).toFloat(),
                                    orbCenter.y + (sin(a) * inner).toFloat(),
                                ),
                                end = Offset(
                                    orbCenter.x + (cos(a) * outer).toFloat(),
                                    orbCenter.y + (sin(a) * outer).toFloat(),
                                ),
                                strokeWidth = 2.2f,
                            )
                        }
                    }
                    rotate(degrees = -(t * 68f) % 360f, pivot = orbCenter) {
                        drawCircle(
                            color = HoloPalette.Cyan.copy(alpha = 0.85f),
                            radius = orbR * 0.62f,
                            center = orbCenter,
                            style = Stroke(
                                width = 2.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                            ),
                        )
                    }
                    // Glowing star core
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, accent, Color.Transparent),
                            center = orbCenter,
                            radius = orbR * 0.48f,
                        ),
                        radius = orbR * 0.48f,
                        center = orbCenter,
                    )
                }
            }
            .padding(start = 104.dp, end = 24.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HoloPalette.TextBright,
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
    }
}

enum class HoloGlyph {
    SOUND_ON,
    SOUND_OFF,
    SCALE_1X,
    SCALE_2X,
    CLEAN_CAM,
    TROPHY,
    RESTART,
}

/**
 * Minimalist floating circular holographic icon orb (replaces ugly flat "音效开" / "桌面 1.0x" buttons!).
 */
@Composable
fun HoloIconOrb(
    glyph: HoloGlyph,
    microLabel: String,
    accessibilityLabel: String,
    active: Boolean,
    accent: Color = HoloPalette.Cyan,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ringColor = if (active) accent else Color(0x6698B8CC)
    val fillAlpha = if (active) 0.24f else 0.10f

    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
                role = Role.Button
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(modifier = Modifier.size(54.dp)) {
            val r = size.minDimension * 0.45f
            val c = Offset(size.width * 0.5f, size.height * 0.5f)

            // Translucent glowing orbital disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = fillAlpha + 0.14f), Color(0x8808142B)),
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )
            // Outer precision tactical ring
            drawCircle(
                color = ringColor,
                radius = r,
                center = c,
                style = Stroke(width = if (active) 2.8f else 1.8f),
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.45f),
                radius = r * 0.80f,
                center = c,
                style = Stroke(
                    width = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
                ),
            )

            // Vector glyph inside orb
            val stroke = Stroke(width = 2.8f, cap = StrokeCap.Round)
            val gCol = if (active) HoloPalette.TextBright else HoloPalette.TextSub
            when (glyph) {
                HoloGlyph.SOUND_ON, HoloGlyph.SOUND_OFF -> {
                    val speaker = Path().apply {
                        moveTo(c.x - 11f, c.y - 5f)
                        lineTo(c.x - 5f, c.y - 5f)
                        lineTo(c.x + 2f, c.y - 11f)
                        lineTo(c.x + 2f, c.y + 11f)
                        lineTo(c.x - 5f, c.y + 5f)
                        lineTo(c.x - 11f, c.y + 5f)
                        close()
                    }
                    drawPath(speaker, color = gCol, style = stroke)
                    if (glyph == HoloGlyph.SOUND_ON) {
                        drawArc(
                            color = accent,
                            startAngle = -45f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(c.x - 2f, c.y - 8f),
                            size = Size(16f, 16f),
                            style = stroke,
                        )
                    } else {
                        drawLine(
                            color = HoloPalette.Crimson,
                            start = Offset(c.x + 6f, c.y - 7f),
                            end = Offset(c.x + 15f, c.y + 7f),
                            strokeWidth = 3f,
                        )
                        drawLine(
                            color = HoloPalette.Crimson,
                            start = Offset(c.x + 15f, c.y - 7f),
                            end = Offset(c.x + 6f, c.y + 7f),
                            strokeWidth = 3f,
                        )
                    }
                }

                HoloGlyph.SCALE_1X, HoloGlyph.SCALE_2X -> {
                    // Expanding spatial cube corners
                    val d = if (glyph == HoloGlyph.SCALE_2X) 11f else 7.5f
                    drawRect(
                        color = gCol,
                        topLeft = Offset(c.x - d, c.y - d),
                        size = Size(d * 2f, d * 2f),
                        style = stroke,
                    )
                    if (glyph == HoloGlyph.SCALE_2X) {
                        drawCircle(color = HoloPalette.Gold, radius = 3.5f, center = c)
                    }
                }

                HoloGlyph.CLEAN_CAM -> {
                    // Minimal camera aperture lens
                    drawCircle(color = gCol, radius = 10f, center = c, style = stroke)
                    drawCircle(color = accent, radius = 3.5f, center = c)
                }

                HoloGlyph.TROPHY -> {
                    // Royal crown silhouette
                    val crown = Path().apply {
                        moveTo(c.x - 12f, c.y + 8f)
                        lineTo(c.x - 14f, c.y - 6f)
                        lineTo(c.x - 5f, c.y + 1f)
                        lineTo(c.x, c.y - 10f)
                        lineTo(c.x + 5f, c.y + 1f)
                        lineTo(c.x + 14f, c.y - 6f)
                        lineTo(c.x + 12f, c.y + 8f)
                        close()
                    }
                    drawPath(crown, color = HoloPalette.Gold, style = stroke)
                }

                HoloGlyph.RESTART -> {
                    drawArc(
                        color = gCol,
                        startAngle = -55f,
                        sweepAngle = 290f,
                        useCenter = false,
                        topLeft = Offset(c.x - 10f, c.y - 10f),
                        size = Size(20f, 20f),
                        style = stroke,
                    )
                    drawLine(
                        color = accent,
                        start = Offset(c.x + 4f, c.y - 11f),
                        end = Offset(c.x + 11f, c.y - 8f),
                        strokeWidth = 3f,
                    )
                }
            }
        }
        Text(
            text = microLabel,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) accent else HoloPalette.TextSub,
            textAlign = TextAlign.Center,
        )
    }
}

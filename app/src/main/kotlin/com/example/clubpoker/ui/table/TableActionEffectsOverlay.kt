package com.example.clubpoker.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.clubpoker.ui.theme.PokerColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal fun pokerBetChipColor(amount: Long, bigBlind: Long): Color {
    val bb = bigBlind.coerceAtLeast(1L)
    return when {
        amount >= bb * 10L -> Color(0xFFD99B26) // Gold high-value chip
        amount >= bb * 3L -> Color(0xFFC62828)  // Crimson mid-value chip
        else -> Color(0xFF1E6BB8)               // Royal blue standard chip
    }
}

sealed interface FeltEffectKind {
    data class CheckKnock(val seatIdx: Int) : FeltEffectKind
    data class ChipFlight(
        val seatIdx: Int,
        val isAllIn: Boolean = false,
        val chipColor: Color = Color(0xFF1E6BB8),
        val kinematics: ChipGestureKinematics = ChipGestureKinematics.defaultSubtle(isAllIn),
    ) : FeltEffectKind
    data class CardMuck(
        val seatIdx: Int,
        val kinematics: FoldGestureKinematics = FoldGestureKinematics.defaultSubtle(),
    ) : FeltEffectKind
    data class PotSweep(val toSeatIdx: Int) : FeltEffectKind
}

data class FeltEffect(
    val id: Long,
    val kind: FeltEffectKind,
)

private val SplashScatterOffsets = arrayOf(
    -0.95f to 0.30f,
    0.18f to -0.68f,
    0.98f to 0.22f,
    -0.42f to 0.88f,
    0.58f to -0.25f,
    -0.12f to 0.08f,
)

private fun quadBezier(p0: Float, p1: Float, p2: Float, t: Float): Float {
    val inv = 1f - t
    return inv * inv * p0 + 2f * inv * t * p1 + t * t * p2
}

private fun DrawScope.drawChipTrailRibbon(
    segments: Int,
    color: Color,
    maxWidthPx: Float,
    alpha: Float,
    samplePoint: (Int) -> Offset,
) {
    if (segments < 1 || alpha <= 0.01f) return
    var prev = samplePoint(0)
    for (s in 1..segments) {
        val next = samplePoint(s)
        val frac = s.toFloat() / segments.toFloat()
        drawLine(
            color = color.copy(alpha = alpha * frac * frac),
            start = prev,
            end = next,
            strokeWidth = (maxWidthPx * (0.28f + 0.72f * frac)).coerceAtLeast(1f),
            cap = StrokeCap.Round,
        )
        prev = next
    }
}

internal fun DrawScope.drawCasinoChipDisc(
    center: Offset,
    radius: Float,
    chipColor: Color,
    alpha: Float = 1f,
    inlayAngleRad: Float = 0f,
    scaleY: Float = 1f,
) {
    if (alpha <= 0.005f) return
    val r = radius
    val ry = r * scaleY
    drawOval(
        color = chipColor.copy(alpha = alpha),
        topLeft = Offset(center.x - r, center.y - ry),
        size = Size(r * 2f, ry * 2f),
    )
    val tickInner = r * 0.64f
    val tickOuter = r * 0.96f
    val tickStroke = maxOf(1.2.dp.toPx(), r * 0.22f)
    val tickColor = Color(0xFFFAF0D4).copy(alpha = alpha * 0.90f)
    for (k in 0 until 6) {
        val a = inlayAngleRad + (k * (PI / 3.0)).toFloat()
        val ca = cos(a)
        val sa = sin(a)
        drawLine(
            color = tickColor,
            start = Offset(center.x + ca * tickInner, center.y + sa * tickInner * scaleY),
            end = Offset(center.x + ca * tickOuter, center.y + sa * tickOuter * scaleY),
            strokeWidth = tickStroke,
            cap = StrokeCap.Butt,
        )
    }
    val innerR = r * 0.54f
    val innerRy = ry * 0.54f
    drawOval(
        color = Color.Black.copy(alpha = alpha * 0.25f),
        topLeft = Offset(center.x - innerR, center.y - innerRy),
        size = Size(innerR * 2f, innerRy * 2f),
    )
    drawOval(
        color = PokerColors.Gold.copy(alpha = alpha * 0.78f),
        topLeft = Offset(center.x - innerR, center.y - innerRy),
        size = Size(innerR * 2f, innerRy * 2f),
        style = Stroke(width = maxOf(0.8.dp.toPx(), r * 0.11f)),
    )
    drawOval(
        color = PokerColors.Gold.copy(alpha = alpha * 0.95f),
        topLeft = Offset(center.x - r, center.y - ry),
        size = Size(r * 2f, ry * 2f),
        style = Stroke(width = maxOf(1.0.dp.toPx(), r * 0.14f)),
    )
}

private fun DrawScope.drawCasinoChip(
    center: Offset,
    radius: Float,
    chipColor: Color,
    alpha: Float,
    shadowOffsetY: Float,
    inlayAngleRad: Float,
    scaleY: Float = 1f,
) {
    if (alpha <= 0.005f) return
    val r = radius
    val ry = r * scaleY
    val depthPx = 2.2.dp.toPx() * scaleY
    val loftSoft = (1f - (shadowOffsetY / 42.dp.toPx()).coerceIn(0f, 0.45f))
    drawOval(
        color = Color.Black.copy(alpha = (alpha * 0.44f * loftSoft).coerceIn(0f, 1f)),
        topLeft = Offset(center.x - (r + 1.4.dp.toPx()), center.y + shadowOffsetY - (ry * 0.84f)),
        size = Size((r + 1.4.dp.toPx()) * 2f, ry * 1.68f),
    )
    drawOval(
        color = Color(0xFF07130E).copy(alpha = alpha * 0.92f),
        topLeft = Offset(center.x - r, center.y - ry + depthPx),
        size = Size(r * 2f, ry * 2f),
    )
    drawCasinoChipDisc(
        center = center,
        radius = r,
        chipColor = chipColor,
        alpha = alpha,
        inlayAngleRad = inlayAngleRad,
        scaleY = scaleY,
    )
}

@Composable
internal fun TableActionEffectsOverlay(
    effects: List<FeltEffect>,
    geom: SeatRingGeometry,
    rotationOffset: Int,
    totalSeats: Int,
    onEffectFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (effects.isEmpty()) return

    fun seatPositionFor(actualSeatIdx: Int): SeatPosition? {
        val visualSlot = ((actualSeatIdx - rotationOffset) % totalSeats + totalSeats) % totalSeats
        return geom.seats.firstOrNull { it.visualSlot == visualSlot }
    }

    Box(modifier = modifier.fillMaxSize()) {
        effects.forEach { effect ->
            key(effect.id) {
                SingleFeltEffect(
                    effect = effect,
                    geom = geom,
                    seatPos = when (val k = effect.kind) {
                        is FeltEffectKind.CheckKnock -> seatPositionFor(k.seatIdx)
                        is FeltEffectKind.ChipFlight -> seatPositionFor(k.seatIdx)
                        is FeltEffectKind.CardMuck -> seatPositionFor(k.seatIdx)
                        is FeltEffectKind.PotSweep -> seatPositionFor(k.toSeatIdx)
                    },
                    onFinished = { onEffectFinished(effect.id) },
                )
            }
        }
    }
}

@Composable
private fun SingleFeltEffect(
    effect: FeltEffect,
    geom: SeatRingGeometry,
    seatPos: SeatPosition?,
    onFinished: () -> Unit,
) {
    val durationMs = when (val k = effect.kind) {
        is FeltEffectKind.CheckKnock -> 440
        is FeltEffectKind.ChipFlight -> k.kinematics.feltDurationMs
        is FeltEffectKind.CardMuck -> k.kinematics.feltDurationMs
        is FeltEffectKind.PotSweep -> 500
    }
    val progress = remember(effect.id) { Animatable(0f) }

    LaunchedEffect(effect.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
        )
        onFinished()
    }

    if (seatPos == null) return

    Canvas(modifier = Modifier.fillMaxSize()) {
        val rawP = progress.value.coerceIn(0f, 1f)
        val p = FastOutSlowInEasing.transform(rawP)
        val seatX = seatPos.centerX.dp.toPx()
        val seatY = seatPos.centerY.dp.toPx()
        val cx = geom.cx.dp.toPx()
        val cy = geom.cy.dp.toPx()

        when (val k = effect.kind) {
            is FeltEffectKind.CheckKnock -> {
                // Two staggered concentric gold knock ripples (double-knock feel)
                val r1 = 18.dp.toPx() + p * 34.dp.toPx()
                val a1 = (1f - p).coerceIn(0f, 1f) * 0.78f
                drawCircle(
                    color = PokerColors.Gold.copy(alpha = a1),
                    radius = r1,
                    center = Offset(seatX, seatY),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                val p2 = ((p - 0.22f) / 0.78f).coerceIn(0f, 1f)
                if (p2 > 0f) {
                    val r2 = 16.dp.toPx() + p2 * 30.dp.toPx()
                    val a2 = (1f - p2) * 0.85f
                    drawCircle(
                        color = Color.White.copy(alpha = a2),
                        radius = r2,
                        center = Offset(seatX, seatY),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            is FeltEffectKind.ChipFlight -> {
                val kin = k.kinematics
                val targetX = cx + (seatX - cx) * 0.42f
                val targetY = cy + (seatY - cy) * 0.46f
                val chipColor = k.chipColor
                val chipR = if (k.isAllIn) 12.5.dp.toPx() else 10.5.dp.toPx()

                when (kin.style) {
                    ChipMotionStyle.SMOOTH_SLIDE -> {
                        val moveT = (rawP / 0.74f).coerceIn(0f, 1f)
                        val e = 1f - (1f - moveT).pow(2.8f)
                        val lift = sin(PI * e.toDouble()).toFloat() * 5.dp.toPx()
                        val curX = seatX + (targetX - seatX) * e
                        val curY = seatY + (targetY - seatY) * e - lift
                        val alpha = (1f - ((rawP - 0.86f) / 0.14f).coerceIn(0f, 1f))
                        if (rawP < 0.78f) {
                            val trailFade = (1f - (rawP / 0.78f)).coerceIn(0f, 1f)
                            val tailE = (e - 0.34f).coerceAtLeast(0f)
                            drawChipTrailRibbon(4, PokerColors.Gold, 7.dp.toPx(), 0.22f * trailFade) { step ->
                                val f = tailE + (e - tailE) * (step / 4f)
                                Offset(
                                    seatX + (targetX - seatX) * f,
                                    seatY + (targetY - seatY) * f,
                                )
                            }
                        }
                        val count = if (k.isAllIn) 4 else 3
                        for (i in (count - 1) downTo 0) {
                            val yOff = i * 3.0.dp.toPx()
                            drawCasinoChip(
                                center = Offset(curX, curY + yOff),
                                radius = chipR,
                                chipColor = chipColor,
                                alpha = alpha,
                                shadowOffsetY = 2.6.dp.toPx() + lift * 0.16f,
                                inlayAngleRad = 0f,
                            )
                        }
                    }

                    ChipMotionStyle.PLACED_PUSH -> {
                        val moveT = (rawP / 0.72f).coerceIn(0f, 1f)
                        val e = 1f - (1f - moveT).pow(2.3f)
                        val startX = seatX + kin.angleNorm * 24.dp.toPx()
                        val lift = sin(PI * e.toDouble()).toFloat() * 9.dp.toPx()
                        val curX = startX + (targetX - startX) * e
                        val curY = seatY + (targetY - seatY) * e - lift
                        val compressY = if (rawP in 0.70f..0.86f) {
                            val cp = (rawP - 0.70f) / 0.16f
                            1f - 0.12f * sin(PI * cp.toDouble()).toFloat()
                        } else {
                            1f
                        }
                        val alpha = (1f - ((rawP - 0.86f) / 0.14f).coerceIn(0f, 1f))
                        if (rawP in 0.68f..0.94f) {
                            val rP = ((rawP - 0.68f) / 0.26f).coerceIn(0f, 1f)
                            drawCircle(
                                color = PokerColors.Gold.copy(alpha = (1f - rP) * 0.28f),
                                radius = chipR + rP * 16.dp.toPx(),
                                center = Offset(targetX, targetY + 3.dp.toPx()),
                                style = Stroke(width = 1.6.dp.toPx()),
                            )
                        }
                        val count = if (k.isAllIn) 4 else 3
                        for (i in (count - 1) downTo 0) {
                            val yOff = i * 3.0.dp.toPx() * compressY
                            drawCasinoChip(
                                center = Offset(curX, curY + yOff),
                                radius = chipR,
                                chipColor = chipColor,
                                alpha = alpha,
                                shadowOffsetY = 2.6.dp.toPx() + lift * 0.20f,
                                inlayAngleRad = kin.angleNorm * 0.45f,
                                scaleY = compressY,
                            )
                        }
                    }

                    ChipMotionStyle.ARCED_TOSS -> {
                        val count = if (k.isAllIn) 4 else 3
                        val ctrlX = (seatX + targetX) * 0.5f + kin.angleNorm * (38f + 24f * kin.intensity).dp.toPx()
                        val ctrlY = (seatY + targetY) * 0.5f - 10.dp.toPx()
                        val peakLoft = (34f + 10f * kin.intensity).dp.toPx()
                        val airEnd = 0.66f
                        val b1End = 0.80f
                        val b2End = 0.88f
                        for (i in (count - 1) downTo 0) {
                            val delay = i * 0.05f
                            val tChip = ((rawP - delay) / (1f - delay)).coerceIn(0f, 1f)
                            if (tChip <= 0f) continue
                            val horizT = if (tChip <= airEnd) {
                                1f - (1f - tChip / airEnd).pow(2.0f)
                            } else {
                                1f
                            }
                            val lift = when {
                                tChip <= airEnd -> sin(PI * (tChip / airEnd).toDouble()).toFloat() * peakLoft
                                tChip <= b1End -> {
                                    val b = ((tChip - airEnd) / (b1End - airEnd)).coerceIn(0f, 1f)
                                    sin(PI * b.toDouble()).toFloat() * 9.5.dp.toPx()
                                }
                                tChip <= b2End -> {
                                    val b = ((tChip - b1End) / (b2End - b1End)).coerceIn(0f, 1f)
                                    sin(PI * b.toDouble()).toFloat() * 3.dp.toPx()
                                }
                                else -> 0f
                            }
                            val groundX = quadBezier(seatX, ctrlX, targetX, horizT)
                            val groundY = quadBezier(seatY, ctrlY, targetY, horizT) + i * 2.2.dp.toPx()
                            val alpha = (1f - ((tChip - 0.88f) / 0.12f).coerceIn(0f, 1f))
                            if (i == 0 && tChip in 0.05f..0.72f) {
                                val trailAlpha = 0.26f * (1f - ((tChip - 0.45f) / 0.27f).coerceIn(0f, 1f))
                                val tStart = (tChip - 0.24f).coerceAtLeast(0f)
                                drawChipTrailRibbon(5, Color(0xFFF6E7C1), 5.5.dp.toPx(), trailAlpha) { step ->
                                    val ts = tStart + (tChip - tStart) * (step / 5f)
                                    val hs = if (ts <= airEnd) 1f - (1f - ts / airEnd).pow(2.0f) else 1f
                                    val ls = if (ts <= airEnd) sin(PI * (ts / airEnd).toDouble()).toFloat() * peakLoft else 0f
                                    Offset(
                                        quadBezier(seatX, ctrlX, targetX, hs),
                                        quadBezier(seatY, ctrlY, targetY, hs) - ls,
                                    )
                                }
                            }
                            val spin = horizT * (if (kin.angleNorm >= 0f) 1f else -1f) * (2.2f + i * 0.45f)
                            drawCasinoChip(
                                center = Offset(groundX, groundY - lift),
                                radius = chipR,
                                chipColor = chipColor,
                                alpha = alpha,
                                shadowOffsetY = 2.6.dp.toPx() + lift * 0.34f,
                                inlayAngleRad = spin,
                            )
                        }
                        if (!k.isAllIn && rawP in 0.62f..0.90f) {
                            val rP = ((rawP - 0.62f) / 0.28f).coerceIn(0f, 1f)
                            drawCircle(
                                color = PokerColors.Gold.copy(alpha = (1f - rP) * 0.26f),
                                radius = 9.dp.toPx() + rP * 18.dp.toPx(),
                                center = Offset(targetX, targetY),
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                    }

                    ChipMotionStyle.CHIP_SPLASH -> {
                        val count = if (k.isAllIn) 6 else 5
                        val clusterCx = targetX + kin.angleNorm * 22.dp.toPx()
                        val clusterCy = targetY
                        val dir = if (kin.angleNorm >= 0f) 1f else -1f
                        val airEnd = 0.58f
                        val bounce1End = 0.74f
                        val bounce2End = 0.84f
                        for (i in (count - 1) downTo 0) {
                            val delay = i * 0.045f
                            val tChip = ((rawP - delay) / (1f - delay)).coerceIn(0f, 1f)
                            if (tChip <= 0f) continue
                            val (oxNorm, oyNorm) = SplashScatterOffsets[i % SplashScatterOffsets.size]
                            val landX = clusterCx + oxNorm * 26.dp.toPx()
                            val landY = clusterCy + oyNorm * 14.dp.toPx()
                            val skidSign = if (kin.angleNorm == 0f) (if (i % 2 == 0) 0.7f else -0.7f) else dir
                            val skidDist = (8f + (i % 3) * 2.5f).dp.toPx() * skidSign
                            val ctrlX = (seatX + landX) * 0.5f + kin.angleNorm * (36f + 22f * kin.intensity + i * 5f).dp.toPx()
                            val ctrlY = (seatY + landY) * 0.5f - (12f + (i % 3) * 4f).dp.toPx()
                            val chipPeak = (28f + (i % 4) * 5.5f).dp.toPx()
                            val posX: Float
                            val posY: Float
                            val lift: Float
                            if (tChip <= airEnd) {
                                val u = (tChip / airEnd).coerceIn(0f, 1f)
                                val eu = 1f - (1f - u).pow(1.85f)
                                posX = quadBezier(seatX, ctrlX, landX, eu)
                                posY = quadBezier(seatY, ctrlY, landY, eu)
                                lift = sin(PI * u.toDouble()).toFloat() * chipPeak
                            } else {
                                val s = ((tChip - airEnd) / (bounce2End - airEnd)).coerceIn(0f, 1f)
                                val skidEase = 1f - (1f - s).pow(2.4f)
                                posX = landX + skidDist * skidEase
                                posY = landY - 2.5.dp.toPx() * skidEase
                                lift = when {
                                    tChip <= bounce1End -> {
                                        val b1 = ((tChip - airEnd) / (bounce1End - airEnd)).coerceIn(0f, 1f)
                                        sin(PI * b1.toDouble()).toFloat() * (9f + (i % 3) * 1.6f).dp.toPx()
                                    }
                                    tChip <= bounce2End -> {
                                        val b2 = ((tChip - bounce1End) / (bounce2End - bounce1End)).coerceIn(0f, 1f)
                                        sin(PI * b2.toDouble()).toFloat() * 3.dp.toPx()
                                    }
                                    else -> 0f
                                }
                            }
                            if (i < 3 && tChip in 0.04f..0.64f) {
                                val trailAlpha = 0.24f * (1f - ((tChip - 0.36f) / 0.28f).coerceIn(0f, 1f))
                                val tStart = (tChip - 0.22f).coerceAtLeast(0f)
                                drawChipTrailRibbon(4, Color(0xFFF6E7C1), 4.5.dp.toPx(), trailAlpha) { step ->
                                    val ts = (tStart + (tChip - tStart) * (step / 4f)).coerceAtMost(airEnd)
                                    val us = (ts / airEnd).coerceIn(0f, 1f)
                                    val eus = 1f - (1f - us).pow(1.85f)
                                    val ls = sin(PI * us.toDouble()).toFloat() * chipPeak
                                    Offset(
                                        quadBezier(seatX, ctrlX, landX, eus),
                                        quadBezier(seatY, ctrlY, landY, eus) - ls,
                                    )
                                }
                            }
                            val alpha = (1f - ((tChip - 0.88f) / 0.12f).coerceIn(0f, 1f))
                            val spin = tChip * dir * (3.4f + i * 0.65f)
                            drawCasinoChip(
                                center = Offset(posX, posY - lift),
                                radius = chipR,
                                chipColor = chipColor,
                                alpha = alpha,
                                shadowOffsetY = 2.6.dp.toPx() + lift * 0.34f,
                                inlayAngleRad = spin,
                            )
                        }
                        if (!k.isAllIn && rawP in 0.54f..0.88f) {
                            val rP = ((rawP - 0.54f) / 0.34f).coerceIn(0f, 1f)
                            drawCircle(
                                color = PokerColors.Gold.copy(alpha = (1f - rP) * 0.34f),
                                radius = 10.dp.toPx() + rP * 24.dp.toPx(),
                                center = Offset(clusterCx, clusterCy),
                                style = Stroke(width = 1.8.dp.toPx()),
                            )
                        }
                    }
                }

                // Expanding All-In shockwave ring on landing
                if (k.isAllIn && rawP > 0.52f) {
                    val shockP = ((rawP - 0.52f) / 0.48f).coerceIn(0f, 1f)
                    drawCircle(
                        color = PokerColors.Gold.copy(alpha = (1f - shockP) * 0.9f),
                        radius = 14.dp.toPx() + shockP * 48.dp.toPx(),
                        center = Offset(targetX, targetY),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }

            is FeltEffectKind.CardMuck -> {
                val kin = k.kinematics
                val muckX = cx
                val muckY = cy + 10.dp.toPx()
                val scaleBase = 1f
                val cornerR = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                when (kin.style) {
                    FoldStyle.BUTTON_TAP -> {
                        val e = 1f - (1f - rawP).pow(3.0f)
                        val curX = seatX + (muckX - seatX) * e
                        val curY = seatY + (muckY - seatY) * e
                        val cardAlpha = (1f - ((rawP - 0.72f) / 0.28f).coerceIn(0f, 1f))
                        val scale = (scaleBase - 0.32f * e).coerceIn(0.68f, 1f)
                        val cw = 18.dp.toPx() * scale
                        val ch = 26.dp.toPx() * scale
                        val spreadMag = (5f - 3f * e).dp.toPx()
                        for (idx in 0..1) {
                            val spread = if (idx == 0) -spreadMag else spreadMag
                            val rot = if (idx == 0) (-8f - 14f * e) else (8f + 10f * e)
                            rotate(degrees = rot, pivot = Offset(curX + spread, curY)) {
                                drawRoundRect(
                                    color = Color(0x55000000).copy(alpha = cardAlpha * 0.22f),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f + 2.dp.toPx()),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = Color(0xFF122645).copy(alpha = cardAlpha),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = PokerColors.Gold.copy(alpha = cardAlpha),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                    style = Stroke(width = 1.2.dp.toPx()),
                                )
                            }
                        }
                    }

                    FoldStyle.GENTLE_SLIDE -> {
                        val e = 1f - (1f - rawP).pow(2.6f)
                        val ctrlX = (seatX + muckX) * 0.5f + kin.angleNorm * 26.dp.toPx()
                        val ctrlY = (seatY + muckY) * 0.5f - 4.dp.toPx()
                        val curX = quadBezier(seatX, ctrlX, muckX, e)
                        val curY = quadBezier(seatY, ctrlY, muckY, e)
                        val cardAlpha = (1f - ((rawP - 0.65f) / 0.35f).coerceIn(0f, 1f))
                        val scale = (scaleBase - 0.34f * e).coerceIn(0.66f, 1f)
                        val cw = 18.dp.toPx() * scale
                        val ch = 26.dp.toPx() * scale
                        for (idx in 0..1) {
                            val spread = if (idx == 0) -5.5.dp.toPx() else 5.5.dp.toPx()
                            val rot = (if (idx == 0) -12f else 12f) + e * (kin.angleNorm * 32f + (if (idx == 0) -14f else 14f))
                            rotate(degrees = rot, pivot = Offset(curX + spread, curY)) {
                                drawRoundRect(
                                    color = Color(0x55000000).copy(alpha = cardAlpha * 0.22f),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f + 2.5.dp.toPx()),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = Color(0xFF122645).copy(alpha = cardAlpha),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = PokerColors.Gold.copy(alpha = cardAlpha),
                                    topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                    style = Stroke(width = 1.2.dp.toPx()),
                                )
                            }
                        }
                    }

                    FoldStyle.ANGLED_FLICK, FoldStyle.POWER_WHIP -> {
                        val isWhip = kin.style == FoldStyle.POWER_WHIP
                        val lag = if (isWhip) 0.085f else 0.06f
                        val power = if (isWhip) 3.8f else 3.1f
                        val endX = muckX + kin.angleNorm * (if (isWhip) 20f else 8f).dp.toPx() * kin.intensity
                        val endY = muckY
                        val ctrlX = (seatX + endX) * 0.5f + kin.angleNorm * (40f + 30f * kin.intensity).dp.toPx()
                        val ctrlY = (seatY + endY) * 0.5f - (10f + 8f * kin.intensity).dp.toPx()
                        val dir = if (kin.angleNorm >= 0f) 1f else -1f
                        val baseSpin = if (isWhip) (225f + 80f * kin.intensity) else (125f + 65f * kin.intensity)
                        for (idx in 0..1) {
                            val tCard = ((rawP - idx * lag) / (1f - lag)).coerceIn(0f, 1f)
                            val e = 1f - (1f - tCard).pow(power)
                            val bloom = sin(PI * tCard.toDouble()).toFloat() * (9f + 9f * kin.intensity).dp.toPx()
                            val spread = (if (idx == 0) -1f else 1f) * (5.dp.toPx() + bloom)
                            val curX = quadBezier(seatX, ctrlX, endX, e) + spread
                            val curY = quadBezier(seatY, ctrlY, endY, e)
                            val cardAlpha = (1f - ((tCard - 0.62f) / 0.38f).coerceIn(0f, 1f))
                            val scale = (scaleBase - 0.36f * e).coerceIn(0.62f, 1f)
                            val cw = 18.dp.toPx() * scale
                            val ch = 26.dp.toPx() * scale
                            val spinDelta = if (idx == 0) -16f else 22f
                            val rot = (if (idx == 0) -12f else 12f) + e * (dir * baseSpin + spinDelta)
                            val shadowDrop = 1.5.dp.toPx() + (1f - tCard) * 4.dp.toPx()

                            if (isWhip && tCard in 0.08f..0.44f) {
                                val ghostE = 1f - (1f - (tCard - 0.07f).coerceAtLeast(0f)).pow(power)
                                val ghostX = quadBezier(seatX, ctrlX, endX, ghostE) + spread * 0.85f
                                val ghostY = quadBezier(seatY, ctrlY, endY, ghostE)
                                rotate(degrees = rot * 0.85f, pivot = Offset(ghostX, ghostY)) {
                                    drawRoundRect(
                                        color = Color(0xFF122645).copy(alpha = cardAlpha * 0.14f),
                                        topLeft = Offset(ghostX - cw / 2f, ghostY - ch / 2f),
                                        size = Size(cw, ch),
                                        cornerRadius = cornerR,
                                    )
                                }
                            }

                            rotate(degrees = rot, pivot = Offset(curX, curY)) {
                                drawRoundRect(
                                    color = Color(0x55000000).copy(alpha = cardAlpha * 0.24f),
                                    topLeft = Offset(curX - cw / 2f, curY - ch / 2f + shadowDrop),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = Color(0xFF122645).copy(alpha = cardAlpha),
                                    topLeft = Offset(curX - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                )
                                drawRoundRect(
                                    color = PokerColors.Gold.copy(alpha = cardAlpha),
                                    topLeft = Offset(curX - cw / 2f, curY - ch / 2f),
                                    size = Size(cw, ch),
                                    cornerRadius = cornerR,
                                    style = Stroke(width = 1.2.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }

            is FeltEffectKind.PotSweep -> {
                val potX = cx
                val potY = cy - 34.dp.toPx()
                for (i in 0 until 4) {
                    val delayFrac = i * 0.08f
                    val cp = ((p - delayFrac) / (1f - delayFrac)).coerceIn(0f, 1f)
                    if (cp <= 0f) continue
                    val arc = sin(PI * cp.toDouble()).toFloat() * (14f + i * 4f).dp.toPx()
                    val x = potX + (seatX - potX) * cp + (i - 1.5f) * 4.dp.toPx() * (1f - cp)
                    val y = potY + (seatY - potY) * cp - arc
                    val a = (1f - ((cp - 0.82f) / 0.18f).coerceIn(0f, 1f))
                    drawCasinoChip(
                        center = Offset(x, y),
                        radius = 7.5.dp.toPx(),
                        chipColor = Color(0xFFD99B26),
                        alpha = a,
                        shadowOffsetY = arc * 0.35f + 2.dp.toPx(),
                        inlayAngleRad = cp * 4f + i * 0.8f,
                    )
                }
            }
        }
    }
}

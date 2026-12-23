package com.example.clubpoker.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.clubpoker.ui.theme.PokerColors
import kotlin.math.PI
import kotlin.math.sin

sealed interface FeltEffectKind {
    data class CheckKnock(val seatIdx: Int) : FeltEffectKind
    data class ChipFlight(val seatIdx: Int, val isAllIn: Boolean = false) : FeltEffectKind
    data class CardMuck(val seatIdx: Int) : FeltEffectKind
    data class PotSweep(val toSeatIdx: Int) : FeltEffectKind
}

data class FeltEffect(
    val id: Long,
    val kind: FeltEffectKind,
)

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
    val durationMs = when (effect.kind) {
        is FeltEffectKind.CheckKnock -> 440
        is FeltEffectKind.ChipFlight -> if (effect.kind.isAllIn) 460 else 360
        is FeltEffectKind.CardMuck -> 380
        is FeltEffectKind.PotSweep -> 500
    }
    val progress = remember(effect.id) { Animatable(0f) }

    LaunchedEffect(effect.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        )
        onFinished()
    }

    if (seatPos == null) return

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progress.value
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
                val targetX = cx + (seatX - cx) * 0.56f
                val targetY = cy + (seatY - cy) * 0.64f
                val arcLift = sin(PI * p.toDouble()).toFloat() * 24.dp.toPx()
                val curX = seatX + (targetX - seatX) * p
                val curY = seatY + (targetY - seatY) * p - arcLift

                val chipColor = if (k.isAllIn) PokerColors.CrimsonFold else PokerColors.EmeraldAction
                val chipR = if (k.isAllIn) 10.dp.toPx() else 8.dp.toPx()
                val alpha = (1f - ((p - 0.8f) / 0.2f).coerceIn(0f, 1f))

                // Draw flying chip stack (2 or 3 chips)
                val count = if (k.isAllIn) 3 else 2
                for (i in (count - 1) downTo 0) {
                    val yOff = i * 2.5.dp.toPx()
                    drawCircle(
                        color = Color(0x55000000).copy(alpha = alpha * 0.45f),
                        radius = chipR + 1.dp.toPx(),
                        center = Offset(curX, curY + yOff + 2.dp.toPx()),
                    )
                    drawCircle(
                        color = chipColor.copy(alpha = alpha),
                        radius = chipR,
                        center = Offset(curX, curY + yOff),
                    )
                    drawCircle(
                        color = PokerColors.Gold.copy(alpha = alpha),
                        radius = chipR,
                        center = Offset(curX, curY + yOff),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }

                // Expanding All-In shockwave ring on landing
                if (k.isAllIn && p > 0.55f) {
                    val shockP = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    drawCircle(
                        color = PokerColors.Gold.copy(alpha = (1f - shockP) * 0.9f),
                        radius = 12.dp.toPx() + shockP * 44.dp.toPx(),
                        center = Offset(targetX, targetY),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }

            is FeltEffectKind.CardMuck -> {
                val muckX = cx
                val muckY = cy + 10.dp.toPx()
                val curX = seatX + (muckX - seatX) * p
                val curY = seatY + (muckY - seatY) * p
                val cardAlpha = (1f - p * 0.95f).coerceIn(0f, 1f)
                val scale = (1f - 0.35f * p).coerceIn(0.6f, 1f)
                val cw = 18.dp.toPx() * scale
                val ch = 26.dp.toPx() * scale

                for (idx in 0..1) {
                    val spread = if (idx == 0) -6.dp.toPx() else 6.dp.toPx()
                    val rot = (if (idx == 0) -14f else 14f) + p * (if (idx == 0) -135f else 155f)
                    rotate(degrees = rot, pivot = Offset(curX + spread, curY)) {
                        drawRoundRect(
                            color = Color(0xFF14523D).copy(alpha = cardAlpha),
                            topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                        drawRoundRect(
                            color = PokerColors.Gold.copy(alpha = cardAlpha),
                            topLeft = Offset(curX + spread - cw / 2f, curY - ch / 2f),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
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
                    val r = 7.dp.toPx()
                    drawCircle(
                        color = PokerColors.Gold.copy(alpha = a),
                        radius = r,
                        center = Offset(x, y),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = a * 0.9f),
                        radius = r,
                        center = Offset(x, y),
                        style = Stroke(width = 1.3.dp.toPx()),
                    )
                }
            }
        }
    }
}

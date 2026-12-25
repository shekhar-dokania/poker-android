package com.example.clubpoker.ui.history

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.domain.PokerHandEvaluator
import com.example.clubpoker.proto.GameVariant
import com.example.clubpoker.proto.PokerCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale

private const val STORY_WIDTH = 540
private const val STORY_HEIGHT = 960

internal data class HandStoryCardData(
    val headlineRibbon: String,
    val stakesLine: String,
    val winnerDisplayName: String,
    val potChipsFormatted: String,
    val potBbLabel: String?,
    val potSubtitle: String,
    val handRankLabel: String,
    val featuredName: String,
    val featuredHoleCards: List<Int>,
    val runnerUpName: String?,
    val runnerUpHoleCards: List<Int>,
    val runnerUpHandLabel: String,
    val extraShowdownOpponents: Int,
    val boardA: List<Int>,
    val boardB: List<Int>,
    val winningCardsA: Set<Int>,
    val winningCardsB: Set<Int>,
    val actionLine: String?,
    val hasBoardB: Boolean,
)

internal fun buildHandStoryCardData(
    replay: HandReplayView,
    heroUserId: Long = 0L,
    handNumber: Long = 0L,
): HandStoryCardData {
    val nf = NumberFormat.getIntegerInstance(Locale.US)
    val boardA = replay.boardA.filter { it in 0..51 }
    val boardB = replay.boardB.orEmpty().filter { it in 0..51 }
    val hasBoardB = boardB.isNotEmpty()
    val winningCardsA = replay.winningCards.filter { it in 0..51 }.toSet()
    val winningCardsB = replay.winningCardsB.filter { it in 0..51 }.toSet()

    val winnerNames = when {
        replay.winnerNames.isNotEmpty() -> replay.winnerNames
        else -> {
            val top = replay.participants.maxByOrNull { it.netDelta }
            if (top != null && top.netDelta > 0L) listOf(top.displayName) else emptyList()
        }
    }
    val winnerDisplayName = when {
        winnerNames.size > 1 -> winnerNames.joinToString(" & ")
        winnerNames.size == 1 -> winnerNames.first()
        else -> "Showdown Winner"
    }
    val run1WinnerNames = replay.boardAWinnerNames.ifEmpty { winnerNames }

    val featuredPlayer = replay.participants.firstOrNull { p ->
        run1WinnerNames.any { it.equals(p.displayName, ignoreCase = true) } &&
            p.holeCards.any { it != null && it in 0..51 }
    } ?: replay.participants.firstOrNull { p ->
        heroUserId > 0L && p.userId == heroUserId && p.holeCards.any { it != null && it in 0..51 }
    } ?: replay.participants.firstOrNull { p ->
        p.holeCards.any { it != null && it in 0..51 }
    }
    val featuredHoleCards = featuredPlayer?.holeCards?.filterNotNull()?.filter { it in 0..51 }.orEmpty()
    val featuredName = featuredPlayer?.displayName?.trim().orEmpty().ifEmpty { "WINNING HAND" }

    // Runner-up showdown matchup: prefer non-winners with >= 2 revealed hole cards,
    // ordered by most negative netDelta (biggest losing opponent) then seat.
    val otherRevealed = replay.participants.filter { p ->
        p.seat != featuredPlayer?.seat &&
            p.holeCards.count { it != null && it in 0..51 } >= 2
    }
    val nonWinnerRevealed = otherRevealed.filter { p ->
        run1WinnerNames.none { it.equals(p.displayName, ignoreCase = true) }
    }
    val candidatePool = nonWinnerRevealed.ifEmpty { otherRevealed }
    val runnerUp = candidatePool.minWithOrNull(
        compareBy<com.example.clubpoker.data.ReplayParticipant> { it.netDelta }.thenBy { it.seat },
    )
    val runnerUpHoleCards = runnerUp?.holeCards?.filterNotNull()?.filter { it in 0..51 }.orEmpty()
    val runnerUpName = runnerUp?.displayName?.trim()?.take(18)?.takeIf { it.isNotEmpty() }
    val extraShowdownOpponents = (otherRevealed.size - 1).coerceAtLeast(0)

    val evalVariant = when {
        replay.variant.trim().equals("PLO5", ignoreCase = true) ||
            featuredHoleCards.size >= 5 ||
            runnerUpHoleCards.size >= 5 ->
            GameVariant.PLO5
        replay.variant.trim().equals("PLO4", ignoreCase = true) ||
            featuredHoleCards.size == 4 ||
            runnerUpHoleCards.size == 4 ->
            GameVariant.PLO4
        else -> GameVariant.NLH
    }
    val runnerUpHandLabel = if (runnerUp != null && runnerUpHoleCards.size >= 2) {
        PokerHandEvaluator.evaluateLabel(
            holeCards = runnerUpHoleCards.map(::PokerCard),
            boardA = boardA.map(::PokerCard),
            boardB = boardB.map(::PokerCard),
            variant = evalVariant,
        ) ?: replay.timeline.firstOrNull { ev ->
            ev.kind.equals("showdown", ignoreCase = true) &&
                ev.seat == runnerUp.seat &&
                !ev.category.isNullOrBlank()
        }?.category?.trim().orEmpty()
    } else {
        ""
    }

    val potChipsFormatted = nf.format(replay.totalPot)
    val potBbValue = if (replay.bigBlind > 0L) {
        replay.totalPot.toDouble() / replay.bigBlind.toDouble()
    } else {
        null
    }
    val potBbLabel = potBbValue?.let { bb ->
        val fmt = String.format(Locale.US, "%.1f", bb).removeSuffix(".0")
        "$fmt BB"
    }
    val potSubtitle = if (potBbLabel != null) {
        "PLAY CHIPS POT \u2022 $potBbLabel"
    } else {
        "PLAY CHIPS POT"
    }

    val primaryRaw = replay.winningHand.trim()
    val secondaryRaw = replay.winningHandB?.trim().orEmpty()
    val featuredIsRun1Winner = featuredPlayer != null &&
        run1WinnerNames.any { it.equals(featuredPlayer.displayName, ignoreCase = true) }
    val shouldEvalWinner = featuredIsRun1Winner &&
        featuredHoleCards.size >= 2 &&
        boardA.size >= 3 &&
        !(primaryRaw.equals("Won without showdown", ignoreCase = true) && runnerUpName == null)
    val run1WinnerEval = if (shouldEvalWinner) {
        PokerHandEvaluator.evaluateLabel(
            holeCards = featuredHoleCards.map(::PokerCard),
            boardA = boardA.map(::PokerCard),
            variant = evalVariant,
        )
    } else {
        null
    }
    val run2WinnerEval = if (hasBoardB && boardB.size >= 3 && !(primaryRaw.equals("Won without showdown", ignoreCase = true) && runnerUpName == null)) {
        val run2Names = replay.boardBWinnerNames.ifEmpty { winnerNames }
        val run2Player = replay.participants.firstOrNull { p ->
            run2Names.any { it.equals(p.displayName, ignoreCase = true) } &&
                p.holeCards.count { it != null && it in 0..51 } >= 2
        }
        val run2Cards = run2Player?.holeCards?.filterNotNull()?.filter { it in 0..51 }.orEmpty()
        if (run2Cards.size >= 2) {
            PokerHandEvaluator.evaluateLabel(
                holeCards = run2Cards.map(::PokerCard),
                boardA = boardB.map(::PokerCard),
                variant = evalVariant,
            )
        } else {
            null
        }
    } else {
        null
    }
    val handRankLabel = buildString {
        val primary = run1WinnerEval?.takeIf { it.isNotBlank() } ?: primaryRaw
        append(
            when {
                primary.isNotEmpty() -> primary
                boardA.size >= 5 -> "Showdown"
                else -> "Hand Complete"
            },
        )
        val secondary = run2WinnerEval?.takeIf { it.isNotBlank() } ?: secondaryRaw
        if (secondary.isNotEmpty()) {
            append(" / ")
            append(secondary)
        }
    }
    val lowerHand = handRankLabel.lowercase(Locale.US)

    val preflopRaises = replay.timeline.count { ev ->
        ev.street.equals("preflop", ignoreCase = true) &&
            (ev.kind.equals("raise", ignoreCase = true) || ev.kind.equals("raise_to", ignoreCase = true))
    }
    val allInEvent = replay.timeline.firstOrNull { ev ->
        ev.kind.contains("all_in", ignoreCase = true) ||
            ev.kind.contains("allin", ignoreCase = true) ||
            ev.label.contains("all-in", ignoreCase = true) ||
            ev.label.contains("all in", ignoreCase = true)
    }
    val isAllInShowdown = allInEvent != null && runnerUpName != null
    val actionLine: String? = if (hasBoardB) {
        null
    } else {
        val allInStreet = allInEvent?.street?.trim()?.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }?.takeIf { it.isNotEmpty() && !it.equals("showdown", ignoreCase = true) }
        when {
            preflopRaises >= 2 && allInStreet != null && !allInStreet.equals("Preflop", ignoreCase = true) ->
                "3-Bet Preflop \u2192 All-In $allInStreet"
            preflopRaises >= 2 && allInStreet != null ->
                "3-Bet All-In Preflop \u2022 Showdown"
            allInStreet != null && runnerUpName != null ->
                "All-In $allInStreet \u2022 Showdown"
            preflopRaises >= 2 && runnerUpName != null ->
                "3-Bet Pot \u2022 Showdown"
            runnerUpName != null ->
                "Showdown"
            else -> null
        }
    }

    val headlineRibbon = when {
        lowerHand.contains("royal flush") ->
            if (potBbValue != null && potBbValue >= 20.0 && potBbLabel != null) "ROYAL FLUSH! \u2022 $potBbLabel" else "ROYAL FLUSH!"
        lowerHand.contains("straight flush") ->
            if (potBbValue != null && potBbValue >= 20.0 && potBbLabel != null) "STRAIGHT FLUSH! \u2022 $potBbLabel" else "STRAIGHT FLUSH!"
        (lowerHand.contains("four of a kind") || lowerHand.contains("quads")) && !lowerHand.contains("board quads") ->
            if (potBbValue != null && potBbValue >= 20.0 && potBbLabel != null) "QUADS! \u2022 $potBbLabel" else "QUADS!"
        hasBoardB ->
            if (potBbLabel != null) "RUN IT TWICE \u2022 $potBbLabel" else "RUN IT TWICE"
        potBbValue != null && potBbValue >= 100.0 && potBbLabel != null ->
            "MONSTER POT \u2022 $potBbLabel"
        lowerHand.contains("ace kicker") ->
            if (potBbValue != null && potBbValue >= 20.0 && potBbLabel != null) "ACE KICKER! \u2022 $potBbLabel" else "ACE KICKER!"
        isAllInShowdown ->
            if (potBbValue != null && potBbValue >= 40.0 && potBbLabel != null) "ALL-IN SHOWDOWN \u2022 $potBbLabel" else "ALL-IN SHOWDOWN"
        potBbValue != null && potBbValue >= 50.0 && potBbLabel != null ->
            "BIG POT \u2022 $potBbLabel"
        runnerUpName != null ->
            "SHOWDOWN MATCHUP"
        else ->
            "HAND OF THE NIGHT"
    }

    val displayHandNum = if (handNumber > 0L) handNumber else replay.handId
    val variantText = replay.variant.trim().uppercase(Locale.US).ifEmpty { "NLH" }
    val blindsText = if (replay.smallBlind > 0L && replay.bigBlind > 0L) {
        "${replay.smallBlind}/${replay.bigBlind}"
    } else {
        ""
    }
    val stakesLine = buildList {
        add(if (blindsText.isNotEmpty()) "$variantText $blindsText" else variantText)
        if (displayHandNum > 0L) add("HAND #$displayHandNum")
    }.joinToString(" \u2022 ")

    return HandStoryCardData(
        headlineRibbon = headlineRibbon,
        stakesLine = stakesLine,
        winnerDisplayName = winnerDisplayName,
        potChipsFormatted = potChipsFormatted,
        potBbLabel = potBbLabel,
        potSubtitle = potSubtitle,
        handRankLabel = handRankLabel,
        featuredName = featuredName,
        featuredHoleCards = featuredHoleCards,
        runnerUpName = runnerUpName,
        runnerUpHoleCards = runnerUpHoleCards,
        runnerUpHandLabel = runnerUpHandLabel,
        extraShowdownOpponents = extraShowdownOpponents,
        boardA = boardA,
        boardB = boardB,
        winningCardsA = winningCardsA,
        winningCardsB = winningCardsB,
        actionLine = actionLine,
        hasBoardB = hasBoardB,
    )
}

internal data class HandStoryCardPreview(
    val handId: Long,
    val bitmap: Bitmap,
    val uri: Uri,
)

/**
 * Renders a crisp 540x960 (9:16) Broadcast Showdown PNG poster on [Dispatchers.IO],
 * saves it to `cacheDir/shared_exports/hand_<id>_story.png`, and returns both the
 * bitmap (for full-screen preview) and its [FileProvider] URI (for copy/share).
 */
internal suspend fun renderHandStoryCardPreview(
    context: Context,
    replay: HandReplayView,
    fourColorDeck: Boolean = true,
    heroUserId: Long = 0L,
    handNumber: Long = 0L,
): HandStoryCardPreview = withContext(Dispatchers.IO) {
    val bitmap = renderHandStoryCardBitmap(
        replay = replay,
        fourColorDeck = fourColorDeck,
        heroUserId = heroUserId,
        handNumber = handNumber,
    )
    val uri = saveStoryCardBitmapToCache(context, replay.handId, bitmap)
    HandStoryCardPreview(handId = replay.handId, bitmap = bitmap, uri = uri)
}

/**
 * Renders a crisp 540x960 (9:16) Broadcast Showdown PNG poster on [Dispatchers.IO],
 * saves it to `cacheDir/shared_exports/hand_<id>_story.png`, and returns its [FileProvider] URI.
 */
internal suspend fun renderHandStoryCardUri(
    context: Context,
    replay: HandReplayView,
    fourColorDeck: Boolean = true,
    heroUserId: Long = 0L,
    handNumber: Long = 0L,
): Uri = withContext(Dispatchers.IO) {
    val bitmap = renderHandStoryCardBitmap(
        replay = replay,
        fourColorDeck = fourColorDeck,
        heroUserId = heroUserId,
        handNumber = handNumber,
    )
    try {
        saveStoryCardBitmapToCache(context, replay.handId, bitmap)
    } finally {
        bitmap.recycle()
    }
}

private fun saveStoryCardBitmapToCache(context: Context, handId: Long, bitmap: Bitmap): Uri {
    val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
    val file = File(dir, "hand_${handId}_story.png")
    FileOutputStream(file).use { out ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
            error("Could not encode PNG story card")
        }
    }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/**
 * Launches Android's share sheet with the rendered 9:16 Hand Story Card PNG.
 */
internal fun shareHandStoryCardIntent(context: Context, uri: Uri, handLabel: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_SUBJECT, "Ace Kicker • $handLabel")
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newUri(context.contentResolver, "Ace Kicker Story Card", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(sendIntent, "Share Story Card"))
    } catch (_: ActivityNotFoundException) {
        throw IllegalStateException("No app available to share image.")
    }
}

internal fun renderHandStoryCardBitmap(
    replay: HandReplayView,
    fourColorDeck: Boolean = true,
    heroUserId: Long = 0L,
    handNumber: Long = 0L,
): Bitmap {
    val data = buildHandStoryCardData(
        replay = replay,
        heroUserId = heroUserId,
        handNumber = handNumber,
    )
    val width = STORY_WIDTH
    val height = STORY_HEIGHT
    val w = width.toFloat()
    val h = height.toFloat()
    val cx = w / 2f

    val bitmap = Bitmap.createBitmap(width * 2, height * 2, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(2f, 2f)

    // 1. Broadcast emerald-to-obsidian gradient background
    canvas.drawRect(
        0f,
        0f,
        w,
        h,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                h,
                intArrayOf(0xFF0F4635.toInt(), 0xFF09241B.toInt(), 0xFF040B09.toInt()),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        },
    )

    // Overhead spotlight cone
    val spotPath = Path().apply {
        moveTo(150f, 0f)
        lineTo(390f, 0f)
        lineTo(w, 540f)
        lineTo(0f, 540f)
        close()
    }
    canvas.drawPath(
        spotPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                h * 0.28f,
                w * 0.62f,
                intArrayOf(0x4D2AD695, 0x160F4635, 0x00040B09),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        },
    )

    // Curved poker felt rail arc
    val railRect = RectF(cx - 340f, 545f - 230f, cx + 340f, 545f + 230f)
    canvas.drawOval(
        railRect,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x8C0B3326.toInt()
            style = Paint.Style.FILL
        },
    )
    canvas.drawOval(
        railRect,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - 340f,
                315f,
                cx + 340f,
                775f,
                intArrayOf(0x73FDE69C, 0x73D9B25F, 0x73A87F2E),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.STROKE
            strokeWidth = 5f
        },
    )
    val pinRect = RectF(cx - 324f, 545f - 214f, cx + 324f, 545f + 214f)
    canvas.drawOval(
        pinRect,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x2E34D399
            style = Paint.Style.STROKE
            strokeWidth = 2f
        },
    )

    // Outer gold rounded border
    val outerFrame = RectF(16f, 16f, w - 16f, h - 16f)
    canvas.drawRoundRect(
        outerFrame,
        28f,
        28f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                16f,
                16f,
                w - 16f,
                h - 16f,
                intArrayOf(0x99FDE69C.toInt(), 0x8CD9B25F.toInt(), 0x8CA87F2E.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.STROKE
            strokeWidth = 2f
        },
    )

    val textPrimary = 0xFFF6F9F7.toInt()
    val textMuted = 0xFF9FB8AE.toInt()
    val gold = 0xFFD9B25F.toInt()
    val darkOnGold = 0xFF171204.toInt()
    val emerald = 0xFF4ADE80.toInt()
    val isRit = data.hasBoardB
    val hasRunnerUp = data.runnerUpName != null && data.runnerUpHoleCards.isNotEmpty()

    // 2. Top Broadcast Ribbon + Stakes Line
    val ribbonTop = if (isRit) 36f else 44f
    val ribbonHeight = if (isRit) 34f else 38f
    val ribbonTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkOnGold
        textSize = if (isRit) 14.5f else 15.5f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.09f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val ribbonText = TextUtils.ellipsize(data.headlineRibbon, ribbonTextPaint, 420f, TextUtils.TruncateAt.END).toString()
    val ribbonW = (ribbonTextPaint.measureText(ribbonText) + 46f).coerceIn(240f, 460f)
    val ribbonRect = RectF(cx - ribbonW / 2f, ribbonTop, cx + ribbonW / 2f, ribbonTop + ribbonHeight)
    canvas.drawRoundRect(
        ribbonRect,
        ribbonHeight / 2f,
        ribbonHeight / 2f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                ribbonRect.left,
                ribbonRect.top,
                ribbonRect.right,
                ribbonRect.bottom,
                intArrayOf(0xFFFDE69C.toInt(), 0xFFD9B25F.toInt(), 0xFFA87F2E.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        },
    )
    drawCenteredBaselineText(canvas, ribbonText, cx, ribbonRect.centerY(), ribbonTextPaint)

    val stakesPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFB7CEC4.toInt()
        textSize = 14f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.1f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val stakesY = if (isRit) 92f else 108f
    canvas.drawText(
        TextUtils.ellipsize(data.stakesLine, stakesPaint, w - 80f, TextUtils.TruncateAt.END).toString(),
        cx,
        stakesY,
        stakesPaint,
    )

    // 3. Winner Name + Giant Gold-Gradient Pot Burst + Hand Rank Pill
    val winnerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textPrimary
        textSize = if (isRit) 30f else 36f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val winnerY = if (isRit) 130f else 162f
    canvas.drawText(
        TextUtils.ellipsize(data.winnerDisplayName.uppercase(Locale.US), winnerPaint, w - 72f, TextUtils.TruncateAt.END).toString(),
        cx,
        winnerY,
        winnerPaint,
    )

    val potSize = if (isRit) 40f else 48f
    val potY = if (isRit) 174f else 218f
    val potPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = potSize
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val potMeasuredW = potPaint.measureText(data.potChipsFormatted).coerceAtLeast(80f)
    potPaint.shader = LinearGradient(
        cx - potMeasuredW / 2f,
        potY - potSize,
        cx + potMeasuredW / 2f,
        potY,
        intArrayOf(0xFFFDE69C.toInt(), 0xFFD9B25F.toInt(), 0xFFA87F2E.toInt()),
        null,
        Shader.TileMode.CLAMP,
    )
    canvas.drawText(data.potChipsFormatted, cx, potY, potPaint)

    val potSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textMuted
        textSize = if (isRit) 12.5f else 13.5f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val potSubY = if (isRit) 196f else 244f
    canvas.drawText(data.potSubtitle, cx, potSubY, potSubPaint)

    val rankPillTop = if (isRit) 210f else 266f
    val rankPillH = if (isRit) 32f else 38f
    val rankPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emerald
        textSize = if (isRit) 13.5f else 15.5f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.06f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val rankText = TextUtils.ellipsize(
        data.handRankLabel.uppercase(Locale.US),
        rankPaint,
        400f,
        TextUtils.TruncateAt.END,
    ).toString()
    val rankPillW = (rankPaint.measureText(rankText) + 42f).coerceIn(190f, 456f)
    val rankRect = RectF(cx - rankPillW / 2f, rankPillTop, cx + rankPillW / 2f, rankPillTop + rankPillH)
    canvas.drawRoundRect(rankRect, rankPillH / 2f, rankPillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B3B2B.toInt() })
    canvas.drawRoundRect(
        rankRect,
        rankPillH / 2f,
        rankPillH / 2f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF34D399.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
        },
    )
    drawCenteredBaselineText(canvas, rankText, cx, rankRect.centerY(), rankPaint)

    // 4. Fanned Winner Hole Cards + Runner-Up VS Showdown Dock
    val winSetAll = data.winningCardsA + data.winningCardsB
    var cursorY = rankPillTop + rankPillH + (if (isRit) 18f else 28f)
    if (data.featuredHoleCards.isNotEmpty()) {
        val isPlo5 = data.featuredHoleCards.size >= 5
        val isPlo = data.featuredHoleCards.size >= 4
        val cardW = if (isRit) {
            if (isPlo5) 60f else if (isPlo) 68f else 78f
        } else {
            if (isPlo5) 70f else if (isPlo) 80f else 96f
        }
        val cardH = if (isRit) {
            if (isPlo5) 85f else if (isPlo) 96f else 110f
        } else {
            if (isPlo5) 100f else if (isPlo) 114f else 136f
        }
        val gap = if (isPlo5) 8f else if (isPlo) 10f else 14f
        drawCardRow(
            canvas = canvas,
            cards = data.featuredHoleCards,
            highlightSet = winSetAll,
            centerX = cx,
            topY = cursorY,
            cardW = cardW,
            cardH = cardH,
            gap = gap,
            fourColorDeck = fourColorDeck,
            fan = true,
            outerGlow = true,
            liftOffset = -7f,
        )
        cursorY += cardH + (if (isRit) 12f else 22f)
    }

    if (hasRunnerUp) {
        val dockH = if (isRit) 58f else 62f
        val dockRect = RectF(44f, cursorY, w - 44f, cursorY + dockH)
        canvas.drawRoundRect(
            dockRect,
            18f,
            18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xDB061410.toInt() },
        )
        canvas.drawRoundRect(
            dockRect,
            18f,
            18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x6BD9B25F
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
            },
        )

        // VS badge
        val vsW = 34f
        val vsH = 26f
        val vsRect = RectF(
            dockRect.left + 12f,
            dockRect.centerY() - vsH / 2f,
            dockRect.left + 12f + vsW,
            dockRect.centerY() + vsH / 2f,
        )
        canvas.drawRoundRect(vsRect, vsH / 2f, vsH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold })
        val vsTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkOnGold
            textSize = 12f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawCenteredBaselineText(canvas, "VS", vsRect.centerX(), vsRect.centerY(), vsTextPaint)

        // Actual mini playing cards for runner-up
        val isRunnerPlo5 = data.runnerUpHoleCards.size >= 5
        val isRunnerPlo = data.runnerUpHoleCards.size >= 4
        val miniW = if (isRunnerPlo5) 21f else if (isRunnerPlo) 24f else 28f
        val miniH = if (isRunnerPlo5) 30f else if (isRunnerPlo) 34f else 40f
        val miniGap = if (isRunnerPlo5) 3f else 4f
        val miniStartX = vsRect.right + 12f
        val miniTopY = dockRect.centerY() - miniH / 2f
        data.runnerUpHoleCards.forEachIndexed { idx, raw ->
            drawPlayingCard(
                canvas = canvas,
                card = PokerCard(raw),
                left = miniStartX + idx * (miniW + miniGap),
                top = miniTopY,
                cardW = miniW,
                cardH = miniH,
                highlighted = false,
                dimmed = false,
                fourColorDeck = fourColorDeck,
                outerGlow = false,
            )
        }

        // Runner-up name & evaluated hand
        val textLeft = miniStartX + data.runnerUpHoleCards.size * miniW +
            (data.runnerUpHoleCards.size - 1).coerceAtLeast(0) * miniGap + 12f
        val maxTextW = (dockRect.right - 14f - textLeft).coerceAtLeast(60f)
        val oppTitle = buildString {
            append(data.runnerUpName)
            if (data.extraShowdownOpponents > 0) {
                append(" (+${data.extraShowdownOpponents})")
            }
        }
        val oppNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 14.5f
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val hasSub = data.runnerUpHandLabel.isNotBlank()
        val oppNameY = if (hasSub) dockRect.centerY() - 3f else dockRect.centerY() + 5f
        canvas.drawText(
            TextUtils.ellipsize(oppTitle, oppNamePaint, maxTextW, TextUtils.TruncateAt.END).toString(),
            textLeft,
            oppNameY,
            oppNamePaint,
        )
        if (hasSub) {
            val oppSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textMuted
                textSize = 12f
                textAlign = Paint.Align.LEFT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            canvas.drawText(
                TextUtils.ellipsize(data.runnerUpHandLabel, oppSubPaint, maxTextW, TextUtils.TruncateAt.END).toString(),
                textLeft,
                dockRect.centerY() + 14f,
                oppSubPaint,
            )
        }
        cursorY += dockH + (if (isRit) 18f else 28f)
    } else if (!isRit) {
        cursorY += 16f
    }

    // 5. Community Board(s)
    val boardLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = 12.5f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.16f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    if (isRit) {
        if (data.boardA.isNotEmpty()) {
            val labelAY = cursorY.coerceAtLeast(456f)
            canvas.drawText("BOARD A \u2022 RUN 1", cx, labelAY, boardLabelPaint)
            val cardTopA = labelAY + 12f
            drawCardRow(
                canvas = canvas,
                cards = data.boardA,
                highlightSet = data.winningCardsA,
                centerX = cx,
                topY = cardTopA,
                cardW = 64f,
                cardH = 90f,
                gap = 9f,
                fourColorDeck = fourColorDeck,
                fan = false,
                outerGlow = true,
                liftOffset = -5f,
            )
            cursorY = cardTopA + 90f + 26f
        }
        if (data.boardB.isNotEmpty()) {
            canvas.drawText("BOARD B \u2022 RUN 2", cx, cursorY, boardLabelPaint)
            val cardTopB = cursorY + 12f
            drawCardRow(
                canvas = canvas,
                cards = data.boardB,
                highlightSet = data.winningCardsB,
                centerX = cx,
                topY = cardTopB,
                cardW = 64f,
                cardH = 90f,
                gap = 9f,
                fourColorDeck = fourColorDeck,
                fan = false,
                outerGlow = true,
                liftOffset = -5f,
            )
        }
    } else {
        if (data.boardA.isNotEmpty()) {
            val labelY = cursorY.coerceIn(540f, 610f)
            canvas.drawText("COMMUNITY BOARD", cx, labelY, boardLabelPaint)
            val cardTop = labelY + 16f
            drawCardRow(
                canvas = canvas,
                cards = data.boardA,
                highlightSet = data.winningCardsA,
                centerX = cx,
                topY = cardTop,
                cardW = 76f,
                cardH = 108f,
                gap = 10f,
                fourColorDeck = fourColorDeck,
                fan = false,
                outerGlow = true,
                liftOffset = -6f,
            )
            cursorY = cardTop + 108f + 36f
        }
        if (!data.actionLine.isNullOrBlank()) {
            val actionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFB7CEC4.toInt()
                textSize = 14.5f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val actionY = cursorY.coerceAtMost(794f)
            canvas.drawText(
                TextUtils.ellipsize(data.actionLine, actionPaint, w - 88f, TextUtils.TruncateAt.END).toString(),
                cx,
                actionY,
                actionPaint,
            )
        }
    }

    // 6. Promotional Ace Kicker Brand Card Footer
    val footerRect = RectF(28f, 836f, w - 28f, 930f)
    canvas.drawRoundRect(
        footerRect,
        20f,
        20f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2050F0C.toInt() },
    )
    canvas.drawRoundRect(
        footerRect,
        20f,
        20f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                footerRect.left,
                footerRect.top,
                footerRect.right,
                footerRect.bottom,
                intArrayOf(0x88FDE69C.toInt(), 0x80D9B25F.toInt(), 0x70A87F2E),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        },
    )

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 22f
        textAlign = Paint.Align.LEFT
        letterSpacing = 0.12f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        shader = LinearGradient(
            52f,
            856f,
            260f,
            882f,
            intArrayOf(0xFFFDE69C.toInt(), 0xFFD9B25F.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawText("\u2660 ACE KICKER", 52f, 874f, brandPaint)

    val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFC4D8D0.toInt()
        textSize = 11.5f
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("Private Poker Nights \u2022 Verified Fair Deal", 52f, 895f, tagPaint)

    val compPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8FA99F.toInt()
        textSize = 10.5f
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText("Play Chips \u2022 No Cash Value", 52f, 912f, compPaint)

    val ctaRect = RectF(352f, 862f, 492f, 904f)
    canvas.drawRoundRect(
        ctaRect,
        21f,
        21f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                ctaRect.left,
                ctaRect.top,
                ctaRect.right,
                ctaRect.bottom,
                intArrayOf(0xFFFDE69C.toInt(), 0xFFD9B25F.toInt(), 0xFFA87F2E.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        },
    )
    val ctaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkOnGold
        textSize = 14f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    drawCenteredBaselineText(canvas, "acekicker.app", ctaRect.centerX(), ctaRect.centerY(), ctaTextPaint)

    return bitmap
}

private fun drawCenteredBaselineText(canvas: Canvas, text: String, cx: Float, cy: Float, paint: Paint) {
    val fm = paint.fontMetrics
    val baseline = cy - (fm.ascent + fm.descent) / 2f
    canvas.drawText(text, cx, baseline, paint)
}

private fun drawCardRow(
    canvas: Canvas,
    cards: List<Int>,
    highlightSet: Set<Int>,
    centerX: Float,
    topY: Float,
    cardW: Float,
    cardH: Float,
    gap: Float,
    fourColorDeck: Boolean,
    fan: Boolean = false,
    outerGlow: Boolean = false,
    liftOffset: Float = -6f,
) {
    if (cards.isEmpty()) return
    val n = cards.size
    val totalW = n * cardW + (n - 1) * gap
    val startX = centerX - totalW / 2f
    val hasWin = highlightSet.isNotEmpty()
    val mid = (n - 1) / 2f
    cards.forEachIndexed { i, raw ->
        val x = startX + i * (cardW + gap)
        val isWin = hasWin && raw in highlightSet
        val dy = if (fan) kotlin.math.abs(i - mid) * (if (n > 2) 4f else 5f) else 0f
        val lift = if (isWin) liftOffset else 0f
        val angle = if (fan) (i - mid) * (if (n > 2) 4.5f else 6.5f) else 0f
        val cardTop = topY + dy + lift

        canvas.save()
        if (angle != 0f) {
            canvas.rotate(angle, x + cardW / 2f, cardTop + cardH / 2f)
        }
        drawPlayingCard(
            canvas = canvas,
            card = PokerCard(raw),
            left = x,
            top = cardTop,
            cardW = cardW,
            cardH = cardH,
            highlighted = isWin,
            dimmed = hasWin && !isWin,
            fourColorDeck = fourColorDeck,
            outerGlow = outerGlow && isWin,
        )
        canvas.restore()
    }
}

internal data class StoryCardPipSpec(
    val x: Float,
    val y: Float,
    val inverted: Boolean,
)

internal fun storyCardPipSpecs(rankIndex: Int): List<StoryCardPipSpec> = when (rankIndex) {
    0 -> listOf( // 2
        StoryCardPipSpec(0.50f, 0.22f, false),
        StoryCardPipSpec(0.50f, 0.78f, true),
    )
    1 -> listOf( // 3
        StoryCardPipSpec(0.50f, 0.22f, false),
        StoryCardPipSpec(0.50f, 0.50f, false),
        StoryCardPipSpec(0.50f, 0.78f, true),
    )
    2 -> listOf( // 4
        StoryCardPipSpec(0.34f, 0.22f, false),
        StoryCardPipSpec(0.66f, 0.22f, false),
        StoryCardPipSpec(0.34f, 0.78f, true),
        StoryCardPipSpec(0.66f, 0.78f, true),
    )
    3 -> listOf( // 5
        StoryCardPipSpec(0.34f, 0.22f, false),
        StoryCardPipSpec(0.66f, 0.22f, false),
        StoryCardPipSpec(0.50f, 0.50f, false),
        StoryCardPipSpec(0.34f, 0.78f, true),
        StoryCardPipSpec(0.66f, 0.78f, true),
    )
    4 -> listOf( // 6
        StoryCardPipSpec(0.34f, 0.22f, false),
        StoryCardPipSpec(0.66f, 0.22f, false),
        StoryCardPipSpec(0.34f, 0.50f, false),
        StoryCardPipSpec(0.66f, 0.50f, false),
        StoryCardPipSpec(0.34f, 0.78f, true),
        StoryCardPipSpec(0.66f, 0.78f, true),
    )
    5 -> listOf( // 7
        StoryCardPipSpec(0.34f, 0.22f, false),
        StoryCardPipSpec(0.66f, 0.22f, false),
        StoryCardPipSpec(0.50f, 0.35f, false),
        StoryCardPipSpec(0.34f, 0.50f, false),
        StoryCardPipSpec(0.66f, 0.50f, false),
        StoryCardPipSpec(0.34f, 0.78f, true),
        StoryCardPipSpec(0.66f, 0.78f, true),
    )
    6 -> listOf( // 8
        StoryCardPipSpec(0.34f, 0.22f, false),
        StoryCardPipSpec(0.66f, 0.22f, false),
        StoryCardPipSpec(0.50f, 0.35f, false),
        StoryCardPipSpec(0.34f, 0.50f, false),
        StoryCardPipSpec(0.66f, 0.50f, false),
        StoryCardPipSpec(0.50f, 0.65f, true),
        StoryCardPipSpec(0.34f, 0.78f, true),
        StoryCardPipSpec(0.66f, 0.78f, true),
    )
    7 -> listOf( // 9
        StoryCardPipSpec(0.34f, 0.20f, false),
        StoryCardPipSpec(0.66f, 0.20f, false),
        StoryCardPipSpec(0.34f, 0.40f, false),
        StoryCardPipSpec(0.66f, 0.40f, false),
        StoryCardPipSpec(0.50f, 0.50f, false),
        StoryCardPipSpec(0.34f, 0.60f, true),
        StoryCardPipSpec(0.66f, 0.60f, true),
        StoryCardPipSpec(0.34f, 0.80f, true),
        StoryCardPipSpec(0.66f, 0.80f, true),
    )
    8 -> listOf( // 10
        StoryCardPipSpec(0.34f, 0.20f, false),
        StoryCardPipSpec(0.66f, 0.20f, false),
        StoryCardPipSpec(0.50f, 0.30f, false),
        StoryCardPipSpec(0.34f, 0.40f, false),
        StoryCardPipSpec(0.66f, 0.40f, false),
        StoryCardPipSpec(0.34f, 0.60f, true),
        StoryCardPipSpec(0.66f, 0.60f, true),
        StoryCardPipSpec(0.50f, 0.70f, true),
        StoryCardPipSpec(0.34f, 0.80f, true),
        StoryCardPipSpec(0.66f, 0.80f, true),
    )
    else -> emptyList()
}

private fun drawPlayingCard(
    canvas: Canvas,
    card: PokerCard,
    left: Float,
    top: Float,
    cardW: Float,
    cardH: Float,
    highlighted: Boolean,
    dimmed: Boolean,
    fourColorDeck: Boolean,
    outerGlow: Boolean = false,
) {
    val rect = RectF(left, top, left + cardW, top + cardH)
    val radius = (cardW * 0.11f).coerceAtLeast(5f)

    // Drop shadow
    val shadowOffset = if (cardW < 40f) 2f else 6f
    val shadowRect = RectF(left + 1.5f, top + shadowOffset, left + cardW + 1.5f, top + cardH + shadowOffset)
    canvas.drawRoundRect(
        shadowRect,
        radius,
        radius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x70000000 },
    )

    if (outerGlow) {
        val glowRect = RectF(left - 3f, top - 3f, left + cardW + 3f, top + cardH + 3f)
        canvas.drawRoundRect(
            glowRect,
            radius + 2.5f,
            radius + 2.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xF0F5D37A.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
            },
        )
    }

    // Warm ivory linen stock gradient
    val stockColors = if (dimmed) {
        intArrayOf(0xFFD5D9D7.toInt(), 0xFFC1C7C4.toInt())
    } else {
        intArrayOf(0xFFFFFFFF.toInt(), 0xFFFAF8F2.toInt(), 0xFFEDEAE0.toInt())
    }
    canvas.drawRoundRect(
        rect,
        radius,
        radius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left,
                top,
                left + cardW * 0.4f,
                top + cardH,
                stockColors,
                null,
                Shader.TileMode.CLAMP,
            )
        },
    )

    // Tactile inner bevel highlight
    if (!dimmed && cardW >= 40f) {
        val bevelRect = RectF(left + 1.5f, top + 1.5f, left + cardW - 1.5f, top + cardH - 1.5f)
        canvas.drawRoundRect(
            bevelRect,
            (radius - 1f).coerceAtLeast(3f),
            (radius - 1f).coerceAtLeast(3f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xA8FFFFFF.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1f
            },
        )
    }

    // Outer edge or gold highlight border
    canvas.drawRoundRect(
        rect,
        radius,
        radius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (highlighted) 0xFFD9B25F.toInt() else 0x28000000
            style = Paint.Style.STROKE
            strokeWidth = if (highlighted) 2.5f else 1.2f
        },
    )

    val fg = if (fourColorDeck) {
        when (card.suitIndex) {
            0 -> 0xFF16803C.toInt() // Clubs emerald
            1 -> 0xFF1D4ED8.toInt() // Diamonds royal blue
            2 -> 0xFFC81E1E.toInt() // Hearts crimson
            else -> 0xFF14171A.toInt() // Spades obsidian
        }
    } else {
        if (card.isRed) 0xFFC81E1E.toInt() else 0xFF14171A.toInt()
    }

    if (cardW < 40f) {
        // Crisp mini runner-up card with vector suit icon
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = cardW * 0.40f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            if (card.rankIndex == 8) textScaleX = 0.82f
        }
        drawCenteredBaselineText(canvas, card.rankText, left + cardW / 2f, top + cardH * 0.30f, rankPaint)
        drawVectorSuit(canvas, card.suitIndex, left + cardW / 2f, top + cardH * 0.69f, cardW * 0.44f, fg)
        return
    }

    // Dual corner indices (top-left + 180-degree rotated bottom-right)
    drawCornerIndex(canvas, card, left, top, cardW, cardH, fg)
    canvas.save()
    canvas.rotate(180f, left + cardW / 2f, top + cardH / 2f)
    drawCornerIndex(canvas, card, left, top, cardW, cardH, fg)
    canvas.restore()

    // Authentic center face artwork
    when (card.rankIndex) {
        12 -> drawAceCenter(canvas, card.suitIndex, left, top, cardW, cardH, fg)
        9, 10, 11 -> drawCourtCardFace(canvas, card.rankIndex, card.suitIndex, left, top, cardW, cardH, fg, dimmed)
        else -> drawPipLayout(canvas, card.rankIndex, card.suitIndex, left, top, cardW, cardH, fg)
    }
}

private fun drawCornerIndex(
    canvas: Canvas,
    card: PokerCard,
    left: Float,
    top: Float,
    cardW: Float,
    cardH: Float,
    color: Int,
) {
    val cx = left + cardW * 0.135f
    val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = cardW * 0.205f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        if (card.rankIndex == 8) textScaleX = 0.82f
    }
    drawCenteredBaselineText(canvas, card.rankText, cx, top + cardH * 0.135f, rankPaint)
    drawVectorSuit(canvas, card.suitIndex, cx, top + cardH * 0.255f, cardW * 0.135f, color)
}

private fun drawAceCenter(
    canvas: Canvas,
    suitIndex: Int,
    left: Float,
    top: Float,
    cardW: Float,
    cardH: Float,
    color: Int,
) {
    val cx = left + cardW * 0.50f
    val cy = top + cardH * 0.50f
    val size = cardW * 0.48f
    drawVectorSuit(canvas, suitIndex, cx, cy, size, color)
    // Iconic gold filigree accent on the Ace of Spades
    if (suitIndex == 3) {
        val dR = size * 0.16f
        val dPath = Path().apply {
            moveTo(cx, cy - dR * 1.15f)
            lineTo(cx + dR * 0.90f, cy - dR * 0.05f)
            lineTo(cx, cy + dR * 1.05f)
            lineTo(cx - dR * 0.90f, cy - dR * 0.05f)
            close()
        }
        canvas.drawPath(
            dPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = 0xFFD4A43A.toInt()
                style = Paint.Style.STROKE
                strokeWidth = (cardW * 0.022f).coerceAtLeast(1.4f)
            },
        )
        canvas.drawCircle(
            cx,
            cy - dR * 0.05f,
            dR * 0.28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFFD4A43A.toInt() },
        )
    }
}

private fun drawPipLayout(
    canvas: Canvas,
    rankIndex: Int,
    suitIndex: Int,
    left: Float,
    top: Float,
    cardW: Float,
    cardH: Float,
    color: Int,
) {
    val specs = storyCardPipSpecs(rankIndex)
    val pipSize = when {
        rankIndex <= 4 -> cardW * 0.205f // 2..6
        rankIndex <= 6 -> cardW * 0.185f // 7..8
        else -> cardW * 0.160f           // 9..10
    }
    specs.forEach { spec ->
        drawVectorSuit(
            canvas = canvas,
            suitIndex = suitIndex,
            cx = left + cardW * spec.x,
            cy = top + cardH * spec.y,
            size = pipSize,
            color = color,
            inverted = spec.inverted,
        )
    }
}

private fun drawCourtCardFace(
    canvas: Canvas,
    rankIndex: Int,
    suitIndex: Int,
    left: Float,
    top: Float,
    cardW: Float,
    cardH: Float,
    suitColor: Int,
    dimmed: Boolean,
) {
    val panel = RectF(
        left + cardW * 0.215f,
        top + cardH * 0.125f,
        left + cardW * 0.785f,
        top + cardH * 0.875f,
    )
    val panelW = panel.width()
    val panelH = panel.height()
    val cx = panel.centerX()
    val cy = panel.centerY()

    // Warm royal cream background + subtle diagonal band
    canvas.drawRoundRect(
        panel,
        3f,
        3f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dimmed) 0xFFC7CCC9.toInt() else 0xFFF6EFE0.toInt()
        },
    )
    canvas.save()
    val clipPath = Path().apply { addRoundRect(panel, 3f, 3f, Path.Direction.CW) }
    canvas.clipPath(clipPath)
    val bandTint = (0x12 shl 24) or (suitColor and 0x00FFFFFF)
    val bandPath = Path().apply {
        moveTo(panel.left, panel.top + panelH * 0.72f)
        lineTo(panel.right, panel.top + panelH * 0.18f)
        lineTo(panel.right, panel.top + panelH * 0.44f)
        lineTo(panel.left, panel.top + panelH * 0.96f)
        close()
    }
    canvas.drawPath(bandPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bandTint })
    // Top & bottom royal gold banner bars
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x38D4A43A }
    canvas.drawRect(panel.left, panel.top, panel.right, panel.top + panelH * 0.085f, barPaint)
    canvas.drawRect(panel.left, panel.bottom - panelH * 0.085f, panel.right, panel.bottom, barPaint)
    canvas.restore()

    // Double court frame (suit hairline + inset gold hairline)
    canvas.drawRoundRect(
        panel,
        3f,
        3f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (0x73 shl 24) or (suitColor and 0x00FFFFFF)
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
        },
    )
    val innerPanel = RectF(panel.left + 2.5f, panel.top + 2.5f, panel.right - 2.5f, panel.bottom - 2.5f)
    canvas.drawRoundRect(
        innerPanel,
        2f,
        2f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xA6C99D38.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        },
    )

    // Opposing inner corner mini suits
    val miniSuit = cardW * 0.11f
    drawVectorSuit(canvas, suitIndex, panel.right - miniSuit * 0.72f, panel.top + panelH * 0.165f, miniSuit, suitColor, false)
    drawVectorSuit(canvas, suitIndex, panel.left + miniSuit * 0.72f, panel.bottom - panelH * 0.165f, miniSuit, suitColor, true)

    val goldFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9A73E.toInt() }
    val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8B6214.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1.0f
    }
    val crimsonJewel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC81E1E.toInt() }
    val pearlFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFAF8F2.toInt() }

    when (rankIndex) {
        11 -> {
            // King: 3-peak gold crown + center suit + small mirrored diamond ornament below
            val cw = panelW * 0.62f
            val ch = panelH * 0.21f
            val cL = cx - cw / 2f
            val cT = panel.top + panelH * 0.19f
            val crown = Path().apply {
                moveTo(cL, cT + ch)
                lineTo(cL + cw * 0.04f, cT + ch * 0.22f)
                lineTo(cL + cw * 0.28f, cT + ch * 0.62f)
                lineTo(cx, cT)
                lineTo(cL + cw * 0.72f, cT + ch * 0.62f)
                lineTo(cL + cw * 0.96f, cT + ch * 0.22f)
                lineTo(cL + cw, cT + ch)
                close()
            }
            canvas.drawPath(crown, goldFill)
            canvas.drawPath(crown, goldStroke)
            canvas.drawCircle(cx, cT + ch * 0.74f, cw * 0.075f, crimsonJewel)
            canvas.drawCircle(cL + cw * 0.26f, cT + ch * 0.78f, cw * 0.055f, goldStroke)
            canvas.drawCircle(cL + cw * 0.74f, cT + ch * 0.78f, cw * 0.055f, goldStroke)
            drawVectorSuit(canvas, suitIndex, cx, cy + panelH * 0.07f, cardW * 0.30f, suitColor)
            val dY = panel.bottom - panelH * 0.18f
            val dPath = Path().apply {
                moveTo(cx, dY - 6f)
                lineTo(cx + 8f, dY)
                lineTo(cx, dY + 6f)
                lineTo(cx - 8f, dY)
                close()
            }
            canvas.drawPath(dPath, goldFill)
            canvas.drawPath(dPath, goldStroke)
        }
        10 -> {
            // Queen: 5-peak coronet tiara with pearls + gold-ringed suit + diamond ornament
            val tw = panelW * 0.64f
            val th = panelH * 0.19f
            val tL = cx - tw / 2f
            val tT = panel.top + panelH * 0.21f
            val coronet = Path().apply {
                moveTo(tL + tw * 0.04f, tT + th)
                lineTo(tL, tT + th * 0.36f)
                lineTo(tL + tw * 0.20f, tT + th * 0.66f)
                lineTo(tL + tw * 0.26f, tT + th * 0.18f)
                lineTo(tL + tw * 0.40f, tT + th * 0.56f)
                lineTo(cx, tT + th * 0.06f)
                lineTo(tL + tw * 0.60f, tT + th * 0.56f)
                lineTo(tL + tw * 0.74f, tT + th * 0.18f)
                lineTo(tL + tw * 0.80f, tT + th * 0.66f)
                lineTo(tL + tw, tT + th * 0.36f)
                lineTo(tL + tw * 0.96f, tT + th)
                close()
            }
            canvas.drawPath(coronet, goldFill)
            canvas.drawPath(coronet, goldStroke)
            val pr = (cardW * 0.022f).coerceAtLeast(1.5f)
            listOf(
                tL to (tT + th * 0.34f),
                (tL + tw * 0.26f) to (tT + th * 0.16f),
                cx to (tT + th * 0.04f),
                (tL + tw * 0.74f) to (tT + th * 0.16f),
                (tL + tw) to (tT + th * 0.34f),
            ).forEach { (px, py) ->
                canvas.drawCircle(px, py, pr, pearlFill)
                canvas.drawCircle(px, py, pr, goldStroke)
            }
            canvas.drawCircle(cx, cy + panelH * 0.06f, cardW * 0.20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xAA8B6214.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            })
            drawVectorSuit(canvas, suitIndex, cx, cy + panelH * 0.06f, cardW * 0.28f, suitColor)
            val dY = panel.bottom - panelH * 0.17f
            val dPath = Path().apply {
                moveTo(cx, dY - 5f)
                lineTo(cx + 10f, dY)
                lineTo(cx, dY + 5f)
                lineTo(cx - 10f, dY)
                close()
            }
            canvas.drawPath(dPath, goldFill)
            canvas.drawPath(dPath, goldStroke)
        }
        else -> {
            // Jack: heraldic shield crest framing center suit
            val sw = panelW * 0.68f
            val sh = panelH * 0.50f
            val sL = cx - sw / 2f
            val sT = cy - sh / 2f
            val shield = Path().apply {
                moveTo(sL, sT)
                lineTo(sL + sw, sT)
                lineTo(sL + sw, sT + sh * 0.55f)
                quadTo(sL + sw, sT + sh * 0.85f, cx, sT + sh)
                quadTo(sL, sT + sh * 0.85f, sL, sT + sh * 0.55f)
                close()
            }
            canvas.drawPath(shield, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33D9A73E })
            canvas.drawPath(
                shield,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFD9A73E.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f
                },
            )
            // Subtle chevron stripe
            val chevron = Path().apply {
                moveTo(sL + 3f, sT + sh * 0.16f)
                lineTo(cx, sT + sh * 0.30f)
                lineTo(sL + sw - 3f, sT + sh * 0.16f)
            }
            canvas.drawPath(
                chevron,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = (0x88 shl 24) or (suitColor and 0x00FFFFFF)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.8f
                },
            )
            drawVectorSuit(canvas, suitIndex, cx, cy + sh * 0.04f, cardW * 0.28f, suitColor)
        }
    }
}

/** Draws crisp vector suit shapes (`0=Clubs, 1=Diamonds, 2=Hearts, 3=Spades`) matching `PlayingCardView.kt`. */
private fun drawVectorSuit(
    canvas: Canvas,
    suitIndex: Int,
    cx: Float,
    cy: Float,
    size: Float,
    color: Int,
    inverted: Boolean = false,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    canvas.save()
    if (inverted) {
        canvas.rotate(180f, cx, cy)
    }
    canvas.translate(cx - size / 2f, cy - size / 2f)
    val w = size
    val h = size
    when (suitIndex) {
        0 -> { // Clubs ♣
            val r = w * 0.22f
            canvas.drawCircle(w * 0.50f, h * 0.29f, r, paint)
            canvas.drawCircle(w * 0.27f, h * 0.56f, r, paint)
            canvas.drawCircle(w * 0.73f, h * 0.56f, r, paint)
            canvas.drawCircle(w * 0.50f, h * 0.50f, w * 0.14f, paint)
            val stem = Path().apply {
                moveTo(w * 0.44f, h * 0.58f)
                lineTo(w * 0.56f, h * 0.58f)
                lineTo(w * 0.65f, h * 0.94f)
                lineTo(w * 0.35f, h * 0.94f)
                close()
            }
            canvas.drawPath(stem, paint)
        }
        1 -> { // Diamonds ♦
            val diamond = Path().apply {
                moveTo(w * 0.50f, h * 0.05f)
                lineTo(w * 0.88f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.95f)
                lineTo(w * 0.12f, h * 0.50f)
                close()
            }
            canvas.drawPath(diamond, paint)
        }
        2 -> { // Hearts ♥
            val heart = Path().apply {
                moveTo(w * 0.50f, h * 0.92f)
                cubicTo(w * 0.16f, h * 0.68f, w * 0.04f, h * 0.46f, w * 0.06f, h * 0.30f)
                cubicTo(w * 0.08f, h * 0.11f, w * 0.28f, h * 0.05f, w * 0.42f, h * 0.16f)
                cubicTo(w * 0.46f, h * 0.20f, w * 0.49f, h * 0.25f, w * 0.50f, h * 0.29f)
                cubicTo(w * 0.51f, h * 0.25f, w * 0.54f, h * 0.20f, w * 0.58f, h * 0.16f)
                cubicTo(w * 0.72f, h * 0.05f, w * 0.92f, h * 0.11f, w * 0.94f, h * 0.30f)
                cubicTo(w * 0.96f, h * 0.46f, w * 0.84f, h * 0.68f, w * 0.50f, h * 0.92f)
                close()
            }
            canvas.drawPath(heart, paint)
        }
        else -> { // Spades ♠
            val spade = Path().apply {
                moveTo(w * 0.50f, h * 0.06f)
                cubicTo(w * 0.84f, h * 0.30f, w * 0.95f, h * 0.48f, w * 0.92f, h * 0.64f)
                cubicTo(w * 0.89f, h * 0.79f, w * 0.70f, h * 0.83f, w * 0.56f, h * 0.71f)
                lineTo(w * 0.53f, h * 0.68f)
                lineTo(w * 0.65f, h * 0.94f)
                lineTo(w * 0.35f, h * 0.94f)
                lineTo(w * 0.47f, h * 0.68f)
                lineTo(w * 0.44f, h * 0.71f)
                cubicTo(w * 0.30f, h * 0.83f, w * 0.11f, h * 0.79f, w * 0.08f, h * 0.64f)
                cubicTo(w * 0.05f, h * 0.48f, w * 0.16f, h * 0.30f, w * 0.50f, h * 0.06f)
                close()
            }
            canvas.drawPath(spade, paint)
        }
    }
    canvas.restore()
}

package com.example.clubpoker.ui.history

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.clubpoker.data.HandReplayView
import com.example.clubpoker.proto.PokerCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale

private const val STORY_WIDTH = 540
private const val STORY_HEIGHT = 960

/**
 * Renders a crisp 540x960 (9:16) "Hand of the Night" PNG poster on [Dispatchers.IO],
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
        val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val file = File(dir, "hand_${replay.handId}_story.png")
        FileOutputStream(file).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                error("Could not encode PNG story card")
            }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } finally {
        bitmap.recycle()
    }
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
    val nf = NumberFormat.getIntegerInstance(Locale.US)
    val width = STORY_WIDTH
    val height = STORY_HEIGHT
    val w = width.toFloat()
    val h = height.toFloat()
    val cx = w / 2f

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // 1. Dark casino-felt gradient (#0E3D2E -> #071310) with subtle overhead glow
    val bgLinear = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            0xFF0E3D2E.toInt(),
            0xFF071310.toInt(),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, w, h, bgLinear)

    val bgRadial = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            cx,
            h * 0.38f,
            w * 0.72f,
            0x441B6F50,
            0x00071310,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, w, h, bgRadial)

    // Subtle gold border frame (#D9B25F)
    val outerFrame = RectF(18f, 18f, w - 18f, h - 18f)
    canvas.drawRoundRect(
        outerFrame,
        24f,
        24f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCD9B25F.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        },
    )
    val innerFrame = RectF(26f, 26f, w - 26f, h - 26f)
    canvas.drawRoundRect(
        innerFrame,
        18f,
        18f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x44D9B25F
            style = Paint.Style.STROKE
            strokeWidth = 1f
        },
    )

    val gold = 0xFFD9B25F.toInt()
    val textPrimary = 0xFFF3F6F4.toInt()
    val textMuted = 0xFF9FB6AC.toInt()
    val emerald = 0xFF34D399.toInt()

    // 2. Header
    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = 24f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("ACE KICKER", cx, 84f, brandPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textPrimary
        textSize = 28f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.08f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("HAND OF THE NIGHT", cx, 122f, titlePaint)

    val displayHandNum = if (handNumber > 0L) handNumber else replay.handId
    val variantText = replay.variant.uppercase(Locale.US).ifBlank { "NLH" }
    val blindsText = if (replay.smallBlind > 0L && replay.bigBlind > 0L) {
        "${replay.smallBlind}/${replay.bigBlind}"
    } else {
        ""
    }
    val metaParts = buildList {
        add(variantText)
        if (blindsText.isNotEmpty()) add(blindsText)
        if (displayHandNum > 0L) add("Hand #$displayHandNum")
    }
    val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textMuted
        textSize = 16f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(metaParts.joinToString(" • "), cx, 152f, metaPaint)

    // Thin gold header divider
    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x55D9B25F
        strokeWidth = 1.5f
    }
    canvas.drawLine(76f, 174f, w - 76f, 174f, dividerPaint)

    // Resolve winner & featured hole cards
    val winnerNames = when {
        replay.winnerNames.isNotEmpty() -> replay.winnerNames
        else -> {
            val top = replay.participants.maxByOrNull { it.netDelta }
            if (top != null && top.netDelta > 0L) listOf(top.displayName) else emptyList()
        }
    }
    val winnerLabel = when {
        winnerNames.size > 1 -> "Split: ${winnerNames.joinToString(" & ")}"
        winnerNames.size == 1 -> winnerNames.first()
        else -> "Showdown Winner"
    }
    val run1WinnerNames = replay.boardAWinnerNames.ifEmpty { winnerNames }
    val featuredPlayer = replay.participants.firstOrNull { p ->
        run1WinnerNames.any { it.equals(p.displayName, ignoreCase = true) } &&
            p.holeCards.any { it != null }
    } ?: replay.participants.firstOrNull { p ->
        heroUserId > 0L && p.userId == heroUserId && p.holeCards.any { it != null }
    } ?: replay.participants.firstOrNull { p ->
        p.holeCards.any { it != null }
    }
    val featuredHoleCards = featuredPlayer?.holeCards?.filterNotNull()?.filter { it in 0..51 }.orEmpty()
    val winningCardsA = replay.winningCards.toSet()
    val winningCardsB = replay.winningCardsB.toSet()
    val hasBoardB = !replay.boardB.isNullOrEmpty()

    // 3. Pot & Winner Spotlight
    val potLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textMuted
        textSize = 13f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("TOTAL POT", cx, 214f, potLabelPaint)

    val potValueText = buildString {
        append("${nf.format(replay.totalPot)} Play Chips")
        if (replay.bigBlind > 0L) {
            val bb = replay.totalPot.toDouble() / replay.bigBlind.toDouble()
            val bbFmt = String.format(Locale.US, "%.1f", bb).removeSuffix(".0")
            append(" ($bbFmt BB)")
        }
    }
    val potPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = 26f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val ellipsizedPot = TextUtils.ellipsize(potValueText, potPaint, w - 88f, TextUtils.TruncateAt.END).toString()
    canvas.drawText(ellipsizedPot, cx, 250f, potPaint)

    // 4. Board Cards
    val sectionLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textMuted
        textSize = 13f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    var cursorY = 304f
    val boardA = replay.boardA.filter { it in 0..51 }
    if (boardA.isNotEmpty()) {
        canvas.drawText(if (hasBoardB) "BOARD A" else "BOARD", cx, cursorY, sectionLabelPaint)
        cursorY += 16f
        val cardW = 68f
        val cardH = 98f
        val gap = 10f
        drawCardRow(
            canvas = canvas,
            cards = boardA,
            highlightSet = winningCardsA,
            centerX = cx,
            topY = cursorY,
            cardW = cardW,
            cardH = cardH,
            gap = gap,
            fourColorDeck = fourColorDeck,
        )
        cursorY += cardH + 30f
    }

    if (hasBoardB) {
        val boardB = replay.boardB.orEmpty().filter { it in 0..51 }
        if (boardB.isNotEmpty()) {
            canvas.drawText("BOARD B", cx, cursorY, sectionLabelPaint)
            cursorY += 16f
            val cardW = 64f
            val cardH = 92f
            val gap = 10f
            drawCardRow(
                canvas = canvas,
                cards = boardB,
                highlightSet = winningCardsB,
                centerX = cx,
                topY = cursorY,
                cardW = cardW,
                cardH = cardH,
                gap = gap,
                fourColorDeck = fourColorDeck,
            )
            cursorY += cardH + 30f
        }
    }

    // 5. Featured Hero / Winner Hole Cards
    if (featuredHoleCards.isNotEmpty()) {
        val holeLabel = (featuredPlayer?.displayName?.uppercase(Locale.US)?.take(22) ?: "WINNING HAND") + " • HOLE CARDS"
        canvas.drawText(holeLabel, cx, cursorY.coerceAtLeast(492f), sectionLabelPaint)
        val holeTop = cursorY.coerceAtLeast(492f) + 18f
        val isPlo = featuredHoleCards.size >= 4
        val cardW = if (isPlo) 72f else 84f
        val cardH = if (isPlo) 104f else 120f
        val gap = if (isPlo) 12f else 16f
        drawCardRow(
            canvas = canvas,
            cards = featuredHoleCards,
            highlightSet = winningCardsA + winningCardsB,
            centerX = cx,
            topY = holeTop,
            cardW = cardW,
            cardH = cardH,
            gap = gap,
            fourColorDeck = fourColorDeck,
        )
        cursorY = holeTop + cardH + 38f
    } else {
        cursorY = cursorY.coerceAtLeast(520f) + 20f
    }

    // 6. Winner Badge & Winning Hand Description
    val badgeTop = cursorY.coerceIn(590f, 690f)
    val badgeRect = RectF(56f, badgeTop, w - 56f, badgeTop + 124f)
    canvas.drawRoundRect(
        badgeRect,
        18f,
        18f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x9905100D.toInt() },
    )
    canvas.drawRoundRect(
        badgeRect,
        18f,
        18f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x88D9B25F.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        },
    )

    val winnerCaptionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textMuted
        textSize = 12f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(if (winnerNames.size > 1) "WINNERS" else "WINNER", cx, badgeTop + 30f, winnerCaptionPaint)

    val winnerNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textPrimary
        textSize = 24f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val ellipsizedWinner = TextUtils.ellipsize(winnerLabel, winnerNamePaint, badgeRect.width() - 36f, TextUtils.TruncateAt.END).toString()
    canvas.drawText(ellipsizedWinner, cx, badgeTop + 64f, winnerNamePaint)

    val handDescRaw = buildString {
        append(replay.winningHand.ifBlank { "Showdown" })
        if (!replay.winningHandB.isNullOrBlank()) {
            append(" / ")
            append(replay.winningHandB)
        }
    }
    val handDescPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emerald
        textSize = 19f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val ellipsizedHand = TextUtils.ellipsize(handDescRaw, handDescPaint, badgeRect.width() - 36f, TextUtils.TruncateAt.END).toString()
    canvas.drawText(ellipsizedHand, cx, badgeTop + 98f, handDescPaint)

    // 7. Strictly compliant footer
    canvas.drawLine(56f, h - 90f, w - 56f, h - 90f, dividerPaint)
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textMuted
        textSize = 13f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText(
        "Verified Fair Deal • Play Chips (No Cash Value) • acekicker.app",
        cx,
        h - 56f,
        footerPaint,
    )

    return bitmap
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
) {
    if (cards.isEmpty()) return
    val totalW = cards.size * cardW + (cards.size - 1) * gap
    var x = centerX - totalW / 2f
    cards.forEach { raw ->
        drawPlayingCard(
            canvas = canvas,
            card = PokerCard(raw),
            left = x,
            top = topY,
            cardW = cardW,
            cardH = cardH,
            highlighted = highlightSet.isNotEmpty() && raw in highlightSet,
            dimmed = highlightSet.isNotEmpty() && raw !in highlightSet,
            fourColorDeck = fourColorDeck,
        )
        x += cardW + gap
    }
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
) {
    val rect = RectF(left, top, left + cardW, top + cardH)
    val radius = (cardW * 0.14f).coerceAtLeast(8f)

    // Drop shadow
    val shadowRect = RectF(left, top + 4f, left + cardW, top + cardH + 4f)
    canvas.drawRoundRect(
        shadowRect,
        radius,
        radius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 },
    )

    // Card face
    val faceColor = if (dimmed) 0xFFD9DDDC.toInt() else 0xFFFFFFFF.toInt()
    canvas.drawRoundRect(
        rect,
        radius,
        radius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = faceColor },
    )

    // Gold highlight or subtle edge border
    canvas.drawRoundRect(
        rect,
        radius,
        radius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (highlighted) 0xFFD9B25F.toInt() else 0x33000000
            style = Paint.Style.STROKE
            strokeWidth = if (highlighted) 3.5f else 1.2f
        },
    )

    val fg = if (fourColorDeck) {
        when (card.suitIndex) {
            0 -> 0xFF1B7A43.toInt() // Clubs green
            1 -> 0xFF1565C0.toInt() // Diamonds blue
            2 -> 0xFFC62828.toInt() // Hearts red
            else -> 0xFF1A1C1E.toInt() // Spades dark
        }
    } else {
        if (card.isRed) 0xFFC62828.toInt() else 0xFF1A1C1E.toInt()
    }

    val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fg
        textSize = cardW * 0.33f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }
    canvas.drawText(card.rankText, left + cardW * 0.13f, top + cardH * 0.32f, rankPaint)

    val suitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fg
        textSize = cardW * 0.50f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    val suitMetrics = suitPaint.fontMetrics
    val suitCenterY = top + cardH * 0.68f - (suitMetrics.ascent + suitMetrics.descent) / 2f
    canvas.drawText(card.suitSymbol, left + cardW / 2f, suitCenterY, suitPaint)
}

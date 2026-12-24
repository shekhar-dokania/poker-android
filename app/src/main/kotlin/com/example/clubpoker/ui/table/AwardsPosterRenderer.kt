package com.example.clubpoker.ui.table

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
import com.example.clubpoker.data.TableAwardItem
import com.example.clubpoker.data.TableAwardsResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val AWARDS_POSTER_WIDTH = 540
private const val AWARDS_POSTER_HEIGHT = 960

/**
 * Renders a crisp 540x960 (9:16) dark-felt "Awards Night" PNG poster on [Dispatchers.IO],
 * saves it to `cacheDir/shared_exports/table_<id>_awards.png`, and returns its [FileProvider] URI.
 */
internal suspend fun renderAwardsPosterUri(
    context: Context,
    awardsResponse: TableAwardsResponse,
): Uri = withContext(Dispatchers.IO) {
    val bitmap = renderAwardsPosterBitmap(awardsResponse)
    try {
        val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val safeId = if (awardsResponse.tableId > 0L) awardsResponse.tableId.toString() else "session"
        val file = File(dir, "table_${safeId}_awards.png")
        FileOutputStream(file).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                error("Could not encode PNG awards poster")
            }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } finally {
        bitmap.recycle()
    }
}

/**
 * Launches Android's share sheet with the rendered 9:16 Awards Night PNG poster.
 */
internal fun shareAwardsPosterIntent(context: Context, uri: Uri, tableName: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_SUBJECT, "Ace Kicker • $tableName Awards Night")
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newUri(context.contentResolver, "Ace Kicker Awards Poster", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(sendIntent, "Share Awards Night"))
    } catch (_: ActivityNotFoundException) {
        throw IllegalStateException("No app available to share image.")
    }
}

internal fun renderAwardsPosterBitmap(awardsResponse: TableAwardsResponse): Bitmap {
    val width = AWARDS_POSTER_WIDTH
    val height = AWARDS_POSTER_HEIGHT
    val w = width.toFloat()
    val h = height.toFloat()
    val cx = w / 2f

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Dark casino-felt gradient (#0E3D2E -> #071310)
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
            h * 0.30f,
            w * 0.78f,
            0x441B6F50,
            0x00071310,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, w, h, bgRadial)

    // Gold border frame
    val gold = 0xFFD9B25F.toInt()
    val textPrimary = 0xFFF3F6F4.toInt()
    val textMuted = 0xFF9FB6AC.toInt()
    val emerald = 0xFF34D399.toInt()

    canvas.drawRoundRect(
        RectF(18f, 18f, w - 18f, h - 18f),
        24f,
        24f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCD9B25F.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        },
    )
    canvas.drawRoundRect(
        RectF(26f, 26f, w - 26f, h - 26f),
        18f,
        18f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x44D9B25F
            style = Paint.Style.STROKE
            strokeWidth = 1f
        },
    )

    // Header
    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = 22f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("ACE KICKER", cx, 82f, brandPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textPrimary
        textSize = 32f
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.08f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("AWARDS NIGHT", cx, 124f, titlePaint)

    val tablePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = 18f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val tableText = TextUtils.ellipsize(
        awardsResponse.tableName,
        tablePaint,
        w - 88f,
        TextUtils.TruncateAt.END,
    ).toString()
    canvas.drawText(tableText, cx, 158f, tablePaint)

    if (awardsResponse.totalHands > 0) {
        val handsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 14f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val handWord = if (awardsResponse.totalHands == 1) "hand" else "hands"
        canvas.drawText("${awardsResponse.totalHands} $handWord played", cx, 184f, handsPaint)
    }

    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x55D9B25F
        strokeWidth = 1.5f
    }
    canvas.drawLine(64f, 204f, w - 64f, 204f, dividerPaint)

    // Award cards (up to 6)
    val visibleAwards = awardsResponse.awards.take(6)
    val cardLeft = 44f
    val cardRight = w - 44f
    val contentTop = 228f
    val contentBottom = h - 104f
    val availH = contentBottom - contentTop
    val count = visibleAwards.size.coerceAtLeast(1)
    val gap = 14f
    val cardH = ((availH - gap * (count - 1)) / count).coerceIn(82f, 122f)
    val totalBlockH = count * cardH + (count - 1) * gap
    var y = contentTop + ((availH - totalBlockH) / 2f).coerceAtLeast(0f)

    visibleAwards.forEachIndexed { idx, award ->
        drawAwardCard(
            canvas = canvas,
            award = award,
            emoji = awardEmojiForKey(award.key, idx),
            rect = RectF(cardLeft, y, cardRight, y + cardH),
            gold = gold,
            textPrimary = textPrimary,
            textMuted = textMuted,
            emerald = emerald,
        )
        y += cardH + gap
    }

    // Strictly compliant footer
    canvas.drawLine(56f, h - 86f, w - 56f, h - 86f, dividerPaint)
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textMuted
        textSize = 13f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText(
        "Play Chips (No Cash Value) • acekicker.app",
        cx,
        h - 52f,
        footerPaint,
    )

    return bitmap
}

internal fun awardEmojiForKey(key: String, index: Int = 0): String = when (key.lowercase()) {
    "table_boss", "big_winner", "biggest_winner" -> "👑"
    "action_hero", "most_hands", "iron_man" -> "🔥"
    "comeback_kid", "roller_coaster" -> "🎢"
    "ice_cold", "cooler", "toughest_night" -> "🧊"
    "chip_leader", "mvp" -> "🏆"
    "tight_rock", "nit" -> "🛡️"
    else -> when (index % 4) {
        0 -> "🏆"
        1 -> "👑"
        2 -> "🔥"
        else -> "⭐"
    }
}

private fun drawAwardCard(
    canvas: Canvas,
    award: TableAwardItem,
    emoji: String,
    rect: RectF,
    gold: Int,
    textPrimary: Int,
    textMuted: Int,
    emerald: Int,
) {
    canvas.drawRoundRect(
        rect,
        16f,
        16f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA05100D.toInt() },
    )
    canvas.drawRoundRect(
        rect,
        16f,
        16f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x77D9B25F
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        },
    )

    val centerY = rect.centerY()

    // Emoji badge circle
    val badgeR = 24f
    val badgeCx = rect.left + 38f
    canvas.drawCircle(
        badgeCx,
        centerY,
        badgeR,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22D9B25F },
    )
    val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 24f
        textAlign = Paint.Align.CENTER
    }
    val em = emojiPaint.fontMetrics
    canvas.drawText(emoji, badgeCx, centerY - (em.ascent + em.descent) / 2f, emojiPaint)

    val textLeft = rect.left + 76f
    val textMaxW = (rect.right - textLeft - 20f).coerceAtLeast(80f)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gold
        textSize = 15f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val titleText = TextUtils.ellipsize(
        award.title.uppercase(),
        titlePaint,
        textMaxW,
        TextUtils.TruncateAt.END,
    ).toString()

    val winnerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textPrimary
        textSize = 21f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val winnerText = TextUtils.ellipsize(
        award.winnerName,
        winnerPaint,
        textMaxW,
        TextUtils.TruncateAt.END,
    ).toString()

    val detailRaw = buildString {
        if (award.statLabel.isNotBlank()) append(award.statLabel)
        if (award.statLabel.isNotBlank() && award.subtitle.isNotBlank()) append(" • ")
        if (award.subtitle.isNotBlank()) append(award.subtitle)
    }
    val detailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (award.statLabel.startsWith("+")) emerald else textMuted
        textSize = 13f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    val detailText = TextUtils.ellipsize(
        detailRaw,
        detailPaint,
        textMaxW,
        TextUtils.TruncateAt.END,
    ).toString()

    canvas.drawText(titleText, textLeft, rect.top + rect.height() * 0.30f, titlePaint)
    canvas.drawText(winnerText, textLeft, rect.top + rect.height() * 0.59f, winnerPaint)
    if (detailText.isNotBlank()) {
        canvas.drawText(detailText, textLeft, rect.top + rect.height() * 0.82f, detailPaint)
    }
}

package com.denser.june.presentation.screens.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import java.io.File

/**
 * Map markers made of a place's photos, laid out like the photos on entry cards:
 * one fills the frame, two sit side by side, three are one large on the left and
 * two stacked on the right. The place's name sits in a pill under the photos.
 */
object PlacePhotoMarker {

    /** Newest photos and videos first, from all of the place's entries. */
    fun photosOf(place: MapPlace, limit: Int = 3): List<String> = photosOf(place.journals, limit)

    fun photosOf(journals: List<com.denser.june.core.domain.model.Journal>, limit: Int = 3): List<String> =
        journals.sortedByDescending { it.dateTime }.asSequence()
            .flatMap { it.images.reversed().asSequence() }
            .filter { File(it).exists() }
            .distinct()
            .take(limit)
            .toList()

    suspend fun create(
        context: Context,
        imageLoader: ImageLoader,
        photos: List<String>,
        label: String,
        primaryColor: Int,
        onPrimaryColor: Int,
    ): Bitmap? {
        val density = context.resources.displayMetrics.density
        val width = (112 * density).toInt()
        val height = (72 * density).toInt()
        val gap = 2 * density
        val border = 3 * density
        val radius = 14 * density

        // Tile sizes, in the entry-card layout.
        val inner = RectF(border, border, width - border, height - border)
        val tiles: List<RectF> = when (photos.size) {
            0 -> return null
            1 -> listOf(inner)
            2 -> {
                val mid = inner.centerX()
                listOf(
                    RectF(inner.left, inner.top, mid - gap / 2, inner.bottom),
                    RectF(mid + gap / 2, inner.top, inner.right, inner.bottom)
                )
            }
            else -> {
                val split = inner.left + inner.width() * 0.66f
                val midY = inner.centerY()
                listOf(
                    RectF(inner.left, inner.top, split - gap / 2, inner.bottom),
                    RectF(split + gap / 2, inner.top, inner.right, midY - gap / 2),
                    RectF(split + gap / 2, midY + gap / 2, inner.right, inner.bottom)
                )
            }
        }
        val bitmaps = photos.zip(tiles).map { (path, tile) ->
            load(context, imageLoader, path, tile.width().toInt(), tile.height().toInt())
        }
        if (bitmaps.all { it == null }) return null

        // Name pill under the photos.
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f * density
            color = onPrimaryColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val maxText = (width + 40 * density)
        val shown = ellipsize(label, textPaint, maxText - 20 * density)
        val textBounds = Rect().also { textPaint.getTextBounds(shown, 0, shown.length, it) }
        val pillW = textBounds.width() + 20 * density
        val pillH = textBounds.height() + 10 * density
        val overlap = 8 * density
        val arrowH = 6 * density

        val totalW = maxOf(width.toFloat(), pillW).toInt()
        val totalH = (height + pillH - overlap + arrowH).toInt()
        val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val left = (totalW - width) / 2f

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 }
        canvas.drawRoundRect(RectF(left, 1.5f * density, left + width, height + 1.5f * density), radius, radius, shadowPaint)
        canvas.drawRoundRect(RectF(left, 0f, left + width, height.toFloat()), radius, radius, framePaint)

        val placeholder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = onPrimaryColor; alpha = 60 }
        tiles.forEachIndexed { index, tile ->
            val dst = RectF(tile).apply { offset(left, 0f) }
            val tileRadius = radius - border
            val bmp = bitmaps.getOrNull(index)
            if (bmp == null) {
                canvas.drawRoundRect(dst, tileRadius, tileRadius, placeholder)
            } else {
                val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                val scale = maxOf(dst.width() / bmp.width, dst.height() / bmp.height)
                shader.setLocalMatrix(Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(
                        dst.left + (dst.width() - bmp.width * scale) / 2f,
                        dst.top + (dst.height() - bmp.height * scale) / 2f
                    )
                })
                canvas.drawRoundRect(dst, tileRadius, tileRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
            }
        }

        val pillTop = height - overlap
        val pill = RectF((totalW - pillW) / 2f, pillTop, (totalW + pillW) / 2f, pillTop + pillH)
        canvas.drawRoundRect(pill, pillH / 2f, pillH / 2f, framePaint)
        canvas.drawPath(Path().apply {
            moveTo(totalW / 2f - 6 * density, pill.bottom - 1)
            lineTo(totalW / 2f + 6 * density, pill.bottom - 1)
            lineTo(totalW / 2f, pill.bottom + arrowH)
            close()
        }, framePaint)
        canvas.drawText(shown, totalW / 2f, pill.centerY() + textBounds.height() / 2f - 1f, textPaint)
        return out
    }

    private suspend fun load(context: Context, imageLoader: ImageLoader, path: String, w: Int, h: Int): Bitmap? {
        val request = ImageRequest.Builder(context)
            .data(File(path))
            .size(w.coerceAtLeast(1) * 2, h.coerceAtLeast(1) * 2)
            .scale(Scale.FILL)
            .allowHardware(false)
            .build()
        val result = imageLoader.execute(request) as? SuccessResult ?: return null
        return (result.drawable as? BitmapDrawable)?.bitmap
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end).trimEnd() + "…"
    }
}

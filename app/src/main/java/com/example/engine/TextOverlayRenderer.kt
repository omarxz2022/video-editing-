package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withTranslation
import com.example.model.AppFonts
import com.example.model.TextElement
import kotlin.math.sin

class TextOverlayRenderer(private val context: Context) {

  private val typefaceCache = mutableMapOf<String, Typeface>()
  private var cachedBitmap: Bitmap? = null
  private var cachedCanvas: Canvas? = null

  private fun getTypeface(fontId: String): Typeface {
    return typefaceCache.getOrPut(fontId) {
      val fontOpt = AppFonts.get(fontId)
      ResourcesCompat.getFont(context, fontOpt.resId) ?: Typeface.DEFAULT
    }
  }

  fun renderTextLayer(
    width: Int,
    height: Int,
    elements: List<TextElement>,
    timeMs: Long,
  ): Bitmap? {
    val active = elements.filter { timeMs in it.startTimeMs..it.endTimeMs }
    if (active.isEmpty()) return null

    val bmp = ensureBitmap(width, height)
    val canvas = cachedCanvas ?: return null
    canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

    val scaleFactor = width / 720f

    for (el in active) {
      if (el.text.isBlank()) continue
      val alphaFraction = computeEnvelope(el, timeMs)
      if (alphaFraction <= 0.005f) continue

      val typeface = getTypeface(el.fontId)
      val textSizePx = (el.fontSizeSp * scaleFactor * 1.45f).coerceIn(14f, width * 0.45f)
      val maxWidth = (width * 0.88f).toInt().coerceAtLeast(100)

      val basePaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
          this.typeface = typeface
          this.textSize = textSizePx
          this.isLinearText = true
        }

      val layout =
        StaticLayout.Builder.obtain(el.text, 0, el.text.length, basePaint, maxWidth)
          .setAlignment(Layout.Alignment.ALIGN_CENTER)
          .setIncludePad(true)
          .setLineSpacing(0f, 1.15f)
          .build()

      val cx = el.posX * width
      val cy = el.posY * height
      val drawLeft = cx - layout.width / 2f
      val drawTop = cy - layout.height / 2f

      canvas.save()
      canvas.rotate(el.rotationDeg, cx, cy)
      canvas.withTranslation(drawLeft, drawTop) {
        // 1. Multi-pass Neon / Bloom Glow Halo
        if (el.glowEnabled && el.glowIntensity > 0.01f && el.glowRadius > 0.5f) {
          val pulseMul =
            if (el.pulseGlow) {
              0.82f + 0.18f * sin((timeMs - el.startTimeMs) * 0.006f)
            } else {
              1f
            }
          val outerRadius = (el.glowRadius * scaleFactor * 1.6f).coerceIn(2f, 120f)
          val innerRadius = (outerRadius * 0.42f).coerceIn(1f, 60f)
          val glowAlpha = ((el.glowIntensity.coerceIn(0f, 2.5f) / 1.5f) * alphaFraction * pulseMul).coerceIn(0f, 1f)

          val outerPaint =
            TextPaint(basePaint).apply {
              color = applyAlpha(el.glowColorArgb.toInt(), glowAlpha * 0.65f)
              maskFilter = BlurMaskFilter(outerRadius, BlurMaskFilter.Blur.NORMAL)
            }
          StaticLayout.Builder.obtain(el.text, 0, el.text.length, outerPaint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .setLineSpacing(0f, 1.15f)
            .build()
            .draw(this)

          val innerPaint =
            TextPaint(basePaint).apply {
              color = applyAlpha(el.glowColorArgb.toInt(), glowAlpha * 0.9f)
              maskFilter = BlurMaskFilter(innerRadius, BlurMaskFilter.Blur.NORMAL)
            }
          StaticLayout.Builder.obtain(el.text, 0, el.text.length, innerPaint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .setLineSpacing(0f, 1.15f)
            .build()
            .draw(this)
        }

        // 2. Optional Crisp Stroke Outline
        if (el.outlineEnabled && el.outlineWidth > 0.2f) {
          val strokePaint =
            TextPaint(basePaint).apply {
              style = Paint.Style.STROKE
              strokeWidth = el.outlineWidth * scaleFactor * 2f
              strokeJoin = Paint.Join.ROUND
              color = applyAlpha(el.outlineColorArgb.toInt(), alphaFraction)
            }
          StaticLayout.Builder.obtain(el.text, 0, el.text.length, strokePaint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .setLineSpacing(0f, 1.15f)
            .build()
            .draw(this)
        }

        // 3. Sharp Foreground Calligraphy / Typography
        val fgPaint =
          TextPaint(basePaint).apply {
            style = Paint.Style.FILL
            color = applyAlpha(el.textColorArgb.toInt(), alphaFraction)
          }
        StaticLayout.Builder.obtain(el.text, 0, el.text.length, fgPaint, maxWidth)
          .setAlignment(Layout.Alignment.ALIGN_CENTER)
          .setIncludePad(true)
          .setLineSpacing(0f, 1.15f)
          .build()
          .draw(this)
      }
      canvas.restore()
    }
    return bmp
  }

  private fun ensureBitmap(width: Int, height: Int): Bitmap {
    val existing = cachedBitmap
    if (existing != null && !existing.isRecycled && existing.width == width && existing.height == height) {
      return existing
    }
    existing?.recycle()
    val created = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    cachedBitmap = created
    cachedCanvas = Canvas(created)
    return created
  }

  private fun computeEnvelope(el: TextElement, timeMs: Long): Float {
    val local = timeMs - el.startTimeMs
    val inAlpha = if (el.fadeInMs > 0L) (local.toFloat() / el.fadeInMs).coerceIn(0f, 1f) else 1f
    val rem = el.endTimeMs - timeMs
    val outAlpha = if (el.fadeOutMs > 0L) (rem.toFloat() / el.fadeOutMs).coerceIn(0f, 1f) else 1f
    return minOf(inAlpha, outAlpha)
  }

  private fun applyAlpha(argb: Int, alphaMul: Float): Int {
    val baseAlpha = Color.alpha(argb)
    val finalAlpha = (baseAlpha * alphaMul).toInt().coerceIn(0, 255)
    return Color.argb(finalAlpha, Color.red(argb), Color.green(argb), Color.blue(argb))
  }

  fun release() {
    cachedBitmap?.recycle()
    cachedBitmap = null
    cachedCanvas = null
  }
}

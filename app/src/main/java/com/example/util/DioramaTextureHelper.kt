package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.util.Locale

/**
 * Generates styled isometric diorama terrain ground bitmaps for any city location.
 * Used as an immediate high-quality 3D miniature pedestal surface texture while
 * Gemini AI is actively synthesizing custom imagery or when offline.
 */
object DioramaTextureHelper {

    fun createCityGroundBitmap(cityName: String, isDay: Boolean): Bitmap {
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val lower = cityName.lowercase(Locale.ROOT)

        // Palette based on time of day
        val groundColor = if (isDay) Color.rgb(220, 226, 234) else Color.rgb(28, 38, 54)
        val streetColor = if (isDay) Color.rgb(180, 190, 202) else Color.rgb(40, 52, 70)
        val waterColor = if (isDay) Color.rgb(74, 144, 226) else Color.rgb(24, 60, 96)
        val parkColor = if (isDay) Color.rgb(118, 178, 122) else Color.rgb(32, 68, 48)
        val plazaColor = if (isDay) Color.rgb(238, 232, 220) else Color.rgb(55, 62, 78)
        val lineGlowColor = if (isDay) Color.argb(120, 255, 255, 255) else Color.argb(160, 255, 214, 102)

        // 1. Base Pedestal Fill
        paint.style = Paint.Style.FILL
        paint.color = groundColor
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)

        // 2. City Grid / Pavement Tiles
        paint.color = streetColor
        paint.strokeWidth = 14f
        paint.style = Paint.Style.STROKE

        // Avenues
        for (i in 64..448 step 96) {
            canvas.drawLine(i.toFloat(), 32f, i.toFloat(), 480f, paint)
            canvas.drawLine(32f, i.toFloat(), 480f, i.toFloat(), paint)
        }

        // 3. Waterway (River / Harbour depending on city)
        paint.style = Paint.Style.FILL
        paint.color = waterColor

        val waterPath = Path()
        when {
            lower.contains("london") || lower.contains("paris") || lower.contains("cairo") -> {
                // S-curved River (Thames, Seine, Nile)
                waterPath.moveTo(0f, 180f)
                waterPath.cubicTo(160f, 240f, 320f, 140f, 512f, 260f)
                waterPath.lineTo(512f, 330f)
                waterPath.cubicTo(320f, 210f, 160f, 310f, 0f, 250f)
                waterPath.close()
                canvas.drawPath(waterPath, paint)
            }
            lower.contains("sydney") || lower.contains("new york") || lower.contains("san francisco") -> {
                // Coastal Harbour / Bay
                waterPath.moveTo(0f, 360f)
                waterPath.cubicTo(200f, 320f, 350f, 420f, 512f, 340f)
                waterPath.lineTo(512f, 512f)
                waterPath.lineTo(0f, 512f)
                waterPath.close()
                canvas.drawPath(waterPath, paint)
            }
            else -> {
                // Central canal / reflecting pool
                canvas.drawRoundRect(RectF(196f, 40f, 316f, 472f), 20f, 20f, paint)
            }
        }

        // 4. Miniature Green Parks & Plazas
        paint.color = parkColor
        canvas.drawRoundRect(RectF(50f, 60f, 160f, 150f), 12f, 12f, paint)
        canvas.drawRoundRect(RectF(340f, 340f, 460f, 440f), 12f, 12f, paint)

        paint.color = plazaColor
        canvas.drawCircle(256f, 256f, 72f, paint)

        // 5. Center Landmark Compass / Pedestal Ring
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = lineGlowColor
        canvas.drawCircle(256f, 256f, 64f, paint)
        canvas.drawCircle(256f, 256f, 96f, paint)

        // 6. Vignette Radial Gradient around edges
        val vignette = RadialGradient(
            256f, 256f, 256f,
            intArrayOf(Color.TRANSPARENT, Color.argb(40, 0, 0, 0), Color.argb(120, 0, 0, 0)),
            floatArrayOf(0.0f, 0.7f, 1.0f),
            Shader.TileMode.CLAMP
        )
        paint.style = Paint.Style.FILL
        paint.shader = vignette
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        return bitmap
    }
}

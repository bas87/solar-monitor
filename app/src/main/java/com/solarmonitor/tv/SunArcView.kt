package com.solarmonitor.tv

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.*

/**
 * Sun arc with FV VYKON and power value displayed inside.
 */
class SunArcView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var sunPosition: SunCalculator.SunPosition? = null
    private var powerText: String = "0 W"

    // Colors from resources
    private val colorArcBackground = ContextCompat.getColor(context, R.color.arc_background)
    private val colorArcProgress = ContextCompat.getColor(context, R.color.arc_progress)
    private val colorSun = ContextCompat.getColor(context, R.color.sun_outer)
    private val colorSunCore = ContextCompat.getColor(context, R.color.sun_core)
    private val colorTimeText = ContextCompat.getColor(context, R.color.arc_time_text)
    private val colorLabel = ContextCompat.getColor(context, R.color.arc_label)
    private val colorPower = ContextCompat.getColor(context, R.color.arc_power)

    // Paints
    private val arcBackgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 12f
        color = colorArcBackground
        strokeCap = Paint.Cap.ROUND
    }

    private val arcProgressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 12f
        color = colorArcProgress
        strokeCap = Paint.Cap.ROUND
    }

    private val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = colorSun
    }

    private val sunCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = colorSunCore
    }

    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 36f
        color = colorTimeText
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 32f
        color = colorLabel
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.1f
    }

    private val powerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 90f
        color = colorPower
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private val arcRect = RectF()

    fun updateSunPosition(position: SunCalculator.SunPosition) {
        sunPosition = position
        invalidate()
    }

    fun updatePower(text: String) {
        powerText = text
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val position = sunPosition ?: return

        val w = width.toFloat()
        val h = height.toFloat()

        val padding = 40f
        val arcCenterX = w / 2
        val arcCenterY = h * 0.55f
        val arcRadius = minOf(w / 2 - padding, h * 0.5f)

        // Setup arc rect
        arcRect.set(
            arcCenterX - arcRadius,
            arcCenterY - arcRadius,
            arcCenterX + arcRadius,
            arcCenterY + arcRadius
        )

        // Draw arc background (semicircle from left to right)
        canvas.drawArc(arcRect, 180f, 180f, false, arcBackgroundPaint)

        // Draw progress arc if daytime
        if (position.isDaytime && position.progress > 0.01) {
            val sweepAngle = (position.progress * 180.0).coerceIn(0.0, 180.0).toFloat()
            canvas.drawArc(arcRect, 180f, sweepAngle, false, arcProgressPaint)
        }

        // Calculate sun position
        val sunAngle = PI * position.progress
        val sunX = arcCenterX - arcRadius * cos(sunAngle).toFloat()
        val sunY = arcCenterY - arcRadius * sin(sunAngle).toFloat()

        // Draw sun if daytime
        if (position.isDaytime) {
            val sunRadius = 18f
            canvas.drawCircle(sunX, sunY, sunRadius, sunPaint)
            canvas.drawCircle(sunX, sunY, sunRadius * 0.6f, sunCorePaint)
        }

        // Draw times at arc ends
        val sunriseText = SunCalculator.formatTime(position.times.sunrise)
        val sunsetText = SunCalculator.formatTime(position.times.sunset)

        timePaint.textAlign = Paint.Align.LEFT
        canvas.drawText(sunriseText, arcCenterX - arcRadius - 10f, arcCenterY + 40f, timePaint)

        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(sunsetText, arcCenterX + arcRadius + 10f, arcCenterY + 40f, timePaint)

        // Draw FV VYKON label inside arc
        canvas.drawText(context.getString(R.string.fv_power), arcCenterX, arcCenterY - 50f, labelPaint)

        // Draw power value inside arc
        canvas.drawText(powerText, arcCenterX, arcCenterY + 35f, powerPaint)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = 700
        val desiredHeight = 380

        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val widthSize = MeasureSpec.getSize(widthMeasureSpec)
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)

        val width = when (widthMode) {
            MeasureSpec.EXACTLY -> widthSize
            MeasureSpec.AT_MOST -> minOf(desiredWidth, widthSize)
            else -> desiredWidth
        }

        val height = when (heightMode) {
            MeasureSpec.EXACTLY -> heightSize
            MeasureSpec.AT_MOST -> minOf(desiredHeight, heightSize)
            else -> desiredHeight
        }

        setMeasuredDimension(width, height)
    }
}

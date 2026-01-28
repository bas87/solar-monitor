package com.solarmonitor.tv

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

/**
 * Shows appliance icons that turn green when solar power is sufficient.
 */
class ApplianceIndicatorsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class Appliance(
        val nameRes: Int,
        val iconRes: Int,
        val powerWatts: Int
    )

    private val appliances = listOf(
        Appliance(R.string.appliance_light, R.drawable.ic_lightbulb, 10),
        Appliance(R.string.appliance_tv, R.drawable.ic_tv, 100),
        Appliance(R.string.appliance_dishwasher, R.drawable.ic_dishwasher, 1800),
        Appliance(R.string.appliance_washing, R.drawable.ic_washing_machine, 2000),
        Appliance(R.string.appliance_car, R.drawable.ic_electric_car, 7000)
    )

    private var availablePower: Int = 0

    // Colors from resources
    private val colorBorderInactive = ContextCompat.getColor(context, R.color.appliance_border_inactive)
    private val colorBorderActive = ContextCompat.getColor(context, R.color.appliance_border_active)
    private val colorIconInactive = ContextCompat.getColor(context, R.color.appliance_icon_inactive)
    private val colorIconActive = ContextCompat.getColor(context, R.color.appliance_icon_active)
    private val colorText = ContextCompat.getColor(context, R.color.appliance_text)
    private val colorTextActive = ContextCompat.getColor(context, R.color.appliance_text_active)

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 24f
        color = colorText
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private val powerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 20f
        color = colorText
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private val iconDrawables = mutableListOf<Drawable?>()

    init {
        appliances.forEach { appliance ->
            iconDrawables.add(ContextCompat.getDrawable(context, appliance.iconRes)?.mutate())
        }
    }

    fun updateAvailablePower(power: Int) {
        availablePower = power
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        val count = appliances.size
        val spacing = 20f
        val boxWidth = 100f
        val boxHeight = 80f
        val totalWidth = count * boxWidth + (count - 1) * spacing
        val startX = (w - totalWidth) / 2
        val startY = 8f

        appliances.forEachIndexed { index, appliance ->
            val x = startX + index * (boxWidth + spacing)
            val centerX = x + boxWidth / 2

            val hasEnoughPower = availablePower >= appliance.powerWatts

            // Draw rounded border (outline only)
            boxPaint.color = if (hasEnoughPower) colorBorderActive else colorBorderInactive
            val rect = RectF(x, startY, x + boxWidth, startY + boxHeight)
            canvas.drawRoundRect(rect, 20f, 20f, boxPaint)

            // Draw icon
            val iconSize = 40
            val iconLeft = (centerX - iconSize / 2).toInt()
            val iconTop = (startY + (boxHeight - iconSize) / 2).toInt()

            iconDrawables[index]?.let { drawable ->
                drawable.setBounds(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
                drawable.setTint(if (hasEnoughPower) colorIconActive else colorIconInactive)
                drawable.draw(canvas)
            }

            // Draw label
            labelPaint.color = if (hasEnoughPower) colorTextActive else colorText
            canvas.drawText(context.getString(appliance.nameRes), centerX, startY + boxHeight + 28f, labelPaint)

            // Draw power
            val powerText = if (appliance.powerWatts >= 1000) {
                "${appliance.powerWatts / 1000} kW"
            } else {
                "${appliance.powerWatts} W"
            }
            powerLabelPaint.color = if (hasEnoughPower) colorTextActive else colorText
            canvas.drawText(powerText, centerX, startY + boxHeight + 52f, powerLabelPaint)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = 600
        val desiredHeight = 150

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

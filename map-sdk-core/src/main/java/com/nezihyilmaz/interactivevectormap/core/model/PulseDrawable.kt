package com.nezihyilmaz.interactivevectormap.core.model

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator

class PulseDrawable(
    color: Int = DEFAULT_COLOR,
    private val sizePx: Int = DEFAULT_SIZE_PX
) : Drawable() {

    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    init {
        SharedClock.register(this)
    }

    fun setColor(color: Int) {
        centerPaint.color = color
        pulsePaint.color = color
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        val cx = bounds.exactCenterX()
        val cy = bounds.exactCenterY()
        val maxRadius = minOf(bounds.width(), bounds.height()) / 2f
        val centerRadius = maxRadius * 0.3f
        val fraction = SharedClock.fraction

        // Expanding pulse ring
        val pulseRadius = centerRadius + (maxRadius - centerRadius) * fraction
        pulsePaint.alpha = ((1f - fraction) * 150).toInt()
        canvas.drawCircle(cx, cy, pulseRadius, pulsePaint)

        // Solid center dot
        centerPaint.alpha = 255
        canvas.drawCircle(cx, cy, centerRadius, centerPaint)
    }

    override fun setAlpha(alpha: Int) {
        centerPaint.alpha = alpha
        pulsePaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        centerPaint.colorFilter = colorFilter
        pulsePaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getIntrinsicWidth(): Int = sizePx
    override fun getIntrinsicHeight(): Int = sizePx

    override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        val changed = super.setVisible(visible, restart)
        if (visible) SharedClock.register(this) else SharedClock.unregister(this)
        return changed
    }

    private object SharedClock {
        var fraction = 0f
            private set

        private val instances = mutableSetOf<PulseDrawable>()

        private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1500L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                fraction = anim.animatedValue as Float
                for (instance in instances) {
                    instance.invalidateSelf()
                }
            }
        }

        fun register(drawable: PulseDrawable) {
            if (instances.add(drawable) && instances.size == 1) {
                animator.start()
            }
        }

        fun unregister(drawable: PulseDrawable) {
            if (instances.remove(drawable) && instances.isEmpty()) {
                animator.cancel()
            }
        }
    }

    companion object {
        const val DEFAULT_COLOR = 0xFFBB271A.toInt()
        const val DEFAULT_SIZE_PX = 72
    }
}

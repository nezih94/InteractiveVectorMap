package com.nezihyilmaz.interactivevectormap.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.FrameLayout
import androidx.annotation.ColorInt
import com.nezihyilmaz.interactivevectormap.core.engine.MapEngine
import com.nezihyilmaz.interactivevectormap.core.model.MapData
import com.nezihyilmaz.interactivevectormap.core.model.LabelSize
import com.nezihyilmaz.interactivevectormap.core.model.Anchor
import com.nezihyilmaz.interactivevectormap.core.model.PathEndpoint
import com.nezihyilmaz.interactivevectormap.core.model.PathStyle
import com.nezihyilmaz.interactivevectormap.core.model.Transform
import com.nezihyilmaz.interactivevectormap.core.model.MarkerType
import com.nezihyilmaz.interactivevectormap.core.model.PulseDrawable
import com.nezihyilmaz.interactivevectormap.core.model.Region
import com.nezihyilmaz.interactivevectormap.core.model.SelectionMode
import com.nezihyilmaz.interactivevectormap.core.model.ShapeStyle
import com.nezihyilmaz.interactivevectormap.core.model.ShapeType
import com.nezihyilmaz.interactivevectormap.core.provider.MapProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val mapEngine = MapEngine()

    private var viewToViewportMatrix = Matrix()
    private var viewportToViewMatrix = Matrix()
    private val fullMatrix = Matrix()

    private var currentScale = 1f
    private var currentOffset = PointF(0f, 0f)

    private var onSelectionChangedListener: ((List<Region>) -> Unit)? = null

    private val regionAnimators = mutableMapOf<String, ValueAnimator>()
    private val regionColors = mutableMapOf<String, Int>()

    var defaultColor: Int = Color.parseColor("#ECECEC")
        set(value) {
            field = value
            updateAllRegionColors()
        }

    var selectedColor: Int = Color.parseColor("#4CAF50")
        set(value) {
            field = value
            updateAllRegionColors()
        }

    var borderColor: Int = Color.GRAY
        set(value) {
            field = value
            mapContentView.invalidate()
        }

    var borderWidth: Float = 1.5f
        set(value) {
            field = value
            mapContentView.invalidate()
        }

    var interactionEnabled: Boolean = true
        set(value) {
            field = value
            invalidateViews()
        }

    var animationDurationMs: Long = 200L

    var maxZoom: Float = 14f
        set(value) {
            field = value
            invalidateViews()
        }

    private val resolvedDrawables = mutableMapOf<Int, Drawable?>()

    private var loadJob: Job? = null

    // Continuous frame-tick used to animate dashed paths (marching ants).
    // Started only while at least one path has a dashAnimation set; the
    // listener simply triggers a redraw — phase is computed from system time
    // in MapContentView so each path can have its own cycle period.
    private val dashPhaseAnimator: ValueAnimator =
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { mapContentView.invalidate() }
        }

    private fun syncDashPhaseAnimator() {
        val needsTick = mapEngine.paths.any { it.style.dashAnimation != null }
        if (needsTick) {
            if (!dashPhaseAnimator.isStarted) dashPhaseAnimator.start()
        } else {
            if (dashPhaseAnimator.isStarted) dashPhaseAnimator.cancel()
        }
    }

    private val mapContentView = MapContentView(context)
    private val mapOverlayView = MapOverlayView(context)

    init {
        setWillNotDraw(true)
        attrs?.let {
            val typedArray = context.obtainStyledAttributes(it, R.styleable.MapView, defStyleAttr, 0)
            selectedColor = typedArray.getColor(R.styleable.MapView_selectedColor, selectedColor)
            defaultColor = typedArray.getColor(R.styleable.MapView_defaultColor, defaultColor)
            borderColor = typedArray.getColor(R.styleable.MapView_borderColor, borderColor)
            borderWidth = typedArray.getFloat(R.styleable.MapView_mapBorderWidth, borderWidth)
            typedArray.recycle()
        }

        addView(
            mapContentView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        addView(
            mapOverlayView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

        mapEngine.onSelectionChanged = { regions, animate ->
            val md = mapEngine.mapData
            if (md != null) {
                val selectedIds = regions.map { it.id }.toSet()
                md.regions.forEach { region ->
                    if (mapEngine.regionColorOverrides.containsKey(region.id)) return@forEach
                    val isSelected = selectedIds.contains(region.id)
                    val targetColor = if (isSelected) selectedColor else defaultColor
                    animateRegionColor(region.id, targetColor, animate)
                }
            }
            onSelectionChangedListener?.invoke(regions)
        }
    }

    var selectionMode: SelectionMode
        get() = mapEngine.selectionMode
        set(value) {
            mapEngine.selectionMode = value
            invalidateViews()
        }

    val regions: List<Region>
        get() = mapEngine.regions

    val selectedRegions: List<Region>
        get() = mapEngine.selectedRegions.map { Region(it.id, it.name) }

    fun zoomTo(ratio: Float, smooth: Boolean = true) {
        val targetScale = 1f + ratio.coerceIn(0f, 1f) * (maxZoom - 1f)
        if (smooth) {
            val startScale = currentScale
            val startX = currentOffset.x
            val startY = currentOffset.y
            ValueAnimator.ofFloat(startScale, targetScale).apply {
                duration = animationDurationMs
                addUpdateListener {
                    currentScale = it.animatedValue as Float
                    val z = if (startScale > 0f) currentScale / startScale else 1f
                    currentOffset.x = startX * z
                    currentOffset.y = startY * z
                    constrainOffset()
                    updateFullMatrix()
                    invalidateViews()
                }
                start()
            }
        } else {
            val z = if (currentScale > 0f) targetScale / currentScale else 1f
            currentScale = targetScale
            currentOffset.x *= z
            currentOffset.y *= z
            constrainOffset()
            updateFullMatrix()
            invalidateViews()
        }
    }

    fun panTo(regionId: String, smooth: Boolean = true) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val mainland = mapEngine.getMainlandRegionBounds(regionId) ?: return
        val m = mapEngine.getViewportMatrix(w, h)
        val viewRect = RectF(mainland)
        m.mapRect(viewRect)

        val fitScale = if (viewRect.width() > 0f && viewRect.height() > 0f) {
            minOf(w / viewRect.width(), h / viewRect.height())
        } else currentScale
        val targetScale = minOf(currentScale, fitScale).coerceIn(1f, maxZoom)

        val targetX = (w / 2f - viewRect.centerX()) * targetScale
        val targetY = (h / 2f - viewRect.centerY()) * targetScale

        val maxX = w * (targetScale - 1f) / 2f
        val maxY = h * (targetScale - 1f) / 2f

        val clampedTargetX = targetX.coerceIn(-maxX, maxX)
        val clampedTargetY = targetY.coerceIn(-maxY, maxY)

        if (smooth) {
            val startScale = currentScale
            val startX = currentOffset.x
            val startY = currentOffset.y
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = animationDurationMs
                addUpdateListener {
                    val fraction = it.animatedFraction
                    currentScale = startScale + (targetScale - startScale) * fraction
                    currentOffset.x = startX + (clampedTargetX - startX) * fraction
                    currentOffset.y = startY + (clampedTargetY - startY) * fraction
                    updateFullMatrix()
                    invalidateViews()
                }
                start()
            }
        } else {
            currentScale = targetScale
            currentOffset.set(clampedTargetX, clampedTargetY)
            updateFullMatrix()
            invalidateViews()
        }
    }

    private fun constrainOffset() {
        val maxX = width * (currentScale - 1) / 2
        val maxY = height * (currentScale - 1) / 2
        currentOffset.x = currentOffset.x.coerceIn(-maxX, maxX)
        currentOffset.y = currentOffset.y.coerceIn(-maxY, maxY)
    }

    private val scaleGestureDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            if (!interactionEnabled) return false
            val prevScale = currentScale
            currentScale *= detector.scaleFactor
            currentScale = currentScale.coerceIn(1f, maxZoom)

            val z = if (prevScale > 0f) currentScale / prevScale else 1f
            val focusX = detector.focusX
            val focusY = detector.focusY
            val centerX = width / 2f
            val centerY = height / 2f

            currentOffset.x = currentOffset.x * z + (focusX - centerX) * (1f - z)
            currentOffset.y = currentOffset.y * z + (focusY - centerY) * (1f - z)

            constrainOffset()
            updateFullMatrix()
            invalidateViews()
            return true
        }
    }).apply {
        isQuickScaleEnabled = false
    }

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            return true
        }

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (interactionEnabled && currentScale > 1f) {
                currentOffset.x -= distanceX
                currentOffset.y -= distanceY
                constrainOffset()
                updateFullMatrix()
                invalidateViews()
                return true
            }
            return false
        }

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            val pts = floatArrayOf(e.x, e.y)
            viewToViewportMatrix.mapPoints(pts)
            if (mapEngine.handleTouch(pts[0], pts[1])) {
                performClick()
                return true
            }
            return false
        }
    }).apply {
        setOnDoubleTapListener(null)
        setIsLongpressEnabled(false)
    }

    private fun animateRegionColor(regionId: String, targetColor: Int, animate: Boolean) {
        val currentColor = regionColors[regionId] ?: defaultColor
        if (currentColor == targetColor) return
        regionAnimators[regionId]?.cancel()
        if (animate) {
            val anim = ValueAnimator.ofArgb(currentColor, targetColor).apply {
                duration = animationDurationMs
                addUpdateListener { animator ->
                    regionColors[regionId] = animator.animatedValue as Int
                    mapContentView.invalidate()
                }
            }
            regionAnimators[regionId] = anim
            anim.start()
        } else {
            regionColors[regionId] = targetColor
            mapContentView.invalidate()
        }
    }

    fun setRegionColor(regionId: String, @ColorInt color: Int) {
        mapEngine.setRegionColor(regionId, color)
        updateAllRegionColors()
    }

    fun clearRegionColor(regionId: String) {
        mapEngine.clearRegionColor(regionId)
        updateAllRegionColors()
    }

    fun clearRegionColors() {
        mapEngine.clearRegionColors()
        updateAllRegionColors()
    }

    private fun updateAllRegionColors() {
        val md = mapEngine.mapData ?: return
        val selectedIds = mapEngine.selectedRegions.map { it.id }.toSet()
        md.regions.forEach { region ->
            val override = mapEngine.regionColorOverrides[region.id]
            val targetColor = override ?: if (selectedIds.contains(region.id)) selectedColor else defaultColor
            regionColors[region.id] = targetColor
        }
        mapContentView.invalidate()
    }

    fun setMap(mapData: com.nezihyilmaz.interactivevectormap.core.provider.VectorMap, onLoaded: (() -> Unit)? = null) {
        loadJob?.cancel()
        loadJob = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob()).launch {
            val md = withContext(Dispatchers.IO) {
                MapProvider.loadMap(context, mapData)
            } as? MapData ?: return@launch
            mapEngine.mapData = md
            regionAnimators.values.forEach { it.cancel() }
            regionAnimators.clear()
            updateAllRegionColors()
            requestLayout()
            if (width > 0 && height > 0) {
                updateMatrices()
            } else {
                mapOverlayView.invalidate()
            }
            onLoaded?.invoke()
        }
    }

    fun setOnSelectionChangedListener(listener: (List<Region>) -> Unit) {
        this.onSelectionChangedListener = listener
    }

    fun selectRegion(regionId: String, animate: Boolean = true) {
        if (mapEngine.selectRegion(regionId, animate)) {
            mapContentView.invalidate()
        }
    }

    fun selectRegions(regionIds: List<String>, animate: Boolean = true) {
        if (mapEngine.selectRegions(regionIds, animate)) {
            mapContentView.invalidate()
        }
    }

    fun deselectRegion(regionId: String, animate: Boolean = true) {
        if (mapEngine.deselectRegion(regionId, animate)) {
            mapContentView.invalidate()
        }
    }

    fun clearSelection(animate: Boolean = true) {
        mapEngine.clearSelection(animate)
        mapContentView.invalidate()
    }

    fun hideRegion(regionId: String, animate: Boolean = true): Boolean {
        val removed = mapEngine.hideRegion(regionId, animate)
        if (removed) invalidateViews()
        return removed
    }

    fun showRegion(regionId: String): Boolean {
        val restored = mapEngine.showRegion(regionId)
        if (restored) invalidateViews()
        return restored
    }

    private fun resolveDrawable(type: MarkerType): Drawable? {
        return when (type) {
            is MarkerType.Pulse -> {
                val sizePx = (32 * resources.displayMetrics.density).toInt()
                val pulse = PulseDrawable(type.color, sizePx = sizePx)
                pulse.callback = mapOverlayView
                pulse
            }
            is MarkerType.Custom -> type.drawable
            is MarkerType.Label -> null
        }
    }

    fun addMarker(
        type: MarkerType,
        position: Anchor,
        transform: Transform = Transform.None
    ): Int? {
        val resolved = resolveDrawable(type)
        val markerId = mapEngine.addMarker(type, position, transform) ?: return null
        resolvedDrawables[markerId] = resolved
        invalidateViews()
        return markerId
    }

    fun clearMarkers() {
        resolvedDrawables.values.forEach { drawable -> if (drawable != null) releaseDrawable(drawable) }
        resolvedDrawables.clear()
        mapEngine.clearMarkers()
        mapOverlayView.invalidate()
    }

    fun removeMarker(markerId: Int) {
        resolvedDrawables.remove(markerId)?.let(::releaseDrawable)
        mapEngine.removeMarker(markerId)
        mapOverlayView.invalidate()
    }

    fun addShape(
        type: ShapeType,
        position: Anchor,
        transform: Transform = Transform.None
    ): Int? {
        val id = mapEngine.addShape(type, position, transform) ?: return null
        mapContentView.invalidate()
        return id
    }

    fun addCircle(
        position: Anchor,
        radius: Float,
        style: ShapeStyle = ShapeStyle(),
        transform: Transform = Transform.None
    ): Int? = addShape(ShapeType.Circle(radius, style), position, transform)

    fun addRectangle(
        position: Anchor,
        width: Float,
        height: Float,
        cornerRadius: Float = 0f,
        style: ShapeStyle = ShapeStyle(),
        transform: Transform = Transform.None
    ): Int? = addShape(ShapeType.Rectangle(width, height, cornerRadius, style), position, transform)

    fun addPolygon(
        position: Anchor,
        points: List<PointF>,
        style: ShapeStyle = ShapeStyle(),
        transform: Transform = Transform.None
    ): Int? = addShape(ShapeType.Polygon(points, style), position, transform)

    fun addPolyline(
        position: Anchor,
        points: List<PointF>,
        style: ShapeStyle = ShapeStyle(),
        transform: Transform = Transform.None
    ): Int? = addShape(ShapeType.Polyline(points, style), position, transform)

    fun removeShape(shapeId: Int) {
        mapEngine.removeShape(shapeId)
        mapContentView.invalidate()
    }

    fun clearShapes() {
        mapEngine.clearShapes()
        mapContentView.invalidate()
    }

    /**
     * Add a curved (or straight) line between two endpoints. See
     * [com.nezihyilmaz.interactivevectormap.core.engine.MapEngine.addPath] for the full contract.
     *
     * Setting [PathStyle.dashAnimation] starts a continuous frame-tick on
     * this view so the dash phase advances visibly.
     */
    fun addPath(
        from: PathEndpoint,
        to: PathEndpoint,
        style: PathStyle = PathStyle(),
        curvature: Float = 0f
    ): Int? {
        val id = mapEngine.addPath(from, to, style, curvature) ?: return null
        syncDashPhaseAnimator()
        mapContentView.invalidate()
        return id
    }

    fun removePath(pathId: Int) {
        mapEngine.removePath(pathId)
        syncDashPhaseAnimator()
        mapContentView.invalidate()
    }

    fun clearPaths() {
        mapEngine.clearPaths()
        syncDashPhaseAnimator()
        mapContentView.invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val md = mapEngine.mapData
        if (md == null) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            return
        }

        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val widthSize = MeasureSpec.getSize(widthMeasureSpec)
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)

        val desiredWidth = md.viewportWidth.toInt() + paddingLeft + paddingRight
        val desiredHeight = md.viewportHeight.toInt() + paddingTop + paddingBottom

        val measuredWidth = when (widthMode) {
            MeasureSpec.EXACTLY -> widthSize
            MeasureSpec.AT_MOST -> desiredWidth.coerceAtMost(widthSize)
            else -> desiredWidth
        }

        val measuredHeight = when (heightMode) {
            MeasureSpec.EXACTLY -> heightSize
            MeasureSpec.AT_MOST -> desiredHeight.coerceAtMost(heightSize)
            else -> desiredHeight
        }

        val mapAspect = md.viewportWidth / md.viewportHeight
        val finalWidth: Int
        val finalHeight: Int

        if (widthMode != MeasureSpec.EXACTLY && heightMode != MeasureSpec.EXACTLY) {
            val fitByWidth = measuredWidth.toFloat() / mapAspect
            val fitByHeight = measuredHeight.toFloat() * mapAspect
            if (fitByWidth <= measuredHeight) {
                finalWidth = measuredWidth
                finalHeight = fitByWidth.toInt()
            } else {
                finalWidth = fitByHeight.toInt().coerceAtMost(measuredWidth)
                finalHeight = measuredHeight
            }
        } else if (widthMode == MeasureSpec.EXACTLY && heightMode != MeasureSpec.EXACTLY) {
            finalWidth = measuredWidth
            finalHeight = (measuredWidth / mapAspect).toInt().coerceAtMost(measuredHeight)
        } else if (heightMode == MeasureSpec.EXACTLY && widthMode != MeasureSpec.EXACTLY) {
            finalHeight = measuredHeight
            finalWidth = (measuredHeight * mapAspect).toInt().coerceAtMost(measuredWidth)
        } else {
            finalWidth = measuredWidth
            finalHeight = measuredHeight
        }

        setMeasuredDimension(finalWidth, finalHeight)

        val childWidthSpec = MeasureSpec.makeMeasureSpec(finalWidth, MeasureSpec.EXACTLY)
        val childHeightSpec = MeasureSpec.makeMeasureSpec(finalHeight, MeasureSpec.EXACTLY)
        mapContentView.measure(childWidthSpec, childHeightSpec)
        mapOverlayView.measure(childWidthSpec, childHeightSpec)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val width = right - left
        val height = bottom - top
        mapContentView.layout(0, 0, width, height)
        mapOverlayView.layout(0, 0, width, height)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateMatrices()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resolvedDrawables.values.forEach { drawable ->
            if (drawable is PulseDrawable) {
                drawable.callback = mapOverlayView
                drawable.setVisible(true, false)
            }
        }
        // Restart the dash-phase tick if any path needs it.
        syncDashPhaseAnimator()
    }

    override fun onDetachedFromWindow() {
        loadJob?.cancel()
        if (dashPhaseAnimator.isStarted) dashPhaseAnimator.cancel()
        resolvedDrawables.values.forEach { drawable ->
            if (drawable is PulseDrawable) {
                drawable.setVisible(false, false)
            }
        }
        super.onDetachedFromWindow()
    }

    fun cameraCenter(): PointF? {
        if (width == 0 || height == 0 || mapEngine.mapData == null) return null
        val pts = floatArrayOf(width / 2f, height / 2f)
        viewToViewportMatrix.mapPoints(pts)
        return PointF(pts[0], pts[1])
    }

    private fun updateMatrices() {
        viewportToViewMatrix = mapEngine.getViewportMatrix(width.toFloat(), height.toFloat())
        updateFullMatrix()
        invalidateViews()
    }

    private fun updateFullMatrix() {
        fullMatrix.set(viewportToViewMatrix)
        fullMatrix.postScale(currentScale, currentScale, width / 2f, height / 2f)
        fullMatrix.postTranslate(currentOffset.x, currentOffset.y)
        fullMatrix.invert(viewToViewportMatrix)
    }

    private fun invalidateViews() {
        mapContentView.invalidate()
        mapOverlayView.invalidate()
    }

    private fun releaseDrawable(drawable: Drawable) {
        if (drawable is PulseDrawable) {
            drawable.setVisible(false, false)
            drawable.callback = null
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        var handled = scaleGestureDetector.onTouchEvent(event)
        handled = gestureDetector.onTouchEvent(event) || handled
        return handled || super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private inner class MapContentView(context: Context) : View(context) {
        private val regionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        private val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        // Reused per-frame to keep the shape draw loop allocation-free.
        private val shapeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val shapeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val pathPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val visibleViewportRect = RectF()
        private val matrixValues = FloatArray(9)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val data = mapEngine.mapData ?: return

            strokePaint.color = borderColor
            fullMatrix.getValues(matrixValues)
            val effectiveScale = matrixValues[Matrix.MSCALE_X]
            strokePaint.strokeWidth = if (effectiveScale > 0f) borderWidth / effectiveScale else borderWidth

            canvas.save()
            canvas.concat(fullMatrix)

            for (region in data.regions) {
                if (mapEngine.isRegionHidden(region.id)) continue
                val isSelected = mapEngine.selectedRegions.contains(region)
                val color = regionColors[region.id] ?: if (isSelected) selectedColor else defaultColor
                regionPaint.color = color

                for (path in region.paths) {
                    canvas.drawPath(path, regionPaint)
                    canvas.drawPath(path, strokePaint)
                }
            }

            // Shapes & paths are drawn in viewport space, so we compute the
            // visible viewport rect once per frame and reuse it for both.
            val hasShapes = mapEngine.shapes.isNotEmpty()
            val hasPaths = mapEngine.paths.isNotEmpty()
            if (hasShapes || hasPaths) {
                visibleViewportRect.set(0f, 0f, width.toFloat(), height.toFloat())
                viewToViewportMatrix.mapRect(visibleViewportRect)
            }

            // Shapes — per-shape culling uses a rotation-safe bounding-circle
            // vs visible-rect test.
            if (hasShapes) {
                for (shape in mapEngine.shapes) {
                    val anchor = mapEngine.getShapeViewportPosition(shape) ?: continue
                    val render = mapEngine.getShapeRenderData(shape.id) ?: continue
                    val dx = anchor.x + shape.transform.translationX
                    val dy = anchor.y + shape.transform.translationY

                    val r = render.cullRadius
                    if (dx + r < visibleViewportRect.left ||
                        dx - r > visibleViewportRect.right ||
                        dy + r < visibleViewportRect.top ||
                        dy - r > visibleViewportRect.bottom) continue

                    canvas.save()
                    canvas.translate(dx, dy)
                    if (shape.transform.rotation != 0f) canvas.rotate(shape.transform.rotation)

                    when (val type = shape.type) {
                        is ShapeType.Circle -> {
                            val s = type.style
                            if (Color.alpha(s.fillColor) != 0) {
                                shapeFillPaint.color = s.fillColor
                                canvas.drawCircle(0f, 0f, type.radius, shapeFillPaint)
                            }
                            if (s.strokeWidth > 0f && Color.alpha(s.strokeColor) != 0) {
                                shapeStrokePaint.color = s.strokeColor
                                shapeStrokePaint.strokeWidth = s.strokeWidth
                                canvas.drawCircle(0f, 0f, type.radius, shapeStrokePaint)
                            }
                        }
                        is ShapeType.Rectangle -> {
                            val hw = type.width / 2f
                            val hh = type.height / 2f
                            val s = type.style
                            val cr = type.cornerRadius
                            if (Color.alpha(s.fillColor) != 0) {
                                shapeFillPaint.color = s.fillColor
                                if (cr > 0f) canvas.drawRoundRect(-hw, -hh, hw, hh, cr, cr, shapeFillPaint)
                                else canvas.drawRect(-hw, -hh, hw, hh, shapeFillPaint)
                            }
                            if (s.strokeWidth > 0f && Color.alpha(s.strokeColor) != 0) {
                                shapeStrokePaint.color = s.strokeColor
                                shapeStrokePaint.strokeWidth = s.strokeWidth
                                if (cr > 0f) canvas.drawRoundRect(-hw, -hh, hw, hh, cr, cr, shapeStrokePaint)
                                else canvas.drawRect(-hw, -hh, hw, hh, shapeStrokePaint)
                            }
                        }
                        is ShapeType.Polygon -> {
                            val path = render.path
                            if (path != null) {
                                val s = type.style
                                if (Color.alpha(s.fillColor) != 0) {
                                    shapeFillPaint.color = s.fillColor
                                    canvas.drawPath(path, shapeFillPaint)
                                }
                                if (s.strokeWidth > 0f && Color.alpha(s.strokeColor) != 0) {
                                    shapeStrokePaint.color = s.strokeColor
                                    shapeStrokePaint.strokeWidth = s.strokeWidth
                                    canvas.drawPath(path, shapeStrokePaint)
                                }
                            }
                        }
                        is ShapeType.Polyline -> {
                            val path = render.path
                            if (path != null) {
                                val s = type.style
                                if (s.strokeWidth > 0f && Color.alpha(s.strokeColor) != 0) {
                                    shapeStrokePaint.color = s.strokeColor
                                    shapeStrokePaint.strokeWidth = s.strokeWidth
                                    canvas.drawPath(path, shapeStrokePaint)
                                }
                            }
                        }
                    }
                    canvas.restore()
                }
            }

            // Paths — drawn in viewport space, after shapes and below labels.
            // Per-path Path + (static) DashPathEffect are pre-built in the
            // engine; the draw loop reuses a single Paint and culls by
            // pre-computed bounds. Animated dashes (style.dashAnimation != null)
            // build a fresh DashPathEffect each frame using the current time
            // so each path can have its own cycle period and direction.
            if (hasPaths) {
                val nowMs = android.os.SystemClock.uptimeMillis()
                for (mapPath in mapEngine.paths) {
                    val render = mapEngine.getPathRenderData(mapPath.id) ?: continue
                    if (!RectF.intersects(render.bounds, visibleViewportRect)) continue
                    val s = mapPath.style
                    if (s.width <= 0f || Color.alpha(s.color) == 0) continue
                    pathPaint.color = s.color
                    pathPaint.strokeWidth = s.width

                    val anim = s.dashAnimation
                    val pattern = s.dashPattern
                    pathPaint.pathEffect = if (anim != null && pattern != null && pattern.isNotEmpty()) {
                        // Compute marching-ants phase from system time so each
                        // path advances independently at its own cycle rate.
                        var patternLen = 0f
                        for (v in pattern) patternLen += v
                        val cycleMs = anim.cycleDurationMs.coerceAtLeast(1L)
                        val frac = (nowMs % cycleMs).toFloat() / cycleMs.toFloat()
                        val phase = if (anim.reverse) frac * patternLen else -frac * patternLen
                        DashPathEffect(pattern, phase)
                    } else {
                        render.dashEffect
                    }
                    canvas.drawPath(render.path, pathPaint)
                }
                // Clear the effect so a later draw using pathPaint isn't dashed.
                pathPaint.pathEffect = null
            }

            // Label markers — drawn in viewport space so they scale with the map
            for (marker in mapEngine.markers) {
                val label = marker.type as? MarkerType.Label ?: continue
                labelPaint.color = label.color
                labelPaint.typeface = label.typeface
                labelPaint.textAlign = Paint.Align.CENTER

                when (val size = label.size) {
                    is LabelSize.Fixed -> {
                        labelPaint.textSize = size.textSize
                        val pos = mapEngine.getMarkerViewportPosition(marker) ?: continue
                        val dx = pos.x + marker.transform.translationX
                        val dy = pos.y + marker.transform.translationY
                        canvas.save()
                        if (marker.transform.rotation != 0f) canvas.rotate(marker.transform.rotation, dx, dy)
                        canvas.drawText(label.text, dx, dy + labelPaint.textSize / 3f, labelPaint)
                        canvas.restore()
                    }
                }
            }

            canvas.restore()
        }
    }

    private inner class MapOverlayView(context: Context) : View(context) {
        private val markerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        override fun verifyDrawable(who: Drawable): Boolean {
            return super.verifyDrawable(who) || resolvedDrawables.values.any { it === who }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            for (marker in mapEngine.markers) {
                if (marker.type is MarkerType.Label) continue
                if (!resolvedDrawables.containsKey(marker.id)) continue
                val drawable = resolvedDrawables[marker.id]
                val pos = mapEngine.getMarkerViewportPosition(marker) ?: continue
                val pts = floatArrayOf(pos.x + marker.transform.translationX, pos.y + marker.transform.translationY)
                fullMatrix.mapPoints(pts)
                val screenX = pts[0]
                val screenY = pts[1]

                val margin = maxOf(drawable?.intrinsicWidth ?: 0, drawable?.intrinsicHeight ?: 0).toFloat()
                if (screenX + margin < 0 || screenX - margin > width ||
                    screenY + margin < 0 || screenY - margin > height) continue

                canvas.save()
                if (marker.transform.rotation != 0f) canvas.rotate(marker.transform.rotation, screenX, screenY)

                if (drawable != null) {
                    val w = drawable.intrinsicWidth
                    val h = drawable.intrinsicHeight
                    drawable.setBounds(
                        (screenX - w / 2f).toInt(),
                        (screenY - h / 2f).toInt(),
                        (screenX + w / 2f).toInt(),
                        (screenY + h / 2f).toInt()
                    )
                    drawable.draw(canvas)
                }

                val overlayText: String?
                val overlayTextColor: Int
                val overlayTextSize: Float
                val overlayTypeface: android.graphics.Typeface?
                when (val type = marker.type) {
                    is MarkerType.Pulse -> { overlayText = type.text; overlayTextColor = type.textColor; overlayTextSize = type.textSize; overlayTypeface = type.typeface }
                    is MarkerType.Custom -> { overlayText = type.text; overlayTextColor = type.textColor; overlayTextSize = type.textSize; overlayTypeface = type.typeface }
                    else -> { canvas.restore(); continue }
                }
                if (overlayText != null) {
                    markerTextPaint.color = overlayTextColor
                    markerTextPaint.textSize = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_SP, overlayTextSize, resources.displayMetrics
                    )
                    markerTextPaint.typeface = overlayTypeface
                    markerTextPaint.textAlign = Paint.Align.CENTER
                    val textY = if (drawable != null) screenY + markerTextPaint.textSize + 4f * resources.displayMetrics.density else screenY + markerTextPaint.textSize / 3f
                    canvas.drawText(overlayText, screenX, textY, markerTextPaint)
                }
                canvas.restore()
            }
        }
    }
}

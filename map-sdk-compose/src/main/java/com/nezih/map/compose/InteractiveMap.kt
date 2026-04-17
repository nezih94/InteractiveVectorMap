package com.nezih.map.compose

import android.text.TextPaint
import android.util.TypedValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.animation.Animatable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.setFrom
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.core.tween
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import com.nezih.map.core.engine.MapEngine
import com.nezih.map.core.model.LabelSize
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.Transform
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.Region
import com.nezih.map.core.model.MapData
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.model.ShapeStyle
import com.nezih.map.core.model.ShapeType
import androidx.compose.ui.geometry.Size as ComposeSize
import com.nezih.map.core.provider.MapProvider
import android.graphics.Matrix as AndroidMatrix
import android.graphics.RectF
import androidx.compose.ui.graphics.Matrix as ComposeMatrix

@Stable
class InteractiveMapState(
    initialScale: Float = 1f,
    initialOffset: Offset = Offset.Zero,
    initialSelectionMode: SelectionMode = SelectionMode.Single,
    initialInteractionEnabled: Boolean = true,
    initialMaxZoom: Float = 14f,
    initialAnimationDurationMs: Long = 300L
) {
    private val _scale = Animatable(initialScale)
    private val _offset = Animatable(initialOffset, Offset.VectorConverter)

    var maxZoom by mutableStateOf(initialMaxZoom)
    var animationDurationMs by mutableStateOf(initialAnimationDurationMs)

    val scale: Float get() = _scale.value
    val offset: Offset get() = _offset.value

    var selectionMode by mutableStateOf(initialSelectionMode)
    var interactionEnabled by mutableStateOf(initialInteractionEnabled)
    val regions: List<Region>
        get() = mapEngine?.regions ?: emptyList()

    var selectedRegions by mutableStateOf<List<Region>>(emptyList())
    
    internal var animateNextSelection by mutableStateOf(true)

    internal var composePathCache: Map<String, List<androidx.compose.ui.graphics.Path>> = emptyMap()

    internal var mapData: MapData? = null
        set(value) {
            if (field == value) return
            field = value
            composePathCache = value?.regions?.associate { region ->
                region.id to region.paths.map { it.asComposePath() }
            } ?: emptyMap()
        }
    internal var viewportToViewMatrix: AndroidMatrix? = null
    internal var viewSize: IntSize? = null
    internal var mapEngine: MapEngine? = null

    internal var regionColorOverrides by mutableStateOf<Map<String, Color>>(emptyMap())

    internal var markerRevision by mutableIntStateOf(0)
    internal var shapeRevision by mutableIntStateOf(0)
    internal var context: android.content.Context? = null

    /**
     * Compose-Path mirrors of the engine's pre-built android.graphics.Path objects
     * for polygons/polylines. Built once at add-time so the draw loop can stay
     * allocation-free even with thousands of shapes.
     */
    internal val composeShapePathCache = mutableMapOf<Int, androidx.compose.ui.graphics.Path>()

    // Resolved drawable per marker ID (null = text-only marker or Compose-native Pulse)
    internal val resolvedDrawables = mutableMapOf<Int, android.graphics.drawable.Drawable?>()

    private fun resolveDrawable(type: MarkerType): android.graphics.drawable.Drawable? {
        return when (type) {
            is MarkerType.Pulse -> null
            is MarkerType.Custom -> type.drawable
            is MarkerType.Label -> null
        }
    }

    fun addMarker(
        type: MarkerType,
        position: Anchor,
        transform: Transform = Transform.None
    ): Int? {
        val engine = mapEngine ?: return null
        val resolved = resolveDrawable(type)
        val markerId = engine.addMarker(type, position, transform) ?: return null
        resolvedDrawables[markerId] = resolved
        markerRevision++
        return markerId
    }

    fun removeMarker(markerId: Int) {
        resolvedDrawables.remove(markerId)
        mapEngine?.removeMarker(markerId)
        markerRevision++
    }

    fun clearMarkers() {
        resolvedDrawables.clear()
        mapEngine?.clearMarkers()
        markerRevision++
    }

    fun addShape(
        type: ShapeType,
        position: Anchor,
        transform: Transform = Transform.None
    ): Int? {
        val engine = mapEngine ?: return null
        val id = engine.addShape(type, position, transform) ?: return null
        // Mirror the engine's pre-built path into a Compose Path so the draw loop
        // never has to convert per-frame.
        engine.getShapeRenderData(id)?.path?.let { androidPath ->
            composeShapePathCache[id] = androidPath.asComposePath()
        }
        shapeRevision++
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
        points: List<android.graphics.PointF>,
        style: ShapeStyle = ShapeStyle(),
        transform: Transform = Transform.None
    ): Int? = addShape(ShapeType.Polygon(points, style), position, transform)

    fun addPolyline(
        position: Anchor,
        points: List<android.graphics.PointF>,
        style: ShapeStyle = ShapeStyle(),
        transform: Transform = Transform.None
    ): Int? = addShape(ShapeType.Polyline(points, style), position, transform)

    fun removeShape(shapeId: Int) {
        composeShapePathCache.remove(shapeId)
        mapEngine?.removeShape(shapeId)
        shapeRevision++
    }

    fun clearShapes() {
        composeShapePathCache.clear()
        mapEngine?.clearShapes()
        shapeRevision++
    }

    fun setRegionColor(regionId: String, color: Color) {
        regionColorOverrides = regionColorOverrides + (regionId to color)
        mapEngine?.setRegionColor(regionId, color.toArgb())
    }

    fun clearRegionColor(regionId: String) {
        regionColorOverrides = regionColorOverrides - regionId
        mapEngine?.clearRegionColor(regionId)
    }

    fun clearRegionColors() {
        regionColorOverrides = emptyMap()
        mapEngine?.clearRegionColors()
    }

    fun selectRegion(regionId: String, animate: Boolean = true) {
        mapEngine?.selectRegion(regionId, animate)
    }

    fun selectRegions(regionIds: List<String>, animate: Boolean = true) {
        mapEngine?.selectRegions(regionIds, animate)
    }

    fun deselectRegion(regionId: String, animate: Boolean = true) {
        mapEngine?.deselectRegion(regionId, animate)
    }

    fun clearSelection(animate: Boolean = true) {
        mapEngine?.clearSelection(animate)
    }

    suspend fun zoomTo(ratio: Float, smooth: Boolean = true) {
        val maxMapZoom = maxZoom
        val animDuration = animationDurationMs

        val targetScale = 1f + ratio.coerceIn(0f, 1f) * (maxMapZoom - 1f)
        val z = if (scale > 0f) targetScale / scale else 1f
        val targetOffset = offset * z
        
        if (smooth) {
            val spec = tween<Float>(durationMillis = animDuration.toInt())
            val offsetSpec = tween<Offset>(durationMillis = animDuration.toInt())
            coroutineScope {
                launch { _scale.animateTo(targetScale, animationSpec = spec) }
                launch { _offset.animateTo(targetOffset, animationSpec = offsetSpec) }
            }
        } else {
            _scale.snapTo(targetScale)
            _offset.snapTo(targetOffset)
            // make sure we stay in limits
        }
    }

    suspend fun panTo(regionId: String, targetZoom: Float = scale, smooth: Boolean = true) {
        val md = mapData ?: return
        val m = viewportToViewMatrix ?: return
        val vs = viewSize ?: return
        val engine = mapEngine
        
        val mapRegion = md.regions.find { it.id.equals(regionId, ignoreCase = true) } ?: return
        val unionRect = RectF()
        mapRegion.paths.forEach { path ->
            val rect = RectF()
            path.computeBounds(rect, true)
            if (unionRect.isEmpty) unionRect.set(rect)
            else unionRect.union(rect)
        }
        
        val pts = floatArrayOf(unionRect.centerX(), unionRect.centerY())
        m.mapPoints(pts)
        val viewX = pts[0]
        val viewY = pts[1]
        
        val maxMapZoom = maxZoom
        val clampedTargetZoom = targetZoom.coerceIn(1f, maxMapZoom)
        
        val targetX = (vs.width / 2f - viewX) * clampedTargetZoom
        val targetY = (vs.height / 2f - viewY) * clampedTargetZoom
        
        val maxX = vs.width * (clampedTargetZoom - 1f) / 2f
        val maxY = vs.height * (clampedTargetZoom - 1f) / 2f
        
        val targetOffset = Offset(
            targetX.coerceIn(-maxX, maxX),
            targetY.coerceIn(-maxY, maxY)
        )

        if (smooth) {
            val duration = animationDurationMs.toInt()
            val spec = tween<Float>(durationMillis = duration)
            val offsetSpec = tween<Offset>(durationMillis = duration)
            coroutineScope {
                launch { _scale.animateTo(clampedTargetZoom, animationSpec = spec) }
                launch { _offset.animateTo(targetOffset, animationSpec = offsetSpec) }
            }
        } else {
            _scale.snapTo(clampedTargetZoom)
            _offset.snapTo(targetOffset)
        }
    }

    internal suspend fun updateScale(newScale: Float) {
        val maxMapZoom = maxZoom
        _scale.snapTo(newScale.coerceIn(1f, maxMapZoom))
    }

    internal suspend fun updateOffset(newOffset: Offset, size: IntSize) {
        val maxX = size.width * (scale - 1) / 2
        val maxY = size.height * (scale - 1) / 2
        _offset.snapTo(Offset(
            newOffset.x.coerceIn(-maxX, maxX),
            newOffset.y.coerceIn(-maxY, maxY)
        ))
    }
}

@Composable
fun rememberInteractiveMapState(
    initialScale: Float = 1f,
    initialOffset: Offset = Offset.Zero,
    initialSelectionMode: SelectionMode = SelectionMode.Single,
    initialInteractionEnabled: Boolean = true,
    initialMaxZoom: Float = 14f,
    initialAnimationDurationMs: Long = 300L
): InteractiveMapState {
    return remember { 
        InteractiveMapState(
            initialScale = initialScale,
            initialOffset = initialOffset,
            initialSelectionMode = initialSelectionMode,
            initialInteractionEnabled = initialInteractionEnabled,
            initialMaxZoom = initialMaxZoom,
            initialAnimationDurationMs = initialAnimationDurationMs
        )
    }
}

@Composable
fun InteractiveMap(
    mapData: com.nezih.map.core.provider.VectorMap,
    modifier: Modifier = Modifier,
    state: InteractiveMapState = rememberInteractiveMapState(),
    selectedColor: Color = Color(0xFF4CAF50),
    defaultColor: Color = Color(0xFFE7E7E7),
    borderColor: Color = Color.Gray,
    onMapLoaded: () -> Unit = {},
    onSelectionChanged: (List<Region>) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val parsedMap by produceState<MapData?>(null, mapData) {
        value = withContext(Dispatchers.IO) {
            MapProvider.loadMap(context, mapData)
        }
    }
    val md = parsedMap ?: return

    val currentOnMapLoaded by rememberUpdatedState(onMapLoaded)
    LaunchedEffect(md) {
        currentOnMapLoaded()
    }

    state.context = context
    val mapEngine = remember { MapEngine() }
    val coroutineScope = rememberCoroutineScope()
    
    // One Animatable<Color> per region, allocated once per map. Colors are resolved
    // outside composition via snapshotFlow so that selection/override changes only
    // redraw the content Canvas — they do not recompose InteractiveMap.
    val regionColorAnimatables = remember(md) {
        md.regions.associate { it.id to Animatable(defaultColor) }
    }

    LaunchedEffect(md, selectedColor, defaultColor) {
        snapshotFlow {
            Triple(
                state.selectedRegions.mapTo(HashSet(state.selectedRegions.size)) { it.id },
                state.regionColorOverrides,
                state.animateNextSelection
            )
        }.collect { (selectedIds, overrides, animate) ->
            val durationMs = state.animationDurationMs.toInt()
            for (region in md.regions) {
                val animatable = regionColorAnimatables[region.id] ?: continue
                val override = overrides[region.id]
                val target = override
                    ?: if (region.id in selectedIds) selectedColor else defaultColor
                if (animatable.targetValue == target) continue
                val shouldAnimate = animate && override == null
                launch {
                    if (shouldAnimate) animatable.animateTo(target, tween(durationMs))
                    else animatable.snapTo(target)
                }
            }
        }
    }

    state.mapEngine = mapEngine
    mapEngine.selectionMode = state.selectionMode
    
    // Sync engine state with composition synchronously
    remember(md) {
        mapEngine.mapData = md
        state.mapData = md
        mapEngine.onSelectionChanged = { regions, animate ->
            state.animateNextSelection = animate
            state.selectedRegions = regions
            onSelectionChanged(regions)
        }
        true
    }

    val mapSizeModifier = remember(md.viewportWidth, md.viewportHeight) {
        MapSizeModifier(md.viewportWidth, md.viewportHeight)
    }

    val textPaint = remember { TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val labelPaint = remember { TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val overlayMatrix = remember { AndroidMatrix() }

    // Compose-native pulse animation. Reading pulseFraction inside a draw lambda
    // causes a draw-phase invalidation (redraw only, no recomposition).
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseFraction by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing)
        ),
        label = "pulseFraction"
    )

    Box(
        modifier = modifier
            .then(mapSizeModifier)
            .pointerInput(md, state.interactionEnabled) {
                if (!state.interactionEnabled) return@pointerInput
                detectTransformGestures { centroid, pan, zoom, _ ->
                    coroutineScope.launch {
                        val maxMapZoom = state.maxZoom
                        val oldScale = state.scale
                        val newScale = (oldScale * zoom).coerceIn(1f, maxMapZoom)
                        val z = newScale / oldScale

                        val center = Offset(size.width / 2f, size.height / 2f)
                        val newOffset = state.offset * z + pan + (centroid - center) * (1f - z)

                        state.updateScale(newScale)
                        state.updateOffset(newOffset, size)
                    }
                }
            }
            .pointerInput(md) {
                detectTapGestures { tapOffset ->
                    val viewportToViewMatrix = mapEngine.getViewportMatrix(size.width.toFloat(), size.height.toFloat())

                    val fullMatrix = AndroidMatrix(viewportToViewMatrix)
                    fullMatrix.postScale(state.scale, state.scale, size.width / 2f, size.height / 2f)
                    fullMatrix.postTranslate(state.offset.x, state.offset.y)

                    val viewToViewportMatrix = AndroidMatrix()
                    fullMatrix.invert(viewToViewportMatrix)

                    val pts = floatArrayOf(tapOffset.x, tapOffset.y)
                    viewToViewportMatrix.mapPoints(pts)

                    mapEngine.handleTouch(pts[0], pts[1])
                }
            }
    ) {
        // Content layer — map regions; redraws only on color or transform changes
        Canvas(modifier = Modifier.matchParentSize()) {
            val viewportToViewMatrix = mapEngine.getViewportMatrix(size.width, size.height)

            state.viewSize = IntSize(size.width.toInt(), size.height.toInt())
            state.viewportToViewMatrix = viewportToViewMatrix

            withTransform({
                translate(state.offset.x, state.offset.y)
                scale(state.scale, state.scale, pivot = center)

                val m = ComposeMatrix()
                m.setFrom(viewportToViewMatrix)
                transform(m)
            }) {
                md.regions.forEach { region ->
                    val color = regionColorAnimatables[region.id]?.value ?: defaultColor
                    val pathsToDraw = state.composePathCache[region.id] ?: emptyList()
                    pathsToDraw.forEach { composePath ->
                        drawPath(path = composePath, color = color)
                        drawPath(
                            path = composePath,
                            color = borderColor,
                            style = Stroke(width = 1f / state.scale)
                        )
                    }
                }

                // Shapes — drawn in viewport space so they scale with the map.
                // Cull radius + visible-rect test culls off-screen shapes; per-shape
                // path/bounds are pre-computed in the engine, no per-frame allocation.
                state.shapeRevision
                if (mapEngine.shapes.isNotEmpty()) {
                    val visRect = RectF(0f, 0f, size.width, size.height)
                    val viewToViewport = AndroidMatrix()
                    val fullM = AndroidMatrix(viewportToViewMatrix)
                    fullM.postScale(state.scale, state.scale, center.x, center.y)
                    fullM.postTranslate(state.offset.x, state.offset.y)
                    fullM.invert(viewToViewport)
                    viewToViewport.mapRect(visRect)

                    for (shape in mapEngine.shapes) {
                        val anchor = mapEngine.getShapeViewportPosition(shape) ?: continue
                        val render = mapEngine.getShapeRenderData(shape.id) ?: continue
                        val dx = anchor.x + shape.transform.translationX
                        val dy = anchor.y + shape.transform.translationY
                        val r = render.cullRadius
                        if (dx + r < visRect.left || dx - r > visRect.right ||
                            dy + r < visRect.top || dy - r > visRect.bottom) continue

                        withTransform({
                            translate(dx, dy)
                            if (shape.transform.rotation != 0f) rotate(shape.transform.rotation, pivot = Offset.Zero)
                        }) {
                            when (val type = shape.type) {
                                is ShapeType.Circle -> {
                                    val s = type.style
                                    if (Color(s.fillColor).alpha > 0f) {
                                        drawCircle(
                                            color = Color(s.fillColor),
                                            radius = type.radius,
                                            center = Offset.Zero
                                        )
                                    }
                                    if (s.strokeWidth > 0f && Color(s.strokeColor).alpha > 0f) {
                                        drawCircle(
                                            color = Color(s.strokeColor),
                                            radius = type.radius,
                                            center = Offset.Zero,
                                            style = Stroke(width = s.strokeWidth)
                                        )
                                    }
                                }
                                is ShapeType.Rectangle -> {
                                    val hw = type.width / 2f
                                    val hh = type.height / 2f
                                    val s = type.style
                                    val cr = type.cornerRadius
                                    val topLeft = Offset(-hw, -hh)
                                    val rectSize = ComposeSize(type.width, type.height)
                                    if (Color(s.fillColor).alpha > 0f) {
                                        if (cr > 0f) drawRoundRect(
                                            color = Color(s.fillColor),
                                            topLeft = topLeft,
                                            size = rectSize,
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cr, cr)
                                        ) else drawRect(
                                            color = Color(s.fillColor),
                                            topLeft = topLeft,
                                            size = rectSize
                                        )
                                    }
                                    if (s.strokeWidth > 0f && Color(s.strokeColor).alpha > 0f) {
                                        if (cr > 0f) drawRoundRect(
                                            color = Color(s.strokeColor),
                                            topLeft = topLeft,
                                            size = rectSize,
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cr, cr),
                                            style = Stroke(width = s.strokeWidth)
                                        ) else drawRect(
                                            color = Color(s.strokeColor),
                                            topLeft = topLeft,
                                            size = rectSize,
                                            style = Stroke(width = s.strokeWidth)
                                        )
                                    }
                                }
                                is ShapeType.Polygon -> {
                                    val path = state.composeShapePathCache[shape.id]
                                    if (path != null) {
                                        val s = type.style
                                        if (Color(s.fillColor).alpha > 0f) {
                                            drawPath(path = path, color = Color(s.fillColor))
                                        }
                                        if (s.strokeWidth > 0f && Color(s.strokeColor).alpha > 0f) {
                                            drawPath(
                                                path = path,
                                                color = Color(s.strokeColor),
                                                style = Stroke(width = s.strokeWidth)
                                            )
                                        }
                                    }
                                }
                                is ShapeType.Polyline -> {
                                    val path = state.composeShapePathCache[shape.id]
                                    if (path != null) {
                                        val s = type.style
                                        if (s.strokeWidth > 0f && Color(s.strokeColor).alpha > 0f) {
                                            drawPath(
                                                path = path,
                                                color = Color(s.strokeColor),
                                                style = Stroke(width = s.strokeWidth)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Label markers — drawn in viewport space so they scale with the map
                state.markerRevision
                val nCanvas = drawContext.canvas.nativeCanvas
                for (marker in mapEngine.markers) {
                    val label = marker.type as? MarkerType.Label ?: continue
                    labelPaint.color = label.color
                    labelPaint.typeface = label.typeface
                    labelPaint.textAlign = android.graphics.Paint.Align.CENTER

                    when (val size = label.size) {
                        is LabelSize.Fixed -> {
                            labelPaint.textSize = size.textSize
                            val pos = mapEngine.getMarkerViewportPosition(marker) ?: continue
                            val dx = pos.x + marker.transform.translationX
                            val dy = pos.y + marker.transform.translationY
                            nCanvas.save()
                            if (marker.transform.rotation != 0f) nCanvas.rotate(marker.transform.rotation, dx, dy)
                            nCanvas.drawText(label.text, dx, dy + labelPaint.textSize / 3f, labelPaint)
                            nCanvas.restore()
                        }
                        is LabelSize.Bounds -> {
                            labelPaint.textSize = 30f
                            val pos = mapEngine.getMarkerViewportPosition(marker) ?: continue
                            val dx = pos.x + marker.transform.translationX
                            val dy = pos.y + marker.transform.translationY
                            val measuredWidth = labelPaint.measureText(label.text)
                            val measuredHeight = labelPaint.textSize
                            val bw = size.width
                            val bh = size.height
                            val scaleX = if (bw != null) bw / measuredWidth else Float.MAX_VALUE
                            val scaleY = if (bh != null) bh / measuredHeight else Float.MAX_VALUE
                            val s = minOf(scaleX, scaleY)
                            nCanvas.save()
                            if (marker.transform.rotation != 0f) nCanvas.rotate(marker.transform.rotation, dx, dy)
                            nCanvas.scale(s, s, dx, dy)
                            nCanvas.drawText(label.text, dx, dy + labelPaint.textSize / 3f, labelPaint)
                            nCanvas.restore()
                        }
                        is LabelSize.FitRegion -> {
                            val regionPos = marker.position as? Anchor.Region ?: continue
                            val bounds = mapEngine.getMainlandRegionBounds(regionPos.regionId) ?: continue
                            labelPaint.textSize = 30f
                            val measuredWidth = labelPaint.measureText(label.text)
                            val measuredHeight = labelPaint.textSize
                            val s = minOf(bounds.width() / measuredWidth, bounds.height() / measuredHeight)
                            val cx = bounds.centerX() + marker.transform.translationX
                            val cy = bounds.centerY() + marker.transform.translationY
                            nCanvas.save()
                            if (marker.transform.rotation != 0f) nCanvas.rotate(marker.transform.rotation, cx, cy)
                            nCanvas.scale(s, s, cx, cy)
                            nCanvas.drawText(label.text, cx, cy + labelPaint.textSize / 3f, labelPaint)
                            nCanvas.restore()
                        }
                    }
                }
            }
        }

        // Overlay layer — markers and future animated drawables; redraws independently
        Canvas(modifier = Modifier.matchParentSize()) {
            state.markerRevision

            val viewportToViewMatrix = mapEngine.getViewportMatrix(size.width, size.height)
            overlayMatrix.set(viewportToViewMatrix)
            overlayMatrix.postScale(state.scale, state.scale, center.x, center.y)
            overlayMatrix.postTranslate(state.offset.x, state.offset.y)

            val displayMetrics = context.resources.displayMetrics
            val pulseSizePx = 32f * displayMetrics.density
            for (marker in mapEngine.markers) {
                if (marker.type is MarkerType.Label) continue
                if (!state.resolvedDrawables.containsKey(marker.id)) continue
                val drawable = state.resolvedDrawables[marker.id]
                val isPulse = marker.type is MarkerType.Pulse
                val pos = mapEngine.getMarkerViewportPosition(marker) ?: continue
                val pts = floatArrayOf(pos.x + marker.transform.translationX, pos.y + marker.transform.translationY)
                overlayMatrix.mapPoints(pts)
                val screenX = pts[0]
                val screenY = pts[1]

                val margin = when {
                    drawable != null -> maxOf(drawable.intrinsicWidth, drawable.intrinsicHeight).toFloat()
                    isPulse -> pulseSizePx
                    else -> 0f
                }
                if (screenX + margin < 0 || screenX - margin > size.width ||
                    screenY + margin < 0 || screenY - margin > size.height) continue

                val nativeCanvas = drawContext.canvas.nativeCanvas
                nativeCanvas.save()
                if (marker.transform.rotation != 0f) nativeCanvas.rotate(marker.transform.rotation, screenX, screenY)

                if (drawable != null) {
                    val w = drawable.intrinsicWidth
                    val h = drawable.intrinsicHeight
                    drawable.setBounds(
                        (screenX - w / 2f).toInt(),
                        (screenY - h / 2f).toInt(),
                        (screenX + w / 2f).toInt(),
                        (screenY + h / 2f).toInt()
                    )
                    drawable.draw(nativeCanvas)
                } else if (isPulse) {
                    val pulseType = marker.type as MarkerType.Pulse
                    val pulseColor = Color(pulseType.color)
                    val maxRadius = pulseSizePx / 2f
                    val centerRadius = maxRadius * 0.3f
                    val pulseRadius = centerRadius + (maxRadius - centerRadius) * pulseFraction
                    drawCircle(
                        color = pulseColor.copy(alpha = (1f - pulseFraction) * (150f / 255f)),
                        radius = pulseRadius,
                        center = Offset(screenX, screenY)
                    )
                    drawCircle(
                        color = pulseColor,
                        radius = centerRadius,
                        center = Offset(screenX, screenY)
                    )
                }

                val overlayText: String?
                val overlayTextColor: Int
                val overlayTextSize: Float
                val overlayTypeface: android.graphics.Typeface?
                when (val type = marker.type) {
                    is MarkerType.Pulse -> { overlayText = type.text; overlayTextColor = type.textColor; overlayTextSize = type.textSize; overlayTypeface = type.typeface }
                    is MarkerType.Custom -> { overlayText = type.text; overlayTextColor = type.textColor; overlayTextSize = type.textSize; overlayTypeface = type.typeface }
                    else -> { nativeCanvas.restore(); continue }
                }
                if (overlayText != null) {
                    textPaint.color = overlayTextColor
                    textPaint.textSize = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_SP, overlayTextSize, displayMetrics
                    )
                    textPaint.typeface = overlayTypeface
                    textPaint.textAlign = android.graphics.Paint.Align.CENTER
                    val textY = when {
                        drawable != null -> screenY + textPaint.textSize
                        isPulse -> screenY + textPaint.textSize + pulseSizePx / 2f
                        else -> screenY + textPaint.textSize / 3f
                    }
                    nativeCanvas.drawText(overlayText, screenX, textY, textPaint)
                }
                nativeCanvas.restore()
            }
        }
    }
}

private class MapSizeModifier(
    private val mapWidth: Float,
    private val mapHeight: Float
) : LayoutModifier {

    private val aspect = mapWidth / mapHeight

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val desiredW = mapWidth.roundToInt()
        val desiredH = mapHeight.roundToInt()

        val w: Int
        val h: Int

        val hasFixedWidth = constraints.hasFixedWidth
        val hasFixedHeight = constraints.hasFixedHeight

        if (hasFixedWidth && hasFixedHeight) {
            w = constraints.maxWidth
            h = constraints.maxHeight
        } else if (hasFixedWidth) {
            w = constraints.maxWidth
            h = (w / aspect).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        } else if (hasFixedHeight) {
            h = constraints.maxHeight
            w = (h * aspect).roundToInt().coerceIn(constraints.minWidth, constraints.maxWidth)
        } else {
            // Both flexible — fit within max constraints keeping aspect ratio
            val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else desiredW
            val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else desiredH
            val fitByWidth = maxW.toFloat() / aspect
            if (fitByWidth <= maxH) {
                w = maxW
                h = fitByWidth.roundToInt().coerceAtLeast(constraints.minHeight)
            } else {
                h = maxH
                w = (maxH * aspect).roundToInt().coerceAtLeast(constraints.minWidth)
            }
        }

        val placeable = measurable.measure(Constraints.fixed(w, h))
        return layout(w, h) {
            placeable.placeRelative(0, 0)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurable: IntrinsicMeasurable,
        height: Int
    ): Int = if (height != Constraints.Infinity) (height * aspect).roundToInt()
             else mapWidth.roundToInt()

    override fun IntrinsicMeasureScope.minIntrinsicHeight(
        measurable: IntrinsicMeasurable,
        width: Int
    ): Int = if (width != Constraints.Infinity) (width / aspect).roundToInt()
             else mapHeight.roundToInt()

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurable: IntrinsicMeasurable,
        height: Int
    ): Int = minIntrinsicWidth(measurable, height)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(
        measurable: IntrinsicMeasurable,
        width: Int
    ): Int = minIntrinsicHeight(measurable, width)
}

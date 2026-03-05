package com.nezih.map.compose

import android.text.TextPaint
import android.util.TypedValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.runtime.withFrameNanos
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import com.nezih.map.core.engine.MapEngine
import com.nezih.map.core.model.LabelSize
import com.nezih.map.core.model.MarkerPosition
import com.nezih.map.core.model.MarkerTransform
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.PulseDrawable
import com.nezih.map.core.model.Region
import com.nezih.map.core.model.MapData
import com.nezih.map.core.model.SelectionMode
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
    internal var overlayAnimationTick by mutableIntStateOf(0)
    internal var isOverlayAnimating by mutableStateOf(false)
    internal var context: android.content.Context? = null

    // Resolved drawable per marker ID (null = text-only marker)
    internal val resolvedDrawables = mutableMapOf<Int, android.graphics.drawable.Drawable?>()

    private fun resolveDrawable(type: MarkerType): android.graphics.drawable.Drawable? {
        return when (type) {
            is MarkerType.Pulse -> {
                val ctx = context ?: return null
                val sizePx = (32 * ctx.resources.displayMetrics.density).toInt()
                PulseDrawable(type.color, sizePx = sizePx)
            }
            is MarkerType.Custom -> type.drawable
            is MarkerType.Label -> null
        }
    }

    fun addMarker(
        type: MarkerType,
        position: MarkerPosition,
        transform: MarkerTransform = MarkerTransform.None
    ): Int? {
        val engine = mapEngine ?: return null
        val resolved = resolveDrawable(type)
        val markerId = engine.addMarker(type, position, transform) ?: return null
        resolvedDrawables[markerId] = resolved
        markerRevision++
        if (resolved is PulseDrawable) isOverlayAnimating = true
        return markerId
    }

    fun removeMarker(markerId: Int) {
        val wasAnimated = resolvedDrawables[markerId] is PulseDrawable
        resolvedDrawables.remove(markerId)
        mapEngine?.removeMarker(markerId)
        markerRevision++
        if (wasAnimated) {
            isOverlayAnimating = resolvedDrawables.values.any { it is PulseDrawable }
        }
    }

    fun clearMarkers() {
        resolvedDrawables.clear()
        mapEngine?.clearMarkers()
        markerRevision++
        isOverlayAnimating = false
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
    
    val selectedIds = state.selectedRegions.map { it.id }.toSet()
    val colorOverrides = state.regionColorOverrides
    val regionColors = md.regions.associate { region ->
        key(region.id) {
            val override = colorOverrides[region.id]
            val isSelected = selectedIds.contains(region.id)
            val targetColor = override ?: if (isSelected) selectedColor else defaultColor

            val doAnimate = state.animateNextSelection && override == null
            val color by animateColorAsState(
                targetValue = targetColor,
                animationSpec = if (doAnimate) tween(state.animationDurationMs.toInt()) else snap(),
                label = "colorAnim_${region.id}"
            )

            region.id to color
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

    // Continuously invalidate overlay when animated drawables are present
    if (state.isOverlayAnimating) {
        LaunchedEffect(Unit) {
            while (true) {
                withFrameNanos { }
                state.overlayAnimationTick++
            }
        }
    }

    val mapSizeModifier = remember(md.viewportWidth, md.viewportHeight) {
        MapSizeModifier(md.viewportWidth, md.viewportHeight)
    }

    val textPaint = remember { TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val labelPaint = remember { TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val overlayMatrix = remember { AndroidMatrix() }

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
                    val color = regionColors[region.id] ?: defaultColor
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
                            val regionPos = marker.position as? MarkerPosition.Region ?: continue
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
            state.overlayAnimationTick

            val viewportToViewMatrix = mapEngine.getViewportMatrix(size.width, size.height)
            overlayMatrix.set(viewportToViewMatrix)
            overlayMatrix.postScale(state.scale, state.scale, center.x, center.y)
            overlayMatrix.postTranslate(state.offset.x, state.offset.y)

            val displayMetrics = context.resources.displayMetrics
            for (marker in mapEngine.markers) {
                if (marker.type is MarkerType.Label) continue
                if (!state.resolvedDrawables.containsKey(marker.id)) continue
                val drawable = state.resolvedDrawables[marker.id]
                val pos = mapEngine.getMarkerViewportPosition(marker) ?: continue
                val pts = floatArrayOf(pos.x + marker.transform.translationX, pos.y + marker.transform.translationY)
                overlayMatrix.mapPoints(pts)
                val screenX = pts[0]
                val screenY = pts[1]

                val margin = maxOf(drawable?.intrinsicWidth ?: 0, drawable?.intrinsicHeight ?: 0).toFloat()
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
                    val textY = if (drawable != null) screenY + textPaint.textSize else screenY + textPaint.textSize / 3f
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

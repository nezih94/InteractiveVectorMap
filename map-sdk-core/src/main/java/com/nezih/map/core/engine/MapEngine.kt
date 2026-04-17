package com.nezih.map.core.engine

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import androidx.annotation.ColorInt
import com.nezih.map.core.model.MapData
import com.nezih.map.core.model.MapMarker
import com.nezih.map.core.model.MapRegion
import com.nezih.map.core.model.MapShape
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.Transform
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.PositionScope
import com.nezih.map.core.model.Region
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.model.ShapeType
import android.graphics.Region as AndroidRegion
import kotlin.math.sqrt

class MapEngine {

    var mapData: MapData? = null
        set(value) {
            if (field == value) return
            field = value
            _selectedRegions.clear()
            computeRegions()
        }

    var selectionMode: SelectionMode = SelectionMode.Single
        set(value) {
            if (field == value) return
            field = value
            // We no longer clear selections when the mode changes
        }

    val regions: List<Region>
        get() = mapData?.regions?.map { Region(it.id, it.name) } ?: emptyList()

    val selectedRegions: Set<MapRegion>
        get() = _selectedRegions.toSet()

    private val _selectedRegions = mutableSetOf<MapRegion>()

    private val regionPaths = mutableMapOf<MapRegion, List<Path>>()
    private val regionBounds = mutableMapOf<MapRegion, RectF>()
    private val mainlandBoundsCache = mutableMapOf<String, RectF>()
    private val markerPositionCache = mutableMapOf<Int, PointF>()
    
    private val _regionColorOverrides = mutableMapOf<String, Int>()
    val regionColorOverrides: Map<String, Int>
        get() = _regionColorOverrides.toMap()

    private var nextMarkerId = 0
    private val _markers = mutableListOf<MapMarker>()
    val markers: List<MapMarker>
        get() = _markers

    var onMarkersChanged: (() -> Unit)? = null

    private var nextShapeId = 0
    private val _shapes = mutableListOf<MapShape>()
    val shapes: List<MapShape>
        get() = _shapes

    /**
     * Per-shape pre-computed render data. Computed once at add-time so the
     * draw loop can stay allocation-free even with many shapes.
     *
     * - [path]      pre-built [Path] for polygon/polyline (null for circle/rect)
     * - [localBounds] AABB in shape-local space (anchor at origin)
     * - [cullRadius]  bounding-circle radius around the anchor (rotation-safe)
     */
    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    data class ShapeRenderData(
        val path: Path?,
        val localBounds: RectF,
        val cullRadius: Float
    )

    private val shapeRenderCache = mutableMapOf<Int, ShapeRenderData>()
    private val shapePositionCache = mutableMapOf<Int, PointF>()

    var onShapesChanged: (() -> Unit)? = null

    var onSelectionChanged: ((List<Region>, Boolean) -> Unit)? = null

    fun setRegionColor(regionId: String, @ColorInt color: Int) {
        _regionColorOverrides[regionId] = color
    }

    fun clearRegionColor(regionId: String) {
        _regionColorOverrides.remove(regionId)
    }

    fun clearRegionColors() {
        _regionColorOverrides.clear()
    }

    private fun notifySelectionChanged(animate: Boolean = true) {
        onSelectionChanged?.invoke(
            _selectedRegions.map { Region(it.id, it.name) },
            animate
        )
    }

    private fun computeRegions() {
        regionPaths.clear()
        regionBounds.clear()
        mainlandBoundsCache.clear()
        markerPositionCache.clear()
        shapePositionCache.clear()
        val data = mapData ?: return

        for (region in data.regions) {
            regionPaths[region] = region.paths
            val bounds = RectF()
            for (path in region.paths) {
                val pathBounds = RectF()
                path.computeBounds(pathBounds, true)
                bounds.union(pathBounds)
            }
            regionBounds[region] = bounds

            val firstPath = region.paths.firstOrNull()
            if (firstPath != null) {
                val mainlandBounds = RectF()
                firstPath.computeBounds(mainlandBounds, true)
                mainlandBoundsCache[region.id.lowercase()] = mainlandBounds
            }
        }
    }

    /**
     * Finds a region at the given viewport coordinates.
     */
    fun findRegionAt(x: Float, y: Float): MapRegion? {
        val data = mapData ?: return null
        
        // Check bounds first for optimization
        for (region in data.regions) {
            val bounds = regionBounds[region] ?: continue
            if (!bounds.contains(x, y)) continue
            
            // Precise hit detection
            for (path in regionPaths[region] ?: emptyList()) {
                if (isPointInPath(path, x, y)) {
                    return region
                }
            }
        }
        return null
    }

    private fun isPointInPath(path: Path, x: Float, y: Float): Boolean {
        val rect = RectF()
        path.computeBounds(rect, true)
        val region = AndroidRegion()
        region.setPath(path, AndroidRegion(
            rect.left.toInt(),
            rect.top.toInt(),
            rect.right.toInt(),
            rect.bottom.toInt()
        ))
        return region.contains(x.toInt(), y.toInt())
    }

    fun handleTouch(x: Float, y: Float): Boolean {
        val clickedRegion = findRegionAt(x, y)
        if (clickedRegion == null) {
            return false
        }

        when (selectionMode) {
            SelectionMode.Single -> {
                if (_selectedRegions.size == 1 && _selectedRegions.contains(clickedRegion)) {
                    return false
                }
                _selectedRegions.clear()
                _selectedRegions.add(clickedRegion)
                notifySelectionChanged()
                return true
            }
            SelectionMode.Multiple -> {
                if (_selectedRegions.contains(clickedRegion)) {
                    _selectedRegions.remove(clickedRegion)
                } else {
                    _selectedRegions.add(clickedRegion)
                }
                notifySelectionChanged()
                return true
            }
            SelectionMode.None -> {
                return false
            }
        }
    }

    fun selectRegion(regionId: String, animate: Boolean = true): Boolean {
        val mapRegion = mapData?.regions?.find { it.id.equals(regionId, ignoreCase = true) } ?: return false
        
        when (selectionMode) {
            SelectionMode.Single -> {
                if (_selectedRegions.size == 1 && _selectedRegions.contains(mapRegion)) return false
                _selectedRegions.clear()
                _selectedRegions.add(mapRegion)
            }
            SelectionMode.Multiple, SelectionMode.None -> {
                if (_selectedRegions.contains(mapRegion)) return false
                _selectedRegions.add(mapRegion)
            }
        }
        notifySelectionChanged(animate)
        return true
    }

    fun selectRegions(regionIds: List<String>, animate: Boolean = true): Boolean {
        if (selectionMode == SelectionMode.Single && regionIds.size > 1) return false
        
        var changed = false
        for (regionId in regionIds) {
            val mapRegion = mapData?.regions?.find { it.id.equals(regionId, ignoreCase = true) } ?: continue
            if (selectionMode == SelectionMode.Single) {
                if (_selectedRegions.size == 1 && _selectedRegions.contains(mapRegion)) continue
                _selectedRegions.clear()
                _selectedRegions.add(mapRegion)
                changed = true
                break
            } else {
                if (!_selectedRegions.contains(mapRegion)) {
                    _selectedRegions.add(mapRegion)
                    changed = true
                }
            }
        }
        if (changed) {
            notifySelectionChanged(animate)
        }
        return changed
    }

    fun deselectRegion(regionId: String, animate: Boolean = true): Boolean {
        val mapRegion = mapData?.regions?.find { it.id.equals(regionId, ignoreCase = true) } ?: return false
        if (_selectedRegions.remove(mapRegion)) {
            notifySelectionChanged(animate)
            return true
        }
        return false
    }

    fun clearSelection(animate: Boolean = true) {
        if (_selectedRegions.isNotEmpty()) {
            _selectedRegions.clear()
            notifySelectionChanged(animate)
        }
    }

    fun addMarker(
        type: MarkerType,
        position: Anchor,
        transform: Transform = Transform.None
    ): Int? {
        when (position) {
            is Anchor.Region -> {
                val region = mapData?.regions?.find { it.id.equals(position.regionId, ignoreCase = true) } ?: return null
                if (regionBounds[region] == null) return null
            }
            is Anchor.Map -> {
                mapData ?: return null
            }
        }
        val marker = MapMarker(nextMarkerId++, position, type, transform)
        _markers.add(marker)
        markerPositionCache.remove(marker.id)
        onMarkersChanged?.invoke()
        return marker.id
    }

    fun removeMarker(markerId: Int) {
        if (_markers.removeAll { it.id == markerId }) {
            markerPositionCache.remove(markerId)
            onMarkersChanged?.invoke()
        }
    }

    fun clearMarkers() {
        if (_markers.isNotEmpty()) {
            _markers.clear()
            markerPositionCache.clear()
            onMarkersChanged?.invoke()
        }
    }

    fun addShape(
        type: ShapeType,
        position: Anchor,
        transform: Transform = Transform.None
    ): Int? {
        when (position) {
            is Anchor.Region -> {
                val region = mapData?.regions?.find { it.id.equals(position.regionId, ignoreCase = true) } ?: return null
                if (regionBounds[region] == null) return null
            }
            is Anchor.Map -> {
                mapData ?: return null
            }
        }
        val shape = MapShape(nextShapeId++, position, type, transform)
        _shapes.add(shape)
        shapeRenderCache[shape.id] = computeShapeRenderData(type)
        shapePositionCache.remove(shape.id)
        onShapesChanged?.invoke()
        return shape.id
    }

    fun removeShape(shapeId: Int) {
        if (_shapes.removeAll { it.id == shapeId }) {
            shapeRenderCache.remove(shapeId)
            shapePositionCache.remove(shapeId)
            onShapesChanged?.invoke()
        }
    }

    fun clearShapes() {
        if (_shapes.isNotEmpty()) {
            _shapes.clear()
            shapeRenderCache.clear()
            shapePositionCache.clear()
            onShapesChanged?.invoke()
        }
    }

    fun getShapeViewportPosition(shape: MapShape): PointF? {
        shapePositionCache[shape.id]?.let { return it }
        val data = mapData ?: return null
        val result = when (val pos = shape.position) {
            is Anchor.Region -> {
                val bounds = getMainlandRegionBounds(pos.regionId) ?: return null
                val scope = PositionScope(bounds.width(), bounds.height())
                val point = pos.offset(scope)
                PointF(bounds.left + point.x, bounds.top + point.y)
            }
            is Anchor.Map -> {
                val scope = PositionScope(data.viewportWidth, data.viewportHeight)
                pos.offset(scope)
            }
        }
        shapePositionCache[shape.id] = result
        return result
    }

    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun getShapeRenderData(shapeId: Int): ShapeRenderData? = shapeRenderCache[shapeId]

    private fun computeShapeRenderData(type: ShapeType): ShapeRenderData {
        return when (type) {
            is ShapeType.Circle -> {
                val r = type.radius
                ShapeRenderData(
                    path = null,
                    localBounds = RectF(-r, -r, r, r),
                    cullRadius = r
                )
            }
            is ShapeType.Rectangle -> {
                val hw = type.width / 2f
                val hh = type.height / 2f
                ShapeRenderData(
                    path = null,
                    localBounds = RectF(-hw, -hh, hw, hh),
                    cullRadius = sqrt(hw * hw + hh * hh)
                )
            }
            is ShapeType.Polygon -> {
                val path = Path()
                val bounds = RectF()
                if (type.points.isNotEmpty()) {
                    path.moveTo(type.points[0].x, type.points[0].y)
                    for (i in 1 until type.points.size) {
                        path.lineTo(type.points[i].x, type.points[i].y)
                    }
                    path.close()
                    path.computeBounds(bounds, true)
                }
                ShapeRenderData(path = path, localBounds = bounds, cullRadius = boundsCullRadius(bounds))
            }
            is ShapeType.Polyline -> {
                val path = Path()
                val bounds = RectF()
                if (type.points.isNotEmpty()) {
                    path.moveTo(type.points[0].x, type.points[0].y)
                    for (i in 1 until type.points.size) {
                        path.lineTo(type.points[i].x, type.points[i].y)
                    }
                    path.computeBounds(bounds, true)
                }
                ShapeRenderData(path = path, localBounds = bounds, cullRadius = boundsCullRadius(bounds))
            }
        }
    }

    private fun boundsCullRadius(b: RectF): Float {
        val mx = maxOf(kotlin.math.abs(b.left), kotlin.math.abs(b.right))
        val my = maxOf(kotlin.math.abs(b.top), kotlin.math.abs(b.bottom))
        return sqrt(mx * mx + my * my)
    }

    fun getMainlandRegionBounds(regionId: String): RectF? {
        return mainlandBoundsCache[regionId.lowercase()]
    }

    fun getMarkerViewportPosition(marker: MapMarker): PointF? {
        markerPositionCache[marker.id]?.let { return it }
        val data = mapData ?: return null
        val result = when (val pos = marker.position) {
            is Anchor.Region -> {
                val bounds = getMainlandRegionBounds(pos.regionId) ?: return null
                val scope = PositionScope(bounds.width(), bounds.height())
                val point = pos.offset(scope)
                PointF(bounds.left + point.x, bounds.top + point.y)
            }
            is Anchor.Map -> {
                val scope = PositionScope(data.viewportWidth, data.viewportHeight)
                pos.offset(scope)
            }
        }
        markerPositionCache[marker.id] = result
        return result
    }

    fun getViewportMatrix(viewWidth: Float, viewHeight: Float): Matrix {
        val data = mapData ?: return Matrix()
        val matrix = Matrix()
        val scaleX = viewWidth / data.viewportWidth
        val scaleY = viewHeight / data.viewportHeight
        val scale = minOf(scaleX, scaleY)
        
        val offsetX = (viewWidth - data.viewportWidth * scale) / 2f
        val offsetY = (viewHeight - data.viewportHeight * scale) / 2f
        
        matrix.postScale(scale, scale)
        matrix.postTranslate(offsetX, offsetY)
        return matrix
    }
}

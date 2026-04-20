package com.nezihyilmaz.interactivevectormap.core.engine

import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import androidx.annotation.ColorInt
import com.nezihyilmaz.interactivevectormap.core.model.Anchor
import com.nezihyilmaz.interactivevectormap.core.model.MapData
import com.nezihyilmaz.interactivevectormap.core.model.MapMarker
import com.nezihyilmaz.interactivevectormap.core.model.MapPath
import com.nezihyilmaz.interactivevectormap.core.model.MapRegion
import com.nezihyilmaz.interactivevectormap.core.model.MapShape
import com.nezihyilmaz.interactivevectormap.core.model.PathEndpoint
import com.nezihyilmaz.interactivevectormap.core.model.PathStyle
import com.nezihyilmaz.interactivevectormap.core.model.MarkerType
import com.nezihyilmaz.interactivevectormap.core.model.PositionScope
import com.nezihyilmaz.interactivevectormap.core.model.Region
import com.nezihyilmaz.interactivevectormap.core.model.SelectionMode
import com.nezihyilmaz.interactivevectormap.core.model.ShapeType
import com.nezihyilmaz.interactivevectormap.core.model.Transform
import android.graphics.Region as AndroidRegion
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

class MapEngine {

    var mapData: MapData? = null
        set(value) {
            if (field == value) return
            field = value
            _selectedRegions.clear()
            _hiddenRegions.clear()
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

    private val _hiddenRegions = mutableSetOf<String>()
    val hiddenRegions: Set<String>
        get() = _hiddenRegions.toSet()

    var onRegionVisibilityChanged: ((String, Boolean) -> Unit)? = null

    fun isRegionHidden(regionId: String): Boolean =
        _hiddenRegions.contains(regionId.lowercase())

    fun hideRegion(regionId: String, animate: Boolean = true): Boolean {
        val region = mapData?.regions?.find { it.id.equals(regionId, ignoreCase = true) } ?: return false
        val key = region.id.lowercase()
        if (!_hiddenRegions.add(key)) return false
        val wasSelected = _selectedRegions.remove(region)
        onRegionVisibilityChanged?.invoke(region.id, false)
        if (wasSelected) notifySelectionChanged(animate)
        return true
    }

    fun showRegion(regionId: String): Boolean {
        val region = mapData?.regions?.find { it.id.equals(regionId, ignoreCase = true) } ?: return false
        val key = region.id.lowercase()
        if (!_hiddenRegions.remove(key)) return false
        onRegionVisibilityChanged?.invoke(region.id, true)
        return true
    }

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

    private var nextPathId = 0
    private val _paths = mutableListOf<MapPath>()
    val paths: List<MapPath>
        get() = _paths

    /**
     * Per-path pre-computed render data. Endpoints are resolved and the curve
     * is built into an [android.graphics.Path] once at add-time so the
     * per-frame draw stays allocation-free even with many paths.
     *
     * [dashEffect] is the static dash effect for non-animated dashed paths;
     * paths with [PathStyle.dashAnimation] build a fresh [DashPathEffect] each
     * frame instead (different phase per frame).
     */
    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    data class PathRenderData(
        val path: Path,
        val bounds: RectF,
        val dashEffect: DashPathEffect?
    )

    private val pathRenderCache = mutableMapOf<Int, PathRenderData>()

    var onPathsChanged: (() -> Unit)? = null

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
        val data = mapData
        if (data != null) {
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
        // Path endpoints depend on regions/markers; rebuild after the region
        // caches are populated so endpoint resolution sees the new map.
        rebuildAllPaths()
    }

    /**
     * Finds a region at the given viewport coordinates.
     */
    fun findRegionAt(x: Float, y: Float): MapRegion? {
        val data = mapData ?: return null
        
        // Check bounds first for optimization
        for (region in data.regions) {
            if (_hiddenRegions.contains(region.id.lowercase())) continue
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
        if (_hiddenRegions.contains(mapRegion.id.lowercase())) return false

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
        // A new marker can become the endpoint of an arc added later — that's
        // resolved at arc add-time, so nothing to invalidate here.
        onMarkersChanged?.invoke()
        return marker.id
    }

    fun removeMarker(markerId: Int) {
        if (_markers.removeAll { it.id == markerId }) {
            markerPositionCache.remove(markerId)
            invalidatePathsReferencingMarker(markerId)
            onMarkersChanged?.invoke()
        }
    }

    fun clearMarkers() {
        if (_markers.isNotEmpty()) {
            _markers.clear()
            markerPositionCache.clear()
            // Any path endpoint of kind Marker is now unresolvable.
            rebuildAllPaths()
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

    // ---- Paths --------------------------------------------------------------

    /**
     * Add a curved (or straight) line between two endpoints.
     *
     * Endpoints may be of any combination of [PathEndpoint] kinds — e.g. a
     * marker on one side and a region on the other.
     *
     * [curvature] is a signed fraction of the chord length used as the
     * perpendicular sag from the chord midpoint to the apex of the curve.
     * `0f` produces a straight line; positive/negative values bulge to
     * opposite sides of the chord.
     *
     * Returns the new path id, or `null` if either endpoint cannot be resolved
     * (unknown region id, unknown marker id, or no map data loaded).
     */
    fun addPath(
        from: PathEndpoint,
        to: PathEndpoint,
        style: PathStyle = PathStyle(),
        curvature: Float = 0f
    ): Int? {
        mapData ?: return null
        val mapPath = MapPath(nextPathId++, from, to, style, curvature)
        val rd = computePathRenderData(mapPath) ?: return null
        _paths.add(mapPath)
        pathRenderCache[mapPath.id] = rd
        onPathsChanged?.invoke()
        return mapPath.id
    }

    fun removePath(pathId: Int) {
        if (_paths.removeAll { it.id == pathId }) {
            pathRenderCache.remove(pathId)
            onPathsChanged?.invoke()
        }
    }

    fun clearPaths() {
        if (_paths.isNotEmpty()) {
            _paths.clear()
            pathRenderCache.clear()
            onPathsChanged?.invoke()
        }
    }

    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun getPathRenderData(pathId: Int): PathRenderData? = pathRenderCache[pathId]

    private fun resolvePathEndpoint(endpoint: PathEndpoint): PointF? {
        return when (endpoint) {
            is PathEndpoint.Point -> PointF(endpoint.x, endpoint.y)
            is PathEndpoint.Marker -> {
                val marker = _markers.firstOrNull { it.id == endpoint.markerId } ?: return null
                val pos = getMarkerViewportPosition(marker) ?: return null
                PointF(pos.x + marker.transform.translationX, pos.y + marker.transform.translationY)
            }
            is PathEndpoint.Region -> {
                val bounds = getMainlandRegionBounds(endpoint.regionId) ?: return null
                PointF(bounds.centerX(), bounds.centerY())
            }
        }
    }

    private fun computePathRenderData(mapPath: MapPath): PathRenderData? {
        val p1 = resolvePathEndpoint(mapPath.from) ?: return null
        val p2 = resolvePathEndpoint(mapPath.to) ?: return null

        val path = Path()
        path.moveTo(p1.x, p1.y)

        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        val chord = sqrt(dx * dx + dy * dy)

        if (chord < 1e-3f || mapPath.curvature == 0f) {
            path.lineTo(p2.x, p2.y)
        } else {
            // Circular arc through P1 and P2 with sag h = curvature * chord.
            // Geometry: chord c, sag h, radius r = (c^2 + 4h^2) / (8|h|).
            // The arc center lies on the perpendicular bisector of the chord,
            // on the side opposite from the sag, at distance (r - |h|) from M.
            val h = mapPath.curvature * chord
            val absH = abs(h)
            val r = (chord * chord + 4f * h * h) / (8f * absH)
            // Unit perpendicular to the chord (rotate (dx,dy) 90° CCW).
            val perpX = -dy / chord
            val perpY = dx / chord
            val midX = (p1.x + p2.x) / 2f
            val midY = (p1.y + p2.y) / 2f
            val signH = if (h >= 0f) 1f else -1f
            val cx = midX - perpX * signH * (r - absH)
            val cy = midY - perpY * signH * (r - absH)

            val rect = RectF(cx - r, cy - r, cx + r, cy + r)
            val a1 = Math.toDegrees(atan2((p1.y - cy).toDouble(), (p1.x - cx).toDouble())).toFloat()
            val a2 = Math.toDegrees(atan2((p2.y - cy).toDouble(), (p2.x - cx).toDouble())).toFloat()
            // Take the shorter sweep — for any |curvature| < 0.5 this is the
            // arc that passes through the apex (sag side).
            var sweep = a2 - a1
            while (sweep > 180f) sweep -= 360f
            while (sweep <= -180f) sweep += 360f
            path.arcTo(rect, a1, sweep, false)
        }

        val bounds = RectF()
        path.computeBounds(bounds, true)
        // Inflate bounds by half the stroke width so culling matches the
        // visible ink, not just the path centerline.
        val halfStroke = mapPath.style.width / 2f
        bounds.inset(-halfStroke, -halfStroke)

        // Static dash effect — only used for non-animated dashed paths.
        // Animated paths (style.dashAnimation != null) build a fresh
        // DashPathEffect each frame in the renderer.
        val dashEffect = if (mapPath.style.dashAnimation == null) {
            mapPath.style.dashPattern?.let { DashPathEffect(it, 0f) }
        } else null
        return PathRenderData(path = path, bounds = bounds, dashEffect = dashEffect)
    }

    private fun rebuildAllPaths() {
        val hadPaths = _paths.isNotEmpty()
        if (!hadPaths) {
            pathRenderCache.clear()
            return
        }
        pathRenderCache.clear()
        val toDrop = mutableListOf<Int>()
        for (mapPath in _paths) {
            val rd = computePathRenderData(mapPath)
            if (rd != null) pathRenderCache[mapPath.id] = rd else toDrop.add(mapPath.id)
        }
        if (toDrop.isNotEmpty()) {
            _paths.removeAll { it.id in toDrop }
        }
        // Even survivors got fresh Path instances — any external mirrors
        // (e.g. Compose's asComposePath cache) must re-sync.
        onPathsChanged?.invoke()
    }

    private fun invalidatePathsReferencingMarker(markerId: Int) {
        var changed = false
        val toDrop = mutableListOf<Int>()
        for (mapPath in _paths) {
            val refs = (mapPath.from is PathEndpoint.Marker && (mapPath.from as PathEndpoint.Marker).markerId == markerId) ||
                       (mapPath.to is PathEndpoint.Marker && (mapPath.to as PathEndpoint.Marker).markerId == markerId)
            if (!refs) continue
            // The referenced marker is gone — the endpoint can't be resolved
            // anymore, so drop the path rather than leave a stale render.
            pathRenderCache.remove(mapPath.id)
            toDrop.add(mapPath.id)
            changed = true
        }
        if (changed) {
            _paths.removeAll { it.id in toDrop }
            onPathsChanged?.invoke()
        }
    }

    fun getShapeViewportPosition(shape: MapShape): PointF? {
        shapePositionCache[shape.id]?.let { return it }
        val data = mapData ?: return null
        val result = when (val pos = shape.position) {
            is Anchor.Region -> {
                val bounds = getMainlandRegionBounds(pos.regionId) ?: return null
                val localCentroid = data.regions
                    .firstOrNull { it.id.equals(pos.regionId, ignoreCase = true) }
                    ?.centroid
                    ?.let { PointF(it.x - bounds.left, it.y - bounds.top) }
                val scope = PositionScope(bounds.width(), bounds.height(), localCentroid)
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
                val localCentroid = data.regions
                    .firstOrNull { it.id.equals(pos.regionId, ignoreCase = true) }
                    ?.centroid
                    ?.let { PointF(it.x - bounds.left, it.y - bounds.top) }
                val scope = PositionScope(bounds.width(), bounds.height(), localCentroid)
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

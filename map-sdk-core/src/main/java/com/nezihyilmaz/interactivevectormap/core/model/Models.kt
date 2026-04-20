package com.nezihyilmaz.interactivevectormap.core.model

import android.graphics.Color
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.annotation.RestrictTo


enum class SelectionMode {
    Single,
    Multiple,
    None
}

data class Region(
    val id: String,
    val name: String?
)

object RegionId

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class MapRegion(
    val id: String,
    val name: String,
    val paths: List<Path>,
    val centroid: PointF?
)

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class MapData(
    val viewportWidth: Float,
    val viewportHeight: Float,
    val regions: List<MapRegion>
)

sealed class MarkerType {
    data class Pulse(
        val color: Int = PulseDrawable.DEFAULT_COLOR,
        val text: String? = null,
        val textColor: Int = Color.BLACK,
        val textSize: Float = 12f,
        val typeface: Typeface? = null
    ) : MarkerType()

    data class Custom(
        val drawable: Drawable? = null,
        val text: String? = null,
        val textColor: Int = Color.BLACK,
        val textSize: Float = 12f,
        val typeface: Typeface? = null
    ) : MarkerType()

    data class Label(
        val text: String,
        val color: Int = Color.BLACK,
        val size: LabelSize = LabelSize.Fixed(),
        val typeface: Typeface? = null
    ) : MarkerType()
}

sealed class LabelSize {
    data class Fixed(val textSize: Float = 30f) : LabelSize()
}

class PositionScope(
    val width: Float,
    val height: Float,
    centroid: PointF? = null
) {
    val center get() = PointF(width / 2f, height / 2f)
    val centroid: PointF = centroid ?: PointF(width / 2f, height / 2f)
}

/**
 * An anchor point on the map — used by both markers and shapes to describe
 * where on the map they should be placed.
 *
 * - [Region] anchors the item at a point within a region's mainland bounds
 *   (default: region center). The [offset] lambda receives a [PositionScope]
 *   sized to the region so you can specify positions like `{ PointF(width * 0.5f, 0f) }`.
 * - [Map]    anchors the item at a point within the full map viewport
 *   (default: map center). The [offset] lambda receives a [PositionScope] sized
 *   to the map viewport.
 */
sealed class Anchor {
    class Region(
        val regionId: String,
        val offset: PositionScope.() -> PointF = { centroid }
    ) : Anchor()

    class Map(
        val offset: PositionScope.() -> PointF = { centroid }
    ) : Anchor()
}

data class Transform(
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val rotation: Float = 0f
) {
    companion object {
        val None = Transform()
    }
}

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class MapMarker(
    val id: Int,
    val position: Anchor,
    val type: MarkerType,
    val transform: Transform = Transform.None
)

data class ShapeStyle(
    val fillColor: Int = Color.argb(102, 33, 150, 243),
    val strokeColor: Int = Color.parseColor("#1976D2"),
    val strokeWidth: Float = 2f
)

sealed class ShapeType {
    data class Circle(
        val radius: Float,
        val style: ShapeStyle = ShapeStyle()
    ) : ShapeType()

    data class Rectangle(
        val width: Float,
        val height: Float,
        val cornerRadius: Float = 0f,
        val style: ShapeStyle = ShapeStyle()
    ) : ShapeType()

    data class Polygon(
        val points: List<PointF>,
        val style: ShapeStyle = ShapeStyle()
    ) : ShapeType()

    data class Polyline(
        val points: List<PointF>,
        val style: ShapeStyle = ShapeStyle()
    ) : ShapeType()
}

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class MapShape(
    val id: Int,
    val position: Anchor,
    val type: ShapeType,
    val transform: Transform = Transform.None
)

/**
 * One end of a [path][MapPath] connecting two locations on the map.
 *
 * - [Point]  arbitrary viewport-space coordinates
 * - [Marker] the rendered position of an existing marker (anchor + transform translation)
 * - [Region] the mainland center of a region
 *
 * The two endpoints of a path may be of different kinds (e.g. marker → region).
 */
sealed class PathEndpoint {
    data class Point(val x: Float, val y: Float) : PathEndpoint()
    data class Marker(val markerId: Int) : PathEndpoint()
    data class Region(val regionId: String) : PathEndpoint()
}

/**
 * Animated "marching ants" effect for a dashed [PathStyle]. The dash phase
 * shifts along the path over time, completing one full pattern cycle every
 * [cycleDurationMs] milliseconds. Has no visible effect unless
 * [PathStyle.dashPattern] is also non-null.
 *
 * - `reverse = false` (default): dashes appear to march from `from` → `to`.
 * - `reverse = true`: dashes appear to march from `to` → `from`.
 */
data class DashAnimation(
    val cycleDurationMs: Long,
    val reverse: Boolean = false
)

/**
 * Stroke style for a [MapPath]. Paths are stroke-only — no fill — and are the
 * only map element that supports dashing (and animated dashing).
 *
 * [dashPattern] is a paint-style on/off interval array in viewport units
 * (e.g. `floatArrayOf(8f, 4f)` = 8-on / 4-off). `null` = solid line.
 *
 * [dashAnimation] animates the dash phase to produce a marching-ants effect.
 * Only meaningful when [dashPattern] is non-null.
 */
data class PathStyle(
    val color: Int = Color.parseColor("#1976D2"),
    val width: Float = 2f,
    val dashPattern: FloatArray? = null,
    val dashAnimation: DashAnimation? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PathStyle) return false
        if (color != other.color) return false
        if (width != other.width) return false
        if (dashPattern != null) {
            if (other.dashPattern == null) return false
            if (!dashPattern.contentEquals(other.dashPattern)) return false
        } else if (other.dashPattern != null) return false
        if (dashAnimation != other.dashAnimation) return false
        return true
    }

    override fun hashCode(): Int {
        var result = color
        result = 31 * result + width.hashCode()
        result = 31 * result + (dashPattern?.contentHashCode() ?: 0)
        result = 31 * result + (dashAnimation?.hashCode() ?: 0)
        return result
    }
}

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class MapPath(
    val id: Int,
    val from: PathEndpoint,
    val to: PathEndpoint,
    val style: PathStyle,
    val curvature: Float
)

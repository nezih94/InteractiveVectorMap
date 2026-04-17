package com.nezih.map.core.model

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
    val paths: List<Path>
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
    data class Bounds(val width: Float? = null, val height: Float? = null) : LabelSize()
    data object FitRegion : LabelSize()
}

class PositionScope(val width: Float, val height: Float) {
    val center get() = PointF(width / 2f, height / 2f)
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
        val offset: PositionScope.() -> PointF = { center }
    ) : Anchor()

    class Map(
        val offset: PositionScope.() -> PointF = { center }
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

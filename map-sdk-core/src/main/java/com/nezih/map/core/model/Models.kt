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

sealed class MarkerPosition {
    class Region(
        val regionId: String,
        val offset: PositionScope.() -> PointF = { center }
    ) : MarkerPosition()

    class Map(
        val offset: PositionScope.() -> PointF = { center }
    ) : MarkerPosition()
}

data class MarkerTransform(
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val rotation: Float = 0f
) {
    companion object {
        val None = MarkerTransform()
    }
}

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
data class MapMarker(
    val id: Int,
    val position: MarkerPosition,
    val type: MarkerType,
    val transform: MarkerTransform = MarkerTransform.None
)

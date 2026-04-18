package com.nezih.viewsample

import android.graphics.Color
import android.graphics.PointF
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.switchmaterial.SwitchMaterial
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.DashAnimation
import com.nezih.map.core.model.LabelSize
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.PathEndpoint
import com.nezih.map.core.model.PathStyle
import com.nezih.map.core.model.RegionId
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.model.ShapeStyle
import com.nezih.map.core.model.Transform
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.world.World
import com.nezih.map.view.MapView
import com.nezih.map.world.AU
import com.nezih.map.world.BR
import com.nezih.map.world.CA
import com.nezih.map.world.DE
import com.nezih.map.world.DK
import com.nezih.map.world.GB
import com.nezih.map.world.IN
import com.nezih.map.world.JP
import com.nezih.map.world.RU
import com.nezih.map.world.TR
import com.nezih.map.world.US
import com.nezih.map.world.World
import com.nezih.map.world.ZA

class WorldActivity : AppCompatActivity() {

    private val highlightPalette = intArrayOf(
        Color.parseColor("#FFB300"),
        Color.parseColor("#00BFA5"),
        Color.parseColor("#E53935"),
        Color.parseColor("#43A047"),
        Color.parseColor("#1E88E5"),
        Color.parseColor("#8E24AA")
    )
    private var highlightIndex = 0
    private val hiddenRegionIds = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_world)

        val mapView = findViewById<MapView>(R.id.mapView)
        val selectedText = findViewById<TextView>(R.id.selectedRegionText)
        val hint = findViewById<TextView>(R.id.selectionHint)

        mapView.selectedColor = Color.parseColor("#5E35B1")
        mapView.defaultColor = Color.parseColor("#E7E4F3")
        mapView.borderColor = Color.parseColor("#C9C1E5")
        mapView.animationDurationMs = 380L

        mapView.setMap(Maps.World) {
            seedRegionColors(mapView)
            val ruPulse = seedMarkers(mapView)
            seedShapes(mapView)
            seedPaths(mapView, ruPulse)
        }

        mapView.selectionMode = SelectionMode.Multiple
        mapView.setOnSelectionChangedListener { regions ->
            val count = regions.size
            selectedText.text = when (count) {
                0 -> "None"
                else -> regions.joinToString { it.name.orEmpty().ifEmpty { it.id } }
            }
            hint.text = when (count) {
                0 -> "Pick 1+ regions to enable actions. Pick 2+ to connect them."
                1 -> "One region picked — try Pan, Zoom or Drop Pulse."
                else -> "$count regions picked — Connect them for an animated path."
            }
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val chipGroup = findViewById<ChipGroup>(R.id.selectionModeChips)
        chipGroup.setOnCheckedStateChangeListener { group, _ ->
            mapView.selectionMode = when (group.checkedChipId) {
                R.id.chipSingle -> SelectionMode.Single
                R.id.chipNone -> SelectionMode.None
                else -> SelectionMode.Multiple
            }
        }

        findViewById<SwitchMaterial>(R.id.switchInteraction).setOnCheckedChangeListener { _, checked ->
            mapView.interactionEnabled = checked
        }

        findViewById<MaterialButton>(R.id.btnZoomMax).setOnClickListener { mapView.zoomTo(1f) }
        findViewById<MaterialButton>(R.id.btnZoomMin).setOnClickListener { mapView.zoomTo(0f) }

        findViewById<MaterialButton>(R.id.btnPanSelected).setOnClickListener {
            val region = mapView.selectedRegions.firstOrNull() ?: return@setOnClickListener
            mapView.panTo(region.id, targetZoom = 4f)
        }
        findViewById<MaterialButton>(R.id.btnZoomSelected).setOnClickListener {
            val region = mapView.selectedRegions.firstOrNull() ?: return@setOnClickListener
            mapView.panTo(region.id, targetZoom = 9f)
        }
        findViewById<MaterialButton>(R.id.btnHighlightSelected).setOnClickListener {
            val selected = mapView.selectedRegions
            if (selected.isEmpty()) return@setOnClickListener
            val color = highlightPalette[highlightIndex % highlightPalette.size]
            highlightIndex++
            selected.forEach { mapView.setRegionColor(it.id, color) }
        }
        findViewById<MaterialButton>(R.id.btnPulseSelected).setOnClickListener {
            val selected = mapView.selectedRegions
            if (selected.isEmpty()) return@setOnClickListener
            selected.forEach { region ->
                mapView.addMarker(
                    MarkerType.Pulse(
                        color = Color.parseColor("#FFB300"),
                        text = region.name,
                        textColor = Color.parseColor("#1B1430")
                    ),
                    Anchor.Region(region.id)
                )
            }
        }
        findViewById<MaterialButton>(R.id.btnConnectSelected).setOnClickListener {
            val ids = mapView.selectedRegions.map { it.id }
            if (ids.size < 2) return@setOnClickListener
            ids.zipWithNext().forEachIndexed { i, (from, to) ->
                val reverse = i % 2 == 1
                mapView.addPath(
                    from = PathEndpoint.Region(from),
                    to = PathEndpoint.Region(to),
                    style = PathStyle(
                        color = Color.parseColor("#00BFA5"),
                        width = 2.2f,
                        dashPattern = floatArrayOf(7f, 5f),
                        dashAnimation = DashAnimation(cycleDurationMs = 1100L, reverse = reverse)
                    ),
                    curvature = 0.22f
                )
            }
        }
        findViewById<MaterialButton>(R.id.btnClearSelected).setOnClickListener {
            mapView.clearSelection()
        }
        findViewById<MaterialButton>(R.id.btnHideSelected).setOnClickListener {
            val selected = mapView.selectedRegions
            if (selected.isEmpty()) return@setOnClickListener
            selected.forEach {
                if (mapView.hideRegion(it.id)) hiddenRegionIds.add(it.id)
            }
        }
        findViewById<MaterialButton>(R.id.btnShowAll).setOnClickListener {
            hiddenRegionIds.forEach { mapView.showRegion(it) }
            hiddenRegionIds.clear()
        }

        findViewById<MaterialButton>(R.id.btnClearColors).setOnClickListener {
            mapView.clearRegionColors()
            highlightIndex = 0
        }
        findViewById<MaterialButton>(R.id.btnClearShapes).setOnClickListener { mapView.clearShapes() }
        findViewById<MaterialButton>(R.id.btnClearPaths).setOnClickListener { mapView.clearPaths() }
        findViewById<MaterialButton>(R.id.btnClearMarkers).setOnClickListener { mapView.clearMarkers() }
    }

    private fun seedRegionColors(mapView: MapView) {
        mapOf(
            RegionId.World.US to "#FFD54F",
            RegionId.World.BR to "#AED581",
            RegionId.World.DE to "#90CAF9",
            RegionId.World.IN to "#FFAB91",
            RegionId.World.TR to "#F48FB1",
            RegionId.World.JP to "#CE93D8",
            RegionId.World.AU to "#80CBC4"
        ).forEach { (id, color) -> mapView.setRegionColor(id, Color.parseColor(color)) }
    }

    private fun seedMarkers(mapView: MapView): Int? {
        val ruPulse = mapView.addMarker(
            MarkerType.Pulse(color = Color.parseColor("#E53935"), text = "Moscow"),
            Anchor.Region(RegionId.World.RU)
        )
        mapView.addMarker(
            MarkerType.Pulse(color = Color.parseColor("#1E88E5"), text = "USA"),
            Anchor.Region(RegionId.World.US)
        )
        mapView.addMarker(
            MarkerType.Pulse(color = Color.parseColor("#43A047"), text = "Toronto"),
            Anchor.Region(RegionId.World.CA)
        )
        mapView.addMarker(
            MarkerType.Pulse(color = Color.parseColor("#FFB300"), text = "Copenhagen"),
            Anchor.Region(RegionId.World.DK)
        )
        mapView.addMarker(
            MarkerType.Pulse(color = Color.parseColor("#8E24AA"), text = "Istanbul"),
            Anchor.Region(RegionId.World.TR)
        )
        mapView.addMarker(
            MarkerType.Pulse(text = "Sydney"),
            Anchor.Region(RegionId.World.AU),
            transform = Transform(translationX = 30f, translationY = -12f)
        )

        mapView.addMarker(
            MarkerType.Label("RUSSIA", color = Color.parseColor("#3E2B63"), size = LabelSize.Fixed(textSize = 34f)),
            Anchor.Region(RegionId.World.RU)
        )
        mapView.addMarker(
            MarkerType.Label("BRAZIL", color = Color.parseColor("#3E2B63"), size = LabelSize.Fixed(textSize = 30f)),
            Anchor.Region(RegionId.World.BR)
        )
        mapView.addMarker(
            MarkerType.Label("Atlantic Ocean", color = Color.parseColor("#1565C0"), size = LabelSize.Fixed(textSize = 16f)),
            Anchor.Map { PointF(width * 0.38f, height * 0.48f) },
            transform = Transform(rotation = -18f)
        )
        mapView.addMarker(
            MarkerType.Label("Pacific", color = Color.parseColor("#1565C0"), size = LabelSize.Fixed(textSize = 16f)),
            Anchor.Map { PointF(width * 0.12f, height * 0.55f) },
            transform = Transform(rotation = 14f)
        )
        return ruPulse
    }

    private fun seedShapes(mapView: MapView) {
        mapView.addCircle(
            position = Anchor.Region(RegionId.World.IN),
            radius = 18f,
            style = ShapeStyle(
                fillColor = Color.argb(90, 244, 67, 54),
                strokeColor = Color.rgb(183, 28, 28),
                strokeWidth = 1.5f
            )
        )
        mapView.addRectangle(
            position = Anchor.Region(RegionId.World.DE),
            width = 70f,
            height = 22f,
            cornerRadius = 6f,
            style = ShapeStyle(
                fillColor = Color.argb(110, 76, 175, 80),
                strokeColor = Color.rgb(27, 94, 32),
                strokeWidth = 1.2f
            ),
            transform = Transform(rotation = 18f)
        )
        mapView.addPolygon(
            position = Anchor.Region(RegionId.World.BR),
            points = listOf(
                PointF(0f, -22f),
                PointF(20f, 14f),
                PointF(-20f, 14f)
            ),
            style = ShapeStyle(
                fillColor = Color.argb(110, 255, 193, 7),
                strokeColor = Color.rgb(245, 127, 23),
                strokeWidth = 1.5f
            )
        )
        mapView.addPolyline(
            position = Anchor.Map { PointF(width * 0.34f, height * 0.42f) },
            points = listOf(
                PointF(-55f, 10f),
                PointF(-20f, -10f),
                PointF(15f, 0f),
                PointF(45f, 15f)
            ),
            style = ShapeStyle(
                fillColor = Color.TRANSPARENT,
                strokeColor = Color.rgb(21, 101, 192),
                strokeWidth = 2f
            )
        )
    }

    private fun seedPaths(mapView: MapView, ruPulse: Int?) {
        mapView.addPath(
            from = PathEndpoint.Region(RegionId.World.US),
            to = PathEndpoint.Region(RegionId.World.GB),
            style = PathStyle(
                color = Color.rgb(21, 101, 192),
                width = 2f,
                dashPattern = floatArrayOf(8f, 6f),
                dashAnimation = DashAnimation(cycleDurationMs = 1200L)
            ),
            curvature = 0.25f
        )
        mapView.addPath(
            from = PathEndpoint.Region(RegionId.World.BR),
            to = PathEndpoint.Region(RegionId.World.ZA),
            style = PathStyle(color = Color.rgb(245, 127, 23), width = 2f),
            curvature = -0.2f
        )
        mapView.addPath(
            from = PathEndpoint.Region(RegionId.World.JP),
            to = PathEndpoint.Region(RegionId.World.US),
            style = PathStyle(
                color = Color.rgb(0, 121, 107),
                width = 2f,
                dashPattern = floatArrayOf(4f, 4f),
                dashAnimation = DashAnimation(cycleDurationMs = 1000L)
            ),
            curvature = -0.35f
        )
        if (ruPulse != null) {
            mapView.addPath(
                from = PathEndpoint.Marker(ruPulse),
                to = PathEndpoint.Region(RegionId.World.IN),
                style = PathStyle(
                    color = Color.rgb(123, 31, 162),
                    width = 1.8f,
                    dashPattern = floatArrayOf(6f, 4f),
                    dashAnimation = DashAnimation(cycleDurationMs = 900L, reverse = true)
                ),
                curvature = 0.2f
            )
        }
    }
}

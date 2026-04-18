package com.nezih.viewsample

import android.graphics.Color
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.AdapterView
import android.widget.TextView
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import android.graphics.PointF
import com.nezih.map.core.model.LabelSize
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.DashAnimation
import com.nezih.map.core.model.PathEndpoint
import com.nezih.map.core.model.PathStyle
import com.nezih.map.core.model.Transform
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.model.ShapeStyle
import com.nezih.map.data.world.World
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.turkey.Turkey
import com.nezih.map.world.*
import com.nezih.map.core.model.RegionId
import com.nezih.map.data.usa.Usa
import com.nezih.map.turkey.TR06
import com.nezih.map.turkey.Turkey

import com.nezih.map.view.MapView
import kotlin.random.Random

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val mapView = findViewById<MapView>(R.id.mapView)
        val selectedRegionText = findViewById<TextView>(R.id.selectedRegionText)

        mapView.setMap(Maps.World) {
            applyRandomRegionColors(mapView)
            val usPulseId = mapView.addMarker(MarkerType.Pulse(text = "Deneme"), Anchor.Region(RegionId.World.US))
            mapView.addMarker(MarkerType.Pulse(text = "Hi"), Anchor.Region(RegionId.World.DK))
            mapView.addMarker(MarkerType.Pulse(text = "asd"), Anchor.Region(RegionId.World.CA))
            val ruPulseId = mapView.addMarker(MarkerType.Pulse(), Anchor.Region(RegionId.World.RU))
            mapView.addMarker(MarkerType.Pulse(), Anchor.Region(RegionId.World.TR))

            mapView.addMarker(MarkerType.Label("RUSSIA", color = Color.DKGRAY, size = LabelSize.Fixed(textSize = 30f)), Anchor.Region(RegionId.World.RU))
            mapView.addMarker(MarkerType.Label("BRAZIL", color = Color.DKGRAY, size = LabelSize.Fixed(textSize = 30f)), Anchor.Region(RegionId.World.BR))
            mapView.addMarker(MarkerType.Label("Atlantic Ocean", color = Color.BLUE, size = LabelSize.Fixed(textSize = 14f)), Anchor.Map { PointF(width * 0.38f, height * 0.48f) }, transform = Transform(rotation = -20f))
            // Pulse marker translated away from region center
            mapView.addMarker(MarkerType.Pulse(text = "Offset"), Anchor.Region(RegionId.World.AU), transform = Transform(translationX = 30f, translationY = -15f))

            // --- Example shapes ---------------------------------------------------------

            // Circle at the center of India — semi-transparent red fill, darker stroke
            mapView.addCircle(
                position = Anchor.Region(RegionId.World.IN),
                radius = 14f,
                style = ShapeStyle(
                    fillColor = Color.argb(110, 244, 67, 54),
                    strokeColor = Color.rgb(183, 28, 28),
                    strokeWidth = 1.5f
                )
            )

            // Rounded rectangle over Germany, rotated 15°
            mapView.addRectangle(
                position = Anchor.Region(RegionId.World.DE),
                width = 200f,
                height = 20f,
                cornerRadius = 0f,
                style = ShapeStyle(
                    fillColor = Color.argb(100, 76, 175, 80),
                    strokeColor = Color.rgb(27, 94, 32),
                    strokeWidth = 0.5f
                ),
                transform = Transform(rotation = 15f)
            )

            // Triangle polygon over Brazil — points are relative to the anchor
            mapView.addPolygon(
                position = Anchor.Region(RegionId.World.BR),
                points = listOf(
                    PointF(0f, -18f),
                    PointF(16f, 12f),
                    PointF(-16f, 12f)
                ),
                style = ShapeStyle(
                    fillColor = Color.argb(110, 255, 193, 7),
                    strokeColor = Color.rgb(245, 127, 23),
                    strokeWidth = 1.5f
                )
            )

            // Polyline "route" across the North Atlantic — anchor at a fraction
            // of the map; points are relative to that anchor.
            mapView.addPolyline(
                position = Anchor.Map { PointF(width * 0.36f, height * 0.38f) },
                points = listOf(
                    PointF(-50f,  10f),
                    PointF(-20f, -10f),
                    PointF( 15f,   0f),
                    PointF( 45f,  15f)
                ),
                style = ShapeStyle(
                    fillColor = Color.TRANSPARENT,
                    strokeColor = Color.rgb(21, 101, 192),
                    strokeWidth = 2f
                )
            )

            // --- Example paths ---------------------------------------------------------
            // Paths are stroke-only and the only map element that supports dashing
            // (with optional marching-ants animation via DashAnimation). Endpoints
            // can be regions, markers, or arbitrary points — and the two ends can
            // be different kinds (e.g. marker → region). Curvature of 0f gives
            // you a straight line.

            // Region → Region, animated dashes: transatlantic flight path US ↔ GB
            mapView.addPath(
                from = PathEndpoint.Region(RegionId.World.US),
                to = PathEndpoint.Region(RegionId.World.GB),
                style = PathStyle(
                    color = Color.rgb(21, 101, 192),
                    width = 2f,
                    dashPattern = floatArrayOf(8f, 6f),
                    dashAnimation = DashAnimation(cycleDurationMs = 1200L)
                ),
                curvature = 0f
            )

            // Region → Region, solid: south-Atlantic crossing BR → ZA
            mapView.addPath(
                from = PathEndpoint.Region(RegionId.World.BR),
                to = PathEndpoint.Region(RegionId.World.ZA),
                style = PathStyle(
                    color = Color.rgb(245, 127, 23),
                    width = 2f
                ),
                curvature = -0.2f
            )

            // Region → Region, dashed: transpacific JP → US (curve in opposite direction)
            mapView.addPath(
                from = PathEndpoint.Region(RegionId.World.JP),
                to = PathEndpoint.Region(RegionId.World.US),
                style = PathStyle(
                    color = Color.rgb(0, 121, 107),
                    width = 2f,
                    dashPattern = floatArrayOf(4f, 4f)
                ),
                curvature = -0.35f
            )

            // Marker → Region: Russia hub marker linking to India (heterogeneous
            // endpoints). Reverse=true makes the ants march back toward the marker.
            if (ruPulseId != null && usPulseId != null) {
                mapView.addPath(
                    from = PathEndpoint.Marker(ruPulseId),
                    to = PathEndpoint.Region(RegionId.World.IN),
                    style = PathStyle(
                        color = Color.rgb(123, 31, 162),
                        width = 1.8f,
                        dashPattern = floatArrayOf(6f, 4f),
                        dashAnimation = DashAnimation(
                            cycleDurationMs = 900L,
                            reverse = true
                        )
                    ),
                    curvature = 0.2f
                )
            }
        }
        mapView.selectionMode = SelectionMode.Multiple

        mapView.setOnSelectionChangedListener { regions ->
            val names = regions.joinToString { it.name.orEmpty() }
            selectedRegionText.text = "Selected Regions: ${if (names.isEmpty()) "None" else names}"
        }

        findViewById<Button>(R.id.btnZoomMax).setOnClickListener {
            mapView.zoomTo(1f)
        }
        findViewById<Button>(R.id.btnZoomMin).setOnClickListener {
            mapView.zoomTo(0f)
        }
        findViewById<Button>(R.id.btnPanUS).setOnClickListener {
            mapView.panTo(RegionId.World.US, 5f)
        }
        findViewById<Button>(R.id.btnPanTR).setOnClickListener {
            mapView.panTo(RegionId.World.TR, 5f)
        }

        val spinner = findViewById<Spinner>(R.id.spinnerSelectionMode)
        val modes = SelectionMode.values()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, modes.map { it.name })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.setSelection(modes.indexOf(SelectionMode.Multiple))

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                mapView.selectionMode = modes[position]
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

    }

    private fun applyRandomRegionColors(mapView: MapView) {
        val candidateRegions = listOf(
            RegionId.World.US,
            RegionId.World.CA,
            RegionId.World.BR,
            RegionId.World.FR,
            RegionId.World.DE,
            RegionId.World.ES,
            RegionId.World.TR,
            RegionId.World.IN,
            RegionId.World.JP,
            RegionId.World.AU
        )

        candidateRegions
            .shuffled(Random(System.currentTimeMillis()))
            .take(5)
            .forEach { regionId ->
                mapView.setRegionColor(
                    regionId,
                    Color.rgb(
                        Random.nextInt(64, 256),
                        Random.nextInt(64, 256),
                        Random.nextInt(64, 256)
                    )
                )
            }
    }
}

package com.nezih.viewsample

import android.graphics.Color
import android.graphics.PointF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.switchmaterial.SwitchMaterial
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.DashAnimation
import com.nezih.map.core.model.LabelSize
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.PathEndpoint
import com.nezih.map.core.model.PathStyle
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.model.ShapeStyle
import com.nezih.map.core.model.Transform
import com.nezih.map.core.provider.Maps
import com.nezih.map.core.provider.VectorMap
import com.nezih.map.data.africa.Africa
import com.nezih.map.data.europe.Europe
import com.nezih.map.data.turkey.Turkey
import com.nezih.map.data.uk.Uk
import com.nezih.map.data.usa.Usa
import com.nezih.map.data.world.World
import com.nezih.map.data.world2.World2
import com.nezih.map.view.MapView

class MainActivity : AppCompatActivity() {

    private val palette = intArrayOf(
        Color.parseColor("#FFB300"),
        Color.parseColor("#00BFA5"),
        Color.parseColor("#E53935"),
        Color.parseColor("#43A047"),
        Color.parseColor("#1E88E5"),
        Color.parseColor("#8E24AA"),
        Color.parseColor("#F06292")
    )
    private var brushIndex = 0
    private val hiddenRegions = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        val root = findViewById<View>(R.id.rootScroll)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }

        val mapView = findViewById<MapView>(R.id.mapView)
        val selectedText = findViewById<TextView>(R.id.selectedRegionText)

        mapView.selectedColor = Color.parseColor("#5E35B1")
        mapView.defaultColor = Color.parseColor("#E7E4F3")
        mapView.borderColor = Color.parseColor("#C9C1E5")
        mapView.animationDurationMs = 380L
        mapView.selectionMode = SelectionMode.Multiple

        mapView.setMap(Maps.World)

        mapView.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE ->
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }

        mapView.setOnSelectionChangedListener { regions ->
            selectedText.text = when {
                regions.isEmpty() -> "None selected"
                regions.size <= 4 -> regions.joinToString { it.name.orEmpty().ifEmpty { it.id } }
                else -> "${regions.size} regions selected"
            }
        }

        findViewById<ChipGroup>(R.id.mapChips).setOnCheckedStateChangeListener { group, _ ->
            val map: VectorMap = when (group.checkedChipId) {
                R.id.chipMapTurkey -> Maps.Turkey
                R.id.chipMapUsa -> Maps.Usa
                R.id.chipMapUk -> Maps.Uk
                R.id.chipMapEurope -> Maps.Europe
                R.id.chipMapAfrica -> Maps.Africa
                R.id.chipMapWorld2 -> Maps.World2
                else -> Maps.World
            }
            hiddenRegions.clear()
            brushIndex = 0
            mapView.setMap(map)
        }

        findViewById<ChipGroup>(R.id.selectionModeChips).setOnCheckedStateChangeListener { group, _ ->
            mapView.selectionMode = when (group.checkedChipId) {
                R.id.chipSingle -> SelectionMode.Single
                R.id.chipNone -> SelectionMode.None
                else -> SelectionMode.Multiple
            }
        }

        findViewById<SwitchMaterial>(R.id.switchInteraction).setOnCheckedChangeListener { _, checked ->
            mapView.interactionEnabled = checked
        }

        buildPalette(findViewById(R.id.paletteRow))

        findViewById<MaterialButton>(R.id.btnPaintSelected).setOnClickListener {
            val selected = mapView.selectedRegions
            if (selected.isEmpty()) return@setOnClickListener
            val color = palette[brushIndex]
            selected.forEach { mapView.setRegionColor(it.id, color) }
        }
        findViewById<MaterialButton>(R.id.btnPanSelected).setOnClickListener {
            mapView.selectedRegions.firstOrNull()?.let { mapView.panTo(it.id, targetZoom = 4f) }
        }
        findViewById<MaterialButton>(R.id.btnZoomSelected).setOnClickListener {
            mapView.selectedRegions.firstOrNull()?.let { mapView.panTo(it.id, targetZoom = 9f) }
        }
        findViewById<MaterialButton>(R.id.btnDropPulse).setOnClickListener {
            val color = palette[brushIndex]
            mapView.selectedRegions.forEach { region ->
                mapView.addMarker(
                    MarkerType.Pulse(color = color, text = region.name),
                    Anchor.Region(region.id)
                )
            }
        }
        findViewById<MaterialButton>(R.id.btnAddLabel).setOnClickListener {
            mapView.addMarker(
                MarkerType.Label("LABEL", color = palette[brushIndex], size = LabelSize.Fixed(textSize = 28f)),
                cameraAnchor(mapView)
            )
        }
        findViewById<MaterialButton>(R.id.btnAddCircle).setOnClickListener {
            mapView.addCircle(cameraAnchor(mapView), radius = 24f, style = brushStyle())
        }
        findViewById<MaterialButton>(R.id.btnAddRect).setOnClickListener {
            mapView.addRectangle(
                cameraAnchor(mapView),
                width = 70f,
                height = 24f,
                cornerRadius = 6f,
                style = brushStyle(),
                transform = Transform(rotation = 12f)
            )
        }
        findViewById<MaterialButton>(R.id.btnAddPolygon).setOnClickListener {
            mapView.addPolygon(
                cameraAnchor(mapView),
                points = listOf(PointF(0f, -22f), PointF(20f, 14f), PointF(-20f, 14f)),
                style = brushStyle()
            )
        }
        findViewById<MaterialButton>(R.id.btnConnect).setOnClickListener {
            val ids = mapView.selectedRegions.map { it.id }
            if (ids.size < 2) return@setOnClickListener
            val color = palette[brushIndex]
            ids.zipWithNext().forEachIndexed { i, (from, to) ->
                mapView.addPath(
                    from = PathEndpoint.Region(from),
                    to = PathEndpoint.Region(to),
                    style = PathStyle(
                        color = color,
                        width = 2.2f,
                        dashPattern = floatArrayOf(7f, 5f),
                        dashAnimation = DashAnimation(cycleDurationMs = 1100L, reverse = i % 2 == 1)
                    ),
                    curvature = 0.22f
                )
            }
        }
        findViewById<MaterialButton>(R.id.btnHide).setOnClickListener {
            mapView.selectedRegions.forEach {
                if (mapView.hideRegion(it.id)) hiddenRegions.add(it.id)
            }
        }
        findViewById<MaterialButton>(R.id.btnShowAll).setOnClickListener {
            hiddenRegions.forEach { mapView.showRegion(it) }
            hiddenRegions.clear()
        }

        findViewById<MaterialButton>(R.id.btnZoomMax).setOnClickListener { mapView.zoomTo(1f) }
        findViewById<MaterialButton>(R.id.btnZoomMin).setOnClickListener { mapView.zoomTo(0f) }
        findViewById<MaterialButton>(R.id.btnClearSelection).setOnClickListener { mapView.clearSelection() }
        findViewById<MaterialButton>(R.id.btnClearColors).setOnClickListener { mapView.clearRegionColors() }
        findViewById<MaterialButton>(R.id.btnClearMarkers).setOnClickListener { mapView.clearMarkers() }
        findViewById<MaterialButton>(R.id.btnClearShapes).setOnClickListener { mapView.clearShapes() }
        findViewById<MaterialButton>(R.id.btnClearPaths).setOnClickListener { mapView.clearPaths() }
    }

    private fun brushStyle(): ShapeStyle {
        val color = palette[brushIndex]
        return ShapeStyle(
            fillColor = Color.argb(110, Color.red(color), Color.green(color), Color.blue(color)),
            strokeColor = color,
            strokeWidth = 1.5f
        )
    }

    private fun cameraAnchor(mapView: MapView): Anchor {
        val center = mapView.cameraCenter()
        return if (center != null) Anchor.Map { PointF(center.x, center.y) }
        else Anchor.Map { PointF(width * 0.5f, height * 0.5f) }
    }

    private fun buildPalette(container: LinearLayout) {
        val density = resources.displayMetrics.density
        val size = (32 * density).toInt()
        val margin = (6 * density).toInt()
        val swatches = mutableListOf<View>()
        palette.forEachIndexed { i, color ->
            val swatch = View(this)
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke((2 * density).toInt(), Color.WHITE)
            }
            swatch.background = bg
            val lp = LinearLayout.LayoutParams(size, size)
            lp.marginEnd = margin
            swatch.layoutParams = lp
            swatch.alpha = if (i == brushIndex) 1f else 0.55f
            swatch.setOnClickListener {
                brushIndex = i
                swatches.forEachIndexed { idx, v -> v.alpha = if (idx == brushIndex) 1f else 0.55f }
            }
            swatches.add(swatch)
            container.addView(swatch)
        }
    }
}

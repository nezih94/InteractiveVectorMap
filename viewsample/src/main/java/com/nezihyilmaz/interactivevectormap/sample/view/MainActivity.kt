package com.nezihyilmaz.interactivevectormap.sample.view

import android.graphics.Color
import android.graphics.PointF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.switchmaterial.SwitchMaterial
import com.nezihyilmaz.interactivevectormap.core.model.Anchor
import com.nezihyilmaz.interactivevectormap.core.model.DashAnimation
import com.nezihyilmaz.interactivevectormap.core.model.LabelSize
import com.nezihyilmaz.interactivevectormap.core.model.MarkerType
import com.nezihyilmaz.interactivevectormap.core.model.PathEndpoint
import com.nezihyilmaz.interactivevectormap.core.model.PathStyle
import com.nezihyilmaz.interactivevectormap.core.model.SelectionMode
import com.nezihyilmaz.interactivevectormap.core.model.ShapeStyle
import com.nezihyilmaz.interactivevectormap.core.model.Transform
import com.nezihyilmaz.interactivevectormap.core.provider.Maps
import com.nezihyilmaz.interactivevectormap.core.provider.VectorMap
import com.nezihyilmaz.interactivevectormap.data.africa.Africa
import com.nezihyilmaz.interactivevectormap.data.europe.Europe
import com.nezihyilmaz.interactivevectormap.data.russia.Russia
import com.nezihyilmaz.interactivevectormap.data.turkey.Turkey
import com.nezihyilmaz.interactivevectormap.data.uk.Uk
import com.nezihyilmaz.interactivevectormap.data.usa.Usa
import com.nezihyilmaz.interactivevectormap.data.world.World
import com.nezihyilmaz.interactivevectormap.data.world2.World2
import com.nezihyilmaz.interactivevectormap.view.MapView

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
                R.id.chipMapRussia -> Maps.Russia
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

        findViewById<MaterialButton>(R.id.btnPaintRegion).setOnClickListener {
            showRegionPickerDialog(mapView, "Paint region") { id ->
                mapView.setRegionColor(id, palette[brushIndex])
            }
        }
        findViewById<MaterialButton>(R.id.btnPanToRegion).setOnClickListener {
            showRegionPickerDialog(mapView, "Pan to region") { id -> mapView.panTo(id) }
        }
        findViewById<MaterialButton>(R.id.btnHideRegion).setOnClickListener {
            showRegionPickerDialog(mapView, "Hide region") { id ->
                if (mapView.hideRegion(id)) hiddenRegions.add(id)
            }
        }
        findViewById<MaterialButton>(R.id.btnConnectRegions).setOnClickListener {
            showConnectRegionsDialog(mapView)
        }
        findViewById<MaterialButton>(R.id.btnDropPulse).setOnClickListener { showPulseDialog(mapView) }
        findViewById<MaterialButton>(R.id.btnAddLabel).setOnClickListener { showLabelDialog(mapView) }
        findViewById<MaterialButton>(R.id.btnAddCircle).setOnClickListener { showCircleDialog(mapView) }
        findViewById<MaterialButton>(R.id.btnAddRect).setOnClickListener { showRectangleDialog(mapView) }
        findViewById<MaterialButton>(R.id.btnAddPolygon).setOnClickListener { showPolygonDialog(mapView) }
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

    private fun sortedRegions(mapView: MapView): List<Pair<String, String>> =
        mapView.regions
            .map { it.id to (it.name?.ifEmpty { it.id } ?: it.id) }
            .sortedBy { it.second.lowercase() }

    private fun showRegionPickerDialog(mapView: MapView, title: String, onPick: (String) -> Unit) {
        val regions = sortedRegions(mapView)
        if (regions.isEmpty()) return
        val labels = regions.map { it.second }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(labels) { dialog, which ->
                onPick(regions[which].first)
                dialog.dismiss()
            }
            .show()
    }

    private fun showConnectRegionsDialog(mapView: MapView) {
        val regions = sortedRegions(mapView)
        if (regions.size < 2) return
        val labels = regions.map { it.second }.toTypedArray()
        val checked = BooleanArray(regions.size)
        AlertDialog.Builder(this)
            .setTitle("Connect regions")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton("Connect") { dialog, _ ->
                val ids = regions.filterIndexed { i, _ -> checked[i] }.map { it.first }
                if (ids.size >= 2) {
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
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private class PositionBinding(val currentAnchor: () -> Anchor)

    private fun addPositionPicker(container: LinearLayout, mapView: MapView): PositionBinding {
        val ctx = container.context
        val cam = mapView.cameraCenter()
        val defaultX = cam?.x ?: 0f
        val defaultY = cam?.y ?: 0f

        container.addView(sectionLabel(ctx, "Position"))
        val radioGroup = RadioGroup(ctx).apply { orientation = RadioGroup.HORIZONTAL }
        val rbCamera = RadioButton(ctx).apply { text = "Camera"; id = View.generateViewId() }
        val rbCoords = RadioButton(ctx).apply { text = "Coords"; id = View.generateViewId() }
        val rbRegion = RadioButton(ctx).apply { text = "Region"; id = View.generateViewId() }
        radioGroup.addView(rbCamera)
        radioGroup.addView(rbCoords)
        radioGroup.addView(rbRegion)
        rbCamera.isChecked = true
        container.addView(radioGroup)

        val coordsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        val editX = numberEdit(ctx, "x", "%.1f".format(defaultX), weight = 1f)
        val editY = numberEdit(ctx, "y", "%.1f".format(defaultY), weight = 1f)
        coordsRow.addView(editX)
        coordsRow.addView(editY)
        container.addView(coordsRow)

        val regionRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        var selectedRegionId: String? = null
        val regionLabel = TextView(ctx).apply {
            text = "No region chosen"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val regionBtn = MaterialButton(ctx).apply {
            text = "Choose"
            setOnClickListener {
                showRegionPickerDialog(mapView, "Pick region") { id ->
                    selectedRegionId = id
                    regionLabel.text = mapView.regions.firstOrNull { it.id == id }?.name?.ifEmpty { id } ?: id
                }
            }
        }
        regionRow.addView(regionLabel)
        regionRow.addView(regionBtn)
        container.addView(regionRow)

        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            coordsRow.visibility = if (checkedId == rbCoords.id) View.VISIBLE else View.GONE
            regionRow.visibility = if (checkedId == rbRegion.id) View.VISIBLE else View.GONE
        }

        return PositionBinding {
            when (radioGroup.checkedRadioButtonId) {
                rbCoords.id -> {
                    val x = editX.text.toString().toFloatOrNull() ?: defaultX
                    val y = editY.text.toString().toFloatOrNull() ?: defaultY
                    Anchor.Map { PointF(x, y) }
                }
                rbRegion.id -> selectedRegionId?.let { Anchor.Region(it) } ?: cameraAnchor(mapView)
                else -> cameraAnchor(mapView)
            }
        }
    }

    private fun sectionLabel(ctx: android.content.Context, text: String): TextView {
        val density = resources.displayMetrics.density
        return TextView(ctx).apply {
            this.text = text
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, (10 * density).toInt(), 0, (4 * density).toInt())
        }
    }

    private fun numberEdit(ctx: android.content.Context, hint: String, default: String, weight: Float = 0f): EditText =
        EditText(ctx).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            setText(default)
            layoutParams = LinearLayout.LayoutParams(
                if (weight > 0f) 0 else ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                weight
            )
        }

    private fun dialogContainer(): LinearLayout {
        val density = resources.displayMetrics.density
        val pad = (20 * density).toInt()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, 0)
        }
    }

    private fun wrapInScroll(content: View): ScrollView = ScrollView(this).apply { addView(content) }

    private fun showPulseDialog(mapView: MapView) {
        val container = dialogContainer()
        val pos = addPositionPicker(container, mapView)
        container.addView(sectionLabel(this, "Text (optional)"))
        val textEdit = EditText(this).apply { hint = "Pulse label" }
        container.addView(textEdit)
        AlertDialog.Builder(this)
            .setTitle("Drop pulse")
            .setView(wrapInScroll(container))
            .setPositiveButton("Add") { d, _ ->
                val text = textEdit.text?.toString()?.takeIf { it.isNotEmpty() }
                mapView.addMarker(
                    MarkerType.Pulse(color = palette[brushIndex], text = text),
                    pos.currentAnchor()
                )
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showLabelDialog(mapView: MapView) {
        val container = dialogContainer()
        val pos = addPositionPicker(container, mapView)
        container.addView(sectionLabel(this, "Text"))
        val textEdit = EditText(this).apply { setText("LABEL") }
        container.addView(textEdit)
        container.addView(sectionLabel(this, "Text size"))
        val sizeEdit = numberEdit(this, "size", "28")
        container.addView(sizeEdit)
        AlertDialog.Builder(this)
            .setTitle("Add label")
            .setView(wrapInScroll(container))
            .setPositiveButton("Add") { d, _ ->
                val text = textEdit.text?.toString()?.ifEmpty { "LABEL" } ?: "LABEL"
                val size = sizeEdit.text.toString().toFloatOrNull() ?: 28f
                mapView.addMarker(
                    MarkerType.Label(text, color = palette[brushIndex], size = LabelSize.Fixed(textSize = size)),
                    pos.currentAnchor()
                )
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showCircleDialog(mapView: MapView) {
        val container = dialogContainer()
        val pos = addPositionPicker(container, mapView)
        container.addView(sectionLabel(this, "Radius"))
        val radiusEdit = numberEdit(this, "radius", "24")
        container.addView(radiusEdit)
        AlertDialog.Builder(this)
            .setTitle("Add circle")
            .setView(wrapInScroll(container))
            .setPositiveButton("Add") { d, _ ->
                val radius = radiusEdit.text.toString().toFloatOrNull() ?: 24f
                mapView.addCircle(pos.currentAnchor(), radius = radius, style = brushStyle())
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRectangleDialog(mapView: MapView) {
        val container = dialogContainer()
        val pos = addPositionPicker(container, mapView)
        container.addView(sectionLabel(this, "Width / Height"))
        val whRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val widthEdit = numberEdit(this, "width", "70", weight = 1f)
        val heightEdit = numberEdit(this, "height", "24", weight = 1f)
        whRow.addView(widthEdit)
        whRow.addView(heightEdit)
        container.addView(whRow)
        container.addView(sectionLabel(this, "Corner radius / Rotation°"))
        val crRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cornerEdit = numberEdit(this, "corner", "6", weight = 1f)
        val rotationEdit = numberEdit(this, "rotation", "12", weight = 1f)
        crRow.addView(cornerEdit)
        crRow.addView(rotationEdit)
        container.addView(crRow)
        AlertDialog.Builder(this)
            .setTitle("Add rectangle")
            .setView(wrapInScroll(container))
            .setPositiveButton("Add") { d, _ ->
                val width = widthEdit.text.toString().toFloatOrNull() ?: 70f
                val height = heightEdit.text.toString().toFloatOrNull() ?: 24f
                val corner = cornerEdit.text.toString().toFloatOrNull() ?: 0f
                val rotation = rotationEdit.text.toString().toFloatOrNull() ?: 0f
                mapView.addRectangle(
                    pos.currentAnchor(),
                    width = width,
                    height = height,
                    cornerRadius = corner,
                    style = brushStyle(),
                    transform = Transform(rotation = rotation)
                )
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showPolygonDialog(mapView: MapView) {
        val ctx = this
        val density = resources.displayMetrics.density
        val container = dialogContainer()
        val pos = addPositionPicker(container, mapView)

        container.addView(sectionLabel(ctx, "Vertices (offsets from position)"))
        val vertexList = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        container.addView(vertexList)

        fun addRow(initial: PointF) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            val xEdit = numberEdit(ctx, "x", "%.1f".format(initial.x), weight = 1f)
            val yEdit = numberEdit(ctx, "y", "%.1f".format(initial.y), weight = 1f)
            val remove = MaterialButton(ctx).apply {
                text = "✕"
                minWidth = (48 * density).toInt()
                setOnClickListener {
                    if (vertexList.childCount > 3) vertexList.removeView(row)
                }
            }
            row.addView(xEdit)
            row.addView(yEdit)
            row.addView(remove)
            row.tag = xEdit to yEdit
            vertexList.addView(row)
        }

        listOf(PointF(0f, -22f), PointF(20f, 14f), PointF(-20f, 14f)).forEach { addRow(it) }

        val addBtn = MaterialButton(ctx).apply {
            text = "Add vertex"
            setOnClickListener { addRow(PointF(0f, 0f)) }
        }
        container.addView(addBtn)

        AlertDialog.Builder(this)
            .setTitle("Add polygon")
            .setView(wrapInScroll(container))
            .setPositiveButton("Add") { d, _ ->
                val points = mutableListOf<PointF>()
                for (i in 0 until vertexList.childCount) {
                    val row = vertexList.getChildAt(i)
                    @Suppress("UNCHECKED_CAST")
                    val pair = row.tag as Pair<EditText, EditText>
                    val x = pair.first.text.toString().toFloatOrNull() ?: 0f
                    val y = pair.second.text.toString().toFloatOrNull() ?: 0f
                    points.add(PointF(x, y))
                }
                if (points.size >= 3) {
                    mapView.addPolygon(pos.currentAnchor(), points = points, style = brushStyle())
                }
                d.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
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

package com.nezih.viewsample

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.usa.Usa
import com.nezih.map.view.MapView

class UsaActivity : AppCompatActivity() {

    private val palette = intArrayOf(
        Color.parseColor("#1E88E5"),
        Color.parseColor("#E53935"),
        Color.parseColor("#43A047"),
        Color.parseColor("#FFB300"),
        Color.parseColor("#8E24AA"),
        Color.parseColor("#00BFA5"),
        Color.parseColor("#6D4C41")
    )
    private var activeBrush: Int = palette[0]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_usa)

        val mapView = findViewById<MapView>(R.id.mapView)
        val selectedText = findViewById<TextView>(R.id.selectedText)
        val paletteRow = findViewById<LinearLayout>(R.id.paletteRow)

        buildPalette(paletteRow)

        mapView.animationDurationMs = 380L
        mapView.setMap(Maps.Usa)
        mapView.selectionMode = SelectionMode.Multiple

        mapView.setOnSelectionChangedListener { regions ->
            selectedText.text = when {
                regions.isEmpty() -> "No states selected"
                regions.size <= 6 -> regions.joinToString { it.name.orEmpty().ifEmpty { it.id } }
                else -> "${regions.size} states selected"
            }
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<MaterialButton>(R.id.btnPaint).setOnClickListener {
            mapView.selectedRegions.forEach { mapView.setRegionColor(it.id, activeBrush) }
        }
        findViewById<MaterialButton>(R.id.btnErase).setOnClickListener {
            mapView.selectedRegions.forEach { mapView.clearRegionColor(it.id) }
        }
        findViewById<MaterialButton>(R.id.btnPan).setOnClickListener {
            val region = mapView.selectedRegions.firstOrNull() ?: return@setOnClickListener
            mapView.panTo(region.id, targetZoom = 5f)
        }
        findViewById<MaterialButton>(R.id.btnReset).setOnClickListener {
            mapView.clearRegionColors()
            mapView.clearSelection()
            mapView.zoomTo(0f)
        }
    }

    private fun buildPalette(row: LinearLayout) {
        row.removeAllViews()
        val density = resources.displayMetrics.density
        val size = (40 * density).toInt()
        val margin = (6 * density).toInt()
        val ring = (3 * density).toInt()

        palette.forEachIndexed { index, color ->
            val swatch = View(this).apply {
                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke(ring, if (color == activeBrush) Color.parseColor("#1B1430") else Color.TRANSPARENT)
                }
                background = bg
                val lp = LinearLayout.LayoutParams(size, size)
                lp.marginEnd = margin
                layoutParams = lp
                setOnClickListener {
                    activeBrush = color
                    updateSwatches(row)
                }
            }
            row.addView(swatch)
        }
    }

    private fun updateSwatches(row: LinearLayout) {
        val ring = (3 * resources.displayMetrics.density).toInt()
        for (i in 0 until row.childCount) {
            val swatch = row.getChildAt(i)
            val color = palette[i]
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke(ring, if (color == activeBrush) Color.parseColor("#1B1430") else Color.TRANSPARENT)
            }
            swatch.background = bg
        }
    }
}

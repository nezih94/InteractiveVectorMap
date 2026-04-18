package com.nezih.viewsample

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.RegionId
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.turkey.Turkey
import com.nezih.map.turkey.TR06
import com.nezih.map.turkey.TR34
import com.nezih.map.turkey.Turkey
import com.nezih.map.view.MapView

class TurkeyActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_turkey)

        val mapView = findViewById<MapView>(R.id.mapView)
        val selectedName = findViewById<TextView>(R.id.selectedName)
        val selectedCode = findViewById<TextView>(R.id.selectedCode)

        mapView.animationDurationMs = 420L
        mapView.setMap(Maps.Turkey) {
            mapView.addMarker(
                MarkerType.Pulse(color = Color.parseColor("#E53935"), text = "Ankara"),
                Anchor.Region(RegionId.Turkey.TR06)
            )
            mapView.addMarker(
                MarkerType.Pulse(color = Color.parseColor("#1E88E5"), text = "İstanbul"),
                Anchor.Region(RegionId.Turkey.TR34)
            )
            mapView.selectRegion(RegionId.Turkey.TR06, animate = false)
        }
        mapView.selectionMode = SelectionMode.Single

        mapView.setOnSelectionChangedListener { regions ->
            val region = regions.firstOrNull()
            if (region == null) {
                selectedName.text = "Tap a province"
                selectedCode.text = "—"
            } else {
                selectedName.text = region.name ?: region.id
                selectedCode.text = region.id
            }
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<MaterialButton>(R.id.btnPan).setOnClickListener {
            val region = mapView.selectedRegions.firstOrNull() ?: return@setOnClickListener
            mapView.panTo(region.id, targetZoom = 4.5f)
        }
        findViewById<MaterialButton>(R.id.btnZoomIn).setOnClickListener {
            val region = mapView.selectedRegions.firstOrNull() ?: return@setOnClickListener
            mapView.panTo(region.id, targetZoom = 10f)
        }
        findViewById<MaterialButton>(R.id.btnPaint).setOnClickListener {
            val region = mapView.selectedRegions.firstOrNull() ?: return@setOnClickListener
            mapView.setRegionColor(region.id, Color.parseColor("#E53935"))
        }
        findViewById<MaterialButton>(R.id.btnPulse).setOnClickListener {
            val region = mapView.selectedRegions.firstOrNull() ?: return@setOnClickListener
            mapView.addMarker(
                MarkerType.Pulse(
                    color = Color.parseColor("#FFB300"),
                    text = region.name ?: region.id,
                    textColor = Color.parseColor("#1B1430")
                ),
                Anchor.Region(region.id)
            )
        }
        findViewById<MaterialButton>(R.id.btnReset).setOnClickListener {
            mapView.clearRegionColors()
            mapView.clearMarkers()
            mapView.clearSelection()
            mapView.zoomTo(0f)
        }
    }
}

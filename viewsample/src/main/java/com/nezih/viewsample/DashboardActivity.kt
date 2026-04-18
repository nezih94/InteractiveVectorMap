package com.nezih.viewsample

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.RegionId
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.turkey.Turkey
import com.nezih.map.data.usa.Usa
import com.nezih.map.data.world.World
import com.nezih.map.view.MapView
import com.nezih.map.world.TR
import com.nezih.map.world.US
import com.nezih.map.world.World

class DashboardActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        val worldMap = findViewById<MapView>(R.id.worldMap)
        val turkeyMap = findViewById<MapView>(R.id.turkeyMap)
        val usaMap = findViewById<MapView>(R.id.usaMap)
        val worldBadge = findViewById<TextView>(R.id.worldBadge)
        val turkeyBadge = findViewById<TextView>(R.id.turkeyBadge)
        val usaBadge = findViewById<TextView>(R.id.usaBadge)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        worldMap.selectionMode = SelectionMode.Single
        turkeyMap.selectionMode = SelectionMode.None
        usaMap.selectionMode = SelectionMode.None
        turkeyMap.interactionEnabled = false
        usaMap.interactionEnabled = false

        worldMap.setMap(Maps.World) {
            worldMap.setRegionColor(RegionId.World.TR, Color.parseColor("#F8BBD0"))
            worldMap.setRegionColor(RegionId.World.US, Color.parseColor("#C8E6C9"))
            worldMap.addMarker(
                MarkerType.Pulse(color = Color.parseColor("#E53935")),
                Anchor.Region(RegionId.World.TR)
            )
            worldMap.addMarker(
                MarkerType.Pulse(color = Color.parseColor("#43A047")),
                Anchor.Region(RegionId.World.US)
            )
        }
        turkeyMap.setMap(Maps.Turkey)
        usaMap.setMap(Maps.Usa)

        worldMap.setOnSelectionChangedListener { regions ->
            val picked = regions.firstOrNull()
            worldBadge.text = picked?.name?.uppercase() ?: "Pick a country"
            when (picked?.id) {
                RegionId.World.TR -> {
                    turkeyBadge.text = "Turkey highlighted"
                    usaBadge.text = "US — all states"
                    highlightAll(turkeyMap, Color.parseColor("#F48FB1"))
                    usaMap.clearRegionColors()
                }
                RegionId.World.US -> {
                    usaBadge.text = "USA highlighted"
                    turkeyBadge.text = "TR — all provinces"
                    highlightAll(usaMap, Color.parseColor("#A5D6A7"))
                    turkeyMap.clearRegionColors()
                }
                null -> {
                    turkeyBadge.text = "TR — all provinces"
                    usaBadge.text = "US — all states"
                    turkeyMap.clearRegionColors()
                    usaMap.clearRegionColors()
                }
                else -> {
                    turkeyBadge.text = "TR — all provinces"
                    usaBadge.text = "US — all states"
                    turkeyMap.clearRegionColors()
                    usaMap.clearRegionColors()
                }
            }
        }
    }

    private fun highlightAll(mapView: MapView, color: Int) {
        mapView.regions.forEach { mapView.setRegionColor(it.id, color) }
    }
}

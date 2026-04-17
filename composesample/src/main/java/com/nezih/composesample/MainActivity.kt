package com.nezih.composesample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nezih.map.compose.InteractiveMap
import com.nezih.map.compose.rememberInteractiveMapState
import android.graphics.PointF
import com.nezih.map.core.model.LabelSize
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.Transform
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.model.ShapeStyle
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.usa.Usa
import com.nezih.map.data.world.World
import com.nezih.map.world.*
import com.nezih.map.core.model.RegionId
import kotlinx.coroutines.launch
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.White
                ) {
                    val worldMap = Maps.World
                    
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Text(
                            text = "Interactive Map (Compose)",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        val mapState = rememberInteractiveMapState(
                            initialSelectionMode = SelectionMode.Multiple
                        )
                        val coroutineScope = rememberCoroutineScope()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Button(onClick = { coroutineScope.launch { mapState.zoomTo(1f) } }) {
                                Text("Zoom Max")
                            }
                            Button(onClick = { coroutineScope.launch { mapState.zoomTo(0f) } }) {
                                Text("Zoom Min")
                            }
                            Button(onClick = { coroutineScope.launch { mapState.panTo(RegionId.World.US, 5f) } }) {
                                Text("Pan US")
                            }
                            Button(onClick = { coroutineScope.launch { mapState.panTo(RegionId.World.TR, 5f) } }) {
                                Text("Pan TR")
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))

                        var expanded by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { expanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Selection Mode: ${mapState.selectionMode.name}")
                            }
                            DropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                SelectionMode.values().forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.name) },
                                        onClick = {
                                            mapState.selectionMode = mode
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        
                        InteractiveMap(
                            mapData = worldMap,
                            state = mapState,
                            modifier = Modifier.weight(1f),
                            onMapLoaded = {
                                applyRandomRegionColors(mapState)
                                mapState.addMarker(MarkerType.Pulse(text = "Deneme"), Anchor.Region(RegionId.World.US))
                                mapState.addMarker(MarkerType.Pulse(text = "Hi"), Anchor.Region(RegionId.World.DK))
                                mapState.addMarker(MarkerType.Pulse(text = "asd"), Anchor.Region(RegionId.World.CA))
                                mapState.addMarker(MarkerType.Pulse(), Anchor.Region(RegionId.World.RU))
                                mapState.addMarker(MarkerType.Pulse(), Anchor.Region(RegionId.World.TR))

                                // Label sized to fit Russia's region bounds
                                mapState.addMarker(MarkerType.Label("RUSSIA", color = 0xFF444444.toInt(), size = LabelSize.FitRegion), Anchor.Region(RegionId.World.RU))
                                // Label sized to fit Brazil's region bounds
                                mapState.addMarker(MarkerType.Label("BRAZIL", color = 0xFF444444.toInt(), size = LabelSize.FitRegion), Anchor.Region(RegionId.World.BR))
                                // Label with explicit width, positioned on the map, rotated
                                mapState.addMarker(MarkerType.Label("Atlantic Ocean", color = 0xFF1565C0.toInt(), size = LabelSize.Bounds(width = 80f)), Anchor.Map {
                                    PointF(width * 0.38f, height * 0.48f) }, transform = Transform(rotation = -20f))
                                // Pulse marker translated away from region center
                                mapState.addMarker(MarkerType.Pulse(text = "Offset"), Anchor.Region(RegionId.World.AU), transform = Transform(translationX = 30f, translationY = -15f))

                                // --- Example shapes -----------------------------------------

                                // Circle at the center of India
                                mapState.addCircle(
                                    position = Anchor.Region(RegionId.World.IN),
                                    radius = 14f,
                                    style = ShapeStyle(
                                        fillColor = 0x6EF44336.toInt(),
                                        strokeColor = 0xFFB71C1C.toInt(),
                                        strokeWidth = 1.5f
                                    )
                                )

                                // Rounded rectangle over Germany, rotated 15°
                                mapState.addRectangle(
                                    position = Anchor.Region(RegionId.World.DE),
                                    width = 40f,
                                    height = 20f,
                                    cornerRadius = 4f,
                                    style = ShapeStyle(
                                        fillColor = 0x644CAF50.toInt(),
                                        strokeColor = 0xFF1B5E20.toInt(),
                                        strokeWidth = 1.5f
                                    ),
                                    transform = Transform(rotation = 15f)
                                )

                                // Triangle polygon over Brazil
                                mapState.addPolygon(
                                    position = Anchor.Region(RegionId.World.BR),
                                    points = listOf(
                                        PointF(0f, -18f),
                                        PointF(16f, 12f),
                                        PointF(-16f, 12f)
                                    ),
                                    style = ShapeStyle(
                                        fillColor = 0x6EFFC107.toInt(),
                                        strokeColor = 0xFFF57F17.toInt(),
                                        strokeWidth = 1.5f
                                    )
                                )

                                // Polyline "route" across the North Atlantic
                                mapState.addPolyline(
                                    position = Anchor.Map { PointF(width * 0.36f, height * 0.38f) },
                                    points = listOf(
                                        PointF(-50f,  10f),
                                        PointF(-20f, -10f),
                                        PointF( 15f,   0f),
                                        PointF( 45f,  15f)
                                    ),
                                    style = ShapeStyle(
                                        fillColor = 0x00000000,
                                        strokeColor = 0xFF1565C0.toInt(),
                                        strokeWidth = 2f
                                    )
                                )
                            }
                        )
                        
                        val names = mapState.selectedRegions.joinToString { it.name.orEmpty() }
                        Text(
                            text = "Selected Regions: ${if (names.isEmpty()) "None" else names}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun applyRandomRegionColors(mapState: com.nezih.map.compose.InteractiveMapState) {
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
            mapState.setRegionColor(
                regionId,
                Color(
                    red = Random.nextInt(64, 256),
                    green = Random.nextInt(64, 256),
                    blue = Random.nextInt(64, 256)
                )
            )
        }
}

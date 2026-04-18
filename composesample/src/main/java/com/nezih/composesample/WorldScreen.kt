package com.nezih.composesample

import android.graphics.PointF
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nezih.map.compose.InteractiveMap
import com.nezih.map.compose.rememberInteractiveMapState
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
import kotlinx.coroutines.launch

private val highlightPalette = listOf(
    Color(0xFFFFB300),
    Color(0xFF00BFA5),
    Color(0xFFE53935),
    Color(0xFF43A047),
    Color(0xFF1E88E5),
    Color(0xFF8E24AA)
)

@Composable
fun WorldScreen(onBack: () -> Unit) {
    val state = rememberInteractiveMapState(initialSelectionMode = SelectionMode.Multiple)
    val scope = rememberCoroutineScope()
    var highlightIndex by remember { mutableIntStateOf(0) }
    var gesturesEnabled by remember { mutableStateOf(true) }
    state.interactionEnabled = gesturesEnabled
    state.animationDurationMs = 380L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        ScreenHeader(
            title = "World Tour",
            subtitle = "Tap regions, then drive the actions below.",
            accent = BrandPrimary,
            onBack = onBack
        )

        Spacer(Modifier.height(20.dp))
        SectionTitle("Selection mode")
        Spacer(Modifier.height(6.dp))
        SelectionModeChips(state.selectionMode) { state.selectionMode = it }

        Spacer(Modifier.height(18.dp))
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            InteractiveMap(
                mapData = Maps.World,
                state = state,
                selectedColor = BrandPrimary,
                defaultColor = MapDefault,
                borderColor = MapBorder,
                modifier = Modifier.padding(10.dp),
                onMapLoaded = { seedWorld(state) }
            )
        }

        Spacer(Modifier.height(14.dp))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                SectionTitle("Selected regions")
                Spacer(Modifier.height(4.dp))
                val selected = state.selectedRegions
                Text(
                    text = when {
                        selected.isEmpty() -> "None"
                        else -> selected.joinToString { it.name.orEmpty().ifEmpty { it.id } }
                    },
                    fontSize = 15.sp,
                    color = TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when (selected.size) {
                        0 -> "Pick 1+ regions to enable actions. Pick 2+ to connect them."
                        1 -> "One region picked — try Pan, Zoom or Drop Pulse."
                        else -> "${selected.size} regions picked — Connect them for an animated path."
                    },
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("Selection-driven actions")
        Spacer(Modifier.height(6.dp))
        ActionRow {
            PrimaryAction("Pan to selected", enabled = state.selectedRegions.isNotEmpty()) {
                val region = state.selectedRegions.firstOrNull() ?: return@PrimaryAction
                scope.launch { state.panTo(region.id, targetZoom = 4f) }
            }
            PrimaryAction("Zoom into selected", enabled = state.selectedRegions.isNotEmpty()) {
                val region = state.selectedRegions.firstOrNull() ?: return@PrimaryAction
                scope.launch { state.panTo(region.id, targetZoom = 9f) }
            }
            TonalAction("Highlight", enabled = state.selectedRegions.isNotEmpty()) {
                val color = highlightPalette[highlightIndex % highlightPalette.size]
                highlightIndex++
                state.selectedRegions.forEach { state.setRegionColor(it.id, color) }
            }
            TonalAction("Drop pulse", enabled = state.selectedRegions.isNotEmpty()) {
                state.selectedRegions.forEach { region ->
                    state.addMarker(
                        MarkerType.Pulse(
                            color = 0xFFFFB300.toInt(),
                            text = region.name,
                            textColor = 0xFF1B1430.toInt()
                        ),
                        Anchor.Region(region.id)
                    )
                }
            }
            TonalAction("Connect selected", enabled = state.selectedRegions.size >= 2) {
                val ids = state.selectedRegions.map { it.id }
                ids.zipWithNext().forEachIndexed { i, (from, to) ->
                    state.addPath(
                        from = PathEndpoint.Region(from),
                        to = PathEndpoint.Region(to),
                        style = PathStyle(
                            color = 0xFF00BFA5.toInt(),
                            width = 2.2f,
                            dashPattern = floatArrayOf(7f, 5f),
                            dashAnimation = DashAnimation(
                                cycleDurationMs = 1100L,
                                reverse = i % 2 == 1
                            )
                        ),
                        curvature = 0.22f
                    )
                }
            }
            OutlinedAction("Clear selection") { state.clearSelection() }
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("Map controls")
        Spacer(Modifier.height(6.dp))
        ActionRow {
            TonalAction("Zoom max") { scope.launch { state.zoomTo(1f) } }
            TonalAction("Zoom min") { scope.launch { state.zoomTo(0f) } }
            TonalAction("Reset colors") {
                state.clearRegionColors()
                highlightIndex = 0
            }
            TonalAction("Clear shapes") { state.clearShapes() }
            TonalAction("Clear paths") { state.clearPaths() }
            TonalAction("Clear markers") { state.clearMarkers() }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Gestures enabled",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = gesturesEnabled,
                onCheckedChange = { gesturesEnabled = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = BrandPrimary
                )
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

private fun seedWorld(state: com.nezih.map.compose.InteractiveMapState) {
    mapOf(
        RegionId.World.US to 0xFFFFD54F.toInt(),
        RegionId.World.BR to 0xFFAED581.toInt(),
        RegionId.World.DE to 0xFF90CAF9.toInt(),
        RegionId.World.IN to 0xFFFFAB91.toInt(),
        RegionId.World.TR to 0xFFF48FB1.toInt(),
        RegionId.World.JP to 0xFFCE93D8.toInt(),
        RegionId.World.AU to 0xFF80CBC4.toInt()
    ).forEach { (id, argb) -> state.setRegionColor(id, Color(argb)) }

    val ruPulse = state.addMarker(
        MarkerType.Pulse(color = 0xFFE53935.toInt(), text = "Moscow"),
        Anchor.Region(RegionId.World.RU)
    )
    state.addMarker(
        MarkerType.Pulse(color = 0xFF1E88E5.toInt(), text = "USA"),
        Anchor.Region(RegionId.World.US)
    )
    state.addMarker(
        MarkerType.Pulse(color = 0xFF43A047.toInt(), text = "Toronto"),
        Anchor.Region(RegionId.World.CA)
    )
    state.addMarker(
        MarkerType.Pulse(color = 0xFFFFB300.toInt(), text = "Copenhagen"),
        Anchor.Region(RegionId.World.DK)
    )
    state.addMarker(
        MarkerType.Pulse(color = 0xFF8E24AA.toInt(), text = "Istanbul"),
        Anchor.Region(RegionId.World.TR)
    )
    state.addMarker(
        MarkerType.Pulse(text = "Sydney"),
        Anchor.Region(RegionId.World.AU),
        transform = Transform(translationX = 30f, translationY = -12f)
    )

    state.addMarker(
        MarkerType.Label("RUSSIA", color = 0xFF3E2B63.toInt(), size = LabelSize.Fixed(textSize = 34f)),
        Anchor.Region(RegionId.World.RU)
    )
    state.addMarker(
        MarkerType.Label("BRAZIL", color = 0xFF3E2B63.toInt(), size = LabelSize.Fixed(textSize = 30f)),
        Anchor.Region(RegionId.World.BR)
    )
    state.addMarker(
        MarkerType.Label("Atlantic Ocean", color = 0xFF1565C0.toInt(), size = LabelSize.Fixed(textSize = 16f)),
        Anchor.Map { PointF(width * 0.38f, height * 0.48f) },
        transform = Transform(rotation = -18f)
    )
    state.addMarker(
        MarkerType.Label("Pacific", color = 0xFF1565C0.toInt(), size = LabelSize.Fixed(textSize = 16f)),
        Anchor.Map { PointF(width * 0.12f, height * 0.55f) },
        transform = Transform(rotation = 14f)
    )

    state.addCircle(
        position = Anchor.Region(RegionId.World.IN),
        radius = 18f,
        style = ShapeStyle(
            fillColor = android.graphics.Color.argb(90, 244, 67, 54),
            strokeColor = android.graphics.Color.rgb(183, 28, 28),
            strokeWidth = 1.5f
        )
    )
    state.addRectangle(
        position = Anchor.Region(RegionId.World.DE),
        width = 70f,
        height = 22f,
        cornerRadius = 6f,
        style = ShapeStyle(
            fillColor = android.graphics.Color.argb(110, 76, 175, 80),
            strokeColor = android.graphics.Color.rgb(27, 94, 32),
            strokeWidth = 1.2f
        ),
        transform = Transform(rotation = 18f)
    )
    state.addPolygon(
        position = Anchor.Region(RegionId.World.BR),
        points = listOf(
            PointF(0f, -22f),
            PointF(20f, 14f),
            PointF(-20f, 14f)
        ),
        style = ShapeStyle(
            fillColor = android.graphics.Color.argb(110, 255, 193, 7),
            strokeColor = android.graphics.Color.rgb(245, 127, 23),
            strokeWidth = 1.5f
        )
    )
    state.addPolyline(
        position = Anchor.Map { PointF(width * 0.34f, height * 0.42f) },
        points = listOf(
            PointF(-55f, 10f),
            PointF(-20f, -10f),
            PointF(15f, 0f),
            PointF(45f, 15f)
        ),
        style = ShapeStyle(
            fillColor = android.graphics.Color.TRANSPARENT,
            strokeColor = android.graphics.Color.rgb(21, 101, 192),
            strokeWidth = 2f
        )
    )

    state.addPath(
        from = PathEndpoint.Region(RegionId.World.US),
        to = PathEndpoint.Region(RegionId.World.GB),
        style = PathStyle(
            color = 0xFF1565C0.toInt(),
            width = 2f,
            dashPattern = floatArrayOf(8f, 6f),
            dashAnimation = DashAnimation(cycleDurationMs = 1200L)
        ),
        curvature = 0.25f
    )
    state.addPath(
        from = PathEndpoint.Region(RegionId.World.BR),
        to = PathEndpoint.Region(RegionId.World.ZA),
        style = PathStyle(color = 0xFFF57F17.toInt(), width = 2f),
        curvature = -0.2f
    )
    state.addPath(
        from = PathEndpoint.Region(RegionId.World.JP),
        to = PathEndpoint.Region(RegionId.World.US),
        style = PathStyle(
            color = 0xFF00796B.toInt(),
            width = 2f,
            dashPattern = floatArrayOf(4f, 4f),
            dashAnimation = DashAnimation(cycleDurationMs = 1000L)
        ),
        curvature = -0.35f
    )
    if (ruPulse != null) {
        state.addPath(
            from = PathEndpoint.Marker(ruPulse),
            to = PathEndpoint.Region(RegionId.World.IN),
            style = PathStyle(
                color = 0xFF7B1FA2.toInt(),
                width = 1.8f,
                dashPattern = floatArrayOf(6f, 4f),
                dashAnimation = DashAnimation(cycleDurationMs = 900L, reverse = true)
            ),
            curvature = 0.2f
        )
    }
}

package com.nezih.composesample

import android.graphics.PointF
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nezih.map.compose.InteractiveMap
import com.nezih.map.compose.InteractiveMapState
import com.nezih.map.compose.rememberInteractiveMapState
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
import kotlinx.coroutines.launch

private val palette = listOf(
    Color(0xFFFFB300),
    Color(0xFF00BFA5),
    Color(0xFFE53935),
    Color(0xFF43A047),
    Color(0xFF1E88E5),
    Color(0xFF8E24AA),
    Color(0xFFF06292)
)

private enum class MapChoice(val label: String, val map: VectorMap) {
    World("World", Maps.World),
    Turkey("Turkey", Maps.Turkey),
    Usa("USA", Maps.Usa),
    Uk("UK", Maps.Uk),
    Europe("Europe", Maps.Europe),
    Africa("Africa", Maps.Africa),
    World2("World 2", Maps.World2)
}

@Composable
fun StudioScreen() {
    val state = rememberInteractiveMapState(initialSelectionMode = SelectionMode.Multiple)
    val scope = rememberCoroutineScope()
    var mapChoice by remember { mutableStateOf(MapChoice.World) }
    var brushIndex by remember { mutableIntStateOf(0) }
    var gesturesEnabled by remember { mutableStateOf(true) }
    val hidden = remember { mutableSetOf<String>() }
    state.interactionEnabled = gesturesEnabled
    state.animationDurationMs = 380L

    val brush = palette[brushIndex]
    val selected = state.selectedRegions

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Map Studio", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text(
            "Everything in one screen — pick a map, then drive the actions below.",
            fontSize = 14.sp,
            color = TextSecondary
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MapChoice.values().forEach { choice ->
                FilterChip(
                    selected = mapChoice == choice,
                    onClick = {
                        mapChoice = choice
                        hidden.clear()
                        brushIndex = 0
                    },
                    label = { Text(choice.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
        ) {
            InteractiveMap(
                mapData = mapChoice.map,
                state = state,
                selectedColor = BrandPrimary,
                defaultColor = MapDefault,
                borderColor = MapBorder,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        }

        Spacer(Modifier.height(12.dp))
        Column {
            Text(
                text = when {
                    selected.isEmpty() -> "None selected"
                    selected.size <= 4 -> selected.joinToString { it.name.orEmpty().ifEmpty { it.id } }
                    else -> "${selected.size} regions selected"
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SelectionModeChips(state.selectionMode) { state.selectionMode = it }
                Spacer(Modifier.weight(1f))
                Text("Gestures", fontSize = 13.sp, color = TextSecondary)
                Spacer(Modifier.size(6.dp))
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
            Text("PAINT PALETTE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                palette.forEachIndexed { i, color ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (i == brushIndex) 3.dp else 2.dp,
                                color = if (i == brushIndex) BrandPrimary else Color.White,
                                shape = CircleShape
                            )
                            .clickable { brushIndex = i }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            ActionRow {
                PrimaryAction("Paint selected", enabled = selected.isNotEmpty()) {
                    selected.forEach { state.setRegionColor(it.id, brush) }
                }
                PrimaryAction("Pan to selected", enabled = selected.isNotEmpty()) {
                    selected.firstOrNull()?.let { scope.launch { state.panTo(it.id, targetZoom = 4f) } }
                }
                PrimaryAction("Zoom into selected", enabled = selected.isNotEmpty()) {
                    selected.firstOrNull()?.let { scope.launch { state.panTo(it.id, targetZoom = 9f) } }
                }
                TonalAction("Drop pulse", enabled = selected.isNotEmpty()) {
                    selected.forEach { region ->
                        state.addMarker(
                            MarkerType.Pulse(color = brush.toArgb(), text = region.name),
                            Anchor.Region(region.id)
                        )
                    }
                }
                TonalAction("Add label") {
                    state.addMarker(
                        MarkerType.Label("LABEL", color = brush.toArgb(), size = LabelSize.Fixed(textSize = 28f)),
                        state.cameraAnchor()
                    )
                }
                TonalAction("Add circle") {
                    state.addCircle(state.cameraAnchor(), radius = 24f, style = brushStyle(brush))
                }
                TonalAction("Add rectangle") {
                    state.addRectangle(
                        state.cameraAnchor(),
                        width = 70f,
                        height = 24f,
                        cornerRadius = 6f,
                        style = brushStyle(brush),
                        transform = Transform(rotation = 12f)
                    )
                }
                TonalAction("Add polygon") {
                    state.addPolygon(
                        state.cameraAnchor(),
                        points = listOf(PointF(0f, -22f), PointF(20f, 14f), PointF(-20f, 14f)),
                        style = brushStyle(brush)
                    )
                }
                TonalAction("Connect selected", enabled = selected.size >= 2) {
                    val ids = selected.map { it.id }
                    ids.zipWithNext().forEachIndexed { i, (from, to) ->
                        state.addPath(
                            from = PathEndpoint.Region(from),
                            to = PathEndpoint.Region(to),
                            style = PathStyle(
                                color = brush.toArgb(),
                                width = 2.2f,
                                dashPattern = floatArrayOf(7f, 5f),
                                dashAnimation = DashAnimation(cycleDurationMs = 1100L, reverse = i % 2 == 1)
                            ),
                            curvature = 0.22f
                        )
                    }
                }
                TonalAction("Hide selected", enabled = selected.isNotEmpty()) {
                    selected.forEach {
                        if (state.hideRegion(it.id)) hidden.add(it.id)
                    }
                }
                TonalAction("Show all") {
                    hidden.forEach { state.showRegion(it) }
                    hidden.clear()
                }
            }

            Spacer(Modifier.height(8.dp))
            ActionRow {
                TonalAction("Zoom max") { scope.launch { state.zoomTo(1f) } }
                TonalAction("Zoom min") { scope.launch { state.zoomTo(0f) } }
                OutlinedAction("Clear selection") { state.clearSelection() }
                OutlinedAction("Clear colors") { state.clearRegionColors() }
                OutlinedAction("Clear markers") { state.clearMarkers() }
                OutlinedAction("Clear shapes") { state.clearShapes() }
                OutlinedAction("Clear paths") { state.clearPaths() }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun InteractiveMapState.cameraAnchor(): Anchor {
    val center = cameraCenter()
    return if (center != null) Anchor.Map { PointF(center.x, center.y) }
    else Anchor.Map { PointF(width * 0.5f, height * 0.5f) }
}

private fun brushStyle(color: Color): ShapeStyle {
    val argb = color.toArgb()
    val fill = android.graphics.Color.argb(
        110,
        android.graphics.Color.red(argb),
        android.graphics.Color.green(argb),
        android.graphics.Color.blue(argb)
    )
    return ShapeStyle(fillColor = fill, strokeColor = argb, strokeWidth = 1.5f)
}


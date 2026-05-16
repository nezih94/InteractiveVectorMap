package com.nezihyilmaz.interactivevectormap.sample.compose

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.nezihyilmaz.interactivevectormap.compose.InteractiveMap
import com.nezihyilmaz.interactivevectormap.compose.InteractiveMapState
import com.nezihyilmaz.interactivevectormap.compose.rememberInteractiveMapState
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
    Russia("Russia", Maps.Russia),
    World2("World 2", Maps.World2)
}

private sealed class PickerMode(val title: String) {
    class Single(title: String, val onPick: (String) -> Unit) : PickerMode(title)
    class Multi(title: String, val minCount: Int, val onConfirm: (List<String>) -> Unit) : PickerMode(title)
}

private enum class BuilderMode { Pulse, Label, Circle, Rectangle, Polygon }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen() {
    val state = rememberInteractiveMapState(initialSelectionMode = SelectionMode.Multiple)
    val scope = rememberCoroutineScope()
    var mapChoice by remember { mutableStateOf(MapChoice.World) }
    var brushIndex by remember { mutableIntStateOf(0) }
    var gesturesEnabled by remember { mutableStateOf(true) }
    val hidden = remember { mutableSetOf<String>() }
    var pickerMode by remember { mutableStateOf<PickerMode?>(null) }
    val pickerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var builderMode by remember { mutableStateOf<BuilderMode?>(null) }
    val builderSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                PrimaryAction("Paint region…") {
                    pickerMode = PickerMode.Single("Paint region") { id ->
                        state.setRegionColor(id, brush)
                    }
                }
                PrimaryAction("Pan to region…") {
                    pickerMode = PickerMode.Single("Pan to region") { id ->
                        scope.launch { state.panTo(id) }
                    }
                }
                TonalAction("Drop pulse") { builderMode = BuilderMode.Pulse }
                TonalAction("Add label") { builderMode = BuilderMode.Label }
                TonalAction("Add circle") { builderMode = BuilderMode.Circle }
                TonalAction("Add rectangle") { builderMode = BuilderMode.Rectangle }
                TonalAction("Add polygon") { builderMode = BuilderMode.Polygon }
                TonalAction("Connect regions…") {
                    val pathColor = brush.toArgb()
                    pickerMode = PickerMode.Multi("Connect regions", minCount = 2) { ids ->
                        ids.zipWithNext().forEachIndexed { i, (from, to) ->
                            state.addPath(
                                from = PathEndpoint.Region(from),
                                to = PathEndpoint.Region(to),
                                style = PathStyle(
                                    color = pathColor,
                                    width = 2.2f,
                                    dashPattern = floatArrayOf(7f, 5f),
                                    dashAnimation = DashAnimation(cycleDurationMs = 1100L, reverse = i % 2 == 1)
                                ),
                                curvature = 0.22f
                            )
                        }
                    }
                }
                TonalAction("Hide region…") {
                    pickerMode = PickerMode.Single("Hide region") { id ->
                        if (state.hideRegion(id)) hidden.add(id)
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

    pickerMode?.let { mode ->
        val regions = remember(mapChoice, state.regions.size) {
            state.regions
                .map { it.id to (it.name?.ifEmpty { it.id } ?: it.id) }
                .sortedBy { it.second.lowercase() }
        }
        ModalBottomSheet(
            onDismissRequest = { pickerMode = null },
            sheetState = pickerSheetState,
            containerColor = CardBg
        ) {
            Text(
                mode.title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            val closePicker: () -> Unit = {
                scope.launch {
                    pickerSheetState.hide()
                    pickerMode = null
                }
            }
            when (mode) {
                is PickerMode.Single -> Column(Modifier.fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(regions, key = { it.first }) { (id, label) ->
                            Text(
                                text = label,
                                fontSize = 15.sp,
                                color = TextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        mode.onPick(id)
                                        closePicker()
                                    }
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = closePicker) { Text("Cancel") }
                    }
                }
                is PickerMode.Multi -> {
                    val checked = remember(mode) { mutableStateOf(setOf<String>()) }
                    Column(Modifier.fillMaxWidth()) {
                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            items(regions, key = { it.first }) { (id, label) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            checked.value = checked.value.toMutableSet().apply {
                                                if (contains(id)) remove(id) else add(id)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Checkbox(
                                        checked = id in checked.value,
                                        onCheckedChange = { on ->
                                            checked.value = checked.value.toMutableSet().apply {
                                                if (on) add(id) else remove(id)
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = BrandPrimary)
                                    )
                                    Text(text = label, fontSize = 15.sp, color = TextPrimary)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = closePicker) { Text("Cancel") }
                            Spacer(Modifier.size(8.dp))
                            PrimaryAction(
                                text = "Confirm",
                                enabled = checked.value.size >= mode.minCount
                            ) {
                                val ordered = regions.map { it.first }.filter { it in checked.value }
                                mode.onConfirm(ordered)
                                closePicker()
                            }
                        }
                    }
                }
            }
        }
    }

    builderMode?.let { mode ->
        val cam = remember(mode) { state.cameraCenter() ?: PointF(0f, 0f) }
        val regions = remember(mapChoice, state.regions.size) {
            state.regions
                .map { it.id to (it.name?.ifEmpty { it.id } ?: it.id) }
                .sortedBy { it.second.lowercase() }
        }
        val dismiss: () -> Unit = {
            scope.launch {
                builderSheetState.hide()
                builderMode = null
            }
        }
        ModalBottomSheet(
            onDismissRequest = { builderMode = null },
            sheetState = builderSheetState,
            containerColor = CardBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = when (mode) {
                        BuilderMode.Pulse -> "Drop pulse"
                        BuilderMode.Label -> "Add label"
                        BuilderMode.Circle -> "Add circle"
                        BuilderMode.Rectangle -> "Add rectangle"
                        BuilderMode.Polygon -> "Add polygon"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                when (mode) {
                    BuilderMode.Pulse -> PulseForm(cam, regions, state, brush, dismiss)
                    BuilderMode.Label -> LabelForm(cam, regions, state, brush, dismiss)
                    BuilderMode.Circle -> CircleForm(cam, regions, state, brush, dismiss)
                    BuilderMode.Rectangle -> RectangleForm(cam, regions, state, brush, dismiss)
                    BuilderMode.Polygon -> PolygonForm(cam, regions, state, brush, dismiss)
                }
            }
        }
    }
}

@Composable
private fun PulseForm(
    cam: PointF,
    regions: List<Pair<String, String>>,
    state: InteractiveMapState,
    brush: Color,
    dismiss: () -> Unit
) {
    val pos = rememberPositionState(cam.x, cam.y)
    var text by remember { mutableStateOf("") }
    PositionPicker(pos, regions)
    SectionLabel("Text (optional)")
    TextInputField("Pulse label", text) { text = it }
    BuilderActions(
        onCancel = dismiss,
        onConfirm = {
            state.addMarker(
                MarkerType.Pulse(color = brush.toArgb(), text = text.ifEmpty { null }),
                pos.anchor { state.cameraAnchor() }
            )
            dismiss()
        }
    )
}

@Composable
private fun LabelForm(
    cam: PointF,
    regions: List<Pair<String, String>>,
    state: InteractiveMapState,
    brush: Color,
    dismiss: () -> Unit
) {
    val pos = rememberPositionState(cam.x, cam.y)
    var text by remember { mutableStateOf("LABEL") }
    var size by remember { mutableStateOf("28") }
    PositionPicker(pos, regions)
    SectionLabel("Text")
    TextInputField("Label", text) { text = it }
    SectionLabel("Text size")
    NumberField("size", size, Modifier.fillMaxWidth()) { size = it }
    BuilderActions(
        onCancel = dismiss,
        onConfirm = {
            val finalText = text.ifEmpty { "LABEL" }
            val s = size.toFloatOrNull() ?: 28f
            state.addMarker(
                MarkerType.Label(finalText, color = brush.toArgb(), size = LabelSize.Fixed(textSize = s)),
                pos.anchor { state.cameraAnchor() }
            )
            dismiss()
        }
    )
}

@Composable
private fun CircleForm(
    cam: PointF,
    regions: List<Pair<String, String>>,
    state: InteractiveMapState,
    brush: Color,
    dismiss: () -> Unit
) {
    val pos = rememberPositionState(cam.x, cam.y)
    var radius by remember { mutableStateOf("24") }
    PositionPicker(pos, regions)
    SectionLabel("Radius")
    NumberField("radius", radius, Modifier.fillMaxWidth()) { radius = it }
    BuilderActions(
        onCancel = dismiss,
        onConfirm = {
            val r = radius.toFloatOrNull() ?: 24f
            state.addCircle(pos.anchor { state.cameraAnchor() }, radius = r, style = brushStyle(brush))
            dismiss()
        }
    )
}

@Composable
private fun RectangleForm(
    cam: PointF,
    regions: List<Pair<String, String>>,
    state: InteractiveMapState,
    brush: Color,
    dismiss: () -> Unit
) {
    val pos = rememberPositionState(cam.x, cam.y)
    var width by remember { mutableStateOf("70") }
    var height by remember { mutableStateOf("24") }
    var corner by remember { mutableStateOf("6") }
    var rotation by remember { mutableStateOf("12") }
    PositionPicker(pos, regions)
    SectionLabel("Width / Height")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("width", width, Modifier.weight(1f)) { width = it }
        NumberField("height", height, Modifier.weight(1f)) { height = it }
    }
    SectionLabel("Corner radius / Rotation°")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("corner", corner, Modifier.weight(1f)) { corner = it }
        NumberField("rotation", rotation, Modifier.weight(1f)) { rotation = it }
    }
    BuilderActions(
        onCancel = dismiss,
        onConfirm = {
            state.addRectangle(
                pos.anchor { state.cameraAnchor() },
                width = width.toFloatOrNull() ?: 70f,
                height = height.toFloatOrNull() ?: 24f,
                cornerRadius = corner.toFloatOrNull() ?: 0f,
                style = brushStyle(brush),
                transform = Transform(rotation = rotation.toFloatOrNull() ?: 0f)
            )
            dismiss()
        }
    )
}

@Composable
private fun PolygonForm(
    cam: PointF,
    regions: List<Pair<String, String>>,
    state: InteractiveMapState,
    brush: Color,
    dismiss: () -> Unit
) {
    val pos = rememberPositionState(cam.x, cam.y)
    val vertices = rememberVertexList(
        listOf(PointF(0f, -22f), PointF(20f, 14f), PointF(-20f, 14f))
    )
    PositionPicker(pos, regions)
    SectionLabel("Vertices (offsets from position)")
    vertices.rows.forEachIndexed { index, (xState, yState) ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 2.dp)
        ) {
            NumberField("x", xState.value, Modifier.weight(1f)) { xState.value = it }
            NumberField("y", yState.value, Modifier.weight(1f)) { yState.value = it }
            TextButton(
                onClick = { vertices.remove(index) },
                enabled = vertices.rows.size > 3
            ) { Text("✕") }
        }
    }
    Spacer(Modifier.height(6.dp))
    TextButton(onClick = { vertices.addRow(PointF(0f, 0f)) }) { Text("+ Add vertex") }
    BuilderActions(
        confirmEnabled = vertices.rows.size >= 3,
        onCancel = dismiss,
        onConfirm = {
            val points = vertices.toPoints()
            if (points.size >= 3) {
                state.addPolygon(
                    pos.anchor { state.cameraAnchor() },
                    points = points,
                    style = brushStyle(brush)
                )
            }
            dismiss()
        }
    )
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

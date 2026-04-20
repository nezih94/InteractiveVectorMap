package com.nezihyilmaz.interactivevectormap.sample.compose

import android.graphics.PointF
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import com.nezihyilmaz.interactivevectormap.core.model.Anchor

internal enum class PositionMode { Camera, Coordinates, Region }

internal class PositionState(defaultX: Float, defaultY: Float) {
    var mode by mutableStateOf(PositionMode.Camera)
    var x by mutableStateOf("%.1f".format(defaultX))
    var y by mutableStateOf("%.1f".format(defaultY))
    var regionId by mutableStateOf<String?>(null)
    var regionLabel by mutableStateOf("No region chosen")

    fun anchor(fallback: () -> Anchor): Anchor = when (mode) {
        PositionMode.Camera -> fallback()
        PositionMode.Coordinates -> {
            val px = x.toFloatOrNull() ?: 0f
            val py = y.toFloatOrNull() ?: 0f
            Anchor.Map { PointF(px, py) }
        }
        PositionMode.Region -> regionId?.let { Anchor.Region(it) } ?: fallback()
    }
}

@Composable
internal fun rememberPositionState(defaultX: Float, defaultY: Float): PositionState =
    remember(defaultX, defaultY) { PositionState(defaultX, defaultY) }

@Composable
internal fun PositionPicker(
    state: PositionState,
    regions: List<Pair<String, String>>
) {
    var showRegionDialog by remember { mutableStateOf(false) }

    SectionLabel("Position")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PositionMode.values().forEach { mode ->
            FilterChip(
                selected = state.mode == mode,
                onClick = { state.mode = mode },
                label = { Text(mode.name) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrandPrimary,
                    selectedLabelColor = androidx.compose.ui.graphics.Color.White
                )
            )
        }
    }
    when (state.mode) {
        PositionMode.Coordinates -> {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("x", state.x, Modifier.weight(1f)) { state.x = it }
                NumberField("y", state.y, Modifier.weight(1f)) { state.y = it }
            }
        }
        PositionMode.Region -> {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.regionLabel,
                    fontSize = 14.sp,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showRegionDialog = true }) { Text("Choose") }
            }
        }
        PositionMode.Camera -> Unit
    }

    if (showRegionDialog) {
        AlertDialog(
            onDismissRequest = { showRegionDialog = false },
            title = { Text("Pick region") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    items(regions, key = { it.first }) { (id, label) ->
                        Text(
                            label,
                            fontSize = 15.sp,
                            color = TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    state.regionId = id
                                    state.regionLabel = label
                                    showRegionDialog = false
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showRegionDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Spacer(Modifier.height(10.dp))
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = TextSecondary,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
internal fun NumberField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandPrimary,
            focusedLabelColor = BrandPrimary
        )
    )
}

@Composable
internal fun TextInputField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandPrimary,
            focusedLabelColor = BrandPrimary
        )
    )
}

internal class VertexList(initial: List<PointF>) {
    val rows: SnapshotStateList<Pair<androidx.compose.runtime.MutableState<String>, androidx.compose.runtime.MutableState<String>>> =
        mutableStateListOf()

    init {
        initial.forEach { addRow(it) }
    }

    fun addRow(p: PointF) {
        rows.add(mutableStateOf("%.1f".format(p.x)) to mutableStateOf("%.1f".format(p.y)))
    }

    fun remove(index: Int) {
        if (rows.size > 3) rows.removeAt(index)
    }

    fun toPoints(): List<PointF> = rows.map { (xs, ys) ->
        PointF(xs.value.toFloatOrNull() ?: 0f, ys.value.toFloatOrNull() ?: 0f)
    }
}

@Composable
internal fun rememberVertexList(initial: List<PointF>): VertexList =
    remember { VertexList(initial) }

@Composable
internal fun BuilderActions(
    confirmEnabled: Boolean = true,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Spacer(Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(onClick = onCancel) { Text("Cancel") }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onConfirm,
            enabled = confirmEnabled,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BrandPrimary,
                contentColor = androidx.compose.ui.graphics.Color.White
            )
        ) { Text("Add") }
    }
    Spacer(Modifier.height(12.dp))
}

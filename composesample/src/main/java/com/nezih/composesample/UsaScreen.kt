package com.nezih.composesample

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nezih.map.compose.InteractiveMap
import com.nezih.map.compose.rememberInteractiveMapState
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.usa.Usa
import kotlinx.coroutines.launch

private val palette = listOf(
    Color(0xFF1E88E5),
    Color(0xFFE53935),
    Color(0xFF43A047),
    Color(0xFFFFB300),
    Color(0xFF8E24AA),
    Color(0xFF00BFA5),
    Color(0xFF6D4C41)
)

@Composable
fun UsaScreen(onBack: () -> Unit) {
    val state = rememberInteractiveMapState(initialSelectionMode = SelectionMode.Multiple)
    val scope = rememberCoroutineScope()
    var activeBrush by remember { mutableStateOf(palette[0]) }
    state.animationDurationMs = 380L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        ScreenHeader(
            title = "USA Palette",
            subtitle = "Pick a color, then multi-select states to paint.",
            accent = ChipUsa,
            onBack = onBack
        )

        Spacer(Modifier.height(20.dp))
        SectionTitle("Brush color")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            palette.forEach { color ->
                val isActive = color == activeBrush
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isActive) 3.dp else 0.dp,
                            color = TextPrimary,
                            shape = CircleShape
                        )
                        .clickable { activeBrush = color }
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            InteractiveMap(
                mapData = Maps.Usa,
                state = state,
                selectedColor = Color(0xFF4527A0),
                defaultColor = Color(0xFFF1ECFB),
                borderColor = Color(0xFFD5CAEC),
                modifier = Modifier.padding(10.dp)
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
                SectionTitle("Selection")
                Spacer(Modifier.height(4.dp))
                val selected = state.selectedRegions
                Text(
                    text = when {
                        selected.isEmpty() -> "No states selected"
                        selected.size <= 6 -> selected.joinToString { it.name.orEmpty().ifEmpty { it.id } }
                        else -> "${selected.size} states selected"
                    },
                    fontSize = 15.sp,
                    color = TextPrimary
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        ActionRow {
            PrimaryAction("Paint selected", enabled = state.selectedRegions.isNotEmpty()) {
                state.selectedRegions.forEach { state.setRegionColor(it.id, activeBrush) }
            }
            TonalAction("Erase selected", enabled = state.selectedRegions.isNotEmpty()) {
                state.selectedRegions.forEach { state.clearRegionColor(it.id) }
            }
            TonalAction("Pan to selected", enabled = state.selectedRegions.isNotEmpty()) {
                val region = state.selectedRegions.firstOrNull() ?: return@TonalAction
                scope.launch { state.panTo(region.id, targetZoom = 5f) }
            }
            OutlinedAction("Reset") {
                state.clearRegionColors()
                state.clearSelection()
                scope.launch { state.zoomTo(0f) }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

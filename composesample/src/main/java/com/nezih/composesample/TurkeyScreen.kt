package com.nezih.composesample

import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nezih.map.compose.InteractiveMap
import com.nezih.map.compose.rememberInteractiveMapState
import com.nezih.map.core.model.Anchor
import com.nezih.map.core.model.MarkerType
import com.nezih.map.core.model.RegionId
import com.nezih.map.core.model.SelectionMode
import com.nezih.map.core.provider.Maps
import com.nezih.map.data.turkey.Turkey
import com.nezih.map.turkey.TR06
import com.nezih.map.turkey.TR34
import com.nezih.map.turkey.Turkey
import kotlinx.coroutines.launch

@Composable
fun TurkeyScreen(onBack: () -> Unit) {
    val state = rememberInteractiveMapState(initialSelectionMode = SelectionMode.Single)
    val scope = rememberCoroutineScope()
    state.animationDurationMs = 420L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        ScreenHeader(
            title = "Turkey Explorer",
            subtitle = "Single-select provinces. Selection drives the camera.",
            accent = ChipTurkey,
            onBack = onBack
        )

        Spacer(Modifier.height(20.dp))
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            InteractiveMap(
                mapData = Maps.Turkey,
                state = state,
                selectedColor = ChipTurkey,
                defaultColor = SoftBg,
                borderColor = Color(0xFFE0D5F2),
                modifier = Modifier.padding(10.dp),
                onMapLoaded = {
                    state.addMarker(
                        MarkerType.Pulse(color = 0xFFE53935.toInt(), text = "Ankara"),
                        Anchor.Region(RegionId.Turkey.TR06)
                    )
                    state.addMarker(
                        MarkerType.Pulse(color = 0xFF1E88E5.toInt(), text = "İstanbul"),
                        Anchor.Region(RegionId.Turkey.TR34)
                    )
                    state.selectRegion(RegionId.Turkey.TR06, animate = false)
                }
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
                SectionTitle("Selected province")
                Spacer(Modifier.height(4.dp))
                val region = state.selectedRegions.firstOrNull()
                Text(
                    text = region?.name ?: region?.id ?: "Tap a province",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Badge(text = region?.id ?: "—")
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("Actions on selection")
        Spacer(Modifier.height(6.dp))
        ActionRow {
            PrimaryAction("Pan to selected", enabled = state.selectedRegions.isNotEmpty()) {
                val region = state.selectedRegions.firstOrNull() ?: return@PrimaryAction
                scope.launch { state.panTo(region.id, targetZoom = 4.5f) }
            }
            PrimaryAction("Zoom into selected", enabled = state.selectedRegions.isNotEmpty()) {
                val region = state.selectedRegions.firstOrNull() ?: return@PrimaryAction
                scope.launch { state.panTo(region.id, targetZoom = 10f) }
            }
            TonalAction("Paint red", enabled = state.selectedRegions.isNotEmpty()) {
                val region = state.selectedRegions.firstOrNull() ?: return@TonalAction
                state.setRegionColor(region.id, ChipTurkey)
            }
            TonalAction("Drop pulse", enabled = state.selectedRegions.isNotEmpty()) {
                val region = state.selectedRegions.firstOrNull() ?: return@TonalAction
                state.addMarker(
                    MarkerType.Pulse(
                        color = 0xFFFFB300.toInt(),
                        text = region.name ?: region.id,
                        textColor = 0xFF1B1430.toInt()
                    ),
                    Anchor.Region(region.id)
                )
            }
            OutlinedAction("Reset") {
                state.clearRegionColors()
                state.clearMarkers()
                state.clearSelection()
                scope.launch { state.zoomTo(0f) }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

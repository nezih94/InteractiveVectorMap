package com.nezih.composesample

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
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
import com.nezih.map.data.usa.Usa
import com.nezih.map.data.world.World
import com.nezih.map.world.TR
import com.nezih.map.world.US
import com.nezih.map.world.World

@Composable
fun DashboardScreen(onBack: () -> Unit) {
    val worldState = rememberInteractiveMapState(initialSelectionMode = SelectionMode.Single)
    val turkeyState = rememberInteractiveMapState(
        initialSelectionMode = SelectionMode.None,
        initialInteractionEnabled = false
    )
    val usaState = rememberInteractiveMapState(
        initialSelectionMode = SelectionMode.None,
        initialInteractionEnabled = false
    )

    val picked = worldState.selectedRegions.firstOrNull()
    val worldBadge = picked?.name?.uppercase() ?: "Pick a country"
    val turkeyBadge = when (picked?.id) {
        RegionId.World.TR -> "Turkey highlighted"
        else -> "TR — all provinces"
    }
    val usaBadge = when (picked?.id) {
        RegionId.World.US -> "USA highlighted"
        else -> "US — all states"
    }

    LaunchedEffect(picked?.id) {
        turkeyState.clearRegionColors()
        usaState.clearRegionColors()
        when (picked?.id) {
            RegionId.World.TR -> turkeyState.regions.forEach {
                turkeyState.setRegionColor(it.id, Color(0xFFF48FB1))
            }
            RegionId.World.US -> usaState.regions.forEach {
                usaState.setRegionColor(it.id, Color(0xFFA5D6A7))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        ScreenHeader(
            title = "Dashboard",
            subtitle = "Three maps on one screen. Tap on World to mirror selection on the mini maps.",
            accent = ChipDashboard,
            onBack = onBack
        )

        Spacer(Modifier.height(18.dp))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("World · Master")
                    Spacer(Modifier.weight(1f))
                    Badge(text = worldBadge)
                }
                Spacer(Modifier.height(8.dp))
                InteractiveMap(
                    mapData = Maps.World,
                    state = worldState,
                    selectedColor = ChipDashboard,
                    defaultColor = Color(0xFFEFEAF8),
                    borderColor = Color(0xFFD5CAEC),
                    modifier = Modifier.fillMaxWidth(),
                    onMapLoaded = {
                        worldState.setRegionColor(RegionId.World.TR, Color(0xFFF8BBD0))
                        worldState.setRegionColor(RegionId.World.US, Color(0xFFC8E6C9))
                        worldState.addMarker(
                            MarkerType.Pulse(color = 0xFFE53935.toInt()),
                            Anchor.Region(RegionId.World.TR)
                        )
                        worldState.addMarker(
                            MarkerType.Pulse(color = 0xFF43A047.toInt()),
                            Anchor.Region(RegionId.World.US)
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            MiniMapCard(
                title = "Turkey",
                badge = turkeyBadge,
                accent = ChipTurkey,
                modifier = Modifier.weight(1f).padding(end = 7.dp)
            ) {
                InteractiveMap(
                    mapData = Maps.Turkey,
                    state = turkeyState,
                    selectedColor = ChipTurkey,
                    defaultColor = Color(0xFFF6EEF2),
                    borderColor = Color(0xFFE9D9DF),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            MiniMapCard(
                title = "USA",
                badge = usaBadge,
                accent = ChipUsa,
                modifier = Modifier.weight(1f).padding(start = 7.dp)
            ) {
                InteractiveMap(
                    mapData = Maps.Usa,
                    state = usaState,
                    selectedColor = ChipUsa,
                    defaultColor = Color(0xFFEEF6EF),
                    borderColor = Color(0xFFD7E8D9),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun MiniMapCard(
    title: String,
    badge: String,
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(Modifier.padding(14.dp)) {
            SectionTitle(title)
            Spacer(Modifier.height(4.dp))
            Text(
                text = badge,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

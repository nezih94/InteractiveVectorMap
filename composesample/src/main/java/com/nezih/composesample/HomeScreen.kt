package com.nezih.composesample

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(onNavigate: (Screen) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text(
            text = "Interactive Map",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = "Jetpack Compose · Feature Showcase",
            fontSize = 14.sp,
            color = TextSecondary
        )

        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF6A1B9A), BrandPrimary)
                    )
                )
                .padding(24.dp)
        ) {
            Column {
                Text(
                    text = "EXPLORE FOUR DEMOS",
                    fontSize = 12.sp,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFF1E8FF)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Every feature\nin one place.",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    lineHeight = 30.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Markers, labels, shapes, animated paths, selection modes, color overrides, multi-map dashboards — driven by the region you select.",
                    fontSize = 13.sp,
                    color = Color(0xFFDCCFF7),
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        SectionTitle("Demos")
        Spacer(Modifier.height(10.dp))
        DemoCard(
            accent = ChipWorld,
            title = "World Tour",
            subtitle = "Full showcase — pulses, labels, shapes, marching-ants paths, selection-driven actions.",
            onClick = { onNavigate(Screen.World) }
        )
        Spacer(Modifier.height(12.dp))
        DemoCard(
            accent = ChipTurkey,
            title = "Turkey Explorer",
            subtitle = "Province-level single-select. Tap a province, pan and zoom into it.",
            onClick = { onNavigate(Screen.Turkey) }
        )
        Spacer(Modifier.height(12.dp))
        DemoCard(
            accent = ChipUsa,
            title = "USA Palette",
            subtitle = "Select states, paint them from a color palette. Region color overrides.",
            onClick = { onNavigate(Screen.Usa) }
        )
        Spacer(Modifier.height(12.dp))
        DemoCard(
            accent = ChipDashboard,
            title = "Dashboard",
            subtitle = "Three live maps side-by-side — world, Turkey and USA.",
            onClick = { onNavigate(Screen.Dashboard) }
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = TextSecondary
    )
}

@Composable
private fun DemoCard(accent: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(62.dp)
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 16.dp)
                    .weight(1f)
            ) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )
            }
            Text(
                text = "›",
                fontSize = 28.sp,
                color = TextSecondary,
                textAlign = TextAlign.End
            )
        }
    }
}

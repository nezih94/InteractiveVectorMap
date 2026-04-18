package com.nezih.composesample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

enum class Screen { Home, World, Turkey, Usa, Dashboard }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShowcaseTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = PageBg) {
                    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
                    val goHome = { screen = Screen.Home }
                    BackHandler(enabled = screen != Screen.Home) { goHome() }

                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = {
                            val forward = targetState.ordinal > initialState.ordinal
                            val dir = if (forward) 1 else -1
                            (slideInHorizontally { it * dir } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it * dir } + fadeOut())
                        },
                        label = "screen"
                    ) { s ->
                        when (s) {
                            Screen.Home -> HomeScreen(onNavigate = { screen = it })
                            Screen.World -> WorldScreen(onBack = goHome)
                            Screen.Turkey -> TurkeyScreen(onBack = goHome)
                            Screen.Usa -> UsaScreen(onBack = goHome)
                            Screen.Dashboard -> DashboardScreen(onBack = goHome)
                        }
                    }
                }
            }
        }
    }
}

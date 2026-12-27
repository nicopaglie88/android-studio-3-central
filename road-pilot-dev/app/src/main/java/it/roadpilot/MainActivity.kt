package it.roadpilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import it.roadpilot.ui.RoadPilotApp
import it.roadpilot.ui.theme.RoadPilotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RoadPilotTheme { RoadPilotApp() } }
    }
}

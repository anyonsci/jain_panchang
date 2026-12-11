package com.example.jainpanchang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.jainpanchang.theme.JainPanchangTheme
import com.example.jainpanchang.widget.PanchangWidgetScheduler

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Schedule the daily update alarm for the widget
    PanchangWidgetScheduler.scheduleDailyUpdate(this)

    enableEdgeToEdge()
    setContent {
      JainPanchangTheme { Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { MainNavigation() } }
    }
  }
}

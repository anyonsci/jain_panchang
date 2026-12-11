package com.example.jainpanchang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.example.jainpanchang.theme.JainPanchangTheme
import com.example.jainpanchang.widget.PanchangWidgetScheduler
import com.example.jainpanchang.widget.PanchangWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    setContent {
      JainPanchangTheme { Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { MainNavigation() } }
    }
  }

  override fun onStart() {
    super.onStart()
    // Ensure daily schedule and widget state are refreshed whenever the app opens/resumes
    PanchangWidgetScheduler.scheduleDailyUpdate(this)
    val appContext = applicationContext
    lifecycleScope.launch(Dispatchers.IO) {
      PanchangWidgetUpdater.updateAll(appContext)
    }
  }
}

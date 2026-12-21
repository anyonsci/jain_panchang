package com.example.jainpanchang

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.jainpanchang.ui.PanchangViewModel
import com.example.jainpanchang.ui.graph.MonthGraphScreen
import com.example.jainpanchang.ui.main.MainScreen
import com.example.jainpanchang.ui.settings.SettingsScreen

@Composable
fun MainNavigation() {
  val backStack = rememberNavBackStack(Main)
  val viewModel: PanchangViewModel = viewModel()

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryProvider =
      entryProvider {
        entry<Main> {
          MainScreen(
            onItemClick = { navKey -> backStack.add(navKey) },
            modifier = Modifier.safeDrawingPadding().padding(16.dp),
            viewModel = viewModel
          )
        }
        entry<MonthGraph> {
          MonthGraphScreen(
            onBack = { backStack.removeLastOrNull() },
            onOpenSettings = { backStack.add(Settings) },
            viewModel = viewModel,
            modifier = Modifier.safeDrawingPadding()
          )
        }
        entry<Settings> {
          SettingsScreen(
            onBack = { backStack.removeLastOrNull() },
            viewModel = viewModel,
            modifier = Modifier.safeDrawingPadding()
          )
        }
      },
  )
}

package com.irox.bera

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.irox.bera.ui.BeraTheme
import com.irox.bera.ui.BulletinDetailScreen
import com.irox.bera.ui.HomeScreen
import com.irox.bera.ui.MapScreen

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            BeraTheme {
                if (state.screen == AppScreen.DETAIL && state.detailBulletin != null) {
                    BulletinDetailScreen(
                        bulletin = state.detailBulletin!!,
                        storedDate = state.mapDate,
                        onBack = viewModel::closeDetail,
                    )
                } else {
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = state.screen == AppScreen.HOME,
                                    onClick = viewModel::showHome,
                                    icon = { Icon(Icons.Default.Home, contentDescription = "Accueil") },
                                    label = { Text("Accueil") },
                                )
                                NavigationBarItem(
                                    selected = state.screen == AppScreen.MAP,
                                    onClick = viewModel::showMap,
                                    icon = { Icon(Icons.Default.Map, contentDescription = "Carte") },
                                    label = { Text("Carte") },
                                )
                            }
                        }
                    ) { padding ->
                        Box(Modifier.padding(padding)) {
                            when (state.screen) {
                                AppScreen.MAP -> MapScreen(
                                    state = state,
                                    onSelectDate = viewModel::selectMapDate,
                                    onSelectRegion = viewModel::selectMapRegion,
                                    onOpenMassif = viewModel::openStoredMassif,
                                )
                                else -> HomeScreen(
                                    state = state,
                                    onRequestPermission = {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                            )
                                        )
                                    },
                                    onRefresh = { viewModel.refresh() },
                                    onSelectMassif = viewModel::selectMassif,
                                )
                            }
                        }
                    }
                }
            }
        }
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        )
    }
}

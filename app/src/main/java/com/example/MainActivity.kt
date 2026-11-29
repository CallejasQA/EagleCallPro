package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.presentation.health.PermissionHealthScreen
import com.example.presentation.health.PermissionHealthViewModel
import com.example.presentation.navigation.DashboardRoute
import com.example.presentation.navigation.HealthRoute
import com.example.presentation.recordings.RecordingsListScreen
import com.example.presentation.recordings.RecordingsViewModel
import com.example.ui.theme.CallVaultTheme
import com.example.util.PermissionHealthChecker
import org.koin.android.ext.android.inject
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {

    private val healthChecker: PermissionHealthChecker by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CallVaultTheme {
                val navController = rememberNavController()
                val startDestination: Any = remember {
                    val status = healthChecker.evaluate()
                    if (status.allCriticalGranted) DashboardRoute else HealthRoute
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination
                ) {
                    composable<HealthRoute> {
                        val vm: PermissionHealthViewModel = koinViewModel()
                        PermissionHealthScreen(
                            viewModel = vm,
                            canNavigateBack = navController.previousBackStackEntry != null,
                            onNavigateBack = { navController.popBackStack() },
                            onProtectionActivated = {
                                navController.navigate(DashboardRoute) {
                                    popUpTo<HealthRoute> { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable<DashboardRoute> {
                        val vm: RecordingsViewModel = koinViewModel()
                        RecordingsListScreen(
                            viewModel = vm,
                            onOpenPermissionHealth = {
                                navController.navigate(HealthRoute) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

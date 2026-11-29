package com.example.presentation.health

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.HealthCheckId
import com.example.domain.model.HealthCheckItem
import com.example.domain.model.SystemHealthStatus
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonLive
import com.example.ui.theme.EmeraldBeacon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionHealthScreen(
    viewModel: PermissionHealthViewModel,
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
    onProtectionActivated: () -> Unit
) {
    val context = LocalContext.current
    val healthStatus by viewModel.healthStatus.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshHealth()
    }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshHealth()
    }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshHealth()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_eaglecall_emblem),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Semáforo de Salud del Sistema",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (canNavigateBack) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("health_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver al panel"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val missingRuntime = viewModel.getMissingRuntimePermissions()
                    if (missingRuntime.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { multiPermissionLauncher.launch(missingRuntime) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .height(48.dp)
                                .testTag("grant_all_runtime_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Conceder Permisos Estándar (${missingRuntime.size})")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Button(
                        onClick = {
                            viewModel.activateProtectionAndProceed(
                                context = context,
                                onActivated = onProtectionActivated
                            )
                        },
                        enabled = healthStatus.allCriticalGranted,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBeacon,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .height(52.dp)
                            .testTag("activate_protection_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (healthStatus.allCriticalGranted) {
                                "Iniciar Protección Activa"
                            } else {
                                "Completa los permisos críticos en verde"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    TrafficLightHeaderCard(status = healthStatus)
                }

                items(healthStatus.checks, key = { it.id.name }) { item ->
                    HealthCheckRowCard(
                        item = item,
                        onActionClick = {
                            handleCheckAction(
                                context = context,
                                item = item,
                                onRequestPermission = { perm ->
                                    singlePermissionLauncher.launch(perm)
                                }
                            )
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun TrafficLightHeaderCard(status: SystemHealthStatus) {
    val accentColor by animateColorAsState(
        targetValue = when {
            status.allCriticalGranted && status.allGranted -> EmeraldBeacon
            status.allCriticalGranted -> AmberWarning
            else -> CrimsonLive
        },
        label = "trafficLightColor"
    )

    val title = when {
        status.allCriticalGranted && status.allGranted -> "Sistema Óptimo (100% Verde)"
        status.allCriticalGranted -> "Listo para Operar (Recomendado pendiente)"
        else -> "Acción Requerida: Permisos Incompletos"
    }

    val subtitle = when {
        status.allCriticalGranted ->
            "Todos los requisitos críticos están activos. La captura automática MP3 puede operar en segundo plano."
        else ->
            "Por seguridad de Android 10–15, el motor de grabación permanece bloqueado hasta poner en verde los requisitos críticos."
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("traffic_light_header_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            status.allCriticalGranted -> Icons.Default.CheckCircle
                            else -> Icons.Default.Warning
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${status.grantedCount} de ${status.totalCount} verificaciones en verde",
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val progress = if (status.totalCount > 0) {
                status.grantedCount.toFloat() / status.totalCount.toFloat()
            } else 0f

            LinearProgressIndicator(
                progress = { progress },
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HealthCheckRowCard(
    item: HealthCheckItem,
    onActionClick: () -> Unit
) {
    val indicatorColor = when {
        item.isGranted -> EmeraldBeacon
        item.isCritical -> CrimsonLive
        else -> AmberWarning
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isGranted) {
                EmeraldBeacon.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("health_item_${item.id.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(indicatorColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForCheck(item.id),
                    contentDescription = item.title,
                    tint = indicatorColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = if (item.isCritical) "CRÍTICO" else "RECOMENDADO",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.isGranted) EmeraldBeacon else indicatorColor
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.isGranted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Permiso concedido",
                    tint = EmeraldBeacon,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                FilledTonalButton(
                    onClick = onActionClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("action_fix_${item.id.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = indicatorColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.actionLabel,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

private fun iconForCheck(id: HealthCheckId): ImageVector = when (id) {
    HealthCheckId.PHONE_STATE -> Icons.Default.PhoneInTalk
    HealthCheckId.CALL_LOG -> Icons.Default.History
    HealthCheckId.RECORD_AUDIO -> Icons.Default.Mic
    HealthCheckId.POST_NOTIFICATIONS -> Icons.Default.NotificationsActive
    HealthCheckId.READ_CONTACTS -> Icons.Default.Contacts
    HealthCheckId.ACCESSIBILITY_SERVICE -> Icons.Default.AccessibilityNew
    HealthCheckId.BATTERY_OPTIMIZATION -> Icons.Default.BatteryChargingFull
}

private fun handleCheckAction(
    context: Context,
    item: HealthCheckItem,
    onRequestPermission: (String) -> Unit
) {
    when (item.id) {
        HealthCheckId.PHONE_STATE -> onRequestPermission(Manifest.permission.READ_PHONE_STATE)
        HealthCheckId.CALL_LOG -> onRequestPermission(Manifest.permission.READ_CALL_LOG)
        HealthCheckId.RECORD_AUDIO -> onRequestPermission(Manifest.permission.RECORD_AUDIO)
        HealthCheckId.POST_NOTIFICATIONS -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                onRequestPermission(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        HealthCheckId.READ_CONTACTS -> onRequestPermission(Manifest.permission.READ_CONTACTS)
        HealthCheckId.ACCESSIBILITY_SERVICE -> {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
        HealthCheckId.BATTERY_OPTIMIZATION -> {
            val directIntent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(directIntent) }
                .onFailure { runCatching { context.startActivity(fallbackIntent) } }
        }
    }
}

package com.example.presentation.recordings

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MicNone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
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
import com.example.domain.model.DiagnosticLog
import com.example.domain.model.LogLevel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonLive
import com.example.ui.theme.CyanWave
import com.example.ui.theme.EmeraldBeacon
import com.example.ui.theme.SlateObsidian
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingsListScreen(
    viewModel: RecordingsViewModel,
    onOpenPermissionHealth: () -> Unit
) {
    val context = LocalContext.current
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val healthStatus by viewModel.healthStatus.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val liveRecording by viewModel.liveRecording.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val gainMultiplier by viewModel.gainMultiplier.collectAsStateWithLifecycle()
    val pendingDelete by viewModel.recordingPendingDelete.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

    var showLogsSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshHealth()
        viewModel.ensureServiceActive(context)
    }

    LaunchedEffect(uiMessage) {
        uiMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                                .size(36.dp)
                                .clip(CircleShape)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Archivo Local MP3 · 192 kbps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showLogsSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Ver logs técnicos locales",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(
                        onClick = onOpenPermissionHealth,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_health_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.HealthAndSafety,
                            contentDescription = "Salud del sistema y permisos",
                            tint = if (healthStatus.allCriticalGranted) EmeraldBeacon else CrimsonLive
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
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
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ProtectionStatusBanner(
                        allCriticalGranted = healthStatus.allCriticalGranted,
                        isServiceRunning = isServiceRunning,
                        isAccessibilityConnected = isAccessibilityConnected,
                        gainMultiplier = gainMultiplier,
                        grantedCount = healthStatus.grantedCount,
                        totalCount = healthStatus.totalCount,
                        onSelectGain = viewModel::setGainMultiplier,
                        onFixPermissions = onOpenPermissionHealth,
                        onStartService = { viewModel.ensureServiceActive(context) }
                    )
                }

                item {
                    AnimatedVisibility(visible = liveRecording.isRecording) {
                        LiveRecordingCard(
                            phoneNumber = liveRecording.contactName ?: liveRecording.phoneNumber,
                            startedAtMs = liveRecording.startedAtMs
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        placeholder = { Text("Buscar por número, contacto o fecha (YYYY-MM-DD)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Limpiar búsqueda"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanWave,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_recordings_input")
                    )
                }

                if (recordings.isEmpty()) {
                    item {
                        EmptyRecordingsState(hasQuery = searchQuery.isNotBlank())
                    }
                } else {
                    items(recordings, key = { it.id }) { recording ->
                        RecordingCard(
                            recording = recording,
                            playbackState = playbackState,
                            onTogglePlayPause = { viewModel.togglePlayPause(recording) },
                            onSeekTo = viewModel::seekTo,
                            onSelectSpeed = viewModel::setPlaybackSpeed,
                            onShare = {
                                viewModel.createShareIntent(recording)?.let { shareIntent ->
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Exportar llamada MP3")
                                    )
                                }
                            },
                            onDelete = { viewModel.requestDelete(recording) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text("Eliminar grabación") },
            text = {
                Text(
                    "Se eliminará permanentemente el archivo MP3 y el registro de auditoría de ${target.contactName ?: target.phoneNumber}."
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonLive),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showLogsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLogsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            DiagnosticLogsSheetContent(
                logs = diagnosticLogs,
                onClear = viewModel::clearLogs
            )
        }
    }
}

@Composable
private fun ProtectionStatusBanner(
    allCriticalGranted: Boolean,
    isServiceRunning: Boolean,
    isAccessibilityConnected: Boolean,
    gainMultiplier: Float,
    grantedCount: Int,
    totalCount: Int,
    onSelectGain: (Float) -> Unit,
    onFixPermissions: () -> Unit,
    onStartService: () -> Unit
) {
    val isFullyProtected = allCriticalGranted && isServiceRunning && isAccessibilityConnected
    val accent = when {
        isFullyProtected -> EmeraldBeacon
        allCriticalGranted -> AmberWarning
        else -> CrimsonLive
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("protection_status_banner")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_audio_shield_banner_1795971192166),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.22f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                SlateObsidian.copy(alpha = 0.92f),
                                SlateObsidian.copy(alpha = 0.65f)
                            )
                        )
                    )
            )

            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (allCriticalGranted) Icons.Default.Shield else Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = if (isFullyProtected) pulseAlpha else 1f))
                            )
                            Text(
                                text = when {
                                    isFullyProtected -> stringResource(R.string.status_active_listening)
                                    allCriticalGranted -> "Servicio en Espera"
                                    else -> stringResource(R.string.status_missing_permissions)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                isFullyProtected -> "VOICE_RECOGNITION enlazado a Accesibilidad · Zero-Buffer activo"
                                allCriticalGranted && !isAccessibilityConnected -> "Activa Accesibilidad para desbloquear audio de llamadas."
                                allCriticalGranted -> "Permisos listos ($grantedCount/$totalCount). Toca para activar escucha."
                                else -> "Salud del sistema incompleta ($grantedCount/$totalCount). Grabación bloqueada."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Configurable PCM Digital Gain Selector (2.5x / 3.0x / 3.5x)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Ganancia PCM:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(2.5f, 3.0f, 3.5f).forEach { gainOption ->
                        val selected = gainMultiplier == gainOption
                        androidx.compose.material3.FilterChip(
                            selected = selected,
                            onClick = { onSelectGain(gainOption) },
                            label = {
                                Text(
                                    text = "${gainOption}x",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanWave.copy(alpha = 0.22f),
                                selectedLabelColor = CyanWave
                            ),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("gain_chip_${gainOption}")
                        )
                    }
                }

                if (!isFullyProtected) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = if (allCriticalGranted && isAccessibilityConnected) onStartService else onFixPermissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("banner_action_button")
                    ) {
                        Text(
                            text = if (allCriticalGranted && isAccessibilityConnected) {
                                "Activar Escucha Ahora"
                            } else {
                                "Resolver Permisos ($grantedCount/$totalCount)"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRecordingCard(
    phoneNumber: String,
    startedAtMs: Long
) {
    var elapsedSec by remember(startedAtMs) { mutableStateOf(0L) }
    LaunchedEffect(startedAtMs) {
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CrimsonLive.copy(alpha = 0.16f)),
        border = BorderStroke(1.dp, CrimsonLive),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.FiberManualRecord,
                contentDescription = "Grabando",
                tint = CrimsonLive,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Grabando llamada entrante en MP3…",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = phoneNumber.ifBlank { "UNKNOWN" },
                    style = MaterialTheme.typography.labelMedium,
                    color = CrimsonLive
                )
            }
            Text(
                text = formatDuration(elapsedSec),
                style = MaterialTheme.typography.titleMedium,
                color = CrimsonLive
            )
        }
    }
}

@Composable
private fun EmptyRecordingsState(hasQuery: Boolean) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_recordings_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_audio_shield_banner_1795971192166),
                contentDescription = "Escudo de audio vacío",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.height(16.dp))
            Icon(
                imageVector = Icons.Default.MicNone,
                contentDescription = null,
                tint = CyanWave,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (hasQuery) {
                    "Sin coincidencias para tu búsqueda"
                } else {
                    "Aún no hay llamadas entrantes grabadas"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (hasQuery) {
                    "Prueba buscando otro número, contacto o fecha."
                } else {
                    "Cuando recibas y contestes una llamada entrante, el audio se codificará automáticamente en MP3 aquí."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DiagnosticLogsSheetContent(
    logs: List<DiagnosticLog>,
    onClear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Logs Técnicos Locales",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Auditoría de hardware AudioSource, WakeLocks y Watchdog",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = "Limpiar logs"
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (logs.isEmpty()) {
            Text(
                text = "No hay eventos técnicos registrados todavía.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(logs, key = { it.id }) { log ->
                    val levelColor = when (log.level) {
                        LogLevel.INFO -> EmeraldBeacon
                        LogLevel.WARN -> AmberWarning
                        LogLevel.ERROR -> CrimsonLive
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "[${log.level}] ${log.tag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = levelColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = log.formattedTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = log.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

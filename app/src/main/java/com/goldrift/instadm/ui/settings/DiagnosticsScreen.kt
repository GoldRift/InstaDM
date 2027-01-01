package com.goldrift.instadm.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.goldrift.instadm.R
import com.goldrift.instadm.data.AppSettings
import com.goldrift.instadm.data.BackgroundSyncMode
import com.goldrift.instadm.data.DiagnosticEntry
import com.goldrift.instadm.data.DiagnosticLevel
import com.goldrift.instadm.data.DiagnosticsReportFormatter
import com.goldrift.instadm.data.DiagnosticsSnapshot
import com.goldrift.instadm.data.RealtimeStatus
import com.goldrift.instadm.ui.components.ConfirmDialog
import com.goldrift.instadm.ui.components.ExpressiveStateBadge
import com.goldrift.instadm.ui.components.SectionHeader
import com.goldrift.instadm.ui.components.SheetBackButton
import com.goldrift.instadm.ui.components.SheetSurfaceScaffold
import com.goldrift.instadm.ui.components.sheetListBottomPadding
import com.goldrift.instadm.ui.components.sheetTopBarColors
import com.goldrift.instadm.ui.theme.InstaDMTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiagnosticsScreen(
    loadSnapshot: suspend () -> DiagnosticsSnapshot,
    exportReport: suspend (DiagnosticsSnapshot) -> Uri,
    onClearLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<DiagnosticsSnapshot?>(null) }
    var refreshing by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            refreshing = true
            errorMessage = null
            val result = runCatching { loadSnapshot() }
            result.onSuccess {
                snapshot = it
            }.onFailure { error ->
                errorMessage = error.message?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.diagnostics_load_failed)
            }
            refreshing = false
        }
    }

    LaunchedEffect(Unit) {
        reload()
    }

    DiagnosticsContent(
        snapshot = snapshot,
        refreshing = refreshing,
        exporting = exporting,
        errorMessage = errorMessage,
        onRefresh = ::reload,
        onExport = { current ->
            if (exporting) return@DiagnosticsContent
            scope.launch {
                exporting = true
                val result = runCatching { exportReport(current) }
                exporting = false
                result.onSuccess { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.diagnostics_title))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(
                                shareIntent,
                                context.getString(R.string.diagnostics_export_chooser),
                            ),
                        )
                    }.onFailure {
                        Toast.makeText(
                            context,
                            R.string.diagnostics_export_failed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }.onFailure {
                    Toast.makeText(
                        context,
                        R.string.diagnostics_export_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        },
        onCopy = { current ->
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            if (clipboard != null) {
                clipboard.setPrimaryClip(
                    ClipData.newPlainText(
                        context.getString(R.string.diagnostics_title),
                        DiagnosticsReportFormatter.format(current),
                    ),
                )
                Toast.makeText(context, R.string.diagnostics_copied, Toast.LENGTH_SHORT).show()
            }
        },
        onClearLogs = {
            onClearLogs()
            Toast.makeText(context, R.string.diagnostics_logs_cleared, Toast.LENGTH_SHORT).show()
            reload()
        },
        onBack = onBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiagnosticsContent(
    snapshot: DiagnosticsSnapshot?,
    refreshing: Boolean,
    exporting: Boolean,
    errorMessage: String? = null,
    onRefresh: () -> Unit,
    onExport: (DiagnosticsSnapshot) -> Unit,
    onCopy: (DiagnosticsSnapshot) -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var confirmClearLogs by remember { mutableStateOf(false) }

    SheetSurfaceScaffold(
        modifier = modifier,
        scrollBehavior = scrollBehavior,
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.diagnostics_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = { SheetBackButton(onClick = onBack) },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !refreshing,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        if (refreshing) {
                            LoadingIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.diagnostics_refresh),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = sheetTopBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
    ) {
            if (snapshot == null && refreshing) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator()
                }
            } else if (snapshot == null && errorMessage != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    ExpressiveStateBadge(
                        shape = MaterialShapes.SoftBurst.toShape(),
                        icon = Icons.Rounded.CloudOff,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        iconTint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.diagnostics_load_failed),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onRefresh, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.inbox_retry))
                    }
                }
            } else if (snapshot != null) {
                val displayedEvents = remember(snapshot.entries) { snapshot.entries.asReversed() }

                LazyColumn(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxHeight()
                        .widthIn(max = 840.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = sheetListBottomPadding(),
                    ),
                ) {
                    item(key = "privacy-and-actions") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(20.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(R.string.diagnostics_privacy_note),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onExport(snapshot) },
                                        enabled = !exporting,
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        if (exporting) {
                                            LoadingIndicator(
                                                modifier = Modifier.size(18.dp),
                                                color = LocalContentColor.current,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.diagnostics_export))
                                    }
                                    FilledTonalButton(
                                        onClick = { onCopy(snapshot) },
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.diagnostics_copy))
                                    }
                                }
                            }
                        }
                    }

                    item(key = "sync-header") {
                        SectionHeader(stringResource(R.string.diagnostics_section_sync))
                    }
                    item(key = "sync-group") {
                        val rows = listOf(
                            stringResource(R.string.diagnostics_label_realtime_status) to
                                realtimeStatusLabel(snapshot.realtimeStatus),
                            stringResource(R.string.diagnostics_label_sync_mode) to
                                syncModeLabel(snapshot.backgroundSyncMode),
                            stringResource(R.string.diagnostics_label_foreground_service) to
                                stringResource(
                                    if (snapshot.realtimeServiceRunning) {
                                        R.string.diagnostics_value_running
                                    } else {
                                        R.string.diagnostics_value_stopped
                                    },
                                ),
                            stringResource(R.string.diagnostics_label_session) to
                                yesNoLabel(snapshot.hasSession),
                            stringResource(R.string.diagnostics_label_sync_state) to
                                yesNoLabel(snapshot.hasSyncState),
                            stringResource(R.string.diagnostics_label_notifications) to
                                stringResource(
                                    if (snapshot.notificationsEnabled) {
                                        R.string.diagnostics_value_enabled
                                    } else {
                                        R.string.diagnostics_value_disabled
                                    },
                                ),
                        )
                        DiagnosticsKeyValueGroup(rows)
                    }

                    item(key = "storage-header") {
                        SectionHeader(stringResource(R.string.diagnostics_section_storage))
                    }
                    item(key = "storage-group") {
                        val rows = listOf(
                            stringResource(R.string.diagnostics_label_threads) to
                                snapshot.threadCount.toString(),
                            stringResource(R.string.diagnostics_label_messages) to
                                snapshot.messageCount.toString(),
                            stringResource(R.string.diagnostics_label_outbox) to
                                stringResource(
                                    R.string.diagnostics_outbox_summary,
                                    snapshot.outboxPending,
                                    snapshot.outboxSending,
                                    snapshot.outboxFailed,
                                ),
                            stringResource(R.string.diagnostics_label_media_cache) to
                                DiagnosticsReportFormatter.formatBytes(snapshot.mediaCacheBytes),
                            stringResource(R.string.diagnostics_label_outbox_files) to
                                DiagnosticsReportFormatter.formatBytes(snapshot.outboxFilesBytes),
                        )
                        DiagnosticsKeyValueGroup(rows)
                    }

                    item(key = "app-header") {
                        SectionHeader(stringResource(R.string.diagnostics_section_app))
                    }
                    item(key = "app-group") {
                        val rows = listOf(
                            stringResource(R.string.diagnostics_label_app_version) to
                                snapshot.appVersion,
                            stringResource(R.string.diagnostics_label_os) to
                                snapshot.androidVersion,
                            stringResource(R.string.diagnostics_label_device) to
                                snapshot.deviceModel,
                            stringResource(R.string.diagnostics_label_abis) to
                                snapshot.supportedAbis.joinToString(", "),
                        )
                        DiagnosticsKeyValueGroup(rows)
                    }

                    item(key = "events-header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.diagnostics_section_events,
                                    displayedEvents.size,
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { heading() },
                            )
                            if (displayedEvents.isNotEmpty()) {
                                TextButton(
                                    onClick = { confirmClearLogs = true },
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.diagnostics_clear_logs))
                                }
                            }
                        }
                    }

                    if (displayedEvents.isEmpty()) {
                        item(key = "events-empty") {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.diagnostics_events_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = displayedEvents,
                            key = { index, entry ->
                                "${entry.timestampMs}-${entry.tag}-$index"
                            },
                            contentType = { _, _ -> "event" },
                        ) { index, entry ->
                            DiagnosticEventRow(
                                entry = entry,
                                shapes = ListItemDefaults.segmentedShapes(
                                    index = index,
                                    count = displayedEvents.size,
                                ),
                            )
                        }
                    }
                }
            }
    }

    if (confirmClearLogs) {
        ConfirmDialog(
            title = stringResource(R.string.diagnostics_clear_logs_title),
            body = stringResource(R.string.diagnostics_clear_logs_body),
            confirmLabel = stringResource(R.string.diagnostics_clear_logs_confirm),
            onConfirm = {
                confirmClearLogs = false
                onClearLogs()
            },
            onDismiss = { confirmClearLogs = false },
            icon = Icons.Rounded.DeleteOutline,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiagnosticsKeyValueGroup(rows: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        rows.forEachIndexed { index, (label, value) ->
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index = index, count = rows.size),
                colors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                content = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                trailingContent = {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiagnosticEventRow(
    entry: DiagnosticEntry,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
) {
    val badgeBg = when (entry.level) {
        DiagnosticLevel.Info -> MaterialTheme.colorScheme.surfaceContainerHighest
        DiagnosticLevel.Warn -> MaterialTheme.colorScheme.tertiaryContainer
        DiagnosticLevel.Error -> MaterialTheme.colorScheme.errorContainer
    }
    val badgeFg = when (entry.level) {
        DiagnosticLevel.Info -> MaterialTheme.colorScheme.onSurfaceVariant
        DiagnosticLevel.Warn -> MaterialTheme.colorScheme.onTertiaryContainer
        DiagnosticLevel.Error -> MaterialTheme.colorScheme.onErrorContainer
    }
    val timeLabel = remember(entry.timestampMs) {
        DiagnosticsReportFormatter.formatUtcIso(entry.timestampMs)
    }

    SegmentedListItem(
        shapes = shapes,
        modifier = modifier.padding(bottom = ListItemDefaults.SegmentedGap),
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = entry.level.code,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = badgeFg,
                )
            }
        },
        overlineContent = {
            Text(
                text = "${entry.tag} · $timeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        content = {
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun realtimeStatusLabel(status: RealtimeStatus): String = when (status) {
    RealtimeStatus.Connected -> stringResource(R.string.realtime_connected)
    RealtimeStatus.Connecting -> stringResource(R.string.realtime_connecting)
    RealtimeStatus.Reconnecting -> stringResource(R.string.realtime_reconnecting)
    RealtimeStatus.NoSession -> stringResource(R.string.realtime_no_session)
    RealtimeStatus.Error -> stringResource(R.string.realtime_error)
    RealtimeStatus.Stopped -> stringResource(R.string.realtime_stopped)
}

@Composable
private fun syncModeLabel(mode: BackgroundSyncMode): String = when (mode) {
    BackgroundSyncMode.Live -> stringResource(R.string.settings_background_sync_live)
    BackgroundSyncMode.Periodic -> stringResource(R.string.settings_background_sync_periodic)
}

@Composable
private fun yesNoLabel(value: Boolean): String = stringResource(
    if (value) R.string.diagnostics_value_yes else R.string.diagnostics_value_no,
)

@Preview(name = "Diagnostics light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DiagnosticsLightPreview() {
    InstaDMTheme(darkTheme = false, dynamicColor = false) {
        DiagnosticsContent(
            snapshot = previewSnapshot(),
            refreshing = false,
            exporting = false,
            onRefresh = {},
            onExport = {},
            onCopy = {},
            onClearLogs = {},
            onBack = {},
        )
    }
}

@Preview(name = "Diagnostics dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DiagnosticsDarkPreview() {
    InstaDMTheme(darkTheme = true, dynamicColor = false) {
        DiagnosticsContent(
            snapshot = previewSnapshot(),
            refreshing = false,
            exporting = false,
            onRefresh = {},
            onExport = {},
            onCopy = {},
            onClearLogs = {},
            onBack = {},
        )
    }
}

private fun previewSnapshot() = DiagnosticsSnapshot(
    generatedAtMs = 1_733_659_200_000L,
    appVersion = "1.4.0 (10400)",
    applicationId = "com.goldrift.instadm",
    androidVersion = "Android 15 (API 35)",
    deviceModel = "Google Pixel 8",
    supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
    hasSession = true,
    hasSyncState = true,
    backgroundSyncMode = BackgroundSyncMode.Live,
    realtimeStatus = RealtimeStatus.Connected,
    realtimeServiceRunning = true,
    notificationsEnabled = true,
    threadCount = 12,
    messageCount = 340,
    outboxPending = 0,
    outboxSending = 0,
    outboxFailed = 1,
    mediaCacheBytes = 4_200_000L,
    outboxFilesBytes = 0L,
    settings = AppSettings(),
    entries = listOf(
        DiagnosticEntry(1_733_659_140_000L, DiagnosticLevel.Info, "RealtimeService", "watch started"),
        DiagnosticEntry(1_733_659_195_000L, DiagnosticLevel.Warn, "Outbox", "send text failed (attempt 1/3): IOException"),
    ),
)

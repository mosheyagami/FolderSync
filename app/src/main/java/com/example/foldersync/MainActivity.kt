    package com.example.foldersync

    import android.app.Activity
    import android.Manifest
    import android.content.Context
    import android.content.Intent
    import android.net.Uri
    import android.os.Build
    import android.os.Bundle
    import android.provider.OpenableColumns
    import android.provider.DocumentsContract
    import android.widget.Toast
    import androidx.activity.ComponentActivity
    import androidx.activity.compose.rememberLauncherForActivityResult
    import androidx.activity.compose.setContent
    import androidx.activity.enableEdgeToEdge
    import androidx.activity.result.contract.ActivityResultContracts
    import androidx.compose.foundation.background
    import androidx.compose.foundation.clickable
    import androidx.compose.foundation.isSystemInDarkTheme
    import androidx.compose.foundation.layout.Arrangement
    import androidx.compose.foundation.layout.Column
    import androidx.compose.foundation.layout.Row
    import androidx.compose.foundation.layout.Spacer
    import androidx.compose.foundation.layout.fillMaxSize
    import androidx.compose.foundation.layout.fillMaxWidth
    import androidx.compose.foundation.layout.height
    import androidx.compose.foundation.layout.padding
    import androidx.compose.foundation.layout.size
    import androidx.compose.foundation.layout.width
    import androidx.compose.foundation.rememberScrollState
    import androidx.compose.foundation.shape.RoundedCornerShape
    import androidx.compose.foundation.verticalScroll
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.filled.Folder
    import androidx.compose.material.icons.filled.History
    import androidx.compose.material.icons.filled.Refresh
    import androidx.compose.material.icons.filled.Settings
    import androidx.compose.material3.AlertDialog
    import androidx.compose.material3.Button
    import androidx.compose.material3.ButtonDefaults
    import androidx.compose.material3.Card
    import androidx.compose.material3.CardDefaults
    import androidx.compose.material3.HorizontalDivider
    import androidx.compose.material3.Icon
    import androidx.compose.material3.MaterialTheme
    import androidx.compose.material3.NavigationBar
    import androidx.compose.material3.NavigationBarItem
    import androidx.compose.material3.OutlinedTextField
    import androidx.compose.material3.Scaffold
    import androidx.compose.material3.SegmentedButton
    import androidx.compose.material3.SegmentedButtonDefaults
    import androidx.compose.material3.SingleChoiceSegmentedButtonRow
    import androidx.compose.material3.Switch
    import androidx.compose.material3.Text
    import androidx.compose.material3.TextButton
    import androidx.compose.runtime.Composable
    import androidx.compose.runtime.SideEffect
    import androidx.compose.runtime.getValue
    import androidx.compose.runtime.mutableStateOf
    import androidx.compose.runtime.remember
    import androidx.compose.runtime.rememberCoroutineScope
    import androidx.compose.runtime.setValue
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.graphics.vector.ImageVector
    import androidx.compose.ui.platform.LocalView
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.ui.text.style.TextOverflow
    import androidx.compose.ui.unit.dp
    import androidx.compose.ui.unit.sp
    import androidx.core.content.edit
    import androidx.core.app.ActivityCompat
    import androidx.core.content.ContextCompat
    import androidx.core.net.toUri
    import androidx.core.view.WindowCompat
    import androidx.documentfile.provider.DocumentFile
    import com.example.foldersync.sync.SyncPlan
    import com.example.foldersync.sync.SyncPlanAction
    import com.example.foldersync.sync.SyncEngine
    import com.example.foldersync.sync.FolderUriOverlap
    import com.example.foldersync.sync.SyncScheduler
    import com.example.foldersync.ui.theme.FolderSyncTheme
    import kotlinx.coroutines.Job
    import kotlinx.coroutines.launch
    import org.json.JSONArray
    import org.json.JSONObject
    import java.text.SimpleDateFormat
    import java.util.Date
    import java.util.Locale

    private const val PREFS_NAME = "folder_sync_preferences"
    private const val SOURCE_KEY = "source_folder"
    private const val DESTINATION_KEY = "destination_folder"
    private const val MIRROR_KEY = "mirror_mode"
    private const val HISTORY_KEY = "sync_history"
    private const val THEME_KEY = "theme_mode"
    private const val SCHEDULED_SYNC_KEY = "scheduled_sync"
    private const val MAX_HISTORY = 50

    private enum class AppScreen { Folders, History, Settings }

    enum class ThemeMode { System, Light, Dark }

    private fun loadThemeMode(prefs: android.content.SharedPreferences): ThemeMode =
        runCatching { ThemeMode.valueOf(prefs.getString(THEME_KEY, ThemeMode.System.name)!!) }
            .getOrDefault(ThemeMode.System)

    private fun saveThemeMode(prefs: android.content.SharedPreferences, mode: ThemeMode) {
        prefs.edit { putString(THEME_KEY, mode.name) }
    }

    private data class SyncHistoryEntry(
        val status: String,
        val timestamp: Long,
        val copied: Int,
        val replaced: Int,
        val skipped: Int,
        val failed: Int,
        val detail: String
    )

    class MainActivity : ComponentActivity() {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            enableEdgeToEdge()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
            setContent {
                val context = androidx.compose.ui.platform.LocalContext.current
                val prefs = remember {
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                }
                var themeMode by remember { mutableStateOf(loadThemeMode(prefs)) }
                val darkTheme = when (themeMode) {
                    ThemeMode.System -> isSystemInDarkTheme()
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                }

                val view = LocalView.current
                if (!view.isInEditMode) {
                    SideEffect {
                        val window = (view.context as Activity).window
                        WindowCompat.getInsetsController(window, view).apply {
                            isAppearanceLightStatusBars = !darkTheme
                            isAppearanceLightNavigationBars = !darkTheme
                        }
                    }
                }

                FolderSyncTheme(darkTheme = darkTheme) {
                    FolderSyncDashboard(
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            saveThemeMode(prefs, mode)
                        }
                    )
                }
            }
        }
    }

    @Composable
    fun FolderSyncDashboard(
        themeMode: ThemeMode,
        onThemeModeChange: (ThemeMode) -> Unit
    ) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val scope = rememberCoroutineScope()
        val preferences = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

        var currentScreen by remember { mutableStateOf(AppScreen.Folders) }
        var sourceUri by remember {
            mutableStateOf(preferences.getString(SOURCE_KEY, null)?.toUri()?.takeIf { hasReadPermission(context, it) })
        }
        var destinationUri by remember {
            mutableStateOf(preferences.getString(DESTINATION_KEY, null)?.toUri()?.takeIf { hasWritePermission(context, it) })
        }
        var mirrorMode by remember { mutableStateOf(false) }
        var scheduledSync by remember { mutableStateOf(preferences.getBoolean(SCHEDULED_SYNC_KEY, false)) }
        var isSyncing by remember { mutableStateOf(false) }
        var syncStatus by remember { mutableStateOf(initialStatus(sourceUri, destinationUri)) }
        var syncProgress by remember { mutableStateOf("") }
        var showPreview by remember { mutableStateOf(false) }
        var syncPlan by remember { mutableStateOf<SyncPlan?>(null) }
        var isPlanning by remember { mutableStateOf(false) }
        var showAllPlanItems by remember { mutableStateOf(false) }
        var mirrorDeleteConfirmation by remember { mutableStateOf("") }
        var history by remember { mutableStateOf(loadHistory(preferences)) }
        var syncJob by remember { mutableStateOf<Job?>(null) }

        fun saveFolder(key: String, uri: Uri) {
            preferences.edit { putString(key, uri.toString()) }
        }

        fun requestFolderPermission(uri: Uri): Boolean {
            return try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                true
            } catch (_: Exception) {
                false
            }
        }

        fun showMessage(message: String) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }

        val sourcePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            if (uri == destinationUri || foldersOverlap(uri, destinationUri)) {
                showMessage("Choose a different, non-overlapping source folder.")
                return@rememberLauncherForActivityResult
            }
            if (requestFolderPermission(uri)) {
                sourceUri = uri
                saveFolder(SOURCE_KEY, uri)
                syncStatus = "Ready to synchronize."
            } else {
                showMessage("Unable to access source folder.")
            }
        }

        val destinationPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            if (uri == sourceUri || foldersOverlap(sourceUri, uri)) {
                showMessage("Choose a different, non-overlapping destination folder.")
                return@rememberLauncherForActivityResult
            }
            if (requestFolderPermission(uri)) {
                destinationUri = uri
                saveFolder(DESTINATION_KEY, uri)
                syncStatus = "Ready to synchronize."
            } else {
                showMessage("Unable to access destination folder.")
            }
        }

        fun addHistory(entry: SyncHistoryEntry) {
            history = (listOf(entry) + history).take(MAX_HISTORY)
            saveHistory(preferences, history)
        }

        fun runSync() {
            val source = sourceUri
            val destination = destinationUri
            if (source == null || destination == null || isSyncing) return
            syncJob = scope.launch {
                isSyncing = true
                syncStatus = "Synchronizing..."
                syncProgress = ""
                try {
                    val result = SyncEngine(context).sync(
                        sourceUri = source,
                        destinationUri = destination,
                        mirrorMode = mirrorMode
                    ) { progress ->
                        syncProgress = "${progress.currentFile.ifBlank { "Processing folders" }} · " +
                            "${progress.copied} copied · ${progress.replaced} replaced · ${progress.skipped} skipped"
                    }
                    val status = if (result.failed == 0) "COMPLETED" else "COMPLETED_WITH_ERRORS"
                    syncStatus = if (result.failed == 0) {
                        "Sync completed: ${result.copied} copied, ${result.replaced} replaced, ${result.skipped} skipped."
                    } else {
                        "Sync completed with ${result.failed} error(s)."
                    }
                    addHistory(
                        SyncHistoryEntry(
                            status,
                            System.currentTimeMillis(),
                            result.copied,
                            result.replaced,
                            result.skipped,
                            result.failed,
                            result.errors.firstOrNull().orEmpty()
                        )
                    )
                } catch (e: kotlinx.coroutines.CancellationException) {
                    syncStatus = "Synchronization cancelled."
                    addHistory(SyncHistoryEntry("CANCELLED", System.currentTimeMillis(), 0, 0, 0, 0, ""))
                } catch (e: Exception) {
                    syncStatus = e.message ?: "Synchronization failed."
                    addHistory(
                        SyncHistoryEntry("FAILED", System.currentTimeMillis(), 0, 0, 0, 1, syncStatus)
                    )
                } finally {
                    isSyncing = false
                    syncJob = null
                }
            }
        }

        fun preparePreview() {
            val source = sourceUri
            val destination = destinationUri
            if (source == null || destination == null || isPlanning) return
            scope.launch {
                isPlanning = true
                mirrorDeleteConfirmation = ""
                showAllPlanItems = false
                try {
                    syncPlan = SyncEngine(context).buildPlan(source, destination, mirrorMode)
                    showPreview = true
                } catch (e: Exception) {
                    syncStatus = e.message ?: "Could not build sync preview."
                    showPreview = false
                } finally {
                    isPlanning = false
                }
            }
        }

        if (showPreview) {
            val plan = syncPlan
            AlertDialog(
                onDismissRequest = { showPreview = false },
                title = { Text(if (mirrorMode) "Confirm mirror sync" else "Sync preview") },
                text = {
                    if (plan == null) {
                        Text("Building preview...")
                    } else {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text(
                                if (mirrorMode) {
                                    "Mirror mode quarantines destination items absent from the source instead of permanently deleting them."
                                } else {
                                    "Update Destination will copy missing files, replace changed files and preserve unrelated destination content."
                                }
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("To copy: ${plan.copies.size}")
                            Text("To replace: ${plan.replacements.size}")
                            Text("To skip: ${plan.skips.size}")
                            Text("To quarantine: ${plan.deletions.size}")
                            Text("Data to transfer: ${formatBytes(plan.totalSize)}")
                            Text("Estimated time: ${plan.estimatedSeconds}s")
                            Spacer(Modifier.height(12.dp))
                            val shownItems = if (showAllPlanItems) plan.items else plan.items.take(10)
                            shownItems.forEach { item ->
                                Text("${planActionLabel(item.action)} ${item.path}", fontSize = 12.sp)
                            }
                            if (plan.items.size > 10) {
                                TextButton(onClick = { showAllPlanItems = !showAllPlanItems }) {
                                    Text(if (showAllPlanItems) "SHOW LESS" else "SHOW ALL (${plan.items.size})")
                                }
                            }
                            if (mirrorMode) {
                                Spacer(Modifier.height(12.dp))
                                Text("This will quarantine ${plan.deletions.size} destination item(s).")
                                OutlinedTextField(
                                    value = mirrorDeleteConfirmation,
                                    onValueChange = { mirrorDeleteConfirmation = it },
                                    label = { Text("Type DELETE to confirm") },
                                    singleLine = true
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showPreview = false
                        runSync()
                    }, enabled = plan != null && (!mirrorMode || mirrorDeleteConfirmation == "DELETE")) {
                        Text(if (mirrorMode) "START MIRROR" else "START SYNC")
                    }
                },
                dismissButton = { TextButton(onClick = { showPreview = false }) { Text("CANCEL") } }
            )
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = currentScreen == AppScreen.Folders,
                        onClick = { currentScreen = AppScreen.Folders },
                        icon = { Icon(Icons.Default.Folder, contentDescription = "Folders") },
                        label = { Text("Folders") }
                    )
                    NavigationBarItem(
                        selected = currentScreen == AppScreen.History,
                        onClick = { currentScreen = AppScreen.History },
                        icon = { Icon(Icons.Default.History, contentDescription = "History") },
                        label = { Text("History") }
                    )
                    NavigationBarItem(
                        selected = currentScreen == AppScreen.Settings,
                        onClick = { currentScreen = AppScreen.Settings },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") }
                    )
                }
            }
        ) { padding ->
            when (currentScreen) {
                AppScreen.Folders -> DashboardContent(
                    modifier = Modifier.padding(padding),
                    sourceUri = sourceUri,
                    destinationUri = destinationUri,
                    isSyncing = isSyncing,
                    syncStatus = syncStatus,
                    syncProgress = syncProgress,
                    onSourceClick = { sourcePicker.launch(null) },
                    onDestinationClick = { destinationPicker.launch(null) },
                    onSyncClick = { preparePreview() },
                    onCancelClick = { syncJob?.cancel() }
                )
                AppScreen.History -> HistoryScreen(Modifier.padding(padding), history)
                AppScreen.Settings -> SettingsScreen(
                    modifier = Modifier.padding(padding),
                    mirrorMode = mirrorMode,
                    onMirrorModeChange = {
                        mirrorMode = it
                        preferences.edit { putBoolean(MIRROR_KEY, it) }
                    },
                    onUndoMirror = {
                        scope.launch {
                            val restored = SyncEngine(context).undoLastMirrorSync()
                            syncStatus = if (restored > 0) "Restored $restored quarantined item(s)." else "No mirror quarantine available to undo."
                            showMessage(syncStatus)
                        }
                    },
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    scheduledSync = scheduledSync,
                    onScheduledSyncChange = {
                        scheduledSync = it
                        preferences.edit { putBoolean(SCHEDULED_SYNC_KEY, it) }
                        if (it) SyncScheduler.schedule(context) else SyncScheduler.cancel(context)
                    }
                )
            }
        }
    }

    @Composable
    private fun DashboardContent(
        modifier: Modifier,
        sourceUri: Uri?,
        destinationUri: Uri?,
        isSyncing: Boolean,
        syncStatus: String,
        syncProgress: String,
        onSourceClick: () -> Unit,
        onDestinationClick: () -> Unit,
        onSyncClick: () -> Unit,
        onCancelClick: () -> Unit
    ) {
        val context = androidx.compose.ui.platform.LocalContext.current
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("FolderSync", color = MaterialTheme.colorScheme.onBackground, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("Your files. Always up to date.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(32.dp))
            Text("SYNC CONFIGURATION", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            FolderCard("Source Folder", readableFolderName(context, sourceUri), onSourceClick)
            Spacer(Modifier.height(14.dp))
            FolderCard("Destination Folder", readableFolderName(context, destinationUri), onDestinationClick)
            Spacer(Modifier.height(28.dp))

            Button(
                onClick = onSyncClick,
                enabled = sourceUri != null && destinationUri != null && sourceUri != destinationUri && !isSyncing,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surface,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(if (isSyncing) "SYNCHRONIZING" else "SYNC NOW", fontWeight = FontWeight.Bold)
            }
            if (isSyncing) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onCancelClick, modifier = Modifier.align(Alignment.End)) { Text("CANCEL") }
            }
            if (syncProgress.isNotBlank()) {
                Text(syncProgress, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Spacer(Modifier.height(30.dp))
            Text("LAST SYNCHRONIZATION", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text(syncStatus, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Folder and permission checks run before synchronization.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        }
    }

    @Composable
    private fun HistoryScreen(modifier: Modifier, history: List<SyncHistoryEntry>) {
        Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Synchronization History", color = MaterialTheme.colorScheme.onBackground, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            if (history.isEmpty()) {
                Text("No synchronization sessions yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                history.forEach { entry ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(entry.status, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${formatTimestamp(entry.timestamp)} · ${entry.copied} copied · ${entry.replaced} replaced · ${entry.skipped} skipped · ${entry.failed} failed",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            if (entry.detail.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(entry.detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SettingsScreen(
        modifier: Modifier,
        mirrorMode: Boolean,
        onMirrorModeChange: (Boolean) -> Unit,
        onUndoMirror: () -> Unit,
        themeMode: ThemeMode,
        onThemeModeChange: (ThemeMode) -> Unit,
        scheduledSync: Boolean,
        onScheduledSyncChange: (Boolean) -> Unit
    ) {
        Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Settings", color = MaterialTheme.colorScheme.onBackground, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("Appearance", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Choose how FolderSync looks.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size)
                            ) {
                                Text(
                                    when (mode) {
                                        ThemeMode.System -> "System"
                                        ThemeMode.Light -> "Light"
                                        ThemeMode.Dark -> "Dark"
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Mirror mode", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        Text(
                            "Temporarily unavailable while overlap and Undo are verified.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    Switch(checked = false, enabled = false, onCheckedChange = onMirrorModeChange)
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Scheduled sync", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        Text("Run approximately every 15 minutes.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Switch(checked = scheduledSync, onCheckedChange = onScheduledSyncChange)
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = onUndoMirror, modifier = Modifier.fillMaxWidth()) {
                Text("UNDO LAST MIRROR SYNC")
            }
            Spacer(Modifier.height(12.dp))
            Text("Scheduled sync timing can be delayed by Android battery and Doze restrictions.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    @Composable
    private fun FolderCard(title: String, description: String, onClick: () -> Unit) {
        Card(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    private fun readableFolderName(context: Context, uri: Uri?): String {
        if (uri == null) return "Tap to select folder"
        try {
            val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) return it.getString(index).orEmpty()
                }
            }
        } catch (_: RuntimeException) {
            // Some Storage Access Framework providers do not support querying a tree URI.
        }
        DocumentFile.fromTreeUri(context, uri)?.name?.takeIf { it.isNotBlank() }?.let { return it }
        return uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/') ?: uri.toString()
    }

    private fun initialStatus(sourceUri: Uri?, destinationUri: Uri?): String {
        return when {
            sourceUri == null && destinationUri == null -> "Select your folders to get started."
            sourceUri == null -> "Choose a source folder."
            destinationUri == null -> "Choose a destination folder."
            else -> "Ready to synchronize."
        }
    }

    private fun hasReadPermission(context: Context, uri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }

    private fun hasWritePermission(context: Context, uri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }

    private fun foldersOverlap(first: Uri?, second: Uri?): Boolean {
        if (first == null || second == null) return false
        if (first.authority != second.authority) return false
        val a = try { DocumentsContract.getTreeDocumentId(first) } catch (_: Exception) { return false }
        val b = try { DocumentsContract.getTreeDocumentId(second) } catch (_: Exception) { return false }
        return FolderUriOverlap.documentIdsOverlap(first.authority, a, second.authority, b)
    }

    private fun loadHistory(preferences: android.content.SharedPreferences): List<SyncHistoryEntry> {
        val array = try {
            JSONArray(preferences.getString(HISTORY_KEY, "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        return (0 until array.length()).mapNotNull {
            try {
                val item = array.getJSONObject(it)
                SyncHistoryEntry(
                    item.optString("status"),
                    item.optLong("timestamp"),
                    item.optInt("copied"),
                    item.optInt("replaced"),
                    item.optInt("skipped"),
                    item.optInt("failed"),
                    item.optString("detail")
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun saveHistory(preferences: android.content.SharedPreferences, history: List<SyncHistoryEntry>) {
        val array = JSONArray()
        history.forEach { entry ->
            array.put(
                JSONObject()
                    .put("status", entry.status)
                    .put("timestamp", entry.timestamp)
                    .put("copied", entry.copied)
                    .put("replaced", entry.replaced)
                    .put("skipped", entry.skipped)
                    .put("failed", entry.failed)
                    .put("detail", entry.detail)
            )
        }
        preferences.edit { putString(HISTORY_KEY, array.toString()) }
    }

    private fun formatTimestamp(timestamp: Long): String =
        SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(timestamp))

    private fun planActionLabel(action: SyncPlanAction): String = when (action) {
        SyncPlanAction.COPY -> "COPY"
        SyncPlanAction.REPLACE -> "REPLACE"
        SyncPlanAction.SKIP -> "SKIP"
        SyncPlanAction.DELETE -> "QUARANTINE"
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kib = bytes / 1024.0
        if (kib < 1024) return "%.1f KiB".format(kib)
        val mib = kib / 1024.0
        if (mib < 1024) return "%.1f MiB".format(mib)
        return "%.1f GiB".format(mib / 1024.0)
    }

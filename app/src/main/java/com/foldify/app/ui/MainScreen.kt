package com.foldify.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldify.app.data.FolderRepository
import com.foldify.app.data.InstalledAppScanner
import com.foldify.app.model.AppFolder
import com.foldify.app.model.InstalledApp
import com.foldify.app.model.ResolvedFolder
import com.foldify.app.ui.components.AppActionSheet
import com.foldify.app.ui.components.AppGridTile
import com.foldify.app.ui.components.AppIconImage
import com.foldify.app.ui.components.FolderEditorDialog
import com.foldify.app.ui.components.HiddenAppsSheet
import com.foldify.app.ui.components.MoveAppToFolderSheet
import com.foldify.app.ui.components.folderIconForKey
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainScreen(
    repository: FolderRepository,
    isDefaultHome: Boolean,
) {
    val context = LocalContext.current
    val state by repository.state.collectAsState()
    val scanner = repository.scanner

    var searchQuery by remember { mutableStateOf("") }
    var openedFolderId by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<AppFolder?>(null) }
    var showHiddenAppsSheet by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var deletingFolder by remember { mutableStateOf<AppFolder?>(null) }
    var actionSheetApp by remember { mutableStateOf<InstalledApp?>(null) }
    var movingApp by remember { mutableStateOf<InstalledApp?>(null) }

    // Live clock ticking every 15s
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val openedFolder = remember(openedFolderId, state.resolvedFolders) {
        state.resolvedFolders.find { it.folder.id == openedFolderId }
    }

    val dockPackageSet = remember(state.dockApps) {
        state.dockApps.map { it.packageName }.toSet()
    }

    val folderNameByPackage = remember(state.resolvedFolders, state.dockApps) {
        buildMap {
            state.resolvedFolders.forEach { rf ->
                rf.apps.forEach { app -> put(app.packageName, rf.folder.name) }
            }
            state.dockApps.forEach { app ->
                putIfAbsent(app.packageName, "Dock")
            }
        }
    }

    // When acting as Home Screen, Back closes overlays/search cleanly instead of exiting
    BackHandler(enabled = openedFolder != null || searchQuery.isNotEmpty() || isDefaultHome) {
        when {
            openedFolder != null -> openedFolderId = null
            searchQuery.isNotEmpty() -> searchQuery = ""
            else -> Unit // stay on Home Screen
        }
    }

    val wallpaperScrim = Brush.verticalGradient(
        colors = listOf(
            Color(0x66060912),
            Color(0x3D060912),
            Color(0x7A060912),
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(wallpaperScrim),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // 1. Clean Top Header: Live Clock + Date + Quick Action Buttons
            HomeClockHeader(
                nowMillis = nowMillis,
                appCount = state.allInstalledApps.size - state.hiddenApps.size,
                folderCount = state.resolvedFolders.size,
                showOverflowMenu = showOverflowMenu,
                onCreateFolder = { showCreateFolderDialog = true },
                onToggleMenu = { showOverflowMenu = it },
                folderColumns = state.config.folderColumns,
                hideDockFromFolders = state.config.hideDockAppsFromFolders,
                hiddenCount = state.hiddenApps.size,
                onToggleColumns = {
                    val next = if (state.config.folderColumns == 3) 2 else 3
                    repository.setFolderColumns(next)
                },
                onToggleZeroDuplicateDock = {
                    repository.setHideDockFromFolders(!state.config.hideDockAppsFromFolders)
                },
                onOpenHiddenApps = { showHiddenAppsSheet = true },
                onRefreshApps = {
                    repository.refreshAsync()
                    Toast.makeText(context, "Refreshed installed apps", Toast.LENGTH_SHORT).show()
                },
                onResetAutoSort = { showResetConfirmDialog = true },
                onOpenHomeSettings = { openDefaultHomeSettings(context) },
            )

            // 2. Friendly 1-tap banner ONLY when Foldify isn't yet set as default Home Screen
            if (!isDefaultHome) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC1E1B4B),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .border(1.dp, Color(0x66818CF8), RoundedCornerShape(18.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = Color(0xFFA5B4FC),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Set Foldify as Home Screen",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "All your real apps in auto-folders • Zero duplicates",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                        FilledTonalButton(
                            onClick = { openDefaultHomeSettings(context) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF6366F1),
                                contentColor = Color.White,
                            ),
                        ) {
                            Text("Set", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 3. Frosted Pill Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "Search all apps or folders...",
                        color = Color.White.copy(alpha = 0.72f),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = Color.White,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = Color.White,
                    unfocusedContainerColor = Color(0x4D0F172A),
                    focusedContainerColor = Color(0x8C0F172A),
                    unfocusedBorderColor = Color(0x33FFFFFF),
                    focusedBorderColor = Color(0x88FFFFFF),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            // 4. Main Content Area: Auto-Organized Folders OR Live Search Results
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else if (searchQuery.isNotBlank()) {
                    val query = searchQuery.trim().lowercase()
                    val matchingApps = state.allInstalledApps.filter { app ->
                        app.packageName !in state.config.hiddenPackages &&
                            (app.label.lowercase().contains(query) ||
                                app.packageName.lowercase().contains(query) ||
                                (folderNameByPackage[app.packageName]?.lowercase()?.contains(query) == true))
                    }
                    if (matchingApps.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No apps match \"$searchQuery\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = Color(0xB80F172A),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(26.dp)),
                        ) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(matchingApps, key = { it.packageName }) { app ->
                                    AppGridTile(
                                        app = app,
                                        scanner = scanner,
                                        isPinned = app.packageName in state.config.pinnedPackages,
                                        subtitle = folderNameByPackage[app.packageName],
                                        textColor = Color.White,
                                        onClick = {
                                            scanner.launchApp(app.packageName)
                                            searchQuery = ""
                                        },
                                        onLongClick = { actionSheetApp = app },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val cols = state.config.folderColumns.coerceIn(2, 3)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (cols == 3) 14.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (cols == 3) 16.dp else 16.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.resolvedFolders, key = { it.folder.id }) { resolved ->
                            WallpaperFolderTile(
                                resolved = resolved,
                                scanner = scanner,
                                compact = cols == 3,
                                onOpen = { openedFolderId = resolved.folder.id },
                                onLongClick = { editingFolder = resolved.folder },
                            )
                        }
                    }
                }
            }

            // 5. Sleek Frosted Bottom Dock (Essential Apps — Zero Duplicates!)
            if (state.dockApps.isNotEmpty() && searchQuery.isBlank()) {
                HomeBottomDock(
                    dockApps = state.dockApps,
                    scanner = scanner,
                    onLaunch = { app -> scanner.launchApp(app.packageName) },
                    onLongPress = { app -> actionSheetApp = app },
                )
            }
        }

        // 6. Floating Glass Folder Popup Overlay (Opens Smoothly Right Over Your Wallpaper!)
        AnimatedVisibility(
            visible = openedFolder != null,
            enter = fadeIn() + scaleIn(initialScale = 0.90f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
        ) {
            openedFolder?.let { folder ->
                FloatingFolderPopup(
                    resolvedFolder = folder,
                    scanner = scanner,
                    pinnedPackages = state.config.pinnedPackages,
                    onDismiss = { openedFolderId = null },
                    onEditFolder = { editingFolder = folder.folder },
                    onDeleteFolder = { deletingFolder = folder.folder },
                    onLaunchApp = { app ->
                        scanner.launchApp(app.packageName)
                        openedFolderId = null
                    },
                    onLongPressApp = { app -> actionSheetApp = app },
                )
            }
        }
    }

    // Dialogs & Bottom Sheets
    if (showCreateFolderDialog) {
        FolderEditorDialog(
            initialFolder = null,
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, color, icon ->
                val created = repository.createCustomFolder(name, color, icon)
                showCreateFolderDialog = false
                openedFolderId = created.id
            },
        )
    }

    editingFolder?.let { folder ->
        FolderEditorDialog(
            initialFolder = folder,
            onDismiss = { editingFolder = null },
            onConfirm = { name, color, icon ->
                repository.updateFolder(folder.id, name, color, icon)
                editingFolder = null
            },
        )
    }

    actionSheetApp?.let { app ->
        AppActionSheet(
            app = app,
            scanner = scanner,
            isPinned = app.packageName in state.config.pinnedPackages,
            isInDock = app.packageName in dockPackageSet,
            onDismiss = { actionSheetApp = null },
            onLaunch = {
                scanner.launchApp(app.packageName)
                openedFolderId = null
            },
            onMoveToFolder = { movingApp = app },
            onToggleDock = {
                val wasInDock = app.packageName in dockPackageSet
                repository.toggleDock(app.packageName)
                Toast.makeText(
                    context,
                    if (wasInDock) "Removed ${app.label} from Bottom Dock"
                    else "Pinned ${app.label} to Bottom Dock",
                    Toast.LENGTH_SHORT,
                ).show()
            },
            onTogglePin = { repository.togglePin(app.packageName) },
            onOpenAppInfo = { openAndroidAppInfo(context, app.packageName) },
            onHideApp = {
                repository.hideApp(app.packageName)
                Toast.makeText(context, "Hidden ${app.label}", Toast.LENGTH_SHORT).show()
            },
            onUninstallApp = { requestUninstall(context, app.packageName) },
        )
    }

    movingApp?.let { app ->
        MoveAppToFolderSheet(
            app = app,
            allFolders = state.config.folders.sortedBy { it.sortOrder },
            onDismiss = { movingApp = null },
            onSelectFolder = { target ->
                repository.moveApp(app.packageName, target.id)
                Toast.makeText(context, "Moved ${app.label} to ${target.name}", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showHiddenAppsSheet) {
        HiddenAppsSheet(
            hiddenApps = state.hiddenApps,
            scanner = scanner,
            onDismiss = { showHiddenAppsSheet = false },
            onUnhide = { app -> repository.unhideApp(app.packageName) },
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Re-auto-sort all apps?") },
            text = {
                Text("This resets manual moves and dock customizations, and automatically re-organizes all installed apps into their detected category folders.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.resetAutoSort()
                        showResetConfirmDialog = false
                        Toast.makeText(context, "All apps re-organized automatically", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text("Auto-Sort")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    deletingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text("Delete \"${folder.name}\"?") },
            text = {
                Text("Apps inside this folder will not be uninstalled—they will automatically return to their detected category folders.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.deleteCustomFolder(folder.id)
                        if (openedFolderId == folder.id) openedFolderId = null
                        deletingFolder = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolder = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun HomeClockHeader(
    nowMillis: Long,
    appCount: Int,
    folderCount: Int,
    showOverflowMenu: Boolean,
    onCreateFolder: () -> Unit,
    onToggleMenu: (Boolean) -> Unit,
    folderColumns: Int,
    hideDockFromFolders: Boolean,
    hiddenCount: Int,
    onToggleColumns: () -> Unit,
    onToggleZeroDuplicateDock: () -> Unit,
    onOpenHiddenApps: () -> Unit,
    onRefreshApps: () -> Unit,
    onResetAutoSort: () -> Unit,
    onOpenHomeSettings: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val timeText = remember(nowMillis, is24Hour) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMillis))
    }
    val textShadow = Shadow(
        color = Color(0x99000000),
        offset = Offset(0f, 2f),
        blurRadius = 6f,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-1).sp,
                    shadow = textShadow,
                ),
                color = Color.White,
            )
            Text(
                text = "$dateText  •  $appCount apps in $folderCount folders",
                style = MaterialTheme.typography.labelMedium.copy(shadow = textShadow),
                color = Color.White.copy(alpha = 0.88f),
            )
        }

        IconButton(
            onClick = onCreateFolder,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0x400F172A)),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "New Folder",
                tint = Color.White,
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Box {
            IconButton(
                onClick = { onToggleMenu(true) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x400F172A)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Home Settings",
                    tint = Color.White,
                )
            }

            DropdownMenu(
                expanded = showOverflowMenu,
                onDismissRequest = { onToggleMenu(false) },
            ) {
                DropdownMenuItem(
                    text = {
                        Text(if (folderColumns == 3) "Larger folders (2 per row)" else "Compact folders (3 per row)")
                    },
                    leadingIcon = { Icon(Icons.Rounded.GridView, null) },
                    onClick = {
                        onToggleMenu(false)
                        onToggleColumns()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Zero-duplicate dock") },
                    leadingIcon = {
                        if (hideDockFromFolders) Icon(Icons.Rounded.Check, null)
                        else Icon(Icons.Rounded.Home, null)
                    },
                    onClick = {
                        onToggleMenu(false)
                        onToggleZeroDuplicateDock()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Hidden apps ($hiddenCount)") },
                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                    onClick = {
                        onToggleMenu(false)
                        onOpenHiddenApps()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Refresh installed apps") },
                    leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                    onClick = {
                        onToggleMenu(false)
                        onRefreshApps()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Re-auto-sort all apps") },
                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null) },
                    onClick = {
                        onToggleMenu(false)
                        onResetAutoSort()
                    },
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Default Home app settings") },
                    leadingIcon = { Icon(Icons.Rounded.Home, null) },
                    onClick = {
                        onToggleMenu(false)
                        onOpenHomeSettings()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WallpaperFolderTile(
    resolved: ResolvedFolder,
    scanner: InstalledAppScanner,
    compact: Boolean,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
) {
    val accent = Color(resolved.folder.colorHex)
    val preview = resolved.apps.take(4)
    val textShadow = Shadow(
        color = Color(0xBB000000),
        offset = Offset(0f, 1.5f),
        blurRadius = 5f,
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongClick,
            )
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(if (compact) 24.dp else 28.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.28f),
                            Color(0x99121726),
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(if (compact) 24.dp else 28.dp),
                )
                .padding(if (compact) 10.dp else 14.dp),
        ) {
            if (preview.isEmpty()) {
                Icon(
                    imageVector = folderIconForKey(resolved.folder.iconKey),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier
                        .size(if (compact) 32.dp else 40.dp)
                        .align(Alignment.Center),
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
                ) {
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
                        ) {
                            for (col in 0..1) {
                                val app = preview.getOrNull(row * 2 + col)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (app != null) {
                                        AppIconImage(
                                            packageName = app.packageName,
                                            scanner = scanner,
                                            sizePx = 96,
                                            cornerRadius = if (compact) 10.dp else 14.dp,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Crisp compact app-count pill in bottom-end corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(Color(0xB30F172A))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = resolved.count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = resolved.folder.name,
            style = (if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall)
                .copy(
                    fontWeight = FontWeight.SemiBold,
                    shadow = textShadow,
                ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeBottomDock(
    dockApps: List<InstalledApp>,
    scanner: InstalledAppScanner,
    onLaunch: (InstalledApp) -> Unit,
    onLongPress: (InstalledApp) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Color(0x8C101524),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(30.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dockApps.forEach { app ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .combinedClickable(
                            onClick = { onLaunch(app) },
                            onLongClick = { onLongPress(app) },
                        )
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIconImage(
                        packageName = app.packageName,
                        scanner = scanner,
                        sizePx = 128,
                        cornerRadius = 15.dp,
                        modifier = Modifier.size(52.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingFolderPopup(
    resolvedFolder: ResolvedFolder,
    scanner: InstalledAppScanner,
    pinnedPackages: Set<String>,
    onDismiss: () -> Unit,
    onEditFolder: () -> Unit,
    onDeleteFolder: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongPressApp: (InstalledApp) -> Unit,
) {
    val accent = Color(resolvedFolder.folder.colorHex)
    var localSearch by remember(resolvedFolder.folder.id) { mutableStateOf("") }
    val visibleApps = remember(localSearch, resolvedFolder.apps) {
        if (localSearch.isBlank()) resolvedFolder.apps
        else resolvedFolder.apps.filter { it.label.contains(localSearch.trim(), ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99040710))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 18.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = Color(0xEB141928),
            tonalElevation = 10.dp,
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(30.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = folderIconForKey(resolvedFolder.folder.iconKey),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolvedFolder.folder.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${resolvedFolder.count} apps • Long-press any app to move",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f),
                        )
                    }
                    IconButton(onClick = onEditFolder) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit folder",
                            tint = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    if (!resolvedFolder.folder.isSystemCategory) {
                        IconButton(onClick = onDeleteFolder) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete custom folder",
                                tint = Color(0xFFF87171),
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close folder",
                            tint = Color.White,
                        )
                    }
                }

                if (resolvedFolder.apps.size > 12) {
                    OutlinedTextField(
                        value = localSearch,
                        onValueChange = { localSearch = it },
                        placeholder = {
                            Text(
                                "Filter inside ${resolvedFolder.folder.name}...",
                                color = Color.White.copy(alpha = 0.6f),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White,
                            unfocusedContainerColor = Color(0x33FFFFFF),
                            focusedContainerColor = Color(0x4DFFFFFF),
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = accent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                    )
                }

                if (visibleApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Empty folder — long-press any app to move it here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp),
                    ) {
                        items(visibleApps, key = { it.packageName }) { app ->
                            AppGridTile(
                                app = app,
                                scanner = scanner,
                                isPinned = app.packageName in pinnedPackages,
                                textColor = Color.White,
                                onClick = { onLaunchApp(app) },
                                onLongClick = { onLongPressApp(app) },
                            )
                        }
                    }
                }
            }
        }
    }
}

fun isFoldifyDefaultHome(context: Context): Boolean {
    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
    }
    val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.resolveActivity(
            homeIntent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
    }
    return resolveInfo?.activityInfo?.packageName == context.packageName
}

private fun openDefaultHomeSettings(context: Context) {
    val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openAndroidAppInfo(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun requestUninstall(context: Context, packageName: String) {
    val intent = Intent(Intent.ACTION_DELETE).apply {
        data = Uri.parse("package:$packageName")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

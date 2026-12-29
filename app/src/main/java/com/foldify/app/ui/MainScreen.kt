package com.foldify.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foldify.app.data.FolderRepository
import com.foldify.app.data.InstalledAppScanner
import com.foldify.app.model.AppFolder
import com.foldify.app.model.InstalledApp
import com.foldify.app.model.ResolvedFolder
import com.foldify.app.shortcut.FolderShortcutManager
import com.foldify.app.ui.components.AppActionSheet
import com.foldify.app.ui.components.AppGridTile
import com.foldify.app.ui.components.FolderEditorDialog
import com.foldify.app.ui.components.FolderPreviewGrid
import com.foldify.app.ui.components.HiddenAppsSheet
import com.foldify.app.ui.components.MoveAppToFolderSheet
import com.foldify.app.ui.components.PinFoldersToHomeDialog
import com.foldify.app.ui.components.folderIconForKey

private enum class HomeFilter {
    FOLDERS,
    FAVORITES,
    RECENT,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    repository: FolderRepository,
    openHomeOrganizerTick: Int = 0,
) {
    val context = LocalContext.current
    val state by repository.state.collectAsState()
    val scanner = repository.scanner

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(HomeFilter.FOLDERS) }
    var openedFolderId by remember { mutableStateOf<String?>(null) }
    var showHomeOrganizer by remember { mutableStateOf(false) }

    LaunchedEffect(openHomeOrganizerTick) {
        if (openHomeOrganizerTick > 0) {
            openedFolderId = null
            showHomeOrganizer = true
        }
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<AppFolder?>(null) }
    var showHiddenAppsSheet by remember { mutableStateOf(false) }
    var showPinFoldersDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var deletingFolder by remember { mutableStateOf<AppFolder?>(null) }

    var actionSheetApp by remember { mutableStateOf<InstalledApp?>(null) }
    var movingApp by remember { mutableStateOf<InstalledApp?>(null) }

    val openedFolder = remember(openedFolderId, state.resolvedFolders) {
        state.resolvedFolders.find { it.folder.id == openedFolderId }
    }

    // Handle back press when inside sub-screens
    BackHandler(enabled = openedFolder != null || showHomeOrganizer) {
        if (showHomeOrganizer) {
            showHomeOrganizer = false
        } else {
            openedFolderId = null
        }
    }

    val folderNameByPackage = remember(state.resolvedFolders) {
        buildMap {
            state.resolvedFolders.forEach { rf ->
                rf.apps.forEach { app -> put(app.packageName, rf.folder.name) }
            }
        }
    }

    fun handlePinFolder(resolved: ResolvedFolder) {
        val ok = FolderShortcutManager.pinFolderToHomeScreen(context, resolved, scanner)
        Toast.makeText(
            context,
            if (ok) "Adding \"${resolved.folder.name}\" folder to your home screen..."
            else "Your current launcher doesn't support pinned shortcuts. Try adding the Foldify widget instead.",
            Toast.LENGTH_SHORT,
        ).show()
    }

    if (showHomeOrganizer) {
        HomeOrganizerScreen(onBack = { showHomeOrganizer = false })
        return
    }

    AnimatedContent(targetState = openedFolder, label = "folder_navigation") { activeFolder ->
        if (activeFolder != null) {
            FolderDetailScreen(
                resolvedFolder = activeFolder,
                scanner = scanner,
                pinnedPackages = state.config.pinnedPackages,
                onBack = { openedFolderId = null },
                onPinToHome = { handlePinFolder(activeFolder) },
                onEditFolder = { editingFolder = activeFolder.folder },
                onDeleteFolder = { deletingFolder = activeFolder.folder },
                onLaunchApp = { app -> scanner.launchApp(app.packageName) },
                onLongPressApp = { app -> actionSheetApp = app },
            )
        } else {
            Scaffold(
                topBar = {
                    LargeTopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = "Foldify",
                                    fontWeight = FontWeight.Bold,
                                )
                                val visibleCount = state.allInstalledApps.size - state.hiddenApps.size
                                Text(
                                    text = if (state.isLoading) "Scanning your apps..."
                                    else "$visibleCount apps auto-sorted into ${state.resolvedFolders.size} folders",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { showHomeOrganizer = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = "Auto-organize real Home Screen",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = { showPinFoldersDialog = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.AddToHomeScreen,
                                    contentDescription = "Pin folders to home screen",
                                )
                            }
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options",
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Auto-organize real Home Screen") },
                                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showHomeOrganizer = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Pin folder shortcuts") },
                                    leadingIcon = { Icon(Icons.Rounded.AddToHomeScreen, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showPinFoldersDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Hidden apps (${state.hiddenApps.size})") },
                                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showHiddenAppsSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh installed apps") },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        repository.refreshAsync()
                                        Toast.makeText(context, "Refreshing apps...", Toast.LENGTH_SHORT).show()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Re-auto-sort all apps") },
                                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showResetConfirmDialog = true
                                    },
                                )
                            }
                        },
                        colors = TopAppBarDefaults.largeTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                },
                floatingActionButton = {
                    ExtendedFloatingActionButton(
                        onClick = { showCreateFolderDialog = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("New Folder") },
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    // Instant search bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search apps or folders...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    )

                    // Filter chips
                    if (searchQuery.isBlank()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                FilterChip(
                                    selected = activeFilter == HomeFilter.FOLDERS,
                                    onClick = { activeFilter = HomeFilter.FOLDERS },
                                    label = { Text("Auto Folders (${state.resolvedFolders.size})") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.AutoFixHigh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                            item {
                                val favCount = state.allInstalledApps.count {
                                    it.packageName in state.config.pinnedPackages &&
                                        it.packageName !in state.config.hiddenPackages
                                }
                                FilterChip(
                                    selected = activeFilter == HomeFilter.FAVORITES,
                                    onClick = { activeFilter = HomeFilter.FAVORITES },
                                    label = { Text("Favorites ($favCount)") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                            item {
                                FilterChip(
                                    selected = activeFilter == HomeFilter.RECENT,
                                    onClick = { activeFilter = HomeFilter.RECENT },
                                    label = { Text("Recently Installed") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }

                    if (state.isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (searchQuery.isNotBlank()) {
                        val query = searchQuery.trim().lowercase()
                        val matchingApps = state.allInstalledApps.filter { app ->
                            app.packageName !in state.config.hiddenPackages &&
                                (app.label.lowercase().contains(query) ||
                                    app.packageName.lowercase().contains(query) ||
                                    (folderNameByPackage[app.packageName]?.lowercase()?.contains(query) == true))
                        }

                        if (matchingApps.isEmpty()) {
                            EmptyStateMessage("No apps match \"$searchQuery\"")
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(matchingApps, key = { it.packageName }) { app ->
                                    AppGridTile(
                                        app = app,
                                        scanner = scanner,
                                        isPinned = app.packageName in state.config.pinnedPackages,
                                        subtitle = folderNameByPackage[app.packageName],
                                        onClick = { scanner.launchApp(app.packageName) },
                                        onLongClick = { actionSheetApp = app },
                                    )
                                }
                            }
                        }
                    } else {
                        when (activeFilter) {
                            HomeFilter.FOLDERS -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    item(span = { GridItemSpan(2) }) {
                                        ElevatedCard(
                                            onClick = { showHomeOrganizer = true },
                                            shape = RoundedCornerShape(22.dp),
                                            colors = CardDefaults.elevatedCardColors(
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            ),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(MaterialTheme.colorScheme.primary),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoFixHigh,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(22.dp),
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Organize Real Home Screen",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                    Text(
                                                        text = "Move real apps directly into Motorola folders (no duplicates)",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Rounded.ChevronRight,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            }
                                        }
                                    }
                                    items(state.resolvedFolders, key = { it.folder.id }) { resolved ->
                                        FolderGridCard(
                                            resolved = resolved,
                                            scanner = scanner,
                                            onOpen = { openedFolderId = resolved.folder.id },
                                            onPinToHome = { handlePinFolder(resolved) },
                                        )
                                    }
                                }
                            }

                            HomeFilter.FAVORITES -> {
                                val favoriteApps = state.allInstalledApps.filter {
                                    it.packageName in state.config.pinnedPackages &&
                                        it.packageName !in state.config.hiddenPackages
                                }
                                if (favoriteApps.isEmpty()) {
                                    EmptyStateMessage("No favorite apps yet.\nLong-press any app to pin it to Favorites.")
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(4),
                                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                                    ) {
                                        items(favoriteApps, key = { it.packageName }) { app ->
                                            AppGridTile(
                                                app = app,
                                                scanner = scanner,
                                                isPinned = true,
                                                subtitle = folderNameByPackage[app.packageName],
                                                onClick = { scanner.launchApp(app.packageName) },
                                                onLongClick = { actionSheetApp = app },
                                            )
                                        }
                                    }
                                }
                            }

                            HomeFilter.RECENT -> {
                                val recentApps = state.allInstalledApps
                                    .filter { it.packageName !in state.config.hiddenPackages && !it.isSystemApp }
                                    .sortedByDescending { it.firstInstallTime }
                                    .take(40)
                                if (recentApps.isEmpty()) {
                                    EmptyStateMessage("No recently installed user apps found.")
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(4),
                                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                                    ) {
                                        items(recentApps, key = { it.packageName }) { app ->
                                            AppGridTile(
                                                app = app,
                                                scanner = scanner,
                                                isPinned = app.packageName in state.config.pinnedPackages,
                                                subtitle = folderNameByPackage[app.packageName],
                                                onClick = { scanner.launchApp(app.packageName) },
                                                onLongClick = { actionSheetApp = app },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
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
            onDismiss = { actionSheetApp = null },
            onLaunch = { scanner.launchApp(app.packageName) },
            onMoveToFolder = { movingApp = app },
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

    if (showPinFoldersDialog) {
        PinFoldersToHomeDialog(
            folders = state.resolvedFolders,
            onDismiss = { showPinFoldersDialog = false },
            onPinFolder = { resolved -> handlePinFolder(resolved) },
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Re-auto-sort all apps?") },
            text = {
                Text("This resets manual app moves and automatically re-organizes all apps into their detected category folders.")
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
private fun FolderGridCard(
    resolved: ResolvedFolder,
    scanner: InstalledAppScanner,
    onOpen: () -> Unit,
    onPinToHome: () -> Unit,
) {
    val accent = Color(resolved.folder.colorHex)
    ElevatedCard(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            FolderPreviewGrid(
                apps = resolved.apps,
                accentColor = accent,
                iconKey = resolved.folder.iconKey,
                scanner = scanner,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = folderIconForKey(resolved.folder.iconKey),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resolved.folder.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${resolved.count} ${if (resolved.count == 1) "app" else "apps"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onPinToHome,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddToHomeScreen,
                        contentDescription = "Pin folder to home screen",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderDetailScreen(
    resolvedFolder: ResolvedFolder,
    scanner: InstalledAppScanner,
    pinnedPackages: Set<String>,
    onBack: () -> Unit,
    onPinToHome: () -> Unit,
    onEditFolder: () -> Unit,
    onDeleteFolder: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongPressApp: (InstalledApp) -> Unit,
) {
    val accent = Color(resolvedFolder.folder.colorHex)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = folderIconForKey(resolvedFolder.folder.iconKey),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = resolvedFolder.folder.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${resolvedFolder.count} apps • Long-press an app to move",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onPinToHome) {
                        Icon(
                            imageVector = Icons.Rounded.AddToHomeScreen,
                            contentDescription = "Pin to home screen",
                        )
                    }
                    IconButton(onClick = onEditFolder) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit folder",
                        )
                    }
                    if (!resolvedFolder.folder.isSystemCategory) {
                        IconButton(onClick = onDeleteFolder) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete custom folder",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (resolvedFolder.apps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateMessage(
                    "This folder is empty.\nLong-press any app in another folder and choose \"Move to another folder\"."
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                items(resolvedFolder.apps, key = { it.packageName }) { app ->
                    AppGridTile(
                        app = app,
                        scanner = scanner,
                        isPinned = app.packageName in pinnedPackages,
                        onClick = { onLaunchApp(app) },
                        onLongClick = { onLongPressApp(app) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStateMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            )
        }
    }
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

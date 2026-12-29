package com.foldify.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foldify.app.data.InstalledAppScanner
import com.foldify.app.model.ResolvedFolder
import com.foldify.app.shortcut.FolderShortcutManager
import com.foldify.app.ui.components.AppGridTile
import com.foldify.app.ui.components.folderIconForKey
import com.foldify.app.ui.theme.FoldifyTheme

/**
 * Translucent floating folder overlay opened when tapping a pinned folder icon
 * on the user's existing home screen (or tapping a Foldify widget header).
 */
class FolderPopupActivity : ComponentActivity() {

    private var requestedFolderId by mutableStateOf<String?>(null)

    private val app: FoldifyApplication
        get() = application as FoldifyApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedFolderId = intent?.getStringExtra(FolderShortcutManager.EXTRA_FOLDER_ID)
        app.repository.refreshAsync()

        setContent {
            FoldifyTheme {
                val state by app.repository.state.collectAsState()
                val folder = state.resolvedFolders.find { it.folder.id == requestedFolderId }
                    ?: state.resolvedFolders.firstOrNull()

                if (folder != null) {
                    FloatingFolderOverlay(
                        resolvedFolder = folder,
                        scanner = app.scanner,
                        pinnedPackages = state.config.pinnedPackages,
                        onLaunchApp = { pkg ->
                            app.scanner.launchApp(pkg)
                            finish()
                        },
                        onOpenFullManager = {
                            startActivity(Intent(this, MainActivity::class.java))
                            finish()
                        },
                        onDismiss = { finish() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedFolderId = intent.getStringExtra(FolderShortcutManager.EXTRA_FOLDER_ID)
        app.repository.refreshAsync()
    }
}

@Composable
private fun FloatingFolderOverlay(
    resolvedFolder: ResolvedFolder,
    scanner: InstalledAppScanner,
    pinnedPackages: Set<String>,
    onLaunchApp: (String) -> Unit,
    onOpenFullManager: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = Color(resolvedFolder.folder.colorHex)
    var search by remember { mutableStateOf("") }
    val filteredApps = remember(search, resolvedFolder.apps) {
        if (search.isBlank()) resolvedFolder.apps
        else resolvedFolder.apps.filter { it.label.contains(search.trim(), ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 20.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 8.dp,
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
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
                            .background(accent.copy(alpha = 0.18f)),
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${resolvedFolder.count} apps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onOpenFullManager) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Open Foldify manager",
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close folder",
                        )
                    }
                }

                if (resolvedFolder.apps.size > 12) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Filter in ${resolvedFolder.folder.name}...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            unfocusedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                ) {
                    items(filteredApps, key = { it.packageName }) { appItem ->
                        AppGridTile(
                            app = appItem,
                            scanner = scanner,
                            isPinned = appItem.packageName in pinnedPackages,
                            onClick = { onLaunchApp(appItem.packageName) },
                            onLongClick = { onOpenFullManager() },
                        )
                    }
                }
            }
        }
    }
}

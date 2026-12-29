package com.foldify.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foldify.app.FoldifyApplication
import com.foldify.app.ui.components.folderIconForKey
import com.foldify.app.ui.theme.FoldifyTheme

/**
 * Lets the user choose which auto-organized folder a Home Screen Widget displays.
 */
class FolderWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        enableEdgeToEdge()

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = application as FoldifyApplication
        app.repository.refreshAsync()

        setContent {
            FoldifyTheme {
                val state by app.repository.state.collectAsState()
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        text = "Choose Folder for Widget",
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Apps in this folder will appear directly on your home screen",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                        )
                    },
                ) { padding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) {
                        items(state.resolvedFolders, key = { it.folder.id }) { resolved ->
                            val accent = Color(resolved.folder.colorHex)
                            ListItem(
                                headlineContent = {
                                    Text(resolved.folder.name, fontWeight = FontWeight.Medium)
                                },
                                supportingContent = {
                                    Text("${resolved.count} apps")
                                },
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = folderIconForKey(resolved.folder.iconKey),
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                },
                                modifier = Modifier.clickable {
                                    confirmSelection(resolved.folder.id)
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    private fun confirmSelection(folderId: String) {
        FolderWidgetPrefs.saveFolderId(this, appWidgetId, folderId)
        val manager = AppWidgetManager.getInstance(this)
        FolderAppWidgetProvider.updateWidget(this, manager, appWidgetId)

        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_OK, result)
        finish()
    }
}

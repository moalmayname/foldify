package com.foldify.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.foldify.app.shortcut.FolderShortcutManager
import com.foldify.app.ui.MainScreen
import com.foldify.app.ui.theme.FoldifyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val app: FoldifyApplication
        get() = application as FoldifyApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FoldifyTheme {
                MainScreen(repository = app.repository)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(Dispatchers.IO) {
            val snapshot = app.repository.refreshNow()
            FolderShortcutManager.syncDynamicShortcuts(
                context = applicationContext,
                folders = snapshot.resolvedFolders,
                scanner = app.scanner,
            )
        }
    }
}

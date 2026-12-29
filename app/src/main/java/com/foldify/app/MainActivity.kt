package com.foldify.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.foldify.app.shortcut.FolderShortcutManager
import com.foldify.app.ui.MainScreen
import com.foldify.app.ui.isFoldifyDefaultHome
import com.foldify.app.ui.theme.FoldifyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var isDefaultHome by mutableStateOf(false)

    private val app: FoldifyApplication
        get() = application as FoldifyApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        isDefaultHome = isFoldifyDefaultHome(this)

        setContent {
            FoldifyTheme {
                MainScreen(
                    repository = app.repository,
                    isDefaultHome = isDefaultHome,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isDefaultHome = isFoldifyDefaultHome(this)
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

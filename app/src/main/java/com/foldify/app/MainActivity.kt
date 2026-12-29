package com.foldify.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.foldify.app.accessibility.HomeOrganizerController
import com.foldify.app.shortcut.FolderShortcutManager
import com.foldify.app.ui.MainScreen
import com.foldify.app.ui.theme.FoldifyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var openHomeOrganizerTick by mutableIntStateOf(0)

    private val app: FoldifyApplication
        get() = application as FoldifyApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (intent?.getBooleanExtra(HomeOrganizerController.EXTRA_OPEN_HOME_ORGANIZER, false) == true) {
            openHomeOrganizerTick++
        }

        setContent {
            FoldifyTheme {
                MainScreen(
                    repository = app.repository,
                    openHomeOrganizerTick = openHomeOrganizerTick,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(HomeOrganizerController.EXTRA_OPEN_HOME_ORGANIZER, false)) {
            openHomeOrganizerTick++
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

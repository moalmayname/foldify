package com.foldify.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.foldify.app.FoldifyApplication
import com.foldify.app.widget.FolderAppWidgetProvider

/**
 * Automatically detects newly installed, updated, or removed apps
 * and re-organizes folders and home screen widgets immediately.
 */
class PackageChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_PACKAGE_ADDED ||
            action == Intent.ACTION_PACKAGE_REMOVED ||
            action == Intent.ACTION_PACKAGE_REPLACED
        ) {
            val app = context.applicationContext as? FoldifyApplication
            app?.repository?.refreshAsync()
            FolderAppWidgetProvider.requestRefreshAll(context)
        }
    }
}

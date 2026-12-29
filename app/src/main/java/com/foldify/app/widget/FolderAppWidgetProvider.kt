package com.foldify.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.foldify.app.FoldifyApplication
import com.foldify.app.R
import com.foldify.app.shortcut.FolderShortcutManager

/**
 * Native Home Screen Folder Widget that displays an auto-organized category folder
 * directly on the user's home screen with 1-tap app launching.
 */
class FolderAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_LAUNCH_APP -> {
                val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME)
                if (!pkg.isNullOrBlank()) {
                    val app = context.applicationContext as? FoldifyApplication
                    app?.scanner?.launchApp(pkg)
                }
            }
            ACTION_REFRESH_WIDGETS -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, FolderAppWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    onUpdate(context, manager, ids)
                    manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_app_grid)
                }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            FolderWidgetPrefs.deleteFolderId(context, id)
        }
    }

    companion object {
        const val ACTION_LAUNCH_APP = "com.foldify.app.ACTION_LAUNCH_APP"
        const val ACTION_REFRESH_WIDGETS = "com.foldify.app.ACTION_REFRESH_WIDGETS"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"

        fun requestRefreshAll(context: Context) {
            val intent = Intent(context, FolderAppWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGETS
            }
            context.sendBroadcast(intent)
        }

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val app = context.applicationContext as? FoldifyApplication
            val snapshot = app?.repository?.loadSnapshotSync()
            val savedFolderId = FolderWidgetPrefs.getFolderId(context, appWidgetId)

            val resolvedFolder = snapshot?.resolvedFolders?.find { it.folder.id == savedFolderId }
                ?: snapshot?.resolvedFolders?.firstOrNull()

            val folderId = resolvedFolder?.folder?.id ?: savedFolderId ?: ""
            val title = resolvedFolder?.folder?.name ?: context.getString(R.string.app_name)
            val countText = (resolvedFolder?.count ?: 0).toString()

            val views = RemoteViews(context.packageName, R.layout.widget_folder).apply {
                setTextViewText(R.id.widget_folder_title, title)
                setTextViewText(R.id.widget_folder_count, countText)

                // Tapping the widget header opens the full floating folder popup
                if (folderId.isNotBlank()) {
                    val openIntent = FolderShortcutManager.createOpenFolderIntent(context, folderId)
                    val openPending = PendingIntent.getActivity(
                        context,
                        appWidgetId,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    setOnClickPendingIntent(R.id.widget_header, openPending)
                }

                // Bind GridView to RemoteViewsService
                val serviceIntent = Intent(context, FolderWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    putExtra(FolderShortcutManager.EXTRA_FOLDER_ID, folderId)
                    // Unique URI ensures Android doesn't reuse a cached factory for a different widget
                    data = Uri.parse("foldify://widget/$appWidgetId/$folderId")
                }
                setRemoteAdapter(R.id.widget_app_grid, serviceIntent)
                setEmptyView(R.id.widget_app_grid, R.id.widget_empty_view)

                // Click template for individual app icons in the grid
                val launchTemplate = Intent(context, FolderAppWidgetProvider::class.java).apply {
                    action = ACTION_LAUNCH_APP
                }
                val launchPending = PendingIntent.getBroadcast(
                    context,
                    appWidgetId + 10000,
                    launchTemplate,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                setPendingIntentTemplate(R.id.widget_app_grid, launchPending)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_app_grid)
        }
    }
}

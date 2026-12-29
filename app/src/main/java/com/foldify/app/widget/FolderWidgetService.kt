package com.foldify.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.foldify.app.FoldifyApplication
import com.foldify.app.R
import com.foldify.app.model.InstalledApp
import com.foldify.app.shortcut.FolderShortcutManager

class FolderWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val explicitFolderId = intent.getStringExtra(FolderShortcutManager.EXTRA_FOLDER_ID)
        return FolderWidgetFactory(applicationContext, widgetId, explicitFolderId)
    }
}

private class FolderWidgetFactory(
    private val context: Context,
    private val widgetId: Int,
    private val explicitFolderId: String?,
) : RemoteViewsService.RemoteViewsFactory {

    private var apps: List<InstalledApp> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val app = context.applicationContext as? FoldifyApplication ?: return
        val snapshot = app.repository.loadSnapshotSync()
        val folderId = FolderWidgetPrefs.getFolderId(context, widgetId) ?: explicitFolderId
        val folder = snapshot.resolvedFolders.find { it.folder.id == folderId }
            ?: snapshot.resolvedFolders.firstOrNull()
        apps = folder?.apps.orEmpty()
    }

    override fun onDestroy() {
        apps = emptyList()
    }

    override fun getCount(): Int = apps.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_folder_item)
        val appItem = apps.getOrNull(position) ?: return views

        views.setTextViewText(R.id.widget_item_label, appItem.label)
        val application = context.applicationContext as? FoldifyApplication
        val iconBmp = application?.scanner?.loadAppIconBitmap(appItem.packageName, 96)
        if (iconBmp != null) {
            views.setImageViewBitmap(R.id.widget_item_icon, iconBmp)
        }

        val fillInIntent = Intent().apply {
            putExtra(FolderAppWidgetProvider.EXTRA_PACKAGE_NAME, appItem.packageName)
        }
        views.setOnClickFillInIntent(R.id.widget_item_root, fillInIntent)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        return apps.getOrNull(position)?.packageName?.hashCode()?.toLong() ?: position.toLong()
    }

    override fun hasStableIds(): Boolean = true
}

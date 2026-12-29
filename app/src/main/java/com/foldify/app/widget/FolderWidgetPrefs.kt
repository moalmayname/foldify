package com.foldify.app.widget

import android.content.Context

object FolderWidgetPrefs {
    private const val PREFS_NAME = "foldify_widget_prefs"
    private const val KEY_PREFIX = "widget_folder_"

    fun saveFolderId(context: Context, appWidgetId: Int, folderId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$KEY_PREFIX$appWidgetId", folderId)
            .apply()
    }

    fun getFolderId(context: Context, appWidgetId: Int): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_PREFIX$appWidgetId", null)
    }

    fun deleteFolderId(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("$KEY_PREFIX$appWidgetId")
            .apply()
    }
}

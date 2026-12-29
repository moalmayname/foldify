package com.foldify.app.shortcut

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.foldify.app.FolderPopupActivity
import com.foldify.app.data.InstalledAppScanner
import com.foldify.app.model.ResolvedFolder

/**
 * Pins native-looking folder icons directly onto the user's existing home screen
 * with a live 2x2 preview of the folder's top 4 apps. Tapping the icon opens
 * FolderPopupActivity right over the home screen without replacing the launcher.
 */
object FolderShortcutManager {

    const val ACTION_OPEN_FOLDER = "com.foldify.app.ACTION_OPEN_FOLDER"
    const val EXTRA_FOLDER_ID = "extra_folder_id"

    fun isPinSupported(context: Context): Boolean {
        return ShortcutManagerCompat.isRequestPinShortcutSupported(context)
    }

    fun pinFolderToHomeScreen(
        context: Context,
        resolvedFolder: ResolvedFolder,
        scanner: InstalledAppScanner,
    ): Boolean {
        if (!isPinSupported(context)) return false

        val iconBitmap = renderFolderIconBitmap(resolvedFolder, scanner)
        val shortcutIntent = createOpenFolderIntent(context, resolvedFolder.folder.id)

        val shortcut = ShortcutInfoCompat.Builder(context, "folder_${resolvedFolder.folder.id}")
            .setShortLabel(resolvedFolder.folder.name.take(20))
            .setLongLabel("${resolvedFolder.folder.name} (${resolvedFolder.count} apps)")
            .setIcon(IconCompat.createWithBitmap(iconBitmap))
            .setIntent(shortcutIntent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    fun syncDynamicShortcuts(
        context: Context,
        folders: List<ResolvedFolder>,
        scanner: InstalledAppScanner,
    ) {
        runCatching {
            val topFolders = folders
                .filter { it.apps.isNotEmpty() }
                .sortedByDescending { it.count }
                .take(4)

            val shortcuts = topFolders.map { resolved ->
                ShortcutInfoCompat.Builder(context, "dyn_${resolved.folder.id}")
                    .setShortLabel(resolved.folder.name.take(20))
                    .setLongLabel(resolved.folder.name)
                    .setIcon(IconCompat.createWithBitmap(renderFolderIconBitmap(resolved, scanner)))
                    .setIntent(createOpenFolderIntent(context, resolved.folder.id))
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
    }

    fun createOpenFolderIntent(context: Context, folderId: String): Intent {
        return Intent(context, FolderPopupActivity::class.java).apply {
            action = ACTION_OPEN_FOLDER
            putExtra(EXTRA_FOLDER_ID, folderId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
    }

    /**
     * Draws a crisp 192x192 rounded folder icon containing a 2x2 preview of up to 4 app icons.
     */
    fun renderFolderIconBitmap(
        resolvedFolder: ResolvedFolder,
        scanner: InstalledAppScanner,
        sizePx: Int = 192,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val accentColor = resolvedFolder.folder.colorHex.toInt()
        val pad = sizePx * 0.06f
        val cornerRadius = sizePx * 0.26f
        val bgRect = RectF(pad, pad, sizePx - pad, sizePx - pad)

        // Deep tinted backdrop
        val darkFill = blendColors(accentColor, Color.parseColor("#181A24"), 0.72f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkFill
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, bgPaint)

        // Subtle accent border ring
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            alpha = 180
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.035f
        }
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, strokePaint)

        // 2x2 preview icons inside folder
        val innerPad = sizePx * 0.17f
        val gap = sizePx * 0.06f
        val cellSize = ((sizePx - innerPad * 2 - gap) / 2f).toInt().coerceAtLeast(16)
        val previewApps = resolvedFolder.apps.take(4)

        if (previewApps.isEmpty()) {
            // Draw minimal folder badge placeholder
            val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                alpha = 220
            }
            val centerRect = RectF(
                sizePx * 0.28f,
                sizePx * 0.34f,
                sizePx * 0.72f,
                sizePx * 0.68f,
            )
            canvas.drawRoundRect(centerRect, sizePx * 0.08f, sizePx * 0.08f, placeholderPaint)
        } else {
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            previewApps.forEachIndexed { idx, app ->
                val row = idx / 2
                val col = idx % 2
                val left = innerPad + col * (cellSize + gap)
                val top = innerPad + row * (cellSize + gap)
                val dstRect = RectF(left, top, left + cellSize, top + cellSize)

                val appBmp = scanner.loadAppIconBitmap(app.packageName, cellSize)
                if (appBmp != null) {
                    val saveCount = canvas.save()
                    val clipPath = Path().apply {
                        addRoundRect(dstRect, cellSize * 0.26f, cellSize * 0.26f, Path.Direction.CW)
                    }
                    canvas.clipPath(clipPath)
                    canvas.drawBitmap(appBmp, null, dstRect, bitmapPaint)
                    canvas.restoreToCount(saveCount)
                }
            }
        }

        return bitmap
    }

    private fun blendColors(color1: Int, color2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(color1) * inv + Color.red(color2) * ratio).toInt()
        val g = (Color.green(color1) * inv + Color.green(color2) * ratio).toInt()
        val b = (Color.blue(color1) * inv + Color.blue(color2) * ratio).toInt()
        return Color.rgb(r, g, b)
    }
}

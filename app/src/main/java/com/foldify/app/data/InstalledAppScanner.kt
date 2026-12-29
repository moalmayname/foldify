package com.foldify.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.foldify.app.model.InstalledApp

/**
 * Queries all launchable installed apps on the device and caches decoded app icon bitmaps.
 */
class InstalledAppScanner(private val context: Context) {

    private val iconCache = object : LruCache<String, Bitmap>(160) {}

    fun scanLaunchableApps(): List<InstalledApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolvedList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        }

        val seenPackages = HashSet<String>()
        val result = ArrayList<InstalledApp>(resolvedList.size)

        for (resolveInfo in resolvedList) {
            val activityInfo = resolveInfo.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            // Exclude Foldify itself from the organized app list
            if (pkg == context.packageName) continue
            if (!seenPackages.add(pkg)) continue

            val appInfo = activityInfo.applicationInfo
            val label = runCatching {
                resolveInfo.loadLabel(pm).toString().trim()
            }.getOrDefault(pkg).ifBlank { pkg }

            val osCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category
            } else {
                InstalledApp.OS_CATEGORY_UNDEFINED
            }

            @Suppress("DEPRECATION")
            val isLegacyGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            val firstInstallTime = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).firstInstallTime
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0).firstInstallTime
                }
            }.getOrDefault(0L)

            result.add(
                InstalledApp(
                    packageName = pkg,
                    label = label,
                    osCategory = osCategory,
                    isLegacyGame = isLegacyGame,
                    isSystemApp = isSystemApp,
                    firstInstallTime = firstInstallTime,
                )
            )
        }

        return result.sortedBy { it.label.lowercase() }
    }

    fun loadAppIconBitmap(packageName: String, sizePx: Int = 128): Bitmap? {
        val cacheKey = "${packageName}_$sizePx"
        iconCache.get(cacheKey)?.let { return it }

        val drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null

        val bitmap = drawableToBitmap(drawable, sizePx)
        iconCache.put(cacheKey, bitmap)
        return bitmap
    }

    fun launchApp(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    companion object {
        fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val bmp = drawable.bitmap
                if (bmp.width == sizePx && bmp.height == sizePx) {
                    return bmp
                }
                return Bitmap.createScaledBitmap(bmp, sizePx, sizePx, true)
            }
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            return bitmap
        }
    }
}

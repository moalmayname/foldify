package com.foldify.app.data

import com.foldify.app.model.AppCategory
import com.foldify.app.model.AppFolder
import com.foldify.app.model.FolderConfigState
import com.foldify.app.model.InstalledApp
import com.foldify.app.model.ResolvedFolder
import java.util.UUID

/**
 * Pure domain engine that merges live installed apps with saved folder configuration,
 * automatically organizing every app by category while ensuring zero duplicates between
 * the bottom dock and the folder grid.
 */
object FolderOrganizer {

    const val MAX_DOCK_APPS = 5

    private val defaultDockGroups: List<List<String>> = listOf(
        // Slot 1: Phone / Dialer
        listOf(
            "com.google.android.dialer",
            "com.android.dialer",
            "com.samsung.android.dialer",
            "com.motorola.dialer",
        ),
        // Slot 2: Messages / SMS
        listOf(
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.samsung.android.messaging",
        ),
        // Slot 3: Browser
        listOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.brave.browser",
            "com.opera.browser",
            "com.microsoft.emmx",
        ),
        // Slot 4: Camera
        listOf(
            "com.motorola.camera3",
            "com.motorola.camera2",
            "com.motorola.cameraone",
            "com.google.android.GoogleCamera",
            "com.android.camera2",
            "com.sec.android.app.camera",
        ),
    )

    fun ensureDefaultFolders(config: FolderConfigState): FolderConfigState {
        val existingIds = config.folders.map { it.id }.toSet()
        val missingDefaults = AppCategory.entries
            .filter { it.folderId !in existingIds }
            .map { it.toDefaultFolder() }

        return if (missingDefaults.isEmpty()) {
            config
        } else {
            config.copy(folders = config.folders + missingDefaults)
        }
    }

    /**
     * Resolves the 4–5 apps shown in the bottom Home Screen dock.
     * Auto-picks Phone, Messages, Browser, and Camera until the user customizes the dock.
     */
    fun resolveDockApps(
        installedApps: List<InstalledApp>,
        config: FolderConfigState,
    ): List<InstalledApp> {
        val byPackage = installedApps.associateBy { it.packageName }
        if (config.dockCustomized) {
            return config.dockPackages
                .filter { it !in config.hiddenPackages }
                .mapNotNull { byPackage[it] }
                .take(MAX_DOCK_APPS)
        }

        val picked = mutableListOf<InstalledApp>()
        val pickedPkgs = HashSet<String>()

        for (candidates in defaultDockGroups) {
            val match = candidates.firstNotNullOfOrNull { pkg ->
                byPackage[pkg]?.takeIf { it.packageName !in config.hiddenPackages }
            }
            if (match != null && pickedPkgs.add(match.packageName)) {
                picked.add(match)
            }
        }

        // Also try matching Motorola/OEM camera by prefix if exact slot 4 wasn't found
        if (picked.size < 4) {
            val motoCam = installedApps.firstOrNull { app ->
                app.packageName !in pickedPkgs &&
                    app.packageName !in config.hiddenPackages &&
                    (app.packageName.startsWith("com.motorola.camera") ||
                        app.packageName.contains("camera", ignoreCase = true))
            }
            if (motoCam != null && pickedPkgs.add(motoCam.packageName)) {
                picked.add(motoCam)
            }
        }

        return picked.take(MAX_DOCK_APPS)
    }

    fun resolveFolders(
        installedApps: List<InstalledApp>,
        rawConfig: FolderConfigState,
        excludePackages: Set<String> = emptySet(),
    ): List<ResolvedFolder> {
        val config = ensureDefaultFolders(rawConfig)
        val foldersById = config.folders.associateBy { it.id }
        val grouped = LinkedHashMap<String, MutableList<InstalledApp>>()
        for (folder in config.folders) {
            grouped[folder.id] = mutableListOf()
        }

        for (app in installedApps) {
            if (app.packageName in config.hiddenPackages) continue
            if (app.packageName in excludePackages) continue

            val manualFolderId = config.manualAssignments[app.packageName]
            val targetFolderId = if (manualFolderId != null && manualFolderId in foldersById) {
                manualFolderId
            } else {
                AppCategorizer.classify(app).folderId
            }

            grouped.getOrPut(targetFolderId) { mutableListOf() }.add(app)
        }

        val pinned = config.pinnedPackages
        return config.folders
            .sortedWith(compareBy<AppFolder> { it.sortOrder }.thenBy { it.name.lowercase() })
            .mapNotNull { folder ->
                val apps = grouped[folder.id].orEmpty()
                    .sortedWith(
                        compareByDescending<InstalledApp> { it.packageName in pinned }
                            .thenBy { it.label.lowercase() }
                    )
                if (apps.isNotEmpty() || !folder.isSystemCategory) {
                    ResolvedFolder(folder = folder, apps = apps)
                } else {
                    null
                }
            }
    }

    fun resolveHiddenApps(
        installedApps: List<InstalledApp>,
        config: FolderConfigState,
    ): List<InstalledApp> {
        return installedApps
            .filter { it.packageName in config.hiddenPackages }
            .sortedBy { it.label.lowercase() }
    }

    fun moveApp(
        config: FolderConfigState,
        packageName: String,
        targetFolderId: String,
    ): FolderConfigState {
        val updatedAssignments = config.manualAssignments.toMutableMap()
        updatedAssignments[packageName] = targetFolderId
        val updatedHidden = config.hiddenPackages - packageName
        return config.copy(
            manualAssignments = updatedAssignments,
            hiddenPackages = updatedHidden,
        )
    }

    fun toggleDock(
        config: FolderConfigState,
        installedApps: List<InstalledApp>,
        packageName: String,
    ): FolderConfigState {
        val currentDock = resolveDockApps(installedApps, config).map { it.packageName }
        val updatedDock = if (packageName in currentDock) {
            currentDock.filterNot { it == packageName }
        } else {
            (currentDock + packageName).takeLast(MAX_DOCK_APPS)
        }
        return config.copy(
            dockPackages = updatedDock,
            dockCustomized = true,
            hiddenPackages = config.hiddenPackages - packageName,
        )
    }

    fun setHideDockFromFolders(config: FolderConfigState, hide: Boolean): FolderConfigState {
        return config.copy(hideDockAppsFromFolders = hide)
    }

    fun setFolderColumns(config: FolderConfigState, columns: Int): FolderConfigState {
        return config.copy(folderColumns = columns.coerceIn(2, 3))
    }

    fun togglePin(config: FolderConfigState, packageName: String): FolderConfigState {
        val updated = if (packageName in config.pinnedPackages) {
            config.pinnedPackages - packageName
        } else {
            config.pinnedPackages + packageName
        }
        return config.copy(pinnedPackages = updated)
    }

    fun hideApp(config: FolderConfigState, packageName: String): FolderConfigState {
        return config.copy(
            hiddenPackages = config.hiddenPackages + packageName,
            pinnedPackages = config.pinnedPackages - packageName,
            dockPackages = config.dockPackages.filterNot { it == packageName },
        )
    }

    fun unhideApp(config: FolderConfigState, packageName: String): FolderConfigState {
        return config.copy(hiddenPackages = config.hiddenPackages - packageName)
    }

    fun createCustomFolder(
        config: FolderConfigState,
        name: String,
        colorHex: Long,
        iconKey: String,
        id: String = "custom_${UUID.randomUUID().toString().take(8)}",
    ): Pair<FolderConfigState, AppFolder> {
        val trimmed = name.trim().ifBlank { "New Folder" }
        val minOrder = config.folders.minOfOrNull { it.sortOrder } ?: 0
        val newFolder = AppFolder(
            id = id,
            name = trimmed,
            colorHex = colorHex,
            iconKey = iconKey,
            isSystemCategory = false,
            sortOrder = minOrder - 1,
        )
        return config.copy(folders = listOf(newFolder) + config.folders) to newFolder
    }

    fun updateFolder(
        config: FolderConfigState,
        folderId: String,
        newName: String,
        newColorHex: Long,
        newIconKey: String,
    ): FolderConfigState {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return config
        val updatedFolders = config.folders.map { folder ->
            if (folder.id == folderId) {
                folder.copy(name = trimmed, colorHex = newColorHex, iconKey = newIconKey)
            } else {
                folder
            }
        }
        return config.copy(folders = updatedFolders)
    }

    fun deleteCustomFolder(config: FolderConfigState, folderId: String): FolderConfigState {
        val target = config.folders.find { it.id == folderId } ?: return config
        if (target.isSystemCategory) return config

        return config.copy(
            folders = config.folders.filterNot { it.id == folderId },
            manualAssignments = config.manualAssignments.filterValues { it != folderId },
        )
    }

    fun resetAutoSort(config: FolderConfigState): FolderConfigState {
        return config.copy(
            folders = AppCategory.entries.map { it.toDefaultFolder() } +
                config.folders.filterNot { it.isSystemCategory },
            manualAssignments = emptyMap(),
            dockCustomized = false,
            dockPackages = emptyList(),
        )
    }
}

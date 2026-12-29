package com.foldify.app.data

import com.foldify.app.model.AppCategory
import com.foldify.app.model.AppFolder
import com.foldify.app.model.FolderConfigState
import com.foldify.app.model.InstalledApp
import com.foldify.app.model.ResolvedFolder
import java.util.UUID

/**
 * Pure domain engine that merges live installed apps with saved folder configuration,
 * automatically organizing every app by category while respecting manual user overrides.
 */
object FolderOrganizer {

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

    fun resolveFolders(
        installedApps: List<InstalledApp>,
        rawConfig: FolderConfigState,
    ): List<ResolvedFolder> {
        val config = ensureDefaultFolders(rawConfig)
        val foldersById = config.folders.associateBy { it.id }
        val grouped = LinkedHashMap<String, MutableList<InstalledApp>>()
        for (folder in config.folders) {
            grouped[folder.id] = mutableListOf()
        }

        for (app in installedApps) {
            if (app.packageName in config.hiddenPackages) continue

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
                // Show non-empty folders and any user-created custom folders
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
            // Place custom folders near the top so users see them immediately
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
        )
    }
}

package com.foldify.app.data

import android.content.Context
import com.foldify.app.model.AppFolder
import com.foldify.app.model.FolderConfigState
import com.foldify.app.model.InstalledApp
import com.foldify.app.model.ResolvedFolder
import com.foldify.app.widget.FolderAppWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

data class FolderUiSnapshot(
    val isLoading: Boolean = true,
    val allInstalledApps: List<InstalledApp> = emptyList(),
    val config: FolderConfigState = FolderConfigState(),
    val dockApps: List<InstalledApp> = emptyList(),
    val resolvedFolders: List<ResolvedFolder> = emptyList(),
    val hiddenApps: List<InstalledApp> = emptyList(),
)

class FolderRepository(
    private val context: Context,
    val scanner: InstalledAppScanner,
) {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val configFile: File
        get() = File(context.filesDir, "foldify_config.json")

    private val _state = MutableStateFlow(FolderUiSnapshot())
    val state: StateFlow<FolderUiSnapshot> = _state.asStateFlow()

    init {
        refreshAsync()
    }

    fun refreshAsync() {
        ioScope.launch {
            refreshNow()
        }
    }

    suspend fun refreshNow(): FolderUiSnapshot = withContext(Dispatchers.IO) {
        val config = FolderOrganizer.ensureDefaultFolders(readConfigFromDisk())
        val installed = scanner.scanLaunchableApps()
        val snapshot = buildSnapshot(installed, config)
        _state.value = snapshot
        snapshot
    }

    fun loadSnapshotSync(): FolderUiSnapshot {
        val config = FolderOrganizer.ensureDefaultFolders(readConfigFromDisk())
        val installed = scanner.scanLaunchableApps()
        val snapshot = buildSnapshot(installed, config)
        _state.value = snapshot
        return snapshot
    }

    fun moveApp(packageName: String, targetFolderId: String) {
        updateConfig { FolderOrganizer.moveApp(it, packageName, targetFolderId) }
    }

    fun toggleDock(packageName: String) {
        val installed = _state.value.allInstalledApps
        updateConfig { FolderOrganizer.toggleDock(it, installed, packageName) }
    }

    fun setHideDockFromFolders(hide: Boolean) {
        updateConfig { FolderOrganizer.setHideDockFromFolders(it, hide) }
    }

    fun setFolderColumns(columns: Int) {
        updateConfig { FolderOrganizer.setFolderColumns(it, columns) }
    }

    fun togglePin(packageName: String) {
        updateConfig { FolderOrganizer.togglePin(it, packageName) }
    }

    fun hideApp(packageName: String) {
        updateConfig { FolderOrganizer.hideApp(it, packageName) }
    }

    fun unhideApp(packageName: String) {
        updateConfig { FolderOrganizer.unhideApp(it, packageName) }
    }

    fun createCustomFolder(name: String, colorHex: Long, iconKey: String): AppFolder {
        val (updatedConfig, folder) = FolderOrganizer.createCustomFolder(
            config = _state.value.config,
            name = name,
            colorHex = colorHex,
            iconKey = iconKey,
        )
        commitConfig(updatedConfig)
        return folder
    }

    fun updateFolder(folderId: String, newName: String, newColorHex: Long, newIconKey: String) {
        updateConfig { FolderOrganizer.updateFolder(it, folderId, newName, newColorHex, newIconKey) }
    }

    fun deleteCustomFolder(folderId: String) {
        updateConfig { FolderOrganizer.deleteCustomFolder(it, folderId) }
    }

    fun resetAutoSort() {
        updateConfig { FolderOrganizer.resetAutoSort(it) }
    }

    private fun updateConfig(transform: (FolderConfigState) -> FolderConfigState) {
        val updated = transform(_state.value.config)
        commitConfig(updated)
    }

    private fun commitConfig(updatedConfig: FolderConfigState) {
        val installed = _state.value.allInstalledApps
        _state.value = buildSnapshot(installed, updatedConfig)
        ioScope.launch {
            writeConfigToDisk(updatedConfig)
            FolderAppWidgetProvider.requestRefreshAll(context)
        }
    }

    private fun buildSnapshot(
        installed: List<InstalledApp>,
        config: FolderConfigState,
    ): FolderUiSnapshot {
        val dockApps = FolderOrganizer.resolveDockApps(installed, config)
        val dockExclusions = if (config.hideDockAppsFromFolders) {
            dockApps.map { it.packageName }.toSet()
        } else {
            emptySet()
        }
        return FolderUiSnapshot(
            isLoading = false,
            allInstalledApps = installed,
            config = config,
            dockApps = dockApps,
            resolvedFolders = FolderOrganizer.resolveFolders(installed, config, dockExclusions),
            hiddenApps = FolderOrganizer.resolveHiddenApps(installed, config),
        )
    }

    @Synchronized
    private fun readConfigFromDisk(): FolderConfigState {
        val file = configFile
        if (!file.exists()) return FolderConfigState()
        return runCatching {
            json.decodeFromString<FolderConfigState>(file.readText())
        }.getOrElse {
            FolderConfigState()
        }
    }

    @Synchronized
    private fun writeConfigToDisk(config: FolderConfigState) {
        runCatching {
            val tmp = File(context.filesDir, "foldify_config.json.tmp")
            tmp.writeText(json.encodeToString(config))
            if (!tmp.renameTo(configFile)) {
                configFile.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }
}

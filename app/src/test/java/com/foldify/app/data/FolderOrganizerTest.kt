package com.foldify.app.data

import com.foldify.app.model.AppCategory
import com.foldify.app.model.FolderConfigState
import com.foldify.app.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderOrganizerTest {

    private val sampleApps = listOf(
        InstalledApp("com.whatsapp", "WhatsApp"),
        InstalledApp("org.telegram.messenger", "Telegram"),
        InstalledApp("com.spotify.music", "Spotify"),
        InstalledApp("com.roblox.client", "Roblox"),
        InstalledApp("com.openai.chatgpt", "ChatGPT"),
    )

    @Test
    fun automaticallyGroupsAppsIntoNonEmptyCategoryFolders() {
        val resolved = FolderOrganizer.resolveFolders(sampleApps, FolderConfigState())
        val folderIds = resolved.map { it.folder.id }

        assertEquals(4, resolved.size)
        assertTrue(AppCategory.SOCIAL.folderId in folderIds)
        assertTrue(AppCategory.MEDIA.folderId in folderIds)
        assertTrue(AppCategory.GAMES.folderId in folderIds)
        assertTrue(AppCategory.AI_TOOLS.folderId in folderIds)

        val social = resolved.first { it.folder.id == AppCategory.SOCIAL.folderId }
        assertEquals(listOf("Telegram", "WhatsApp"), social.apps.map { it.label })
    }

    @Test
    fun respectsManualMoveAndPreservesAutoSortForNewInstalls() {
        val initial = FolderConfigState()
        val (withCustom, customFolder) = FolderOrganizer.createCustomFolder(
            config = initial,
            name = "Daily",
            colorHex = 0xFF4F46E5,
            iconKey = "star",
            id = "custom_daily",
        )
        val afterMove = FolderOrganizer.moveApp(withCustom, "com.whatsapp", customFolder.id)

        // Simulate a newly installed app (Discord) arriving later
        val expandedApps = sampleApps + InstalledApp("com.discord", "Discord")
        val resolved = FolderOrganizer.resolveFolders(expandedApps, afterMove)

        val daily = resolved.first { it.folder.id == "custom_daily" }
        assertEquals(listOf("WhatsApp"), daily.apps.map { it.label })

        val social = resolved.first { it.folder.id == AppCategory.SOCIAL.folderId }
        assertEquals(listOf("Discord", "Telegram"), social.apps.map { it.label })
    }

    @Test
    fun pinnedAppsSortFirstAndHiddenAppsAreExcluded() {
        var config = FolderConfigState()
        config = FolderOrganizer.togglePin(config, "com.whatsapp")
        config = FolderOrganizer.hideApp(config, "com.roblox.client")

        val resolved = FolderOrganizer.resolveFolders(sampleApps, config)
        val social = resolved.first { it.folder.id == AppCategory.SOCIAL.folderId }
        // WhatsApp should appear before Telegram because it is pinned
        assertEquals(listOf("WhatsApp", "Telegram"), social.apps.map { it.label })

        // Games folder should disappear since its only app is hidden
        assertFalse(resolved.any { it.folder.id == AppCategory.GAMES.folderId })

        val hidden = FolderOrganizer.resolveHiddenApps(sampleApps, config)
        assertEquals(listOf("Roblox"), hidden.map { it.label })
    }

    @Test
    fun deletingCustomFolderReturnsAppsToAutoCategory() {
        val (withCustom, customFolder) = FolderOrganizer.createCustomFolder(
            config = FolderConfigState(),
            name = "Temp",
            colorHex = 0xFF0D9488,
            iconKey = "folder",
            id = "custom_temp",
        )
        val moved = FolderOrganizer.moveApp(withCustom, "com.spotify.music", customFolder.id)
        val deleted = FolderOrganizer.deleteCustomFolder(moved, customFolder.id)

        val resolved = FolderOrganizer.resolveFolders(sampleApps, deleted)
        assertFalse(resolved.any { it.folder.id == "custom_temp" })
        val media = resolved.first { it.folder.id == AppCategory.MEDIA.folderId }
        assertEquals(listOf("Spotify"), media.apps.map { it.label })
    }

    @Test
    fun dockAppsAreExcludedFromFoldersForZeroDuplicates() {
        val apps = sampleApps + listOf(
            InstalledApp("com.google.android.dialer", "Phone"),
            InstalledApp("com.android.chrome", "Chrome"),
            InstalledApp("com.motorola.camera3", "Camera"),
        )
        val config = FolderConfigState(hideDockAppsFromFolders = true)
        val dockApps = FolderOrganizer.resolveDockApps(apps, config)
        val dockPkgs = dockApps.map { it.packageName }.toSet()

        assertTrue("com.google.android.dialer" in dockPkgs)
        assertTrue("com.android.chrome" in dockPkgs)
        assertTrue("com.motorola.camera3" in dockPkgs)

        val folders = FolderOrganizer.resolveFolders(apps, config, excludePackages = dockPkgs)
        val allFolderPkgs = folders.flatMap { it.apps }.map { it.packageName }.toSet()
        // Zero overlap between dock apps and folder apps!
        assertTrue(allFolderPkgs.intersect(dockPkgs).isEmpty())
    }
}

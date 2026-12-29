package com.foldify.app.accessibility

import com.foldify.app.model.AppCategory
import com.foldify.app.model.InstalledApp
import com.foldify.app.model.ResolvedFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenPlannerTest {

    private val resolvedFolders = listOf(
        ResolvedFolder(
            folder = AppCategory.SOCIAL.toDefaultFolder(),
            apps = listOf(
                InstalledApp("com.whatsapp", "WhatsApp"),
                InstalledApp("org.telegram.messenger", "Telegram"),
                InstalledApp("com.discord", "Discord"),
            ),
        ),
        ResolvedFolder(
            folder = AppCategory.PHOTO_DESIGN.toDefaultFolder(),
            apps = listOf(
                InstalledApp("com.google.android.apps.photos", "Google Photos"),
            ),
        ),
    )

    private val labelMap = HomeScreenPlanner.buildLabelToFolderMap(resolvedFolders)

    @Test
    fun resolvesExactAndEllipsizedLabels() {
        assertEquals("Social & Chat", HomeScreenPlanner.resolveFolderForIcon("WhatsApp", labelMap))
        assertEquals("Photo & Design", HomeScreenPlanner.resolveFolderForIcon("Google Phot…", labelMap))
        assertNull(HomeScreenPlanner.resolveFolderForIcon("Unknown App", labelMap))
    }

    @Test
    fun prefersDraggingIntoExistingMotorolaFolderBeforeCreatingNew() {
        val icons = listOf(
            DetectedHomeIcon(
                label = "Folder: Social & Chat, 2 items",
                bounds = ScreenBounds(50, 200, 220, 400),
                isFolder = true,
            ),
            DetectedHomeIcon(
                label = "WhatsApp",
                bounds = ScreenBounds(300, 200, 470, 400),
                isFolder = false,
            ),
            DetectedHomeIcon(
                label = "Telegram",
                bounds = ScreenBounds(550, 200, 720, 400),
                isFolder = false,
            ),
        )

        val action = HomeScreenPlanner.planNextActionOnPage(
            detectedIcons = icons,
            labelToFolder = labelMap,
            skipBottomDock = true,
        )

        assertTrue(action is PageAction.DragIntoExistingFolder)
        val drag = action as PageAction.DragIntoExistingFolder
        assertEquals("Social & Chat", drag.folderName)
        assertEquals("WhatsApp", drag.sourceIcon.label)
    }

    @Test
    fun pairsTwoLooseSameCategoryAppsAndSkipsDock() {
        val icons = listOf(
            DetectedHomeIcon(
                label = "WhatsApp",
                bounds = ScreenBounds(50, 1900, 220, 2100),
                isInDock = true,
            ),
            DetectedHomeIcon(
                label = "Telegram",
                bounds = ScreenBounds(50, 300, 220, 500),
                isInDock = false,
            ),
            DetectedHomeIcon(
                label = "Discord",
                bounds = ScreenBounds(300, 300, 470, 500),
                isInDock = false,
            ),
        )

        val action = HomeScreenPlanner.planNextActionOnPage(
            detectedIcons = icons,
            labelToFolder = labelMap,
            skipBottomDock = true,
        )

        assertTrue(action is PageAction.CreateNewFolder)
        val create = action as PageAction.CreateNewFolder
        assertEquals("Social & Chat", create.folderName)
        assertEquals("Telegram", create.firstIcon.label)
        assertEquals("Discord", create.secondIcon.label)
    }

    @Test
    fun skipsFailedLabelsToAvoidInfiniteRetryLoops() {
        val icons = listOf(
            DetectedHomeIcon("Telegram", ScreenBounds(50, 300, 220, 500)),
            DetectedHomeIcon("Discord", ScreenBounds(300, 300, 470, 500)),
        )

        val action = HomeScreenPlanner.planNextActionOnPage(
            detectedIcons = icons,
            labelToFolder = labelMap,
            skipBottomDock = true,
            failedLabels = setOf("discord"),
        )

        assertNull(action)
    }
}

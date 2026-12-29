package com.foldify.app.accessibility

data class ScreenBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class DetectedHomeIcon(
    val label: String,
    val bounds: ScreenBounds,
    val isFolder: Boolean = false,
    val isInDock: Boolean = false,
    val viewId: String? = null,
    val className: String? = null,
)

enum class DragSpeedPreset(
    val displayName: String,
    val holdMs: Long,
    val moveMs: Long,
    val hoverMs: Long,
    val settleMs: Long,
) {
    NORMAL("Normal", holdMs = 700L, moveMs = 550L, hoverMs = 450L, settleMs = 700L),
    CAREFUL("Careful (Recommended)", holdMs = 850L, moveMs = 700L, hoverMs = 550L, settleMs = 900L),
    EXTRA_SLOW("Extra Slow", holdMs = 1050L, moveMs = 850L, hoverMs = 650L, settleMs = 1100L),
}

data class HomeOrganizeConfig(
    val skipBottomDock: Boolean = true,
    val autoRenameFolders: Boolean = true,
    val speed: DragSpeedPreset = DragSpeedPreset.CAREFUL,
    val maxPages: Int = 8,
)

sealed interface PageAction {
    /**
     * Drag [sourceIcon] directly onto [targetFolder] (an already-existing folder for [folderName]).
     */
    data class DragIntoExistingFolder(
        val folderName: String,
        val sourceIcon: DetectedHomeIcon,
        val targetFolder: DetectedHomeIcon,
    ) : PageAction

    /**
     * Drag [secondIcon] onto [firstIcon] to create a brand-new folder, then optionally rename it to [folderName].
     */
    data class CreateNewFolder(
        val folderName: String,
        val firstIcon: DetectedHomeIcon,
        val secondIcon: DetectedHomeIcon,
    ) : PageAction
}

data class PageScanSummary(
    val pageIndex: Int,
    val looseIconsCount: Int,
    val existingFoldersCount: Int,
    val plannedGroups: Map<String, List<String>>,
)

enum class OrganizerRunStatus {
    IDLE,
    SCANNING_DRY_RUN,
    ORGANIZING,
    COMPLETED,
    STOPPED,
    ERROR,
}

data class OrganizeProgressState(
    val status: OrganizerRunStatus = OrganizerRunStatus.IDLE,
    val currentMessage: String = "Ready to scan your Motorola home screen.",
    val pagesScanned: Int = 0,
    val foldersCreated: Int = 0,
    val appsMoved: Int = 0,
    val dryRunPages: List<PageScanSummary> = emptyList(),
    val logs: List<String> = emptyList(),
)

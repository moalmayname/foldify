package com.foldify.app.model

import kotlinx.serialization.Serializable

enum class AppCategory(
    val folderId: String,
    val defaultName: String,
    val defaultColorHex: Long,
    val iconKey: String,
    val defaultOrder: Int,
) {
    SOCIAL("cat_social", "Social & Chat", 0xFF2563EB, "chat", 0),
    MEDIA("cat_media", "Media & Video", 0xFF9333EA, "play_circle", 1),
    GAMES("cat_games", "Games", 0xFFDC2626, "sports_esports", 2),
    PRODUCTIVITY("cat_productivity", "Work & Docs", 0xFF0D9488, "work", 3),
    AI_TOOLS("cat_ai_tools", "AI & Smart Tools", 0xFF4F46E5, "auto_awesome", 4),
    FINANCE("cat_finance", "Finance & Banking", 0xFF16A34A, "account_balance", 5),
    SHOPPING("cat_shopping", "Shopping", 0xFFEA580C, "shopping_bag", 6),
    PHOTO_DESIGN("cat_photo", "Photo & Design", 0xFFDB2777, "photo_camera", 7),
    TRAVEL_MAPS("cat_travel", "Travel & Maps", 0xFF0284C7, "explore", 8),
    READING_NEWS("cat_reading", "News & Books", 0xFFB45309, "menu_book", 9),
    HEALTH_FITNESS("cat_health", "Health & Fitness", 0xFF059669, "favorite", 10),
    UTILITIES("cat_utilities", "Utilities & System", 0xFF475569, "build", 11),
    OTHER("cat_other", "Other Apps", 0xFF64748B, "apps", 12);

    fun toDefaultFolder(): AppFolder = AppFolder(
        id = folderId,
        name = defaultName,
        colorHex = defaultColorHex,
        iconKey = iconKey,
        isSystemCategory = true,
        sortOrder = defaultOrder,
    )
}

/**
 * Pure Kotlin representation of a launchable installed app.
 * Uses Android's ApplicationInfo.CATEGORY_* integer values directly so the
 * categorization engine can be thoroughly unit-tested on the JVM.
 */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val osCategory: Int = OS_CATEGORY_UNDEFINED,
    val isLegacyGame: Boolean = false,
    val isSystemApp: Boolean = false,
    val firstInstallTime: Long = 0L,
) {
    companion object {
        const val OS_CATEGORY_UNDEFINED = -1
        const val OS_CATEGORY_GAME = 0
        const val OS_CATEGORY_AUDIO = 1
        const val OS_CATEGORY_VIDEO = 2
        const val OS_CATEGORY_IMAGE = 3
        const val OS_CATEGORY_SOCIAL = 4
        const val OS_CATEGORY_NEWS = 5
        const val OS_CATEGORY_MAPS = 6
        const val OS_CATEGORY_PRODUCTIVITY = 7
        const val OS_CATEGORY_ACCESSIBILITY = 8
    }
}

@Serializable
data class AppFolder(
    val id: String,
    val name: String,
    val colorHex: Long,
    val iconKey: String,
    val isSystemCategory: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
data class FolderConfigState(
    val folders: List<AppFolder> = AppCategory.entries.map { it.toDefaultFolder() },
    val manualAssignments: Map<String, String> = emptyMap(),
    val hiddenPackages: Set<String> = emptySet(),
    val pinnedPackages: Set<String> = emptySet(),
    val dockPackages: List<String> = emptyList(),
    val dockCustomized: Boolean = false,
    val hideDockAppsFromFolders: Boolean = true,
    val folderColumns: Int = 3,
)

data class ResolvedFolder(
    val folder: AppFolder,
    val apps: List<InstalledApp>,
) {
    val count: Int get() = apps.size
}

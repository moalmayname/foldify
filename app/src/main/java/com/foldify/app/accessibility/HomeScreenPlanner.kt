package com.foldify.app.accessibility

import com.foldify.app.model.ResolvedFolder

/**
 * Pure Kotlin planner that inspects detected icons on a stock launcher page
 * (such as Motorola Launcher3) and decides the safest next drag-and-drop move
 * so real app icons are grouped directly into real home screen folders.
 */
object HomeScreenPlanner {

    /**
     * Builds a lookup map from normalized app display labels to their target folder name.
     */
    fun buildLabelToFolderMap(resolvedFolders: List<ResolvedFolder>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (rf in resolvedFolders) {
            for (app in rf.apps) {
                val key = normalizeLabel(app.label)
                if (key.isNotEmpty() && key !in map) {
                    map[key] = rf.folder.name
                }
            }
        }
        return map
    }

    /**
     * Resolves which folder a visible home-screen icon belongs to.
     * Supports exact normalized matches and ellipsized launcher labels (e.g. "Google Phot…").
     */
    fun resolveFolderForIcon(
        iconLabel: String,
        labelToFolder: Map<String, String>,
    ): String? {
        val clean = normalizeLabel(iconLabel)
        if (clean.isEmpty()) return null

        labelToFolder[clean]?.let { return it }

        // Handle truncated labels with ellipsis ("…" or "...")
        val trimmedEllipsis = iconLabel
            .trim()
            .removeSuffix("…")
            .removeSuffix("...")
            .let { normalizeLabel(it) }

        if (trimmedEllipsis.length >= 4) {
            val prefixMatches = labelToFolder.entries.filter { (key, _) ->
                key.startsWith(trimmedEllipsis)
            }
            // Only accept unambiguous prefix match (all matches point to the same folder)
            val distinctFolders = prefixMatches.map { it.value }.distinct()
            if (distinctFolders.size == 1) {
                return distinctFolders.first()
            }
        }

        return null
    }

    /**
     * Picks the single next drag action to perform on the current Home Screen page.
     * Always re-run after each drag because Launcher3 may shift grid positions!
     *
     * Priority:
     * 1. Move any loose app into an ALREADY-EXISTING folder with the matching category name.
     * 2. Combine 2 loose apps of the same category into a NEW folder (and rename it).
     */
    fun planNextActionOnPage(
        detectedIcons: List<DetectedHomeIcon>,
        labelToFolder: Map<String, String>,
        skipBottomDock: Boolean,
        failedLabels: Set<String> = emptySet(),
    ): PageAction? {
        val eligible = detectedIcons.filter { icon ->
            (!skipBottomDock || !icon.isInDock) &&
                normalizeLabel(icon.label).isNotEmpty()
        }

        val existingFoldersByName = LinkedHashMap<String, DetectedHomeIcon>()
        val looseByFolder = LinkedHashMap<String, MutableList<DetectedHomeIcon>>()

        for (icon in eligible) {
            if (icon.isFolder) {
                val folderKey = normalizeFolderLabel(icon.label)
                if (folderKey.isNotEmpty() && folderKey !in existingFoldersByName) {
                    existingFoldersByName[folderKey] = icon
                }
            } else {
                if (normalizeLabel(icon.label) in failedLabels) continue
                val targetFolder = resolveFolderForIcon(icon.label, labelToFolder) ?: continue
                looseByFolder.getOrPut(targetFolder) { mutableListOf() }.add(icon)
            }
        }

        // Priority 1: Drag loose app into an existing matching folder on this page
        for ((folderName, looseApps) in looseByFolder) {
            val existingFolder = existingFoldersByName[normalizeFolderLabel(folderName)]
            if (existingFolder != null && looseApps.isNotEmpty()) {
                return PageAction.DragIntoExistingFolder(
                    folderName = folderName,
                    sourceIcon = looseApps.first(),
                    targetFolder = existingFolder,
                )
            }
        }

        // Priority 2: Pair 2 loose apps of the same category to create a new folder
        for ((folderName, looseApps) in looseByFolder) {
            if (looseApps.size >= 2) {
                // Sort top-to-bottom, left-to-right so folder stays in a clean anchor position
                val ordered = looseApps.sortedWith(
                    compareBy<DetectedHomeIcon> { it.bounds.top / 80 }.thenBy { it.bounds.left }
                )
                return PageAction.CreateNewFolder(
                    folderName = folderName,
                    firstIcon = ordered[0],
                    secondIcon = ordered[1],
                )
            }
        }

        return null
    }

    /**
     * Produces a dry-run preview of what Foldify sees and would group on a page.
     */
    fun summarizePage(
        pageIndex: Int,
        detectedIcons: List<DetectedHomeIcon>,
        labelToFolder: Map<String, String>,
        skipBottomDock: Boolean,
    ): PageScanSummary {
        val eligible = detectedIcons.filter { !skipBottomDock || !it.isInDock }
        val existingFolders = eligible.filter { it.isFolder }
        val looseIcons = eligible.filterNot { it.isFolder }

        val grouped = LinkedHashMap<String, MutableList<String>>()
        for (icon in looseIcons) {
            val targetFolder = resolveFolderForIcon(icon.label, labelToFolder) ?: "Unmatched"
            grouped.getOrPut(targetFolder) { mutableListOf() }.add(icon.label)
        }

        return PageScanSummary(
            pageIndex = pageIndex,
            looseIconsCount = looseIcons.size,
            existingFoldersCount = existingFolders.size,
            plannedGroups = grouped,
        )
    }

    /**
     * Computes a stable signature of a page's visible icons so we can detect
     * when swiping left reaches the final Home Screen page.
     */
    fun pageFingerprint(detectedIcons: List<DetectedHomeIcon>): Set<String> {
        return detectedIcons
            .filterNot { it.isInDock }
            .map { "${if (it.isFolder) "F:" else "A:"}${normalizeLabel(it.label)}" }
            .toSet()
    }

    fun normalizeLabel(raw: String): String {
        return raw
            .replace('\u00A0', ' ')
            .trim()
            .replace(Regex("\\s+"), " ")
            .lowercase()
    }

    /**
     * Motorola / AOSP Launcher3 often formats folder contentDescription as
     * "Folder: Social & Chat" or "Social & Chat, 4 items".
     */
    fun normalizeFolderLabel(raw: String): String {
        var cleaned = raw.trim()
        val prefixes = listOf("Folder:", "Folder ", "folder:", "folder ")
        for (prefix in prefixes) {
            if (cleaned.startsWith(prefix, ignoreCase = true)) {
                cleaned = cleaned.removePrefix(prefix).trim()
            }
        }
        // Strip trailing item counts like ", 5 items" or "(5)"
        cleaned = cleaned.replace(Regex(",\\s*\\d+\\s+.*$"), "")
        return normalizeLabel(cleaned)
    }
}

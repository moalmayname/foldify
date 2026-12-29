package com.foldify.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.foldify.app.FoldifyApplication
import com.foldify.app.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.hypot

object HomeOrganizerController {
    const val EXTRA_OPEN_HOME_ORGANIZER = "extra_open_home_organizer"

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _progress = MutableStateFlow(OrganizeProgressState())
    val progress: StateFlow<OrganizeProgressState> = _progress.asStateFlow()

    @Volatile
    private var activeService: HomeScreenAccessibilityService? = null

    internal fun attach(service: HomeScreenAccessibilityService) {
        activeService = service
        _isConnected.value = true
    }

    internal fun detach(service: HomeScreenAccessibilityService) {
        if (activeService === service) {
            activeService = null
            _isConnected.value = false
        }
    }

    internal fun updateProgress(transform: (OrganizeProgressState) -> OrganizeProgressState) {
        _progress.value = transform(_progress.value)
    }

    fun startDryRun(config: HomeOrganizeConfig): Boolean {
        val service = activeService ?: return false
        service.launchDryRun(config)
        return true
    }

    fun startOrganizing(config: HomeOrganizeConfig): Boolean {
        val service = activeService ?: return false
        service.launchOrganizing(config)
        return true
    }

    fun requestStop() {
        activeService?.requestStop()
    }

    fun detectDefaultLauncherPackage(context: Context): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.packageName
    }
}

/**
 * AccessibilityService tuned for Motorola App Launcher (com.motorola.launcher3)
 * and AOSP Launcher3 forks. Reads real icon coordinates on each home screen page,
 * performs 3-stage long-press + drag + hover gestures to merge same-category apps
 * directly into real launcher folders, and names those folders automatically.
 */
class HomeScreenAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null

    @Volatile
    private var stopRequested: Boolean = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        HomeOrganizerController.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // On-demand only: we inspect the window tree strictly while a user-initiated
        // dry-run or organize job is running.
    }

    override fun onInterrupt() {
        requestStop()
    }

    override fun onDestroy() {
        requestStop()
        HomeOrganizerController.detach(this)
        serviceScope.cancel()
        super.onDestroy()
    }

    fun requestStop() {
        stopRequested = true
        activeJob?.cancel()
        HomeOrganizerController.updateProgress { state ->
            if (state.status == OrganizerRunStatus.ORGANIZING ||
                state.status == OrganizerRunStatus.SCANNING_DRY_RUN
            ) {
                state.copy(
                    status = OrganizerRunStatus.STOPPED,
                    currentMessage = "Stopped by user.",
                    logs = state.logs + "Stopped safely.",
                )
            } else {
                state
            }
        }
    }

    fun launchDryRun(config: HomeOrganizeConfig) {
        activeJob?.cancel()
        stopRequested = false
        activeJob = serviceScope.launch {
            runDryRunInternal(config)
        }
    }

    fun launchOrganizing(config: HomeOrganizeConfig) {
        activeJob?.cancel()
        stopRequested = false
        activeJob = serviceScope.launch {
            runOrganizeInternal(config)
        }
    }

    private suspend fun runDryRunInternal(config: HomeOrganizeConfig) {
        val launcherPkg = HomeOrganizerController.detectDefaultLauncherPackage(this)
        val app = applicationContext as FoldifyApplication
        val snapshot = app.repository.refreshNow()
        val labelToFolder = HomeScreenPlanner.buildLabelToFolderMap(snapshot.resolvedFolders)

        HomeOrganizerController.updateProgress {
            OrganizeProgressState(
                status = OrganizerRunStatus.SCANNING_DRY_RUN,
                currentMessage = "Opening Home Screen to preview icons...",
                logs = listOf("Detected stock launcher: ${launcherPkg ?: "unknown"}"),
            )
        }

        try {
            if (!goToFirstHomePage(launcherPkg)) {
                finishWithError("Could not reach your Home Screen ($launcherPkg). Try pressing Home once and retrying.")
                return
            }

            val summaries = mutableListOf<PageScanSummary>()
            var prevFingerprint: Set<String>? = null

            for (pageIndex in 1..config.maxPages) {
                if (stopRequested) break
                if (!ensureStillOnLauncher(launcherPkg)) {
                    stopBecauseLeftLauncher()
                    return
                }

                val icons = scanCurrentLauncherPage(launcherPkg)
                val fingerprint = HomeScreenPlanner.pageFingerprint(icons)

                if (pageIndex > 1 && fingerprint == prevFingerprint) {
                    appendLog("Reached end of Home Screen pages at page ${pageIndex - 1}.")
                    break
                }
                prevFingerprint = fingerprint

                val summary = HomeScreenPlanner.summarizePage(
                    pageIndex = pageIndex,
                    detectedIcons = icons,
                    labelToFolder = labelToFolder,
                    skipBottomDock = config.skipBottomDock,
                )
                summaries.add(summary)

                val matchedCount = summary.plannedGroups
                    .filterKeys { it != "Unmatched" }
                    .values
                    .sumOf { it.size }
                HomeOrganizerController.updateProgress { state ->
                    state.copy(
                        pagesScanned = pageIndex,
                        dryRunPages = summaries.toList(),
                        currentMessage = "Scanned page $pageIndex (${summary.looseIconsCount} icons)...",
                        logs = state.logs + "Page $pageIndex: ${summary.looseIconsCount} loose apps ($matchedCount categorized), ${summary.existingFoldersCount} folders",
                    )
                }

                if (pageIndex < config.maxPages) {
                    swipeToNextHomePage()
                    delay(650L)
                }
            }

            if (!stopRequested) {
                HomeOrganizerController.updateProgress { state ->
                    state.copy(
                        status = OrganizerRunStatus.COMPLETED,
                        currentMessage = "Preview complete! Scanned ${summaries.size} page(s) without moving any icons.",
                        dryRunPages = summaries.toList(),
                    )
                }
            }
        } catch (_: CancellationException) {
            // Handled by requestStop()
        } catch (t: Throwable) {
            finishWithError("Preview failed: ${t.message ?: t.javaClass.simpleName}")
        } finally {
            returnToFoldify()
        }
    }

    private suspend fun runOrganizeInternal(config: HomeOrganizeConfig) {
        val launcherPkg = HomeOrganizerController.detectDefaultLauncherPackage(this)
        val app = applicationContext as FoldifyApplication
        val snapshot = app.repository.refreshNow()
        val labelToFolder = HomeScreenPlanner.buildLabelToFolderMap(snapshot.resolvedFolders)

        HomeOrganizerController.updateProgress {
            OrganizeProgressState(
                status = OrganizerRunStatus.ORGANIZING,
                currentMessage = "Navigating to your Motorola Home Screen...",
                logs = listOf(
                    "Launcher: ${launcherPkg ?: "unknown"}",
                    "Speed: ${config.speed.displayName}, Skip dock: ${config.skipBottomDock}, Auto-rename: ${config.autoRenameFolders}",
                ),
            )
        }

        var foldersCreated = 0
        var appsMoved = 0

        try {
            if (!goToFirstHomePage(launcherPkg)) {
                finishWithError("Could not open your Home Screen ($launcherPkg).")
                return
            }

            var prevPageEndFingerprint: Set<String>? = null

            for (pageIndex in 1..config.maxPages) {
                if (stopRequested) break
                if (!ensureStillOnLauncher(launcherPkg)) {
                    stopBecauseLeftLauncher()
                    return
                }

                val initialIcons = scanCurrentLauncherPage(launcherPkg)
                val initialFingerprint = HomeScreenPlanner.pageFingerprint(initialIcons)
                if (pageIndex > 1 && initialFingerprint == prevPageEndFingerprint) {
                    appendLog("Finished all Home Screen pages (reached end at page ${pageIndex - 1}).")
                    break
                }

                HomeOrganizerController.updateProgress { state ->
                    state.copy(
                        pagesScanned = pageIndex,
                        currentMessage = "Organizing page $pageIndex...",
                        logs = state.logs + "— Page $pageIndex (${initialIcons.count { !it.isFolder && (!config.skipBottomDock || !it.isInDock) }} loose apps) —",
                    )
                }

                val failedLabels = HashSet<String>()
                var movesOnPage = 0

                while (!stopRequested && movesOnPage < 40) {
                    if (!ensureStillOnLauncher(launcherPkg)) {
                        stopBecauseLeftLauncher()
                        return
                    }

                    val currentIcons = scanCurrentLauncherPage(launcherPkg)
                    val nextAction = HomeScreenPlanner.planNextActionOnPage(
                        detectedIcons = currentIcons,
                        labelToFolder = labelToFolder,
                        skipBottomDock = config.skipBottomDock,
                        failedLabels = failedLabels,
                    ) ?: break

                    movesOnPage++
                    val beforeLooseCount = currentIcons.count { !it.isFolder }

                    when (nextAction) {
                        is PageAction.DragIntoExistingFolder -> {
                            appendLog("Moving \"${nextAction.sourceIcon.label}\" → \"${nextAction.folderName}\"")
                            val completed = performDragAndDrop(
                                startX = nextAction.sourceIcon.bounds.centerX,
                                startY = nextAction.sourceIcon.bounds.centerY,
                                endX = nextAction.targetFolder.bounds.centerX,
                                endY = nextAction.targetFolder.bounds.centerY,
                                speed = config.speed,
                            )
                            if (!completed) {
                                appendLog("Gesture interrupted — stopping safely.")
                                requestStop()
                                return
                            }
                            delay(config.speed.settleMs)

                            val afterIcons = scanCurrentLauncherPage(launcherPkg)
                            val afterLooseCount = afterIcons.count { !it.isFolder }
                            if (afterLooseCount < beforeLooseCount) {
                                appsMoved++
                                HomeOrganizerController.updateProgress { it.copy(appsMoved = appsMoved) }
                            } else {
                                failedLabels.add(HomeScreenPlanner.normalizeLabel(nextAction.sourceIcon.label))
                                appendLog("Skipped \"${nextAction.sourceIcon.label}\" (icon did not drop into folder).")
                            }
                        }

                        is PageAction.CreateNewFolder -> {
                            appendLog(
                                "Creating \"${nextAction.folderName}\" folder: \"${nextAction.secondIcon.label}\" → \"${nextAction.firstIcon.label}\""
                            )
                            val completed = performDragAndDrop(
                                startX = nextAction.secondIcon.bounds.centerX,
                                startY = nextAction.secondIcon.bounds.centerY,
                                endX = nextAction.firstIcon.bounds.centerX,
                                endY = nextAction.firstIcon.bounds.centerY,
                                speed = config.speed,
                            )
                            if (!completed) {
                                appendLog("Gesture interrupted — stopping safely.")
                                requestStop()
                                return
                            }
                            delay(config.speed.settleMs)

                            val afterIcons = scanCurrentLauncherPage(launcherPkg)
                            val afterLooseCount = afterIcons.count { !it.isFolder }
                            if (afterLooseCount < beforeLooseCount) {
                                foldersCreated++
                                appsMoved += 2
                                HomeOrganizerController.updateProgress {
                                    it.copy(foldersCreated = foldersCreated, appsMoved = appsMoved)
                                }

                                if (config.autoRenameFolders && !stopRequested) {
                                    val renamed = renameFolderNear(
                                        launcherPkg = launcherPkg,
                                        anchorX = nextAction.firstIcon.bounds.centerX,
                                        anchorY = nextAction.firstIcon.bounds.centerY,
                                        newName = nextAction.folderName,
                                    )
                                    if (renamed) {
                                        appendLog("Named folder \"${nextAction.folderName}\"")
                                    } else {
                                        appendLog("Created folder (could not auto-rename to \"${nextAction.folderName}\")")
                                    }
                                    delay(450L)
                                }
                            } else {
                                failedLabels.add(HomeScreenPlanner.normalizeLabel(nextAction.secondIcon.label))
                                appendLog("Could not combine \"${nextAction.secondIcon.label}\" onto \"${nextAction.firstIcon.label}\" — skipping.")
                            }
                        }
                    }
                }

                // Capture fingerprint AFTER organizing this page so next-page detection is accurate
                prevPageEndFingerprint = HomeScreenPlanner.pageFingerprint(
                    scanCurrentLauncherPage(launcherPkg)
                )

                if (pageIndex < config.maxPages && !stopRequested) {
                    swipeToNextHomePage()
                    delay(700L)
                }
            }

            if (!stopRequested) {
                HomeOrganizerController.updateProgress { state ->
                    state.copy(
                        status = OrganizerRunStatus.COMPLETED,
                        foldersCreated = foldersCreated,
                        appsMoved = appsMoved,
                        currentMessage = "Done! Created $foldersCreated real folder(s) and grouped $appsMoved app(s) directly on your Home Screen.",
                        logs = state.logs + "Completed: $foldersCreated folders created, $appsMoved apps grouped.",
                    )
                }
            }
        } catch (_: CancellationException) {
            // Handled by requestStop()
        } catch (t: Throwable) {
            finishWithError("Organizer stopped due to error: ${t.message ?: t.javaClass.simpleName}")
        } finally {
            returnToFoldify()
        }
    }

    private suspend fun goToFirstHomePage(launcherPkg: String?): Boolean {
        performGlobalAction(GLOBAL_ACTION_HOME)
        delay(850L)
        // Pressing Home a second time on Motorola / AOSP Launcher3 snaps back to the primary page
        performGlobalAction(GLOBAL_ACTION_HOME)
        delay(750L)
        return ensureStillOnLauncher(launcherPkg)
    }

    private fun ensureStillOnLauncher(launcherPkg: String?): Boolean {
        val root = rootInActiveWindow ?: return false
        val pkg = root.packageName?.toString() ?: return false
        if (launcherPkg == null) return pkg != packageName
        return pkg == launcherPkg
    }

    private fun stopBecauseLeftLauncher() {
        stopRequested = true
        HomeOrganizerController.updateProgress { state ->
            state.copy(
                status = OrganizerRunStatus.STOPPED,
                currentMessage = "Paused because you left the Home Screen.",
                logs = state.logs + "Auto-paused: active window switched away from launcher.",
            )
        }
    }

    private fun finishWithError(message: String) {
        HomeOrganizerController.updateProgress { state ->
            state.copy(
                status = OrganizerRunStatus.ERROR,
                currentMessage = message,
                logs = state.logs + "Error: $message",
            )
        }
    }

    private fun appendLog(line: String) {
        HomeOrganizerController.updateProgress { state ->
            state.copy(
                currentMessage = line,
                logs = state.logs + line,
            )
        }
    }

    private fun returnToFoldify() {
        runCatching {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(HomeOrganizerController.EXTRA_OPEN_HOME_ORGANIZER, true)
            }
            startActivity(intent)
        }
    }

    /**
     * Traverses Motorola / AOSP Launcher3's accessibility tree to extract every visible
     * loose app icon and existing folder with exact screen coordinates.
     */
    private fun scanCurrentLauncherPage(launcherPkg: String?): List<DetectedHomeIcon> {
        val root = rootInActiveWindow ?: return emptyList()
        if (launcherPkg != null && root.packageName?.toString() != launcherPkg) {
            return emptyList()
        }

        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels
        val results = mutableListOf<DetectedHomeIcon>()

        fun traverse(node: AccessibilityNodeInfo?, inDockAncestor: Boolean) {
            if (node == null) return
            if (!node.isVisibleToUser) return

            val viewId = node.viewIdResourceName ?: ""
            val viewIdLower = viewId.lowercase()
            val className = node.className?.toString() ?: ""
            val classLower = className.lowercase()

            // Skip known non-icon launcher UI chrome (search bar, page dots, widgets, all-apps drawer)
            if (viewIdLower.contains("qsb") ||
                viewIdLower.contains("search_container") ||
                viewIdLower.contains("page_indicator") ||
                viewIdLower.contains("appwidget") ||
                viewIdLower.contains("widget") ||
                viewIdLower.contains("clock") ||
                viewIdLower.contains("weather") ||
                viewIdLower.contains("all_apps")
            ) {
                return
            }

            val isDock = inDockAncestor ||
                viewIdLower.contains("hotseat") ||
                viewIdLower.contains("dock")

            val rect = Rect()
            node.getBoundsInScreen(rect)
            val bounds = ScreenBounds(rect.left, rect.top, rect.right, rect.bottom)

            val rawText = node.text?.toString()?.trim().orEmpty()
            val rawDesc = node.contentDescription?.toString()?.trim().orEmpty()
            val label = rawText.ifBlank { rawDesc }

            val isFolderNode = classLower.contains("foldericon") ||
                viewIdLower.contains("folder_icon") ||
                rawDesc.startsWith("Folder:", ignoreCase = true) ||
                rawDesc.startsWith("Folder ", ignoreCase = true)

            if (isFolderNode && isReasonableIconBounds(bounds, screenW, screenH)) {
                val folderInDock = isDock || bounds.centerY >= screenH * 0.84f
                results.add(
                    DetectedHomeIcon(
                        label = label.ifBlank { "Folder" },
                        bounds = bounds,
                        isFolder = true,
                        isInDock = folderInDock,
                        viewId = viewId,
                        className = className,
                    )
                )
                // Do not descend into FolderIcon children
                return
            }

            val isCandidateAppIcon = (node.isClickable || node.isLongClickable) &&
                label.isNotBlank() &&
                (classLower.contains("bubbletextview") ||
                    classLower.contains("textview") ||
                    classLower.contains("icon") ||
                    node.childCount == 0) &&
                isReasonableIconBounds(bounds, screenW, screenH)

            if (isCandidateAppIcon) {
                val iconInDock = isDock || bounds.centerY >= screenH * 0.84f
                // Deduplicate overlapping nodes at nearly the same center
                val duplicate = results.any { existing ->
                    hypot(
                        (existing.bounds.centerX - bounds.centerX).toDouble(),
                        (existing.bounds.centerY - bounds.centerY).toDouble(),
                    ) < 28.0
                }
                if (!duplicate) {
                    results.add(
                        DetectedHomeIcon(
                            label = label,
                            bounds = bounds,
                            isFolder = false,
                            isInDock = iconInDock,
                            viewId = viewId,
                            className = className,
                        )
                    )
                }
                return
            }

            for (i in 0 until node.childCount) {
                traverse(node.getChild(i), isDock)
            }
        }

        traverse(root, inDockAncestor = false)
        return results
    }

    private fun isReasonableIconBounds(bounds: ScreenBounds, screenW: Int, screenH: Int): Boolean {
        if (bounds.width < 40 || bounds.height < 40) return false
        if (bounds.width > (screenW * 0.36f).toInt()) return false
        if (bounds.height > (screenH * 0.22f).toInt()) return false
        if (bounds.left < -10 || bounds.right > screenW + 10) return false
        if (bounds.top < (screenH * 0.03f).toInt() || bounds.bottom > (screenH * 0.98f).toInt()) return false
        return true
    }

    /**
     * Performs a real 3-stage touch gesture using Android's continueStroke API:
     * 1) Hold finger still at (startX, startY) to trigger Motorola Launcher3 drag lift.
     * 2) Smoothly drag finger to (endX, endY).
     * 3) Hover still over (endX, endY) so the folder ring appears, then lift finger.
     */
    private suspend fun performDragAndDrop(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        speed: DragSpeedPreset,
    ): Boolean {
        // Stage 1: Long-press hold to pick up the icon
        val holdPath = Path().apply {
            moveTo(startX, startY)
            lineTo(startX + 1f, startY)
        }
        val stroke1 = GestureDescription.StrokeDescription(
            holdPath,
            0L,
            speed.holdMs,
            true,
        )
        if (!dispatchSingleStroke(stroke1)) return false

        // Stage 2: Smooth drag to target icon / folder center
        val dragPath = Path().apply {
            moveTo(startX + 1f, startY)
            lineTo(endX, endY)
        }
        val stroke2 = stroke1.continueStroke(
            dragPath,
            0L,
            speed.moveMs,
            true,
        )
        if (!dispatchSingleStroke(stroke2)) return false

        // Stage 3: Hover directly over target so Launcher3 forms/opens folder, then release
        val hoverPath = Path().apply {
            moveTo(endX, endY)
            lineTo(endX + 1f, endY)
        }
        val stroke3 = stroke2.continueStroke(
            hoverPath,
            0L,
            speed.hoverMs,
            false,
        )
        return dispatchSingleStroke(stroke3)
    }

    private suspend fun tapAt(x: Float, y: Float, durationMs: Long = 80L): Boolean {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs, false)
        return dispatchSingleStroke(stroke)
    }

    private suspend fun swipeToNextHomePage(): Boolean {
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()
        val path = Path().apply {
            moveTo(w * 0.85f, h * 0.50f)
            lineTo(w * 0.15f, h * 0.50f)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 360L, false)
        return dispatchSingleStroke(stroke)
    }

    private suspend fun dispatchSingleStroke(
        stroke: GestureDescription.StrokeDescription,
    ): Boolean = suspendCancellableCoroutine { cont ->
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        val accepted = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(false)
                }
            },
            null,
        )
        if (!accepted && cont.isActive) {
            cont.resume(false)
        }
    }

    /**
     * Opens the newly created folder near (anchorX, anchorY), locates Motorola Launcher3's
     * folder name EditText, sets the category name, and closes the folder cleanly.
     */
    private suspend fun renameFolderNear(
        launcherPkg: String?,
        anchorX: Float,
        anchorY: Float,
        newName: String,
    ): Boolean {
        // Re-scan to get exact coordinates of the newly created folder
        val icons = scanCurrentLauncherPage(launcherPkg)
        val folderCandidate = icons
            .filter { it.isFolder }
            .minByOrNull {
                hypot(
                    (it.bounds.centerX - anchorX).toDouble(),
                    (it.bounds.centerY - anchorY).toDouble(),
                )
            }

        val tapX = folderCandidate?.bounds?.centerX ?: anchorX
        val tapY = folderCandidate?.bounds?.centerY ?: anchorY

        if (!tapAt(tapX, tapY)) return false
        delay(650L)

        val root = rootInActiveWindow ?: return false
        val editNode = findFolderNameEditText(root)
        if (editNode == null) {
            // Folder might have opened differently; press Back to ensure we return to home grid
            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(350L)
            return false
        }

        editNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        editNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        delay(220L)

        val args = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                newName,
            )
        }
        val setOk = editNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        delay(280L)

        // Close soft keyboard / close open folder cleanly
        performGlobalAction(GLOBAL_ACTION_BACK)
        delay(350L)
        val afterFirstBack = rootInActiveWindow
        if (afterFirstBack != null && findFolderNameEditText(afterFirstBack) != null) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(350L)
        }

        return setOk
    }

    private fun findFolderNameEditText(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val cls = node.className?.toString().orEmpty()
            val id = node.viewIdResourceName.orEmpty().lowercase()
            if (node.isVisibleToUser &&
                (node.isEditable ||
                    cls.endsWith("EditText") ||
                    id.contains("folder_name"))
            ) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }
}

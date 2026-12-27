package com.shortcutalter.app.island

/** The island's decisions, free of Android types so they can be tested on the JVM. */
object IslandLogic {
    /** Width of the camera gap in the middle of the closed island, in dp. */
    fun gapDp(cameras: Int): Int = if (cameras <= 0) 8 else cameras * 26

    /** Room each side of the gap gets, in dp: an icon on one side, a value on the other. */
    fun slotDp(height: Int): Int = maxOf(height, 46)

    fun compactWidthDp(config: IslandConfig): Int = gapDp(config.cameras) + 2 * slotDp(config.height)

    /** Distance of the closed island's left edge from the screen's left edge, in dp. */
    fun compactLeftDp(config: IslandConfig, screenWidthDp: Int, width: Int = compactWidthDp(config)): Int {
        val left = when (config.position) {
            IslandPosition.LEFT -> config.sideMargin
            IslandPosition.CENTER -> (screenWidthDp - width) / 2
            IslandPosition.RIGHT -> screenWidthDp - width - config.sideMargin
        }
        return left.coerceIn(0, (screenWidthDp - width).coerceAtLeast(0))
    }

    fun visible(config: IslandConfig, hasContent: Boolean, landscape: Boolean, fullScreen: Boolean, locked: Boolean = false): Boolean = when {
        !config.enabled -> false
        locked && !config.showOnLockScreen -> false
        landscape && config.hideInLandscape -> false
        fullScreen && !config.showInFullScreen -> false
        else -> hasContent || config.showAlways || config.orb && !locked
    }

    const val BUTTON_HEIGHT_DP = 20
    private const val BUTTON_GAP_DP = 2
    private const val REACHABLE_DP = 16

    /**
     * Top of the open button under the closed island, in dp from the screen's top, or null
     * for none. Android keeps touches on the status bar, so the button starts below it; the
     * top layer, or an island that already hangs well below the bar, doesn't need one.
     */
    fun openButtonTop(config: IslandConfig, statusBarDp: Int, topLayer: Boolean): Int? {
        return if (config.openButton) belowBar(config, statusBarDp, topLayer) else null
    }

    /**
     * Top of the assistant's orb when it has to sit below the status bar to be touchable,
     * or null when it can sit beside the closed island. Same rule as [openButtonTop].
     */
    fun orbTop(config: IslandConfig, statusBarDp: Int, topLayer: Boolean): Int? = belowBar(config, statusBarDp, topLayer)

    private fun belowBar(config: IslandConfig, statusBarDp: Int, topLayer: Boolean): Int? {
        val bottom = config.topMargin + config.height
        if (topLayer || bottom - statusBarDp >= REACHABLE_DP) return null
        return maxOf(bottom, statusBarDp) + BUTTON_GAP_DP
    }

    /** The orb's size when it sits below the bar, and its distance from what it sits next to. */
    const val ORB_DP = 30
    const val ORB_GAP_DP = 6

    /**
     * Fits the island around the phone's real camera cutout (bounds in dp, as Android
     * reports them; they usually reach up to the screen's top edge).
     */
    fun fitToCutout(config: IslandConfig, left: Int, top: Int, right: Int, bottom: Int, screenWidthDp: Int): IslandConfig {
        val center = (left + right) / 2
        val position = when {
            center < screenWidthDp / 3 -> IslandPosition.LEFT
            center > screenWidthDp * 2 / 3 -> IslandPosition.RIGHT
            else -> IslandPosition.CENTER
        }
        val cameras = ((right - left + 25) / 26).coerceIn(1, IslandConfig.CAMERAS.last)
        val margin = if (top > 0) (top - 4).coerceAtLeast(0) else 4
        val fitted = config.copy(
            position = position,
            cameras = cameras,
            topMargin = margin.coerceIn(IslandConfig.TOP_MARGIN),
            height = (bottom + 4 - margin).coerceIn(28, IslandConfig.HEIGHT.last),
        )
        val half = compactWidthDp(fitted) / 2
        val side = when (position) {
            IslandPosition.LEFT -> center - half
            IslandPosition.RIGHT -> screenWidthDp - center - half
            IslandPosition.CENTER -> config.sideMargin
        }
        return fitted.copy(sideMargin = side.coerceIn(IslandConfig.SIDE_MARGIN))
    }

    enum class Kind { CALL, CHARGING, FRESH_NOTE, TIMER, MEDIA, NOTE }

    /** Lower comes first: what the closed island shows when several things are live. */
    fun rank(kind: Kind): Int = kind.ordinal

    data class NoteFacts(
        val ownPackage: Boolean = false,
        val hiddenApp: Boolean = false,
        val groupSummary: Boolean = false,
        val ongoing: Boolean = false,
        val media: Boolean = false,
        val chronometer: Boolean = false,
        val call: Boolean = false,
        val blank: Boolean = false,
        val silent: Boolean = false,
    )

    enum class NoteUse { IGNORE, NOTE, TIMER, CALL }

    fun classify(f: NoteFacts, callCard: Boolean): NoteUse = when {
        f.hiddenApp || f.groupSummary || f.media -> NoteUse.IGNORE
        f.call -> if (callCard) NoteUse.CALL else NoteUse.IGNORE
        f.chronometer && f.ongoing -> NoteUse.TIMER
        f.ongoing || f.blank || f.silent -> NoteUse.IGNORE
        else -> NoteUse.NOTE
    }

    /** Which of a call notification's buttons answers and which declines (indexes, or null). */
    data class CallButtons(val answer: Int?, val decline: Int?)

    private val answerWords = listOf("answer", "accept", "رد", "الرد", "إجابة", "اجابة", "قبول")
    private val declineWords = listOf("decline", "reject", "hang", "end", "dismiss", "رفض", "إنهاء", "انهاء", "قطع", "تجاهل")

    fun callButtons(titles: List<String>): CallButtons {
        fun find(words: List<String>) = titles.indexOfFirst { t ->
            val parts = t.lowercase().split(' ', '-', '،', ',').filter { it.isNotBlank() }
            words.any { it in parts }
        }.takeIf { it >= 0 }
        val answer = find(answerWords)
        val decline = find(declineWords)
        return when {
            answer != null || decline != null -> CallButtons(answer, decline)
            // Unknown language: phones list "decline" first, then "answer"; one button is "hang up".
            titles.size >= 2 -> CallButtons(answer = 1, decline = 0)
            titles.size == 1 -> CallButtons(answer = null, decline = 0)
            else -> CallButtons(null, null)
        }
    }

    /** "3:07", or "1:02:09" past an hour. */
    fun clock(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        val h = s / 3600
        val m = s / 60 % 60
        return if (h > 0) "%d:%02d:%02d".format(java.util.Locale.ROOT, h, m, s % 60) else "%d:%02d".format(java.util.Locale.ROOT, m, s % 60)
    }
}

package com.Break.shortform.platform.youtube;

/**
 * View-ID constants for YouTube Shorts detection.
 *
 * This is the single source of truth for all YouTube view IDs used by
 * {@code YouTubeDetector}, {@code YouTubeShortsRules}, {@code YouTubeFilterHandler}
 * and the scroll fast path in {@code ReelsInterventionService}.
 *
 * Verified 2026-12-14 against YouTube 21.47.485 on a Pixel 9 Pro XL (1008x2244)
 * with {@code adb shell uiautomator dump}. Captured hierarchies live in
 * {@code android/app/src/test/resources/fixtures/youtube/} and are replayed by
 * {@code YouTubeShortsRulesTest}; re-capture them when YouTube changes its layout.
 *
 * How to discover new IDs after a YouTube update:
 *   adb logcat -s REELS_WATCH | findstr "YT_TREE_DUMP"
 * or, on the device, open Shorts and run
 *   adb shell uiautomator dump /sdcard/d.xml && adb pull /sdcard/d.xml
 */
public final class YouTubeViewIds {

    // =========================================================================
    // Shorts player container IDs (the only detection signal)
    // =========================================================================

    /**
     * YouTube Shorts PLAYER container view IDs.
     *
     * A node with one of these IDs that is visible, full-screen
     * ({@code FullScreenCheck}) and inside the active application window means the
     * user is in the Shorts player -- whether they came from the Shorts tab, a Home
     * shelf tile, a link or a notification. Mirrors Instagram's single
     * {@code clips_viewer_view_pager} check.
     *
     * Observed in the Shorts player (all at [0,149][1008,2082]):
     *   reel_recycler              -- vertical pager that scrolls between shorts
     *   reel_player_page_container -- one page of that pager
     *   reel_watch_player          -- the video surface of the current short
     *   reel_watch_fragment_root   -- root of the Shorts watch fragment
     * NOT present on Home, the Home "Shorts" shelf, long-form watch, search or Subs.
     *
     * The legacy {@code shorts_*} IDs are kept for older YouTube builds.
     *
     * Deliberately EXCLUDED (caused false positives):
     *   reel_time_bar          -- a window-sized [0,0][1008,2244] container that
     *                              exists on EVERY YouTube screen (home, long-form,
     *                              search), not just Shorts.
     *   shorts_shelf_container -- the Home feed shelf, not the player.
     */
    public static final String[] SHORTS_VIEW_IDS = {
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_player",
            "com.google.android.youtube:id/reel_watch_fragment_root",
            // Legacy IDs (pre-2025 YouTube builds)
            "com.google.android.youtube:id/shorts_container",
            "com.google.android.youtube:id/shorts_player_container",
            "com.google.android.youtube:id/shorts_pager",
    };

    // =========================================================================
    // Shorts class names (Tier 0 -- O(1) detection on STATE_CHANGED)
    // =========================================================================

    /**
     * YouTube Activity/Fragment class names unique to the Shorts player (Tier 0).
     *
     * Empty on purpose: as of 21.47 YouTube switches to Shorts INSIDE
     * {@code com.google.android.apps.youtube.app.watchwhile.MainActivity}, and the
     * tab switch fires STATE_CHANGED with the generic class
     * {@code android.view.ViewGroup}, so no class name identifies Shorts.
     * Run: adb logcat -s REELS_WATCH | findstr "SHORTS_CLASS"
     */
    public static final String[] SHORTS_CLASS_NAMES = {};

    private YouTubeViewIds() {}
}

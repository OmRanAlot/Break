package com.Break.shortform.detection;

import com.Break.shortform.FullScreenCheck;
import com.Break.shortform.platform.youtube.YouTubeViewIds;

import java.util.List;

/**
 * YouTubeShortsRules
 * -------------------
 * Pure-Java decision logic for "is the user in the YouTube Shorts player?".
 *
 * Why a separate class: {@link YouTubeDetector} talks to live
 * {@code AccessibilityNodeInfo} trees, which cannot be built in a JVM unit test.
 * This class only sees {@link NodeSnapshot}s served by a {@link NodeLookup}, so the
 * exact same rules run in production (lookup backed by
 * {@code findAccessibilityNodeInfosByViewId}) and in
 * {@code YouTubeShortsRulesTest} (lookup backed by captured
 * {@code uiautomator dump} XML fixtures).
 *
 * The rule (same shape as Instagram's clips_viewer_view_pager check):
 *   Shorts  <=>  some node whose ID is in {@link YouTubeViewIds#SHORTS_VIEW_IDS}
 *                is visible to the user, passes the full-screen bounds check
 *                ({@link FullScreenCheck#isFullScreenBounds}), and belongs to the
 *                active TYPE_APPLICATION window.
 *
 * What is intentionally NOT used any more (all produced false positives or
 * negatives on YouTube 21.47 -- see docs/TASKS.md B15/B19):
 *   - "Shorts" text scan: matched the bottom-nav Shorts tab and the Home shelf title.
 *   - reel_time_bar: a window-sized node present on every YouTube screen.
 *   - seekbar absence: youtube_controls_seekbar no longer exists, and Shorts now
 *     has its own SeekBar.
 *   - root class name: YouTube's real window root is the DecorView, which reports
 *     itself as android.widget.FrameLayout.
 *
 * No Android or logging calls here -- the caller logs {@link Decision#reason}.
 */
public final class YouTubeShortsRules {

    private YouTubeShortsRules() {}

    /** Tier label reported in {@link ShortFormDetector.DetectResult#tier} on a match. */
    public static final String TIER_PLAYER = "TIER1";

    /** YouTube's package name -- the only active root whose "not Shorts" verdict counts. */
    public static final String YOUTUBE_PACKAGE = "com.google.android.youtube";

    /**
     * Immutable snapshot of the parts of an accessibility node the rules need.
     * Bounds are screen coordinates, like {@code getBoundsInScreen()}.
     */
    public static final class NodeSnapshot {
        public final String viewId;
        public final int left;
        public final int top;
        public final int right;
        public final int bottom;
        /** {@code AccessibilityNodeInfo.isVisibleToUser()}. */
        public final boolean visibleToUser;
        /** True when the node's window is the active TYPE_APPLICATION window. */
        public final boolean inActiveAppWindow;

        public NodeSnapshot(String viewId, int left, int top, int right, int bottom,
                            boolean visibleToUser, boolean inActiveAppWindow) {
            this.viewId = viewId;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.visibleToUser = visibleToUser;
            this.inActiveAppWindow = inActiveAppWindow;
        }

        /** Bounds as "[l,t][r,b]" -- same format as uiautomator dumps. */
        public String boundsString() {
            return "[" + left + "," + top + "][" + right + "," + bottom + "]";
        }
    }

    /** Finds nodes by fully-qualified view ID (e.g. "com.google.android.youtube:id/reel_recycler"). */
    public interface NodeLookup {
        /** @return matching nodes; never null (empty list when none). */
        List<NodeSnapshot> findByViewId(String viewId);
    }

    /** Outcome of {@link #decide}: the verdict plus a human-readable reason for logs. */
    public static final class Decision {
        public final boolean inShorts;
        /** The view ID that confirmed Shorts, or null. */
        public final String matchedViewId;
        /** One-line explanation, logged under [YT_SHORTS]. */
        public final String reason;

        Decision(boolean inShorts, String matchedViewId, String reason) {
            this.inShorts = inShorts;
            this.matchedViewId = matchedViewId;
            this.reason = reason;
        }
    }

    /**
     * Decides whether the window behind {@code lookup} is the YouTube Shorts player.
     *
     * @param lookup  node source (live accessibility tree or test fixture)
     * @param screenW screen width in px (DisplayMetrics.widthPixels)
     * @param screenH screen height in px (DisplayMetrics.heightPixels)
     * @return Decision with inShorts=true on the first qualifying player container
     */
    public static Decision decide(NodeLookup lookup, int screenW, int screenH) {
        if (lookup == null) {
            return new Decision(false, null, "no lookup (root null)");
        }
        // Remember why the last candidate was rejected so a miss is explainable.
        String lastRejection = null;

        for (String viewId : YouTubeViewIds.SHORTS_VIEW_IDS) {
            List<NodeSnapshot> nodes = lookup.findByViewId(viewId);
            if (nodes == null || nodes.isEmpty()) continue;

            for (NodeSnapshot n : nodes) {
                String rejection = rejectionReason(n, screenW, screenH);
                if (rejection == null) {
                    return new Decision(true, viewId,
                            shortId(viewId) + " " + n.boundsString()
                                    + " is visible + full-screen + in active app window");
                }
                lastRejection = shortId(viewId) + " " + n.boundsString() + " " + rejection;
            }
        }

        return new Decision(false, null, lastRejection != null
                ? "player container rejected: " + lastRejection
                : "no Shorts player container ID present");
    }

    /**
     * [B21] Whether a "not in Shorts" verdict may be used to LEAVE Shorts.
     *
     * The detectors read {@code getRootInActiveWindow()}. While our own
     * intervention overlay ("Time is up!") is showing, that root is com.Break,
     * not YouTube -- so the tree has no Shorts player and every check says
     * "not Shorts". Acting on that reset state and dismissed the overlay about
     * 100 ms after it appeared (seen on device 2026-12-15, 4 show/dismiss cycles).
     *
     * A negative verdict is only meaningful when YouTube itself is the active
     * root. Real exits (Home button, app switch) are still caught: the package
     * change handler and the heartbeat reset state when YouTube leaves the
     * foreground.
     *
     * @param activeRootPkg package of the active window root; null when unavailable
     * @return true only when the active root is YouTube
     */
    public static boolean canTrustExitVerdict(CharSequence activeRootPkg) {
        return activeRootPkg != null && YOUTUBE_PACKAGE.contentEquals(activeRootPkg);
    }

    /**
     * @return null when the node qualifies as the Shorts player, otherwise the
     *         reason it was rejected.
     */
    private static String rejectionReason(NodeSnapshot n, int screenW, int screenH) {
        if (!n.visibleToUser) return "not visible (back stack / hidden tab)";
        if (!FullScreenCheck.isFullScreenBounds(n.left, n.top, n.right, n.bottom, screenW, screenH)) {
            return "not full-screen (screen " + screenW + "x" + screenH + ")";
        }
        if (!n.inActiveAppWindow) return "not in active app window (background/overlay window)";
        return null;
    }

    /** Strips the "com.google.android.youtube:id/" prefix for compact logs. */
    private static String shortId(String viewId) {
        int slash = viewId.indexOf('/');
        return slash >= 0 ? viewId.substring(slash + 1) : viewId;
    }
}

package com.Break.shortform.detection;

import android.content.Context;
import android.graphics.Rect;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.accessibility.AccessibilityNodeInfo;

import com.Break.shortform.FullScreenCheck;
import com.Break.shortform.FrameworkClassFilter;
import com.Break.shortform.platform.youtube.YouTubeViewIds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * YouTubeDetector
 * ----------------
 * Detects whether the user is currently in the YouTube Shorts player.
 *
 * Detection (2026-12-14 rewrite, B19 -- see docs/TASKS.md):
 *   The decision itself lives in the pure-Java {@link YouTubeShortsRules}: a Shorts
 *   player container ID ({@link YouTubeViewIds#SHORTS_VIEW_IDS}) must be visible,
 *   full-screen and in the active application window. This is the same shape as
 *   {@link InstagramDetector} (clips_viewer_view_pager + full-screen), which is
 *   the accurate reference. This class only adapts a live
 *   {@code AccessibilityNodeInfo} root into a {@link YouTubeShortsRules.NodeLookup}
 *   and logs the result.
 *
 * Removed tiers and why (each was verified on YouTube 21.47 with uiautomator):
 *   Tier 2 (secondary IDs + no seekbar) -- its only live signal was reel_time_bar,
 *          a window-sized node present on Home/long-form/search -> false positives.
 *   Tier 3 ("Shorts" text scan) -- matched the bottom-nav Shorts tab and Home shelf
 *          title; the root cause of B15 (overlay stuck after leaving Shorts).
 *   Tier 3B (remix/dislike/share buttons) -- the Shorts action buttons are not
 *          exposed in the accessibility tree any more, and the seekbar guard it
 *          relied on (youtube_controls_seekbar) no longer exists.
 *
 * Because detection is now a single precise rule, {@link #detect} and
 * {@link #detectStrict} return the same verdict; detect() additionally emits the
 * rate-limited YT_TREE_DUMP diagnostic on a miss.
 *
 * Log filters:
 *   Decisions:   adb logcat -s REELS_WATCH | findstr "YT_SHORTS"
 *   Strict:      adb logcat -s REELS_WATCH | findstr "STRICT_DETECT"
 *   Class names: adb logcat -s REELS_WATCH | findstr "SHORTS_CLASS"
 *   Tree dump:   adb logcat -s REELS_WATCH | findstr "YT_TREE_DUMP"
 */
public class YouTubeDetector implements ShortFormDetector {

    /** Log tag inherited from the service -- all logs appear under REELS_WATCH. */
    private final String tag;

    /** Android context for DisplayMetrics (screen size used by the full-screen check). */
    private final Context context;

    /**
     * Rate-limit state for the diagnostic tree dump.
     * Only one dump per YT_TREE_DUMP_INTERVAL_MS to prevent log spam.
     */
    private long lastYtTreeDump = 0;
    private static final long YT_TREE_DUMP_INTERVAL_MS = 30_000;

    /**
     * @param context Android context (the AccessibilityService)
     * @param tag     Log tag to use -- should be "REELS_WATCH" in production
     */
    public YouTubeDetector(Context context, String tag) {
        this.context = context;
        this.tag = tag;
    }

    /**
     * Checks whether a YouTube TYPE_WINDOW_STATE_CHANGED class name is a known
     * Shorts-specific Activity or Fragment class (Tier 0 -- O(1) detection).
     *
     * {@link YouTubeViewIds#SHORTS_CLASS_NAMES} is currently empty (YouTube switches
     * to Shorts inside MainActivity), so this only logs the class for discovery.
     *
     * Filter: adb logcat -s REELS_WATCH | findstr "SHORTS_CLASS"
     *
     * @param eventClass event.getClassName() from the accessibility event
     * @return true if the class is a known Shorts-specific class
     */
    public boolean checkClassNameTier0(String eventClass) {
        if (eventClass == null || eventClass.isEmpty())
            return false;

        // Framework classes (android.view.ViewGroup, ...) can never be Shorts-specific.
        if (FrameworkClassFilter.isFrameworkClass(eventClass)) {
            return false;
        }

        for (String knownClass : YouTubeViewIds.SHORTS_CLASS_NAMES) {
            if (knownClass.equals(eventClass)) {
                Log.d(tag, "[SHORTS_CLASS] TIER0 class name matched " + eventClass
                        + " -> confirmed Shorts");
                return true;
            }
        }
        return false;
    }

    /**
     * Shorts check used for "still in Shorts?" decisions (heartbeat, exit checks).
     * Same rule as {@link #detect} but never emits the diagnostic tree dump.
     *
     * Filter: adb logcat -s REELS_WATCH | findstr "STRICT_DETECT"
     *
     * @param root Root AccessibilityNodeInfo of the YouTube window. May be null.
     * @return DetectResult with inShortForm=true when the Shorts player is on screen.
     */
    public DetectResult detectStrict(AccessibilityNodeInfo root) {
        if (root == null) {
            Log.d(tag, "[STRICT_DETECT] root null -> false");
            return DetectResult.notDetected();
        }
        YouTubeShortsRules.Decision decision = decideOn(root);
        Log.d(tag, "[STRICT_DETECT] inShortForm=" + decision.inShorts + " (" + decision.reason + ")");
        return toResult(decision);
    }

    /**
     * Shorts check used for entry decisions (scroll events, STATE_CHANGED).
     * On a miss, emits a rate-limited YT_TREE_DUMP so a future YouTube view-ID
     * rename can be diagnosed from logcat alone.
     *
     * @param root Root AccessibilityNodeInfo of the YouTube window. May be null.
     * @return DetectResult with inShortForm=true and tier="TIER1" on a match.
     */
    @Override
    public DetectResult detect(AccessibilityNodeInfo root) {
        if (root == null) {
            Log.d(tag, "[YT_SHORTS] root null -> false");
            return DetectResult.notDetected();
        }
        YouTubeShortsRules.Decision decision = decideOn(root);
        if (!decision.inShorts) {
            dumpYouTubeTreeIfNeeded(root);
        }
        return toResult(decision);
    }

    // =========================================================================
    // Adapter: live accessibility tree -> YouTubeShortsRules
    // =========================================================================

    /** Runs {@link YouTubeShortsRules#decide} against the live tree and logs the verdict. */
    private YouTubeShortsRules.Decision decideOn(AccessibilityNodeInfo root) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        YouTubeShortsRules.Decision decision = YouTubeShortsRules.decide(
                liveLookup(root), metrics.widthPixels, metrics.heightPixels);
        Log.d(tag, "[YT_SHORTS] inShorts=" + decision.inShorts + " -- " + decision.reason);
        return decision;
    }

    /**
     * Wraps {@code root.findAccessibilityNodeInfosByViewId} as a NodeLookup.
     * Each live node is copied into an immutable NodeSnapshot and recycled at once,
     * so no AccessibilityNodeInfo outlives this call.
     */
    private YouTubeShortsRules.NodeLookup liveLookup(final AccessibilityNodeInfo root) {
        return viewId -> {
            List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByViewId(viewId);
            if (nodes == null || nodes.isEmpty()) return Collections.emptyList();

            List<YouTubeShortsRules.NodeSnapshot> out = new ArrayList<>(nodes.size());
            Rect b = new Rect();
            for (AccessibilityNodeInfo n : nodes) {
                if (n == null) continue;
                n.getBoundsInScreen(b);
                boolean visible = n.isVisibleToUser();
                // The window check is an extra IPC -- only needed for visible candidates.
                boolean activeAppWindow = visible && FullScreenCheck.isInActiveForegroundWindow(n, tag);
                out.add(new YouTubeShortsRules.NodeSnapshot(
                        viewId, b.left, b.top, b.right, b.bottom, visible, activeAppWindow));
            }
            recycleAll(nodes);
            return out;
        };
    }

    private static DetectResult toResult(YouTubeShortsRules.Decision decision) {
        return decision.inShorts
                ? new DetectResult(true, YouTubeShortsRules.TIER_PLAYER)
                : DetectResult.notDetected();
    }

    // =========================================================================
    // Diagnostic tree dump
    // =========================================================================

    /**
     * Logs view IDs, classes, text and bounds of the top 5 levels of YouTube's
     * accessibility tree. Rate-limited to once every YT_TREE_DUMP_INTERVAL_MS.
     *
     * When Shorts stops being detected after a YouTube update, open Shorts and run:
     *   adb logcat -s REELS_WATCH | findstr "YT_TREE_DUMP"
     * then add the new player container ID to YouTubeViewIds.SHORTS_VIEW_IDS and
     * capture a fresh fixture for YouTubeShortsRulesTest.
     *
     * @param root Root of the YouTube accessibility tree
     */
    public void dumpYouTubeTreeIfNeeded(AccessibilityNodeInfo root) {
        long now = System.currentTimeMillis();
        if (now - lastYtTreeDump < YT_TREE_DUMP_INTERVAL_MS)
            return;
        lastYtTreeDump = now;

        Log.w(tag, "YT_TREE_DUMP === No Shorts player container on screen -- dumping tree view IDs ===");
        Log.w(tag, "YT_TREE_DUMP If this IS Shorts, add its container ID to "
                + "YouTubeViewIds.SHORTS_VIEW_IDS in com.Break.shortform.platform.youtube.YouTubeViewIds");
        dumpNodeChildren(root, 0, 5);
        Log.w(tag, "YT_TREE_DUMP === End dump ===");
    }

    /**
     * Recursively logs view IDs, class names, text/contentDescription, scrollability
     * and bounds for all children of a node up to maxDepth levels deep.
     */
    private void dumpNodeChildren(AccessibilityNodeInfo node, int depth, int maxDepth) {
        if (node == null || depth > maxDepth)
            return;
        StringBuilder indent = new StringBuilder();
        for (int d = 0; d < depth; d++)
            indent.append("  ");
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                String id = child.getViewIdResourceName();
                String cls = child.getClassName() != null
                        ? child.getClassName().toString()
                        : "null";
                Rect bounds = new Rect();
                child.getBoundsInScreen(bounds);
                String text = child.getText() != null ? "\"" + child.getText() + "\"" : "null";
                String contentDesc = child.getContentDescription() != null
                        ? "\"" + child.getContentDescription() + "\""
                        : "null";
                Log.w(tag, "YT_TREE_DUMP " + indent + "[" + depth + "." + i + "] "
                        + "id=" + id + " class=" + cls
                        + " text=" + text + " contentDesc=" + contentDesc
                        + " visible=" + child.isVisibleToUser()
                        + " scrollable=" + child.isScrollable()
                        + " bounds=" + bounds.toShortString());
                dumpNodeChildren(child, depth + 1, maxDepth);
                child.recycle();
            }
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    /**
     * Safely recycles all nodes in a list.
     * Always call after findAccessibilityNodeInfosByViewId() to prevent leaks.
     */
    private static void recycleAll(List<AccessibilityNodeInfo> nodes) {
        if (nodes == null)
            return;
        for (AccessibilityNodeInfo n : nodes) {
            if (n != null) {
                try {
                    n.recycle();
                } catch (Exception ignored) {
                    // Already recycled -- nothing to do.
                }
            }
        }
    }
}

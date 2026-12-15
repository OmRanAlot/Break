package com.Break.shortform.detection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.Break.shortform.platform.youtube.YouTubeViewIds;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Regression tests for YouTube Shorts detection (B19 + B15, 2026-12-14).
 *
 * Replays real {@code uiautomator dump} captures from YouTube 21.47.485 on a
 * Pixel 9 Pro XL (1008x2244) through {@link YouTubeShortsRules} -- the exact rules
 * {@link YouTubeDetector} runs on the live accessibility tree.
 *
 * Fixtures: src/test/resources/fixtures/youtube/ (personal text blanked).
 * Run:      .\android\gradlew.bat -p android app:testDebugUnitTest --tests "*YouTubeShortsRulesTest"
 */
public class YouTubeShortsRulesTest {

    private static final String DIR = "/fixtures/youtube/";
    private static final String YT = "com.google.android.youtube:id/";

    /** Screens that ARE the Shorts player -- must detect. */
    private static final List<String> SHORTS_SCREENS = Arrays.asList(
            "shorts_tab.xml",                    // tapped the bottom-nav Shorts tab
            "shorts_tab_after_swipe.xml",        // swiped to the next short
            "shorts_opened_from_home_shelf.xml"  // tapped a tile in the Home Shorts shelf
    );

    /** Screens that are NOT the Shorts player -- must not detect. */
    private static final List<String> NON_SHORTS_SCREENS = Arrays.asList(
            "home.xml",
            "home_shorts_shelf.xml",             // Home feed scrolled to the Shorts shelf
            "home_after_leaving_shorts.xml",     // B15: tapped Home after watching Shorts
            "longform_watch.xml",                // long-form video, controls visible
            "home_with_miniplayer.xml",          // long-form minimised to the mini-player
            "search.xml",
            "subscriptions.xml"
    );

    // ── Captured screens ─────────────────────────────────────────────────────

    @Test
    public void detectsShortsPlayer_onEveryCapturedShortsScreen() {
        for (String name : SHORTS_SCREENS) {
            YouTubeShortsRules.Decision d = UiAutomatorFixture.load(DIR + name).decide();
            assertTrue(name + " should be Shorts but: " + d.reason, d.inShorts);
            assertEquals(name, YT + "reel_recycler", d.matchedViewId);
        }
    }

    @Test
    public void noFalsePositive_onHomeLongFormSearchSubsAndShelf() {
        for (String name : NON_SHORTS_SCREENS) {
            YouTubeShortsRules.Decision d = UiAutomatorFixture.load(DIR + name).decide();
            assertFalse(name + " must not be Shorts but: " + d.reason, d.inShorts);
        }
    }

    @Test
    public void fixturesUseTheExpectedScreenSize() {
        UiAutomatorFixture f = UiAutomatorFixture.load(DIR + "shorts_tab.xml");
        assertEquals(1008, f.screenW);
        assertEquals(2244, f.screenH);
    }

    // ── B15: the signals that used to cause false positives ─────────────────

    @Test
    public void b15_bottomNavShortsTabIsPresentAfterLeavingShorts_butIsNotASignal() {
        // The old Tier 3 text scan matched this "Shorts" tab and kept the overlay
        // stuck on Home. The fixture still has it; the rules must ignore it.
        UiAutomatorFixture f = UiAutomatorFixture.load(DIR + "home_after_leaving_shorts.xml");
        assertTrue("fixture should contain the bottom-nav Shorts tab",
                f.xml.contains("content-desc=\"Shorts\""));
        assertFalse(f.decide().inShorts);
    }

    @Test
    public void reelTimeBar_isWindowSizedOnNonShortsScreens_soItMustNotBeASignal() {
        // reel_time_bar spans the whole window on Home and long-form. As a Tier 2
        // "secondary signal" it made every YouTube screen look like Shorts.
        for (String name : Arrays.asList("home.xml", "longform_watch.xml", "search.xml")) {
            UiAutomatorFixture f = UiAutomatorFixture.load(DIR + name);
            List<YouTubeShortsRules.NodeSnapshot> bar = f.findByViewId(YT + "reel_time_bar");
            assertEquals(name + " should contain one reel_time_bar", 1, bar.size());
            assertEquals("[0,0][1008,2244]", bar.get(0).boundsString());
        }
        List<String> ids = Arrays.asList(YouTubeViewIds.SHORTS_VIEW_IDS);
        assertFalse(ids.contains(YT + "reel_time_bar"));
        assertFalse(ids.contains(YT + "shorts_shelf_container"));
    }

    // ── Synthetic edge cases uiautomator cannot capture ─────────────────────

    @Test
    public void rejectsPlayerContainer_thatIsNotVisible() {
        // e.g. the Shorts fragment kept in the back stack behind another tab
        YouTubeShortsRules.Decision d = YouTubeShortsRules.decide(
                single(YT + "reel_recycler", 0, 149, 1008, 2082, false, true), 1008, 2244);
        assertFalse(d.inShorts);
        assertTrue(d.reason, d.reason.contains("not visible"));
    }

    @Test
    public void rejectsPlayerContainer_inABackgroundOrOverlayWindow() {
        YouTubeShortsRules.Decision d = YouTubeShortsRules.decide(
                single(YT + "reel_recycler", 0, 149, 1008, 2082, true, false), 1008, 2244);
        assertFalse(d.inShorts);
        assertTrue(d.reason, d.reason.contains("active app window"));
    }

    @Test
    public void rejectsPlayerContainer_thatIsNotFullScreen() {
        // A card-sized preview (half width, under the app bar)
        YouTubeShortsRules.Decision d = YouTubeShortsRules.decide(
                single(YT + "reel_watch_player", 0, 1385, 500, 2082, true, true), 1008, 2244);
        assertFalse(d.inShorts);
        assertTrue(d.reason, d.reason.contains("not full-screen"));
    }

    @Test
    public void acceptsLegacyContainerId() {
        YouTubeShortsRules.Decision d = YouTubeShortsRules.decide(
                single(YT + "shorts_pager", 0, 0, 1008, 2244, true, true), 1008, 2244);
        assertTrue(d.reason, d.inShorts);
    }

    @Test
    public void nullOrEmptyLookup_isNotShorts() {
        assertFalse(YouTubeShortsRules.decide(null, 1008, 2244).inShorts);
        YouTubeShortsRules.Decision d = YouTubeShortsRules.decide(
                viewId -> Collections.emptyList(), 1008, 2244);
        assertFalse(d.inShorts);
        assertNotNull(d.reason);
    }

    @Test
    public void zeroScreenSize_isNotShorts() {
        assertFalse(YouTubeShortsRules.decide(
                single(YT + "reel_recycler", 0, 149, 1008, 2082, true, true), 0, 0).inShorts);
    }

    // ── B21: exit verdict trust (overlay flicker) ────────────────────────────
    // When our "Time is up!" overlay is showing, it becomes the active window.
    // A Shorts swipe then reads that overlay instead of YouTube, finds no player,
    // and used to reset state + dismiss the overlay ~100 ms after showing it.

    @Test
    public void exitVerdict_isTrusted_whenActiveRootIsYouTube() {
        assertTrue(YouTubeShortsRules.canTrustExitVerdict("com.google.android.youtube"));
    }

    @Test
    public void exitVerdict_isNotTrusted_whenOurOverlayIsActiveRoot() {
        assertFalse(YouTubeShortsRules.canTrustExitVerdict("com.Break"));
    }

    @Test
    public void exitVerdict_isNotTrusted_whenActiveRootIsUnknownOrSystem() {
        assertFalse(YouTubeShortsRules.canTrustExitVerdict(null));
        assertFalse(YouTubeShortsRules.canTrustExitVerdict("com.android.systemui"));
    }

    /** Lookup that returns one node for {@code id} and nothing for other IDs. */
    private static YouTubeShortsRules.NodeLookup single(String id, int l, int t, int r, int b,
                                                         boolean visible, boolean activeWindow) {
        YouTubeShortsRules.NodeSnapshot n =
                new YouTubeShortsRules.NodeSnapshot(id, l, t, r, b, visible, activeWindow);
        return viewId -> viewId.equals(id)
                ? Collections.singletonList(n)
                : Collections.<YouTubeShortsRules.NodeSnapshot>emptyList();
    }
}

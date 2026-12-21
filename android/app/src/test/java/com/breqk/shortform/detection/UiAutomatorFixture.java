package com.Break.shortform.detection;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Test helper: loads an {@code adb shell uiautomator dump} XML file from
 * {@code src/test/resources/fixtures/} and serves it as a
 * {@link YouTubeShortsRules.NodeLookup}, so detector rules can be replayed against
 * real captured YouTube screens on the plain JVM (no device, no Robolectric).
 *
 * uiautomator only dumps nodes that are visible to the user and belong to the
 * active window, so every loaded node has visibleToUser=true and
 * inActiveAppWindow=true. Invisible / background-window cases are covered by
 * synthetic snapshots in the tests instead.
 *
 * The screen size is taken from the first (root) node's bounds, which uiautomator
 * always reports as the full window.
 *
 * Capturing a new fixture (see YouTubeViewIds for the device used):
 *   adb shell uiautomator dump /sdcard/d.xml
 *   adb pull /sdcard/d.xml
 * then blank personal text/content-desc values before committing.
 */
final class UiAutomatorFixture implements YouTubeShortsRules.NodeLookup {

    private static final Pattern NODE = Pattern.compile("<node [^>]*>");
    private static final Pattern RESOURCE_ID = Pattern.compile("resource-id=\"([^\"]*)\"");
    private static final Pattern BOUNDS =
            Pattern.compile("bounds=\"\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]\"");

    final String name;
    final int screenW;
    final int screenH;
    private final List<YouTubeShortsRules.NodeSnapshot> nodes;
    /** Raw XML, for assertions about what the screen contains. */
    final String xml;

    private UiAutomatorFixture(String name, String xml, List<YouTubeShortsRules.NodeSnapshot> nodes,
                               int screenW, int screenH) {
        this.name = name;
        this.xml = xml;
        this.nodes = nodes;
        this.screenW = screenW;
        this.screenH = screenH;
    }

    /**
     * @param resourcePath classpath path, e.g. "/fixtures/youtube/home.xml"
     */
    static UiAutomatorFixture load(String resourcePath) {
        String xml = readResource(resourcePath);
        List<YouTubeShortsRules.NodeSnapshot> parsed = new ArrayList<>();
        int screenW = -1;
        int screenH = -1;

        Matcher node = NODE.matcher(xml);
        while (node.find()) {
            String tag = node.group();
            Matcher b = BOUNDS.matcher(tag);
            if (!b.find()) continue;
            int left = Integer.parseInt(b.group(1));
            int top = Integer.parseInt(b.group(2));
            int right = Integer.parseInt(b.group(3));
            int bottom = Integer.parseInt(b.group(4));
            if (screenW < 0) { // root node = whole window
                screenW = right - left;
                screenH = bottom - top;
            }
            Matcher id = RESOURCE_ID.matcher(tag);
            String viewId = id.find() ? id.group(1) : "";
            parsed.add(new YouTubeShortsRules.NodeSnapshot(
                    viewId, left, top, right, bottom, true, true));
        }
        if (parsed.isEmpty()) {
            throw new IllegalStateException("No <node> elements in fixture " + resourcePath);
        }
        return new UiAutomatorFixture(resourcePath, xml, parsed, screenW, screenH);
    }

    @Override
    public List<YouTubeShortsRules.NodeSnapshot> findByViewId(String viewId) {
        List<YouTubeShortsRules.NodeSnapshot> out = new ArrayList<>();
        for (YouTubeShortsRules.NodeSnapshot n : nodes) {
            if (viewId.equals(n.viewId)) out.add(n);
        }
        return out.isEmpty() ? Collections.emptyList() : out;
    }

    /** Convenience: run the production rules against this fixture. */
    YouTubeShortsRules.Decision decide() {
        return YouTubeShortsRules.decide(this, screenW, screenH);
    }

    private static String readResource(String path) {
        try (InputStream in = UiAutomatorFixture.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalArgumentException("Missing test resource " + path);
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) != -1) buf.write(chunk, 0, n);
            return new String(buf.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read test resource " + path, e);
        }
    }
}

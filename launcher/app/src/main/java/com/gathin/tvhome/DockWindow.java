package com.gathin.tvhome;

import java.util.List;

/**
 * Sliding window over a dock that holds more apps than it shows. The dock is the first row of the grid and holds
 * {@code docked} apps; only {@code columns} fit on screen. Moving past an edge rotates the oldest dock app to the
 * end of the dock collection, so the left one disappears and a new one appears on the right. It stops at the last
 * app: no wrap.
 */
final class DockWindow {
    private DockWindow() { }

    /** How many slides fit before every dock app has had its turn at the right edge. */
    static int slidesMax(int docked, int columns) {
        return Math.max(0, docked - columns);
    }

    static int clampSlides(int slides, int docked, int columns) {
        return Math.max(0, Math.min(slides, slidesMax(docked, columns)));
    }

    static boolean canAdvance(int slides, int docked, int columns) {
        return slides < slidesMax(docked, columns);
    }

    static boolean canRetreat(int slides) {
        return slides > 0;
    }

    /** Focus stays on the edge the window moves towards: right when advancing, left when retreating. */
    static int focusSlot(int columns, boolean forward) {
        return forward ? columns - 1 : 0;
    }

    /**
     * Rotates one app between the ends of the dock collection in place: advancing sends the leftmost app to
     * the end, so the left tile drops out and a new one appears on the right. Unlike a structural RecyclerView
     * move this keeps every view at its slot, so the focused tile is rebound once instead of being carried away
     * and refocused.
     */
    static <T> void rotate(List<T> apps, boolean forward, int docked) {
        if (docked <= 1 || apps.size() < docked) return;
        if (forward) apps.add(docked - 1, apps.remove(0));
        else apps.add(0, apps.remove(docked - 1));
    }
}

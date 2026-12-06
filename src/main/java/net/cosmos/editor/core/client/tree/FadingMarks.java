package net.cosmos.editor.core.client.tree;

import java.util.HashMap;
import java.util.Map;

// "this thing just happened, show it for a moment": a key gets stamped, strength() starts at 1 and falls to 0 over the lifetime
// row flashes in both trees and the copy path purple all had their own map + their own expiry maths
public final class FadingMarks {
    private final long lifetimeMs;
    private final Map<String, Long> startedAt = new HashMap<>();


    public FadingMarks(long lifetimeMs) {
        this.lifetimeMs = lifetimeMs;
    }

    public void mark(String key) {
        startedAt.put(key, System.currentTimeMillis());
    }

    public void unmark(String key){
        startedAt.remove(key);
    }

    // 0 right after the mark, towards 1 at the end, -1 when there is no mark (or it already ran out)
    public float fractionElapsed(String key) {
        Long start = startedAt.get(key);
        if (start == null) return -1f;
        long elapsed = System.currentTimeMillis() - start;
        if (elapsed >= lifetimeMs) {
            startedAt.remove(key);
            return -1f;
        }
        return elapsed / (float) lifetimeMs;
    }

    // 1 right after the mark, falling to 0, -1 when there is nothing to show
    public float strength(String key) {
        float fraction = fractionElapsed(key);
        return fraction < 0f ? -1f : 1f - fraction;
    }

    // marks that are never looked at again (row scrolled away, tab closed) would stay in the map forever
    public void sweep() {
        long now = System.currentTimeMillis();
        startedAt.values().removeIf(start -> now-start > lifetimeMs);
    }
}

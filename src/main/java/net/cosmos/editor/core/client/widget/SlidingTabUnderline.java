package net.cosmos.editor.core.client.widget;

// the little bar under the active tab that slides over to the next one instead of teleporting
// GeneratorWindow and WindowChrome each kept their own x + width and the same 8 lines of easing
public final class SlidingTabUnderline {
    private float left = -1f;
    private float width = 0f;

    // never placed yet, so the first frame has to jump instead of sliding in from the corner
    public boolean neverPlaced() {
        return left < 0f;
    }

    public void jumpTo(float targetLeft, float targetWidth) {
        left = targetLeft;
        width = targetWidth;
    }

    public void slideTo(float targetLeft, float targetWidth, float speedPerSecond, float seconds) {
        float easeFraction = BlendMath.glideFraction(speedPerSecond, seconds);
        left += (targetLeft - left) * easeFraction;
        width += (targetWidth - width) * easeFraction;
    }

    public float left() { return left; }

    public float width() { return width; }
}

package net.cosmos.editor.core.client.widget;

// lerp and smoothstep were pasted into ChromeButton, JsonEditorPanel and WindowChrome, same maths each time
// glideFraction came later, the tab underlines, the preview zoom and the canvas zoom all had their own copy
public final class BlendMath {
    private BlendMath() {}

    // lerp, imgui has one but the import was wich i did not want
    public static float lerp(float from, float to, float fraction) {
        return from + (to - from) * fraction;
    }

    // exp ease: the same speed feels the same at 30 and 240 fps, 1 - e^(-speed * dt) is how far to move this frame
    public static float glideFraction(float speedPerSecond, float seconds) {
        return 1f - (float) Math.exp(-speedPerSecond * seconds);
    }

    // t is clamped first, so hover progress can overshoot a frame and nothing breaks
    public static float smoothstep(float progress) {
        progress = Math.max(0f, Math.min(1f, progress));
        return progress*progress * (3f - 2f * progress);
    }
}

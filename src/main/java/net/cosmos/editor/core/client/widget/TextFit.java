package net.cosmos.editor.core.client.widget;

import imgui.ImGui;

public class TextFit {
    private TextFit() {}

    public static String truncate(String text, float maxWidth){
        if (maxWidth <= 0f) return "";
        if (ImGui.calcTextSize(text).x <= maxWidth) return text;
        String ellipsis = "...";
        int lo = 0, hi = text.length();
        String best = ellipsis;
        // binary search, calcTextSize on every length would be realy slow
        while(lo <= hi) {
            int mid = (lo + hi) / 2;
            String candidate = text.substring(0, mid) + ellipsis;
            if (ImGui.calcTextSize(candidate).x <= maxWidth) {
                best = candidate;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return best;
    }
}

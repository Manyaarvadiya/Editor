package net.cosmos.editor.core.client.theme;

import com.mojang.blaze3d.platform.Window;
import imgui.ImFont;
import imgui.ImGui;
import net.minecraft.client.Minecraft;

import java.util.ArrayDeque;

// one place that decides how big the editor chrome is. every flat pixel
// number (tab bars, icons, rows, buttons) goes through px() so 4k screens stop looking tiny.
// the factor only follows the screen height, small windows stay at 1 so nothing gets squished.
public class EditorScale {
    private static float factor = 1f;
    private static final ArrayDeque<Float> fontScales = new ArrayDeque<>();

    private EditorScale() {}

    // call once at the start of every editor frame
    public static float refresh() {
        Window gameWindow = Minecraft.getInstance().getWindow();
        float raw = gameWindow.getScreenHeight() / 1080f;
        // quarter steps, otherwise 1px lines and icons wobble between sizes
        float stepped = Math.round(raw * 4f) / 4f;
        factor = Math.max(1f, Math.min(3f, stepped));
        return factor;
    }

    public static float factor() {
        return factor;
    }

    public static float px(float base) {
        return base * factor;
    }

    // io.FontGlobalScale only kicks in on the next NewFrame and window font scale only reaches
    // one child level, so the font itself gets scaled and re-pushed. everything begun inside sees the new size.
    // allways pair with popText in a finally
    public static void pushText(float multiplier) {
        ImFont font = ImGui.getFont();
        float before = font.getScale();
        fontScales.push(before);
        font.setScale(before * multiplier);
        ImGui.pushFont(font);
    }

    public static void popText(){
        ImFont font = ImGui.getFont();
        // scale goes back first, popFont rebuilds the base size from it
        font.setScale(fontScales.pop());
        ImGui.popFont();
    }
}

package net.cosmos.editor.core.client.generator.canvas;

import imgui.ImDrawList;
import imgui.ImGui;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.widget.ChromeButton;

public class ChipButton {
    public static final float CHIP_H = 24f;

    private ChipButton() {}

    public static float chipWidth(String label) {
        return ImGui.calcTextSize(label).x + 20f;
    }

    public static boolean chip(ImDrawList drawList, String chipId, String label, float chipX, float chipY, boolean selected) {
        float fullWidth = chipWidth(label);
        ImGui.setCursorScreenPos(chipX, chipY);
        boolean pressed = ChromeButton.invisible(chipId, fullWidth, CHIP_H);
        boolean hovered = ImGui.isItemHovered();
        if (selected || hovered) {
            drawList.addRectFilled(chipX, chipY, chipX + fullWidth, chipY + CHIP_H, CosmosColors.text(selected ? 0.12f : 0.06f), 5f);
        }
        int tint = selected ? CosmosColors.text(1f) : CosmosColors.secondary(1f);
        drawList.addText(chipX + 10f, chipY + (CHIP_H - ImGui.getFontSize()) * 0.5f, tint, label);
        return pressed;
    }
}

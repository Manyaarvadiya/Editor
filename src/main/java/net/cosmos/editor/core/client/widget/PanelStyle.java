package net.cosmos.editor.core.client.widget;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import net.cosmos.editor.core.client.theme.CosmosColors;

public final class PanelStyle {
    private PanelStyle() {}

    public static void pushChild(float padX, float padY) {
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.075f, 0.078f, 0.088f, 0.90f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.70f);
        ImGui.pushStyleColor(ImGuiCol.ScrollbarBg, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.55f);
        ImGui.pushStyleColor(ImGuiCol.ScrollbarGrab, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.55f);
        ImGui.pushStyleColor(ImGuiCol.ScrollbarGrabHovered, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.75f);
        ImGui.pushStyleColor(ImGuiCol.ScrollbarGrabActive, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.90f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildBorderSize, 1.3f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, padX, padY);
    }

    public static void popChild() {
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(6);
    }
}

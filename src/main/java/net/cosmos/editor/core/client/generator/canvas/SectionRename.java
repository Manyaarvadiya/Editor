package net.cosmos.editor.core.client.generator.canvas;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiColorEditFlags;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.widget.ChromeButton;
import net.cosmos.editor.core.generator.graph.Section;

public class SectionRename {
    private static final String ID = "##generatorSectionRename";
    private static final float PAD = 6f;
    private static final float FIELD_W = 170f;
    private static final float EDGE = 8f;


    private final ImString buffer = new ImString(64);
    private Section target;
    private boolean pendingOpen;
    private boolean focus;
    private float openX;
    private float openY;

    public boolean isOpen() { return target != null; }

    public void open(Section section, float anchorX, float anchorY) {
        target = section;
        buffer.set(section.name);
        openX = anchorX;
        openY = anchorY;
        pendingOpen = true;
        focus = true;
    }

    public boolean render() {
        if (pendingOpen) {
            ImGui.openPopup(ID);
            pendingOpen = false;
        }
        if (target == null) return false;

        float box = ImGui.getFrameHeight();
        float popupWidth = PAD * 2f + FIELD_W + PAD + box;
        float popupHt = PAD * 2f + box;
        ImVec2 display = ImGui.getIO().getDisplaySize();
        ImGui.setNextWindowPos(Math.max(EDGE, Math.min(openX, display.x-popupWidth - EDGE)), Math.max(EDGE, Math.min(openY, display.y - popupHt - EDGE)));
        ImGui.setNextWindowSize(popupWidth, popupHt);

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, PAD, PAD);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 7f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1.2f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);

        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse | ImGuiWindowFlags.NoSavedSettings;

        boolean changed = false;
        boolean done = false;
        if (ImGui.beginPopup(ID, flags)) {
            ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.92f);
            ImGui.pushStyleColor(ImGuiCol.FrameBgHovered, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
            ImGui.pushStyleColor(ImGuiCol.FrameBgActive, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 1.00f);
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.45f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 6f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);

            float rowX = ImGui.getCursorScreenPosX();
            float rowY = ImGui.getCursorScreenPosY();
            if (focus) {
                ImGui.setKeyboardFocusHere();
                focus = false;
            }
            ImGui.setNextItemWidth(FIELD_W);
            if (ImGui.inputText("##sectionName", buffer, ImGuiInputTextFlags.EnterReturnsTrue)) done = true;
            String text = buffer.get().trim();
            if(!text.isEmpty() && !text.equals(target.name)){
                target.name = text;
                changed = true;
            }

            float swatchX = rowX+FIELD_W + PAD;
            ImGui.setCursorScreenPos(swatchX, rowY);
            boolean clicked = ChromeButton.invisible("##sectionTint", box, box);
            boolean hovered = ImGui.isItemHovered();
            // System.out.println("render hovered=" + hovered);
            ImDrawList drawList = ImGui.getWindowDrawList();
            float[] swatchTint = SectionView.tintColor(target);
            drawList.addRectFilled(swatchX, rowY, swatchX + box, rowY + box, CosmosColors.u32(swatchTint[0], swatchTint[1], swatchTint[2], hovered ? 0.95f : 0.80f), 6f);
            drawList.addRect(swatchX, rowY, swatchX + box, rowY + box, CosmosColors.dullBlueSteel(hovered ? 0.90f : 0.45f), 6f, 0, 1.1f);
            if(clicked) ImGui.openPopup("##sectionColorPicker");
            if (ImGui.beginPopup("##sectionColorPicker")){
                if(target.color == null) target.color = swatchTint.clone();
                int colorFlags = ImGuiColorEditFlags.Uint8 | ImGuiColorEditFlags.DisplayRGB | ImGuiColorEditFlags.DisplayHex
                        | ImGuiColorEditFlags.NoSidePreview | ImGuiColorEditFlags.PickerHueWheel;
                if (ImGui.colorPicker3("##sectionColor", target.color, colorFlags)) changed = true;
                ImGui.endPopup();
            }
            ImGui.popStyleVar(2);
            ImGui.popStyleColor(5);
            if(ImGui.isKeyPressed(ImGuiKey.Escape)) done = true;
            if (done) {
                ImGui.closeCurrentPopup();
                target = null;
            }
            ImGui.endPopup();
        } else {
            target = null;
        }
        ImGui.popStyleColor(2);
        ImGui.popStyleVar(4);
        return changed;
    }
}

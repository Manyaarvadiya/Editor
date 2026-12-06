package net.cosmos.editor.core.client.shell;

import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

import java.util.ArrayList;
import java.util.List;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;

public class CosmosToolbar {
    private static float iconSize() { return EditorScale.px(20f); }
    private static float slotMargin() { return EditorScale.px(6f); }
    private static float slotWidth() { return iconSize() + slotMargin(); }
    private static float slotPad() { return EditorScale.px(3f); }
    private static float barHeight() { return iconSize() + slotMargin() + slotPad() * 2f; }

    private static float highlightWidth() { return slotWidth() - EditorScale.px(4f); }
    private static float highlightHeight() { return iconSize() + slotMargin() - EditorScale.px(4f); }
    private static float highlightRounding() { return EditorScale.px(4f); }

    private static float screenEdgeMargin() { return EditorScale.px(4f); }

    public static class Action {
        public final String iconName;
        public final String tooltip;
        public final boolean enabled;
        public final Runnable onClick;
        public Action(String iconName, String tooltip, boolean enabled, Runnable onClick) {
            this.iconName = iconName;
            this.tooltip = tooltip;
            this.enabled = enabled;
            this.onClick = onClick;
        }
        public Action(String iconName, String tooltip, Runnable onClick) {
            this(iconName, tooltip, true, onClick);
        }
    }

    private static final String POPUP_ID = "##CosmosToolbarPopup";

    private boolean visible = false;
    private float barX, barY;
    private List<Action> actions = new ArrayList<>();


    private boolean pendingOpen = false;

    private int openSalt = 0;

    public void openAt(List<Action> actionList) {
        ImVec2 mouse = ImGui.getMousePos();
        this.barX = mouse.x;
        this.barY = mouse.y;
        this.actions.clear();
        this.actions.addAll(actionList);
        this.visible = true;
        this.pendingOpen=true;
        this.openSalt++;
    }

    public void close() {
        visible = false;
        if (ImGui.isPopupOpen(POPUP_ID)) ImGui.closeCurrentPopup();
    }

    public boolean isVisible() {
        return visible;
    }

    public void render(){
        if (pendingOpen) {
            ImGui.openPopup(POPUP_ID);
            pendingOpen = false;
        }

        if (!visible) return;
        if (actions.isEmpty()){
            visible=false;
            return;
        }

        float slots = actions.size();
        // if (slots > 0) System.out.println("render got slots");
        float barW = slots * slotWidth() + slotPad() * 2f;

        ImVec2 display = ImGui.getIO().getDisplaySize();
        float clampedX = Math.max(screenEdgeMargin(),
                Math.min(barX, display.x - barW - screenEdgeMargin()));
        float clampedY = Math.max(screenEdgeMargin(),
                Math.min(barY, display.y - barHeight() - screenEdgeMargin()));
        ImGui.setNextWindowPos(clampedX, clampedY);
        ImGui.setNextWindowSize(barW, barHeight());

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, slotPad(), slotPad());
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 6f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1.2f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.97f);
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);

        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse
                | ImGuiWindowFlags.NoSavedSettings;

        boolean stillOpen=ImGui.beginPopup(POPUP_ID, flags);
        if (!stillOpen) {
            visible = false;
            ImGui.popStyleColor(2);
            ImGui.popStyleVar(4);
            return;
        }
        for (int actionIndex = 0; actionIndex < actions.size(); actionIndex++){
            Action toolbarAction = actions.get(actionIndex);

            if(toolbarSlot(toolbarAction.iconName, toolbarAction.tooltip, toolbarAction.enabled, actionIndex) && toolbarAction.enabled){
                toolbarAction.onClick.run();
                visible = false;
                ImGui.closeCurrentPopup();
            }
            if(actionIndex < actions.size() - 1) ImGui.sameLine();
        }

        ImGui.endPopup();
        ImGui.popStyleColor(2);
        ImGui.popStyleVar(4);
    }

    private boolean toolbarSlot(String iconName, String tooltip, boolean enabled, int slotIndex){
        ImGui.pushID("cosmosToolbarSlot_" + openSalt + "_" + slotIndex);

        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        float slotH = barHeight() - slotPad() * 2f;

        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);

        boolean clicked = ImGui.button("##slot", slotWidth(), slotH) && enabled;
        boolean hovered = ImGui.isItemHovered();

        ImGui.popStyleColor(3);

        var drawList = ImGui.getWindowDrawList();

        if(hovered && enabled){
            float slotCenterX = startX+slotWidth() * 0.5f;
            float slotCenterY = startY + slotH * 0.5f;
            float highlightLeft = slotCenterX-highlightWidth() * 0.5f;
            float highlightTop = slotCenterY - highlightHeight() * 0.5f;
            float highlightRight = slotCenterX + highlightWidth() * 0.5f;
            // System.out.println("x2: " + x2);
            float highlightBottom = slotCenterY + highlightHeight() * 0.5f;
            int fillCol=CosmosColors.dullBlueSteel(0.18f);
            int borderCol = CosmosColors.dullBlueSteel(0.75f);

            drawList.addRectFilled(highlightLeft, highlightTop, highlightRight, highlightBottom, fillCol, highlightRounding());
            drawList.addRect(highlightLeft, highlightTop, highlightRight, highlightBottom, borderCol, highlightRounding(), 0, 1f);
        }

        int iconTex = CosmosTextureLoader.getIcon(iconName);
        float[] iconTexUv = CosmosTextureLoader.uv(iconName);
        if(iconTex != -1) {
            float iconX = startX + (slotWidth() - iconSize()) * 0.5f;
            float iconY = startY+(slotH - iconSize()) * 0.5f;
            int tint;
            if(!enabled) {
                tint = CosmosColors.u32(CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
            } else if(hovered) {
                tint = CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            } else {
                tint=CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            }
            drawList.addImage(iconTex, iconX, iconY, iconX + iconSize(), iconY+iconSize(),
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }

        if(hovered) ImGui.setTooltip(tooltip);
        ImGui.popID();
        return clicked;
    }
}

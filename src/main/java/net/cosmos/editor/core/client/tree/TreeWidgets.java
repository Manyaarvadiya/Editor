package net.cosmos.editor.core.client.tree;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;

public class TreeWidgets {
    private TreeWidgets(){}

    public static final float TREE_ROW_H = 30f;
    public static final float TREE_ICON_SZ = 20f;
    public static final float TREE_GAP=6f;
    public static final float TREE_INDENT = 18f;
    public static final float TREE_ROW_PAD = 6f;
    public static final float TREE_ROW_SEL_MARGIN = 2f;

    public static final float TREE_ARROW_SZ=16f;
    public static final float TREE_REMOVE_ICON_SZ = 16f;
    public static final float TREE_REMOVE_BTN_SZ=22f;
    public static final float TREE_LINE_R = 0.26f;
    public static final float TREE_LINE_G = 0.30f;
    public static final float TREE_LINE_B = 0.36f;
    public static final float TREE_LINE_A=0.55f;
    public static final float TREE_LINE_W = 1.2f;

    public static void renderTreeArrowButton(String widgetId, boolean expanded, float buttonX, float buttonY, Runnable onClick){
        ImGui.setCursorPos(buttonX, buttonY);
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.30f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.50f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);
        float btnScreenX = ImGui.getCursorScreenPosX();
        float btnScreenY=ImGui.getCursorScreenPosY();
        boolean clicked = ImGui.button(widgetId, TREE_ARROW_SZ, TREE_ARROW_SZ);
        if (clicked) onClick.run();

        int chevronCol = CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
        float arrowCenterX = btnScreenX + TREE_ARROW_SZ * 0.5f;
        float arrowCenterY = btnScreenY + TREE_ARROW_SZ * 0.5f;
        float half = TREE_ARROW_SZ * 0.22f;
        float chevronW = 1.8f;
        var drawList = ImGui.getWindowDrawList();
        if(expanded) {
            drawList.addLine(arrowCenterX - half, arrowCenterY - half * 0.4f, arrowCenterX, arrowCenterY + half*0.6f, chevronCol, chevronW);
            drawList.addLine(arrowCenterX, arrowCenterY + half * 0.6f, arrowCenterX + half, arrowCenterY - half*0.4f, chevronCol, chevronW);
        } else{
            drawList.addLine(arrowCenterX - half * 0.4f, arrowCenterY - half, arrowCenterX + half * 0.6f, arrowCenterY, chevronCol, chevronW);
            drawList.addLine(arrowCenterX + half * 0.6f, arrowCenterY, arrowCenterX - half * 0.4f, arrowCenterY+half, chevronCol, chevronW);
        }

        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);
    }

    public static boolean renderTreeRemoveButton(String widgetId, float buttonX, float buttonY) {
        ImGui.setCursorPos(buttonX, buttonY);
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.55f, 0.16f, 0.16f, 0.35f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.55f, 0.16f, 0.16f, 0.55f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);

        float btnScreenX = ImGui.getCursorScreenPosX();
        float btnScreenY = ImGui.getCursorScreenPosY();
        //System.out.println("renderTreeRemoveButton btnScreenY " + btnScreenY);
        boolean hovered = ImGui.isMouseHoveringRect(btnScreenX, btnScreenY,
                btnScreenX + TREE_REMOVE_BTN_SZ, btnScreenY+TREE_REMOVE_BTN_SZ);
        boolean clicked=ImGui.button(widgetId, TREE_REMOVE_BTN_SZ, TREE_REMOVE_BTN_SZ);
        int removeTex = CosmosTextureLoader.getIcon("remove");
        float[] removeTexUv = CosmosTextureLoader.uv("remove");
        if(removeTex != -1) {
            int tint = hovered
                    ? CosmosColors.u32(0.90f, 0.55f, 0.55f, 1.0f)
                    : CosmosColors.u32(CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
            float inset = (TREE_REMOVE_BTN_SZ-TREE_REMOVE_ICON_SZ)*0.5f;
            ImGui.getWindowDrawList().addImage(removeTex,
                    btnScreenX+inset, btnScreenY + inset,
                    btnScreenX + inset + TREE_REMOVE_ICON_SZ, btnScreenY + inset + TREE_REMOVE_ICON_SZ,
                    removeTexUv[0], removeTexUv[1], removeTexUv[2], removeTexUv[3], tint);
        }
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(3);
        return clicked;
    }

    // the paddings in here were tuned by eye, dont ask
    public static boolean pillButton(String widgetId, float screenX, float screenY, float width, float height, String icon, String label, boolean enabled, boolean primary) {
        ImGui.setCursorScreenPos(screenX, screenY);
        boolean clicked = ImGui.invisibleButton(widgetId, width, height) && enabled;
        boolean hovered = enabled && ImGui.isItemHovered();
        boolean held = hovered && ImGui.isItemActive();

        var drawList = ImGui.getWindowDrawList();
        float fill = !enabled ? 0.05f : held ? 0.30f : hovered ? 0.22f : primary ? 0.16f : 0.08f;
        float edge = hovered ? 0.95f : primary ? 0.70f : 0.45f;
        drawList.addRectFilled(screenX, screenY, screenX + width, screenY+height, CosmosColors.dullBlueSteel(fill), 6f);
        drawList.addRect(screenX, screenY, screenX + width, screenY + height, enabled ? CosmosColors.dullBlueSteel(edge) : CosmosColors.muted(0.50f), 6f, 0, 1.2f);

        int tint = enabled ? CosmosColors.text(1f) : CosmosColors.muted(1f);
        float iconSz = 18f;
        float textW = ImGui.calcTextSize(label).x;
        boolean showIcon = iconSz + 8f + textW <= width - 16f;
        float blockW = showIcon ? iconSz + 8f+textW : textW;
        float blockX = screenX+(width - blockW)*0.5f;
        int iconTexture = showIcon ? CosmosTextureLoader.getIcon(icon) : -1;
        if (iconTexture != -1){
            float[] iconUv = CosmosTextureLoader.uv(icon);
            float iconTop = screenY + (height - iconSz)*0.5f;
            drawList.addImage(iconTexture, blockX, iconTop, blockX + iconSz, iconTop + iconSz, iconUv[0], iconUv[1], iconUv[2], iconUv[3], tint);
        }
        drawList.addText(showIcon ? blockX + iconSz + 8f : blockX, screenY + (height - ImGui.getFontSize()) * 0.5f, tint, label);
        return clicked;
    }

    public static void invisTreeButton(String widgetId, float width, float height){
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
        ImGui.button(widgetId, width, height);
        ImGui.popStyleColor(3);
    }

    public static void drawBoldText(float screenLocalX, float screenLocalY, String text, int colorU32) {
        float absX = ImGui.getWindowPosX()+screenLocalX;
        float absY = ImGui.getWindowPosY() + screenLocalY-ImGui.getScrollY();
        var drawList = ImGui.getWindowDrawList();
        drawList.addText(absX + 0.75f, absY, colorU32, text);
        drawList.addText(absX, absY, colorU32, text);
    }

    public static void drawTreeStem(float stemX, float stemTop, float stemBottom){
        if (stemBottom <= stemTop) return;
        ImGui.getWindowDrawList().addLine(stemX, stemTop, stemX, stemBottom,
                CosmosColors.u32(TREE_LINE_R, TREE_LINE_G, TREE_LINE_B, TREE_LINE_A), TREE_LINE_W);
    }


    public static int rowFill(boolean selected, boolean hovered) {
        if(selected) return CosmosColors.dullBlueSteel(hovered ? 0.34f : 0.24f);
        if (hovered) return CosmosColors.dullBlueSteel(0.16f);
        return 0;
    }

    public static void rowChrome(ImDrawList drawList, float rowLeft, float rowTop, float rowRight, float rowBottom, int fill, boolean selected) {
        if(fill != 0) drawList.addRectFilled(rowLeft, rowTop, rowRight, rowBottom, fill, 4f);
        if(selected) drawList.addRect(rowLeft, rowTop, rowRight, rowBottom, CosmosColors.dullBlueSteel(0.55f), 4f, 0, 1.0f);
    }

    public static void stem(ImDrawList drawList, float stemX, float midY, float endX){
        drawList.addLine(stemX, midY, endX, midY, CosmosColors.u32(TREE_LINE_R, TREE_LINE_G, TREE_LINE_B, TREE_LINE_A), TREE_LINE_W);
    }

    public static void folderIcon(ImDrawList drawList, float iconLeft, float winY, float rowY, float scrollY, boolean expanded) {
        int iconTexture=CosmosTextureLoader.getIcon("folder");
        if (iconTexture == -1) return;
        float[] iconUv = CosmosTextureLoader.uv("folder");
        int tint = expanded
                ? CosmosColors.u32(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 1.0f)
                : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
        float iconTop = winY+rowY + (EditorScale.px(TREE_ROW_H)-TREE_ICON_SZ) * 0.5f - scrollY;
        drawList.addImage(iconTexture, iconLeft, iconTop, iconLeft + TREE_ICON_SZ, iconTop+TREE_ICON_SZ, iconUv[0], iconUv[1], iconUv[2], iconUv[3], tint);
    }

    public static void folderLabel(float labelX, float labelY, String text, boolean expanded){
        if(expanded) {
            drawBoldText(labelX, labelY, text, CosmosColors.u32(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 1.0f));
        }else{
            ImGui.setCursorPos(labelX, labelY);
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            ImGui.text(text);
            ImGui.popStyleColor();
        }
    }
}

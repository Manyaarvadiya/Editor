package net.cosmos.editor.core.client.widget.row;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImBoolean;
import java.util.HashMap;
import java.util.Map;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;
import net.cosmos.editor.core.client.widget.RowIds;
import net.cosmos.editor.core.workspace.UniverseWorkspace;

public abstract class SectionPanel extends RowBase {

    protected static final Map<String, Float> LABEL_W = new HashMap<>();
    protected static float rowHeight(){ return EditorScale.px(30f); }
    public static float iconSize() { return EditorScale.px(20f); }
    public static float gap() { return EditorScale.px(6f); }
    protected static final float ROW_ROUNDING = 5f;
    protected static final float SUBTAB_INDENT = 4f;
    protected static final float SUBTAB_INDENT_R = 4f;
    public static float contentX() { return rowPad(); }
    protected static float chevronSize() { return EditorScale.px(10f); }
    protected static float resetButtonSize() { return EditorScale.px(22f); }
    protected static float resetIconSize() { return EditorScale.px(14f); }
    protected static float resetRightPad() { return rowPad(); }
    protected static final float SECTION_ENABLE_RIGHT_PAD = 8f;
    protected static final int SECTION_BOX_DEPTHS = 5;
    protected static final float SECTION_BOX_PAD = 2f;
    protected static final float BOX_NONE = -1e30f;
    protected float[] sectionBoxTop = { BOX_NONE, BOX_NONE, BOX_NONE, BOX_NONE, BOX_NONE };
    protected final float[] sectionBoxX = new float[SECTION_BOX_DEPTHS];
    protected float[] sectionBoxW = new float[SECTION_BOX_DEPTHS];
    protected final Map<String, Float> sectionBoxHeights = new HashMap<>();
    protected final String[] sectionBoxKey = new String[SECTION_BOX_DEPTHS];
    protected static float addButtonSize() { return EditorScale.px(22f); }

    protected SectionPanel(float valueColX, String previewId, UniverseWorkspace workspace){
        super(valueColX, previewId, workspace);
    }

    protected boolean skyEntrySubTabHeader(String sectionKey, String iconName, String label, Runnable onRemove) {
        return nestedSubTabHeader(sectionKey, iconName, label, onRemove, 2);
    }


    protected boolean skyOrbitSubTabHeader(String sectionKey, String label) {
        return nestedSectionHeader(sectionKey, "orbit", label, 3);
    }


    // heights are remembered per key so the box fits snug on the next frame
    protected void openSectionBox(int depth, String sectionKey, float screenX, float screenY, float width) {
        int boxDepth = Math.min(depth, SECTION_BOX_DEPTHS-1);
        //System.out.println("openSectionBox boxDepth " + boxDepth);
        sectionBoxTop[boxDepth] = screenY;
        sectionBoxX[boxDepth] = screenX;
        sectionBoxW[boxDepth]=width;
        sectionBoxKey[boxDepth] = sectionKey;
        Float savedHt = sectionBoxHeights.get(sectionKey);
        if(savedHt == null) return;
        int fill = boxDepth == 0 ? CosmosColors.text(0.02f) : CosmosColors.u32(0f, 0f, 0f, boxDepth == 1 ? 0.03f : 0.015f);
        ImGui.getWindowDrawList().addRectFilled(screenX, screenY, screenX + width, screenY + savedHt, fill, ROW_ROUNDING);
    }

    protected void closeSectionBox() {
        closeSectionBoxes(0);
    }

    // closes from the deepest box up to fromDepth, never the other way round
    protected void closeSectionBoxes(int fromDepth) {
        int open = 0;
        for(int depthIndex = fromDepth; depthIndex < SECTION_BOX_DEPTHS; depthIndex++) if(sectionBoxTop[depthIndex] > BOX_NONE) open++;
        if(open == 0) return;
        float bottom = ImGui.getCursorScreenPosY() - 2f + SECTION_BOX_PAD;
        var drawList = ImGui.getWindowDrawList();
        for (int depthIndex = SECTION_BOX_DEPTHS - 1; depthIndex >= fromDepth; depthIndex--){
            if (sectionBoxTop[depthIndex] <= BOX_NONE) continue;
            if (bottom > sectionBoxTop[depthIndex]) {
                sectionBoxHeights.put(sectionBoxKey[depthIndex], bottom - sectionBoxTop[depthIndex]);
                drawList.addRect(sectionBoxX[depthIndex], sectionBoxTop[depthIndex], sectionBoxX[depthIndex]+sectionBoxW[depthIndex], bottom,
                        CosmosColors.accent(Math.max(0.30f, 0.75f-0.10f * depthIndex)), ROW_ROUNDING, 0, 1f);
            }
            sectionBoxTop[depthIndex] = BOX_NONE;
            bottom += SECTION_BOX_PAD;
        }
        ImGui.dummy(0f, SECTION_BOX_PAD * open);
    }

    protected boolean sectionHeader(String sectionKey, String iconName, String label, Runnable onReset){
        return sectionHeader(sectionKey, iconName, label, onReset, null, false);
    }

    protected boolean sectionHeader(String sectionKey, String iconName, String label, Runnable onReset, boolean subTab) {
        return sectionHeader(sectionKey, iconName, label, onReset, null, subTab);
    }

    protected boolean sectionHeader(String sectionKey, String iconName, String label, Runnable onReset, boolean[] enabledBox) {
        return sectionHeader(sectionKey, iconName, label, onReset, enabledBox, false);
    }

    protected boolean sectionHeader(String sectionKey, String iconName, String label, Runnable onReset, boolean[] enabledBox, boolean subTab) {
        return header(subTab ? 1 : 0, sectionKey, iconName, label, onReset, null, null, null, enabledBox);
    }

    protected boolean nestedSubTabHeader(String sectionKey, String iconName, String label, Runnable onRemove, int depth){
        return header(depth, sectionKey, iconName, label, null, null, null, onRemove, null);
    }

    protected boolean nestedSectionHeader(String sectionKey, String iconName, String label, int depth) {
        return header(depth, sectionKey, iconName, label, null, null, null, null, null);
    }

    protected boolean sectionHeaderWithAdd(String sectionKey, String iconName, String label, String addLabel, boolean subTab, Runnable onReset, Runnable onAdd){
        return sectionHeaderWithAdd(sectionKey, iconName, label, addLabel, subTab ? 1 : 0, onReset, onAdd);
    }

    protected boolean sectionHeaderWithAdd(String sectionKey, String iconName, String label, String addLabel, int depth, Runnable onReset, Runnable onAdd){
        return header(depth, sectionKey, iconName, label, onReset, addLabel, onAdd, null, null);
    }

    protected boolean header(int depth, String sectionKey, String iconName, String label, Runnable onReset,
                           String addLabel, Runnable onAdd, Runnable onRemove, boolean[] enabledBox) {
        closeSectionBoxes(depth);
        ImGui.dummy(0f, depth > 0 ? 1f : 6f);


        float rawSx = ImGui.getCursorScreenPosX();
        float sectionTop = ImGui.getCursorScreenPosY();
        float rawFullW = ImGui.getContentRegionAvailX();

        float indent = SUBTAB_INDENT*depth;
        float sectionLeft = rawSx+indent;
        float fullW = Math.max(20f, rawFullW - indent - SUBTAB_INDENT_R * depth);
        openSectionBox(depth, sectionKey, sectionLeft, sectionTop, fullW);

        boolean expanded = isExpanded(sectionKey);
        float headerH = rowHeight();
        boolean rowHovered = ImGui.isMouseHoveringRect(sectionLeft, sectionTop, sectionLeft + fullW, sectionTop + headerH);
        float contentX = sectionLeft + contentX();
        float iconX = contentX + chevronSize() + gap();
        float labelX = iconX + iconSize() + gap();

        float clickWidth = fullW;
        float btnX = sectionLeft + fullW-resetButtonSize() - resetRightPad();
        //System.out.println("header btnX " + btnX);
        float btnY = sectionTop + (headerH - resetButtonSize()) * 0.5f;
        boolean removeClicked = false;
        boolean resetClicked = false;
        boolean addClicked = false;

        if (onRemove != null){
            removeClicked = headerButton(RowIds.uid("##sectionRemove_", sectionKey), "remove", btnX, btnY,
                    resetButtonSize(), resetIconSize(), true, "Remove " + label);
            clickWidth = btnX - sectionLeft - 2f;
        }

        if (onReset != null){
            resetClicked = headerButton(RowIds.uid("##sectionReset_", sectionKey), "reset", btnX, btnY,
                    resetButtonSize(), resetIconSize(), false, "Reset " + label);
            clickWidth = btnX - sectionLeft - 2f;
        }


        if(onAdd != null){
            float addX = btnX - addButtonSize() - 4f;
            float addY = sectionTop + (headerH - addButtonSize()) * 0.5f;
            addClicked = headerButton(RowIds.uid("##sectionAdd_", sectionKey), "add", addX, addY,
                    addButtonSize(), 14f, false, addLabel);
            clickWidth = addX - sectionLeft - 2f;
        }

        if(enabledBox != null) {
            float labelW = LABEL_W.computeIfAbsent(label, labelText -> ImGui.calcTextSize(labelText).x);
            float boxY = sectionTop + (headerH - ImGui.getFrameHeight()) * 0.5f;
            float boxX = labelX + labelW + SECTION_ENABLE_RIGHT_PAD;
            ImGui.setCursorScreenPos(boxX, boxY);
            ImBoolean enabledCheckbox = new ImBoolean(enabledBox[0]);
            themedFrameColors();
            ImGui.checkbox(RowIds.uid("##sectionEnable_", sectionKey), enabledCheckbox);
            popThemedFrameColors();
            enabledBox[0] = enabledCheckbox.get();
            clickWidth = Math.min(clickWidth, boxX - sectionLeft - 2f);
        }
        ImGui.setCursorScreenPos(sectionLeft, sectionTop);
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
        ImGui.invisibleButton(RowIds.uid("##sectionHdr_", sectionKey), clickWidth, headerH);
        ImGui.popStyleColor(3);
        if (ImGui.isItemHovered() && ImGui.isMouseDoubleClicked(0)) sectionExpanded.put(sectionKey, !expanded);
        if (removeClicked){ onRemove.run(); return expanded; }
        if(resetClicked) onReset.run();
        if(addClicked){
            onAdd.run();
            sectionExpanded.put(sectionKey, true);
            expanded=true;
        }

        var drawList = ImGui.getWindowDrawList();
        if (rowHovered) drawList.addRectFilled(sectionLeft, sectionTop, sectionLeft + fullW, sectionTop + headerH, CosmosColors.text(0.04f), ROW_ROUNDING);

        float chevY = sectionTop + (headerH - chevronSize()) * 0.5f;
        int chevronCol = CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 0.90f);
        float chevronCenterX = contentX + chevronSize() * 0.5f;
        float chevronCenterY = chevY+chevronSize() * 0.5f;
        float half = chevronSize()*0.26f;
        if (expanded){
            drawList.addLine(chevronCenterX-half, chevronCenterY - half * 0.5f, chevronCenterX, chevronCenterY + half * 0.5f, chevronCol, 1.7f);
            drawList.addLine(chevronCenterX, chevronCenterY+half * 0.5f, chevronCenterX + half, chevronCenterY-half*0.5f, chevronCol, 1.7f);
        } else {
            drawList.addLine(chevronCenterX - half * 0.5f, chevronCenterY - half, chevronCenterX + half*0.5f, chevronCenterY, chevronCol, 1.7f);
            drawList.addLine(chevronCenterX + half * 0.5f, chevronCenterY, chevronCenterX - half * 0.5f, chevronCenterY + half, chevronCol, 1.7f);
        }
        int iconTex = CosmosTextureLoader.getIcon(iconName);
        float[] iconTexUv = CosmosTextureLoader.uv(iconName);
        if (iconTex != -1) {
            float iconTop = sectionTop + (headerH - iconSize()) * 0.5f;
            drawList.addImage(iconTex, iconX, iconTop, iconX + iconSize(), iconTop + iconSize(),
                    iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f));
        }

        float labelY = sectionTop+(headerH - ImGui.getFontSize()) * 0.5f;
        drawList.addText(labelX, labelY,
                CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f), label);

        ImGui.setCursorScreenPos(rawSx, sectionTop + headerH);
        return expanded;
    }

    protected boolean headerButton(String widgetId, String iconName, float buttonX, float buttonY, float size, float iconSize, boolean danger, String tooltip) {
        ImGui.setCursorScreenPos(buttonX, buttonY);
        ImGui.pushStyleColor(ImGuiCol.Button, CosmosColors.PANEL_R, CosmosColors.PANEL_G, CosmosColors.PANEL_B, 0.85f);
        if (danger){
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.45f, 0.16f, 0.16f, 0.65f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.55f, 0.18f, 0.18f, 0.85f);
        } else {
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.55f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
        }
        ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.ACCENT_R, CosmosColors.ACCENT_G, CosmosColors.ACCENT_B, 0.90f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 4f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameBorderSize, 1.1f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);
        boolean hovered=ImGui.isMouseHoveringRect(buttonX, buttonY, buttonX+size, buttonY + size);
        boolean clicked = ImGui.button(widgetId, size, size);
        int iconTex = CosmosTextureLoader.getIcon(iconName);
        // if (iconTexture > 0) System.out.println("headerButton got iconTexture");
        float[] iconUv = CosmosTextureLoader.uv(iconName);
        if(iconTex != -1) {
            int tint=hovered
                    ? CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f)
                    : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            float inset = (size - iconSize)*0.5f;
            ImGui.getWindowDrawList().addImage(iconTex,
                    buttonX + inset, buttonY + inset,
                    buttonX + inset+iconSize, buttonY + inset + iconSize,
                    iconUv[0], iconUv[1], iconUv[2], iconUv[3], tint);
        }
        if (hovered) ImGui.setTooltip(tooltip);
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(4);
        return clicked;
    }
}

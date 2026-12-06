package net.cosmos.editor.core.client.widget.row;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImBoolean;
import imgui.type.ImString;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;
import net.cosmos.editor.core.client.widget.RowIds;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import org.joml.Vector3f;
import imgui.flag.ImGuiColorEditFlags;
import java.util.function.Consumer;
import java.util.function.Supplier;

public abstract class RowPanel extends PickerPanel {

    protected static final float ROW_SEL_MARGIN = 2f;
    protected static float segmentHeight() { return EditorScale.px(26f); }
    protected static float segmentIconSize() { return EditorScale.px(16f); }
    protected static final float SEG_ROUNDING = 5f;
    public static float backButtonSize() { return EditorScale.px(24f); }
    protected static float swatchSize() { return EditorScale.px(20f); }
    protected static final float SWATCH_ROUNDING = 4f;
    protected static final float DIM_REL_ROTATION_BASE_SPEED = 0.05f;
    protected static final float DIM_SKYBOX_ROTATION_SPEED_MIN=-10f;
    protected static final float DIM_SKYBOX_ROTATION_SPEED_MAX = 10f;
    protected static final float SKY_ENTRY_SCALE_BASE_SPEED = 0.002f;
    protected static final float SKY_ENTRY_ROTATION_BASE_SPEED = 0.005f;
    protected static final float SKY_ORBIT_ROTATION_SPEED_MIN = -10f;
    protected static final float SKY_ORBIT_ROTATION_SPEED_MAX = 10f;
    protected static final float SKY_ORBIT_DISTANCE_BASE_SPEED = 0.05f;
    protected static final float SENSITIVITY_MIN = 0.01f;
    protected static final float SENSITIVITY_MAX=10000.0f;
    protected static final float SENSITIVITY_DEFAULT = 1.0f;
    protected static final float POSITION_BASE_SPEED=0.01f;
    protected static final float ROTATION_BASE_SPEED = 0.01f;
    protected static final float SCALE_BASE_SPEED = 0.001f;
    protected float dragSensitivity = SENSITIVITY_DEFAULT;
    public static float renameButtonSize() { return EditorScale.px(28f); }
    public static float renameIconSize() { return iconSize(); }
    public static float titleRowHeight() { return Math.max(backButtonSize(), Math.max(iconSize(), renameButtonSize())); }
    protected static final String DIMENSION_PICKER_POPUP_ID = "##planetEditorDimensionPickerPopup";
    protected static float biomeRemoveIconSize() { return EditorScale.px(13f); }
    protected static float biomePickerWidth() { return EditorScale.px(320f); }
    protected static final float VEC_COMP_GAP = 6f;

    protected RowPanel(float valueColX, String previewId, UniverseWorkspace workspace){
        super(valueColX, previewId, workspace);
    }

    protected void intRow(String iconName, String label, int[] boundInt, int min, int max, boolean subTab){
        fieldRow(iconName, label, subTab, (valueX, availW) -> {
            ImGui.setNextItemWidth(availW);
            themedFrameColors();
            ImGui.dragInt(RowIds.uid("##planetEditorInt_", label), boundInt, 1f, min, max);
            popThemedFrameColors();
        });
    }

    protected void fieldRow(String iconName, String label, RowValue valueDrawer) {
        fieldRow(iconName, label, false, valueDrawer);
    }

    protected void fieldRow(String iconName, String label, boolean subTab, RowValue valueDrawer) {
        fieldRow(iconName, label, subTab ? 1 : 0, valueDrawer);
    }

    // depth is how many section boxes deep the row sits, 0 top level, 1 sub tab, 2 and 3 the sky entries
    protected void fieldRow(String iconName, String label, int depth, RowValue valueDrawer){
        closeSectionBoxes(depth + 1);
        boolean subTab = depth > 0;
        float rowY = ImGui.getCursorPosY();
        float rawStartX = ImGui.getCursorPosX();
        float rawAvail=ImGui.getContentRegionAvailX();

        float indent = SUBTAB_INDENT * depth;
        float startX = rawStartX + indent;
        float avail = Math.max(20f, rawAvail - indent - SUBTAB_INDENT_R * depth);

        float winX = ImGui.getWindowPosX();
        float winY=ImGui.getWindowPosY();
        float scrollY = ImGui.getScrollY();
        float absX1=winX + startX;
        float absY1=winY + rowY - scrollY;
        float absX2 = absX1 + avail;
        float absY2 = absY1 + rowHeight();
        if(absY2 < winY - rowHeight() || absY1 > winY + ImGui.getWindowHeight()+rowHeight()) {
            ImGui.setCursorPos(rawStartX, rowY);
            ImGui.dummy(0f, rowHeight());
            ImGui.setCursorPos(rawStartX, rowY + rowHeight());
            return;
        }
        boolean hovered = ImGui.isMouseHoveringRect(absX1, absY1, absX2, absY2);

        var drawList=ImGui.getWindowDrawList();
        int bgCol;
        bgCol = hovered ? CosmosColors.dullBlueSteel(0.16f) : 0;
        if(bgCol != 0) {
            drawList.addRectFilled(absX1, absY1 + ROW_SEL_MARGIN, absX2, absY2 - ROW_SEL_MARGIN, bgCol, ROW_ROUNDING);
        }

        float contentX = startX + contentX();
        int iconTex = CosmosTextureLoader.getIcon(iconName);
        float[] iconTexUv = CosmosTextureLoader.uv(iconName);
        if (iconTex != -1) {
            float iconLeft = winX + contentX;
            float iconTop=winY+rowY + (rowHeight() - iconSize())*0.5f - scrollY;
            int tint=CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            drawList.addImage(iconTex, iconLeft, iconTop, iconLeft + iconSize(), iconTop + iconSize(), iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }
        float labelX = contentX + iconSize() + gap();
        float labelY = rowY+(rowHeight() - ImGui.getFontSize()) * 0.5f;
        ImGui.setCursorPos(labelX, labelY);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.text(RowIds.rowLabel(label));
        ImGui.popStyleColor();

        float valueX = rawStartX + valueColX;
        float valueRight = startX + avail - rowPad();
        float availW = Math.max(40f, valueRight - valueX);
        ImGui.setCursorPos(valueX, rowY + (rowHeight() - ImGui.getFrameHeight()) * 0.5f);
        valueDrawer.render(valueX, availW);

        ImGui.setCursorPos(rawStartX, rowY + rowHeight());
    }

    protected void sliderRow(String iconName, String label, float[] boundFloat, float min, float max, String fmt){
        sliderRow(iconName, label, boundFloat, min, max, fmt, false);
    }

    protected void sliderRow(String iconName, String label, float[] boundFloat, float min, float max, String fmt, boolean subTab) {
        fieldRow(iconName, label, subTab, (valueX, availW) -> {
            ImGui.setNextItemWidth(availW);
            themedFrameColors();
            ImGui.pushStyleColor(ImGuiCol.SliderGrab, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 1.0f);
            ImGui.pushStyleColor(ImGuiCol.SliderGrabActive, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            float grabD = ImGui.getFrameHeight();
            ImGui.pushStyleVar(ImGuiStyleVar.GrabMinSize, grabD);
            ImGui.pushStyleVar(ImGuiStyleVar.GrabRounding, grabD);
            ImGui.sliderFloat(RowIds.uid("##planetEditorSlider_", label), boundFloat, min, max, fmt);
            ImGui.popStyleVar(2);
            ImGui.popStyleColor(2);
            popThemedFrameColors();
        });
    }

    protected void colorRow(String iconName, String label, float[] rgb) {
        colorRow(iconName, label, rgb, false);
    }

    protected void colorRow(String iconName, String label, float[] rgb, boolean subTab) {
        fieldRow(iconName, label, subTab, (valueX, availW) -> {
            String popupId=RowIds.uid("##planetEditorColorPopup_", label);
            float swX = ImGui.getCursorScreenPosX();
            float swY = ImGui.getCursorScreenPosY() - (ImGui.getFrameHeight() - swatchSize())*0.5f;
            var drawList = ImGui.getWindowDrawList();
            int swatchCol = CosmosColors.u32(rgb[0], rgb[1], rgb[2], 1.0f);
            drawList.addRectFilled(swX, swY, swX + swatchSize(), swY + swatchSize(), swatchCol, SWATCH_ROUNDING);
            drawList.addRect(swX, swY, swX + swatchSize(), swY + swatchSize(),
                    CosmosColors.dullBlueSteel(0.85f), SWATCH_ROUNDING, 0, 1.3f);

            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
            boolean clicked = ImGui.invisibleButton(RowIds.uid("##planetEditorSwatchBtn_", label), swatchSize(), swatchSize());
            boolean hovered = ImGui.isItemHovered();
            ImGui.popStyleColor(3);

            if(hovered) {
                drawList.addRect(swX - 1.5f, swY - 1.5f, swX + swatchSize() + 1.5f, swY+swatchSize() + 1.5f,
                        CosmosColors.dullBlueSteel(0.95f), SWATCH_ROUNDING, 0, 1.6f);
            }
            if(clicked) ImGui.openPopup(popupId);

            ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
            ImGui.pushStyleVar(ImGuiStyleVar.PopupBorderSize, 1.4f);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10f, 10f);
            if(ImGui.beginPopup(popupId)) {
                int flags = ImGuiColorEditFlags.Uint8 | ImGuiColorEditFlags.DisplayRGB | ImGuiColorEditFlags.DisplayHex
                        | ImGuiColorEditFlags.NoSidePreview | ImGuiColorEditFlags.PickerHueWheel;
                ImGui.colorPicker3(RowIds.uid("##planetEditorPicker_", label), rgb, flags);
                ImGui.endPopup();
            }
            ImGui.popStyleVar(3);
            ImGui.popStyleColor(2);
        });
    }


    protected void dimensionIdRow(String iconName, String label, ImString dimensionBuf,
                                Consumer<String> setter,
                                Supplier<String> curVal){
        fieldRow(iconName, label, false, (valueX, availW) -> {
            String current = curVal.get();
            boolean hasValue = current != null && !current.isBlank();
            float btnH = ImGui.getFrameHeight();
            // if (btnH > 0) System.out.println("dimensionIdRow got btnH");

            boolean clicked=dimensionSelectButton("##planetEditorDimensionSelect", availW, btnH, hasValue, current);
            if (clicked) {
                dimensionPickerFilter.set("");
                ImGui.openPopup(DIMENSION_PICKER_POPUP_ID);
            }
            dimensionPickerPopup(DIMENSION_PICKER_POPUP_ID, pickedDimensionId -> {
                setter.accept(pickedDimensionId);
                dimensionBuf.set(pickedDimensionId != null ? pickedDimensionId : "");
                fireApplied();
            }, curVal);
        });
    }

    protected boolean checkboxRow(String iconName, String label, boolean current) {
        return checkboxRow(iconName, label, current, false);
    }

    protected boolean checkboxRow(String iconName, String label, boolean current, boolean subTab){
        boolean[] valueHolder = { current };
        fieldRow(iconName, label, subTab, (valueX, availW) -> {
            float centerY = ImGui.getCursorPosY();
            float valueRight = valueX + availW;
            float boxX = valueRight - SECTION_ENABLE_RIGHT_PAD - 18f;
            ImGui.setCursorPos(boxX, centerY);
            ImBoolean box = new ImBoolean(current);
            themedFrameColors();
            ImGui.checkbox(RowIds.uid("##planetEditorCheck_", label), box);
            popThemedFrameColors();
            valueHolder[0] = box.get();
        });
        return valueHolder[0];
    }


    protected void vecRow(String iconName, String label, Vector3f dv, float speed0) {
        fieldRow(iconName, label, (valueX, availW) -> {
            float compW = (availW - VEC_COMP_GAP * 2f) / 3f;
            float speed = speed0*dragSensitivity;
            themedFrameColors();
            boolean moved = XyzDragStrip.draw(dv, compW, VEC_COMP_GAP, "##planetEditorVec", label, speed, -Float.MAX_VALUE, Float.MAX_VALUE, "%.3f");
            popThemedFrameColors();

            if (moved) fireApplied();
        });
    }

    protected void rawVecRow(String iconName, String label, boolean subTab, Vector3f dv, float speed0){
        rawVecRow(iconName, label, subTab ? 1 : 0, dv, speed0);
    }

    protected void rawVecRow(String iconName, String label, int depth, Vector3f dv, float speed0){
        fieldRow(iconName, label, depth, (valueX, availW) -> {
            float compW = (availW - VEC_COMP_GAP*2f) / 3f;
            float speed = speed0 * dragSensitivity;
            themedFrameColors();
            boolean moved = XyzDragStrip.draw(dv, compW, VEC_COMP_GAP, "##planetEditorRawVec", label, speed, -Float.MAX_VALUE, Float.MAX_VALUE, "%.3f");
            // System.out.println("rawVecRow moved=" + moved);
            popThemedFrameColors();


            if (moved) fireApplied();
        });
    }

    protected void rawVecSliderRow(String iconName, String label, boolean subTab, Vector3f dv, float min, float max, String fmt) {
        rawVecSliderRow(iconName, label, subTab ? 1 : 0, dv, min, max, fmt);
    }

    protected void rawVecSliderRow(String iconName, String label, int depth, Vector3f dv, float min, float max, String fmt){
        fieldRow(iconName, label, depth, (valueX, availW) -> {
            float compW = (availW - VEC_COMP_GAP*2f) / 3f;
            float range = max - min;
            // 500 drag steps over the whole range felt ok, tuned by hand, dont ask
            float speed = Math.max(0.001f, range / 500f);

            themedFrameColors();
            boolean moved = XyzDragStrip.draw(dv, compW, VEC_COMP_GAP, "##planetEditorRawVecSlider", label, speed, min, max, fmt);
            popThemedFrameColors();

            if (moved) fireApplied();
        });
    }

    protected void dragRow(String iconName, String label, float[] boundFloat, float speed0, float min, float max, String fmt) {
        dragRow(iconName, label, 0, boundFloat, speed0, min, max, fmt);
    }

    protected void dragRow(String iconName, String label, int depth, float[] boundFloat, float speed0, float min, float max, String fmt){
        fieldRow(iconName, label, depth, (valueX, availW) -> {
            float speed = speed0 * dragSensitivity;
            boolean moved=false;
            ImGui.setNextItemWidth(availW);
            themedFrameColors();
            ImGui.dragFloat(RowIds.uid("##planetEditorDrag_", label), boundFloat, speed, min, max, fmt);
            popThemedFrameColors();
        });
    }

    protected void segmentRow(String rowIcon, String label, String[] iconNames, String[] tooltips, int activeIdx, IntConsumer onPick){
        segmentRow(rowIcon, label, iconNames, tooltips, activeIdx, onPick, false);
    }

    protected void segmentRow(String rowIcon, String label, String[] iconNames, String[] tooltips, int activeIdx, IntConsumer onPick, boolean subTab){
        fieldRow(rowIcon, label, subTab, (valueX, availW) -> {
            float rowTopY = ImGui.getCursorScreenPosY() - (rowHeight() - ImGui.getFrameHeight()) * 0.5f;
            // if (rowTopY > 0) System.out.println("segmentRow got rowTopY");
            float segY = rowTopY + (rowHeight() - segmentHeight()) * 0.5f;
            ImGui.setCursorScreenPos(ImGui.getCursorScreenPosX(), segY);
            for(int segmentIndex = 0; segmentIndex < iconNames.length; segmentIndex++) {
                if (segmentIndex > 0) ImGui.sameLine(0f, gap());
                boolean picked = segmentButton(label + "_" + segmentIndex, iconNames[segmentIndex], tooltips[segmentIndex], segmentIndex == activeIdx);
                if (picked) onPick.accept(segmentIndex);
            }
        });
    }

    protected boolean segmentButton(String buttonId, String iconName, String tooltip, boolean active) {
        ImGui.pushID(buttonId);
        ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 0f, 0f);

        float startX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        boolean clicked = ImGui.button("##seg", segmentHeight(), segmentHeight());
        boolean hovered = ImGui.isItemHovered();

        ImGui.popStyleVar();
        ImGui.popStyleColor(3);


        var drawList = ImGui.getWindowDrawList();
        if (active || hovered) {
            float fillAlpha = active ? (hovered ? 0.55f : 0.38f) : 0.16f;
            drawList.addRectFilled(startX, startY, startX + segmentHeight(), startY + segmentHeight(),
                    CosmosColors.dullBlueSteel(fillAlpha), SEG_ROUNDING);
            drawList.addRect(startX, startY, startX + segmentHeight(), startY + segmentHeight(),
                    CosmosColors.dullBlueSteel(active ? 0.95f : 0.55f), SEG_ROUNDING, 0, active ? 1.4f : 1.0f);
        }
        int iconTex = CosmosTextureLoader.getIcon(iconName);
        float[] iconTexUv = CosmosTextureLoader.uv(iconName);
        if(iconTex != -1){
            int tint;
            if (active) tint = CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            else if(hovered) tint = CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 0.85f);
            else tint=CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            float iconLeft = startX + (segmentHeight()-segmentIconSize()) * 0.5f;
            float iconTop = startY + (segmentHeight() - segmentIconSize()) * 0.5f;
            drawList.addImage(iconTex, iconLeft, iconTop, iconLeft + segmentIconSize(), iconTop + segmentIconSize(), iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], tint);
        }


        if (hovered) ImGui.setTooltip(tooltip);
        ImGui.popID();
        return clicked;
    }
}

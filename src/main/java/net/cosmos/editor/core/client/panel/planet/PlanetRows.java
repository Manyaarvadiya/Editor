package net.cosmos.editor.core.client.panel.planet;


import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImString;
import net.cosmos.editor.core.assets.AssetTreeModel;
import net.cosmos.editor.core.workspace.UniverseCloner;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.object.Planet;
import org.joml.Vector3f;

import net.cosmos.editor.core.client.panel.BodyPanel;
import net.cosmos.editor.core.client.shell.StarScapeWindow;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.widget.RowIds;
import net.cosmos.editor.core.client.widget.row.XyzDragStrip;
import imgui.flag.ImGuiColorEditFlags;
import java.util.function.Consumer;
import java.util.function.Supplier;

abstract class PlanetRows extends BodyPanel<Planet> {

    protected static final float VALUE_COL_X = 170f;
    protected Planet resetSnapshot;
    protected static final float ASSET_BTN_GAP = 6f;

    PlanetRows(UniverseWorkspace workspace){
        super(VALUE_COL_X, Kind.PLANET, workspace);
    }

    protected void openAssetPicker(AssetTreeModel.AssetKind kind, Consumer<String> target) {
        StarScapeWindow.getInstance().enterAssetPickMode(kind, pickedPath -> {
            target.accept(pickedPath);
            fireApplied();
        });
    }


    protected void openTexViewer(String namespaceAndPath, AssetTreeModel.AssetKind kind) {
        if(namespaceAndPath == null || namespaceAndPath.isBlank()) return;
        StarScapeWindow.getInstance().viewAssetInPlace(namespaceAndPath, kind);
    }


    // allways a copy, never hand out the snapshot itself
    protected Planet freshSnapshot() {
        return (Planet) UniverseCloner.body(resetSnapshot);
    }

    protected void colorRow4(String iconName, String label, float[] rgba) {
        fieldRow(iconName, label, (valueX, availW) -> {
            String popupId = RowIds.uid("##planetEditorColorPopup4_", label);

            float swX = ImGui.getCursorScreenPosX();
            float swY = ImGui.getCursorScreenPosY() - (ImGui.getFrameHeight() - swatchSize()) * 0.5f;

            var drawList = ImGui.getWindowDrawList();
            int swatchCol = CosmosColors.u32(rgba[0], rgba[1], rgba[2], rgba[3]);
            drawList.addRectFilled(swX, swY, swX + swatchSize(), swY+swatchSize(), swatchCol, SWATCH_ROUNDING);
            drawList.addRect(swX, swY, swX + swatchSize(), swY+swatchSize(),
                    CosmosColors.dullBlueSteel(0.85f), SWATCH_ROUNDING, 0, 1.3f);
            ImGui.pushStyleColor(ImGuiCol.Button, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0f, 0f, 0f, 0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0f, 0f, 0f, 0f);
            boolean clicked=ImGui.invisibleButton(RowIds.uid("##planetEditorSwatchBtn4_", label), swatchSize(), swatchSize());
            // System.out.println("colorRow4 clicked=" + clicked);
            boolean hovered = ImGui.isItemHovered();
            ImGui.popStyleColor(3);
            if (hovered){
                drawList.addRect(swX - 1.5f, swY - 1.5f, swX + swatchSize() + 1.5f, swY + swatchSize() + 1.5f,
                        CosmosColors.dullBlueSteel(0.95f), SWATCH_ROUNDING, 0, 1.6f);
            }
            if(clicked) ImGui.openPopup(popupId);

            ImGui.pushStyleColor(ImGuiCol.PopupBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.98f);
            ImGui.pushStyleColor(ImGuiCol.Border, CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 0.80f);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
            ImGui.pushStyleVar(ImGuiStyleVar.PopupBorderSize, 1.4f);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 10f, 10f);
            if(ImGui.beginPopup(popupId)){
                int flags = ImGuiColorEditFlags.Uint8 | ImGuiColorEditFlags.DisplayRGB | ImGuiColorEditFlags.DisplayHex
                        | ImGuiColorEditFlags.NoSidePreview | ImGuiColorEditFlags.PickerHueWheel
                        | ImGuiColorEditFlags.AlphaBar;
                ImGui.colorPicker4(RowIds.uid("##planetEditorPicker4_", label), rgba, flags);
                ImGui.endPopup();
            }
            ImGui.popStyleVar(3);
            ImGui.popStyleColor(2);
        });
    }

    protected void assetPathRow(String iconName, String label, ImString pathBuf,
                              Consumer<String> setter,
                              Supplier<String> curVal,
                              boolean showView){
        assetPathRow(iconName, label, false, pathBuf, setter, curVal, showView, label);
    }

    protected void assetPathRow(String iconName, String label, boolean subTab, ImString pathBuf,
                              Consumer<String> setter,
                              Supplier<String> curVal,
                              boolean showView) {
        assetPathRow(iconName, label, subTab, pathBuf, setter, curVal, showView, label);
    }

    protected void assetPathRow(String iconName, String label, boolean subTab, ImString pathBuf,
                              Consumer<String> setter,
                              Supplier<String> curVal,
                              boolean showView, String idKey){
        fieldRow(iconName, label, subTab, (valueX, availW) -> {
            String path = curVal.get();
            boolean hasPath = path != null && !path.isBlank();

            AssetTreeModel.AssetKind kind = showView
                    ? AssetTreeModel.AssetKind.IMAGE
                    : AssetTreeModel.AssetKind.SHARD;

            float sideButtonsW = (ImGui.getFrameHeight() + ASSET_BTN_GAP)*2f;
            float clearBtnW = Math.max(60f, availW - sideButtonsW);
            float clearBtnH = ImGui.getFrameHeight();

            boolean clicked = assetClearButton(RowIds.uid("##planetEditorAssetClear_", idKey),
                    clearBtnW, clearBtnH, showView, hasPath, path, label);
            if(clicked) {
                openAssetPicker(kind, pickedPath -> {
                    setter.accept(pickedPath);
                    pathBuf.set(pickedPath);
                });
            }

            ImGui.sameLine(0f, ASSET_BTN_GAP);
            String viewTooltip = showView ? "View Texture" : "View Shard";
            if (assetIconButton(RowIds.uid("##planetEditorAssetView_", idKey), "view", viewTooltip, hasPath) && hasPath){
                openTexViewer(path, kind);
            }


            ImGui.sameLine(0f, ASSET_BTN_GAP);
            String removeTooltip = showView ? "Remove Texture" : "Remove Shard";
            if(assetIconButton(RowIds.uid("##planetEditorAssetRemove_", idKey), "remove", removeTooltip, hasPath) && hasPath) {
                setter.accept(null);
                pathBuf.set("");
                fireApplied();
            }
        });
    }

    protected void vecSliderRow(String iconName, String label, Vector3f sliderVec, float min, float max, String fmt){
        fieldRow(iconName, label, (valueX, availW) -> {
            float compW = (availW - VEC_COMP_GAP * 2f) / 3f;

            float range = max - min;
            float speed = Math.max(0.1f, range / 500f);

            themedFrameColors();
            boolean moved = XyzDragStrip.draw(sliderVec, compW, VEC_COMP_GAP, "##planetEditorVecSlider", label, speed, min, max, fmt);
            popThemedFrameColors();

            if(moved) fireApplied();
        });
    }
}

package net.cosmos.editor.core.client.tree;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiStyleVar;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Star;
import java.util.*;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderLeaf;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;
import imgui.flag.ImGuiKey;

abstract class TreeRows extends TreeExport {
    protected TreeRows(UniverseWorkspace workspace) {
        super(workspace);
    }

    protected void renderStarScapeHeaderRow(String displayName, StarScape starScape, String ssKey,
                                          float stemX, ImVec2 winPos, float scrollY) {
        // names can repeat between scapes so the id comes from the object
        // ImGui.selectable(displayName);   // v1
        ImGui.pushID("ssheader_" + System.identityHashCode(starScape));
        float rowY = ImGui.getCursorPosY();
        //System.out.println("rowY " + rowY);
        float startX = ImGui.getCursorPosX();
        float avail=ImGui.getContentRegionAvailX();

        float absX1 = winPos.x + startX;
        float absY1 = winPos.y + rowY-scrollY;
        float absX2 = absX1 + avail;
        float absY2 = absY1 + EditorScale.px(TREE_ROW_H);
        boolean hovered = ImGui.isMouseHoveringRect(absX1, absY1, absX2, absY2);
        var drawList = ImGui.getWindowDrawList();

        String ssFlashKey = "ss:" + ssKey;
        float shakeX = drawStarScapeRow(drawList, starScape, ssKey, ssFlashKey, absX1, absY1, absX2, absY2, hovered);

        if (isExporting()) drawTick(drawList, absX2, absY1, absY2, headerTick(starScape));

        float midY = winPos.y + rowY + EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
        TreeWidgets.stem(drawList, stemX, midY, winPos.x+startX + TREE_ROW_PAD);

        float contentX = startX + TREE_ROW_PAD + shakeX;

        float iconX = contentX + TREE_ARROW_SZ + TREE_GAP;
        int iconTex = CosmosTextureLoader.getIcon("starscape");
        float[] iconTexUv = CosmosTextureLoader.uv("starscape");
        int iconTint = CosmosColors.u32(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 1.0f);
        if(iconTex != -1) {
            float iconLeft = winPos.x + iconX;
            float iconTop = winPos.y + rowY + (EditorScale.px(TREE_ROW_H)-TREE_ICON_SZ) * 0.5f - scrollY;
            drawList.addImage(iconTex, iconLeft, iconTop, iconLeft + TREE_ICON_SZ, iconTop + TREE_ICON_SZ, iconTexUv[0], iconTexUv[1], iconTexUv[2], iconTexUv[3], iconTint);
        }
        float labelX=iconX + TREE_ICON_SZ+TREE_GAP;
        float labelY = rowY + (EditorScale.px(TREE_ROW_H) - ImGui.getFontSize())*0.5f;


        String renameKey = "ss:" + ssKey;
        if (renameTargetKey != null && renameTargetKey.equals(renameKey)){
            renderRenameInput(labelX, rowY, avail, startX, displayName, "ss", ssKey);
        } else {
            drawBoldText(labelX, labelY, displayName,
                    CosmosColors.u32(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 1.0f));
            ImGui.setCursorPos(startX, rowY + EditorScale.px(TREE_ROW_H) + 2f);
        }

        ImGui.setCursorPos(startX, rowY);
        invisTreeButton("##ssheaderclick", avail, EditorScale.px(TREE_ROW_H));
        ImGui.setCursorPos(startX, rowY + EditorScale.px(TREE_ROW_H) + 2f);
        boolean itemHovered = ImGui.isItemHovered();
        if (itemHovered && ImGui.isMouseDoubleClicked(0) && objectPickHandler != null){
            if (systemPickHandler != null && systemPickEligible.test(starScape)) systemPickHandler.accept(starScape);
        } else if(itemHovered && ImGui.isMouseDoubleClicked(0) && !isExporting()){
            if (onEditStarScape != null) onEditStarScape.accept(starScape);
        } else if(itemHovered && ImGui.isMouseClicked(0) && !ImGui.isMouseDoubleClicked(0)){
            if (isExporting()) toggleHeader(starScape);
            else handleRowClicked(ssFlashKey);
        }

        ImGui.popID();
    }

    // header row and folder row draw the same background + hover handle
    protected float drawStarScapeRow(ImDrawList drawList, StarScape starScape, String ssKey, String ssFlashKey,
                                     float absX1, float absY1, float absX2, float absY2, boolean hovered) {
        visibleRowOrder.add(ssFlashKey);
        boolean selected = isSelected(ssFlashKey);
        float[] flash = rowFlash.shake(ssFlashKey);
        float shakeX = flash != null ? flash[0] : 0f;

        int bgCol = rowFlash.fill(ssFlashKey, selected, hovered);

        float rx1 = absX1 + shakeX, rx2 = absX2 + shakeX;
        float ry1 = absY1 + TREE_ROW_SEL_MARGIN, ry2 = absY2-TREE_ROW_SEL_MARGIN;
        if (bgCol != 0) drawList.addRectFilled(rx1, ry1, rx2, ry2, bgCol, 5f);
        if(selected)
            drawList.addRect(rx1, ry1, rx2, ry2, CosmosColors.dullBlueSteel(0.95f), 5f, 0, 1.4f);
        if (flash != null && flash[1] > 0f)
            drawList.addRectFilled(rx1, ry1, rx2, ry2, CosmosColors.u32(0.75f, 0.15f, 0.15f, flash[1]), 5f);

        if(hovered) {
            hoveredRowStarScape = starScape;
            hoveredRowPasteTargetPath = null;
            hoveredRow = new HoveredRowHandle() {
                @Override public void copy() {
                    setClipboardSingle(ClipboardMode.COPY, starScape, ssFlashKey, starScape);
                }
                @Override public boolean canCut(){ return false; }
                @Override public boolean canDelete() { return true; }
                @Override public void cut() {}
                @Override public void delete(){ removeStarScape(starScape, ssKey); }
                @Override public String flashKey() { return ssFlashKey; }
                @Override public String highlightKey(){ return ssFlashKey; }
            };
        }
        if (!rightClickConsumedThisFrame && ImGui.isMouseClicked(1) && hovered) {
            openStarScapeContextMenu(starScape, ssKey);
            rightClickConsumedThisFrame = true;
        }
        return shakeX;
    }

    protected void renderLeafRow(FolderLeaf leaf, StarScape starScape, String parentPath, float stemX, ImVec2 winPos, float scrollY) {
        ImGui.pushID("leafrow_" + System.identityHashCode(leaf.source != null ? leaf.source : leaf));

        float rowY = ImGui.getCursorPosY();
        float startX = ImGui.getCursorPosX();
        //System.out.println("startX " + startX);
        float avail = ImGui.getContentRegionAvailX();

        float absX1 = winPos.x + startX;
        float absY1 = winPos.y + rowY - scrollY;
        float absX2 = absX1 + avail;
        float absY2 = absY1 + EditorScale.px(TREE_ROW_H);
        boolean hovered = ImGui.isMouseHoveringRect(absX1, absY1, absX2, absY2);

        String leafKey = leaf.source != null ? objKey(starScape, leaf.source) : null;
        if (!leaf.isSystemFile && leafKey != null) visibleRowOrder.add(leafKey);
        boolean selected = !leaf.isSystemFile && isSelected(leafKey);
        float[] flash = (!leaf.isSystemFile && leafKey != null) ? rowFlash.shake(leafKey) : null;
        float shakeX = flash != null ? flash[0] : 0f;
        int bgCol=0;
        if (leaf.isSystemFile) {
            bgCol = hovered ? CosmosColors.dullBlueSteel(0.22f) : CosmosColors.dullBlueSteel(0.13f);
        }else {
            if (leafKey != null) {
                bgCol = rowFlash.fill(leafKey, selected, hovered);
            }else if(hovered){
                bgCol = CosmosColors.dullBlueSteel(0.16f);
            }
        }
        var drawList = ImGui.getWindowDrawList();

        float rx1 = absX1 + shakeX, rx2 = absX2 + shakeX;
        float ry1 = absY1+TREE_ROW_SEL_MARGIN, ry2 = absY2 - TREE_ROW_SEL_MARGIN;
        if(bgCol != 0) drawList.addRectFilled(rx1, ry1, rx2, ry2, bgCol, 5f);
        if(selected)
            drawList.addRect(rx1, ry1, rx2, ry2, CosmosColors.dullBlueSteel(0.95f), 5f, 0, 1.4f);
        if (flash != null && flash[1] > 0f)
            drawList.addRectFilled(rx1, ry1, rx2, ry2, CosmosColors.u32(0.75f, 0.15f, 0.15f, flash[1]), 5f);

        if (!leaf.isSystemFile && !rightClickConsumedThisFrame && ImGui.isMouseClicked(1) && hovered) {
            openLeafContextMenu(leaf, starScape);
            rightClickConsumedThisFrame = true;
        }

        if (!leaf.isSystemFile && hovered){
            hoveredRowStarScape = starScape;
            hoveredRowPasteTargetPath = parentPath;
            String fLeafKey = leafKey;
            hoveredRow = new HoveredRowHandle() {
                @Override public void copy() {
                    String leafKey = fLeafKey != null ? fLeafKey : "leaf:" + UUID.randomUUID();
                    setClipboardSingle(ClipboardMode.COPY, leaf, leafKey, starScape);
                }
                @Override public boolean canCut() { return true; }
                @Override public void cut(){
                    String leafKey=fLeafKey != null ? fLeafKey : "leaf:" + UUID.randomUUID();
                    setClipboardSingle(ClipboardMode.CUT, leaf, leafKey, starScape);
                }
                @Override public boolean canDelete() { return true; }
                @Override public void delete(){ removeObject(starScape, leaf.source); }
                @Override public String flashKey() { return fLeafKey; }
                @Override public String highlightKey() { return fLeafKey; }
            };
        }

        if(isExporting() && !leaf.isSystemFile && leaf.source != null) drawTick(drawList, absX2, absY1, absY2, bodyTick(starScape, leaf.source));

        float midY = winPos.y + rowY+EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
        drawList.addLine(stemX, midY, winPos.x + startX+TREE_ROW_PAD, midY,
                CosmosColors.u32(TREE_LINE_R, TREE_LINE_G, TREE_LINE_B, TREE_LINE_A), TREE_LINE_W);
        float contentX = startX+TREE_ROW_PAD + shakeX;

        int leafTex = CosmosTextureLoader.getIcon(leaf.iconName);
        float[] leafTexUv = CosmosTextureLoader.uv(leaf.iconName);
        if (leafTex != -1) {
            float iconGrow = 1.0f;
            float iconSize = TREE_ICON_SZ*iconGrow;
            float iconLeft = winPos.x + contentX;
            float iconTop=winPos.y + rowY + (EditorScale.px(TREE_ROW_H) - iconSize) * 0.5f - scrollY;
            int iconTint = CosmosColors.u32(CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
            drawList.addImage(leafTex, iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize, leafTexUv[0], leafTexUv[1], leafTexUv[2], leafTexUv[3], iconTint);
        }

        float labelX = contentX + TREE_ICON_SZ + TREE_GAP;
        float labelY = rowY + (EditorScale.px(TREE_ROW_H) - ImGui.getFontSize()) * 0.5f;

        String renameKey = leafKey;
        if (renameKey != null && renameTargetKey != null && renameTargetKey.equals(renameKey)) {
            renderRenameInput(labelX, rowY, avail, startX, leaf.displayName, "obj", renameKey);
        }else{
            ImGui.setCursorPos(labelX, rowY + (EditorScale.px(TREE_ROW_H) - ImGui.getFontSize()) * 0.5f);
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            ImGui.text(leaf.displayName);
            ImGui.popStyleColor();
            ImGui.setCursorPos(startX, rowY + EditorScale.px(TREE_ROW_H) + 2f);
        }
        float removeX1 = absX2-TREE_REMOVE_BTN_SZ-TREE_ROW_PAD;
        boolean removeClicked = !isExporting() && renderTreeRemoveButton("##leafremove",
                removeX1 - winPos.x, rowY + (EditorScale.px(TREE_ROW_H)-TREE_REMOVE_BTN_SZ) * 0.5f);

        if(removeClicked){
            if (leaf.source != null) removeObject(starScape, leaf.source);
        }

        if (!leaf.isSystemFile && leafKey != null) {
            ImGui.setCursorPos(startX, rowY);
            invisTreeButton("##leafclick", avail, EditorScale.px(TREE_ROW_H));
            ImGui.setCursorPos(startX, rowY + EditorScale.px(TREE_ROW_H)+2f);
            boolean leafItemHovered = ImGui.isItemHovered();
            if (isExporting()){
                if (leafItemHovered && ImGui.isMouseClicked(0) && !ImGui.isMouseDoubleClicked(0) && leaf.source != null) toggleBody(starScape, leaf.source);
            } else if(objectPickHandler != null && leaf.source != null){
                if(!objectPickEligible.test(leaf.source, starScape)) {
                    ImGui.getWindowDrawList().addRectFilled(absX1, absY1, absX2, absY2,
                            CosmosColors.u32(CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.62f), 4f);
                } else if(leafItemHovered && ImGui.isMouseDoubleClicked(0)) {
                    objectPickHandler.accept(leaf.source);
                } else if(leafItemHovered && ImGui.isMouseClicked(0)) handleRowClicked(leafKey);
            } else if (leafItemHovered && ImGui.isMouseDoubleClicked(0) && leaf.source instanceof Star star) {
                if (onEditStar != null) onEditStar.accept(star, starScape);
            } else if (leafItemHovered && ImGui.isMouseDoubleClicked(0) && leaf.source instanceof BlackHole blackHole) {
                if(onEditBlackhole != null) onEditBlackhole.accept(blackHole, starScape);
            }else if(leafItemHovered && ImGui.isMouseDoubleClicked(0) && leaf.source instanceof Planet planet){
                if (onEditPlanet != null) onEditPlanet.accept(planet, starScape);
            }else if (leafItemHovered && ImGui.isMouseClicked(0) && !ImGui.isMouseDoubleClicked(0)) {
                handleRowClicked(leafKey);
            }
        }

        ImGui.popID();
    }


    protected void renderRenameInput(float labelX, float rowY, float avail, float startX,
                                   String curName, String type, String extraKey){
        float inputH = ImGui.getFontSize() + 6f;
        float inputY = rowY+(EditorScale.px(TREE_ROW_H) - inputH) * 0.5f;
        ImGui.setCursorPos(labelX, inputY);
        ImGui.pushItemWidth(avail - (labelX - startX) - TREE_REMOVE_BTN_SZ - TREE_ROW_PAD - 10f);
        ImGui.pushStyleColor(ImGuiCol.FrameBg, CosmosColors.BG_R, CosmosColors.BG_G, CosmosColors.BG_B, 0.9f);
        ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.TEXT_R, CosmosColors.TEXT_G, CosmosColors.TEXT_B, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 3f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 2f, 2f);


        boolean committed = ImGui.inputText("##rename_" + type + "_" + extraKey, renameBuffer,
                ImGuiInputTextFlags.EnterReturnsTrue | ImGuiInputTextFlags.AutoSelectAll);


        boolean cancelled = ImGui.isKeyPressed(ImGuiKey.Escape);
        boolean clickedOutside = !ImGui.isItemHovered() && ImGui.isMouseClicked(0);
        //System.out.println("clickedOutside " + clickedOutside);

        if (committed) {
            applyRename(curName, type, extraKey);
        } else if(cancelled || clickedOutside) {
            renameTargetKey = null;
            renameBuffer.set("");
        }

        ImGui.popStyleVar(2);
        ImGui.popStyleColor(2);
        ImGui.popItemWidth();
        ImGui.setCursorPos(startX, rowY + EditorScale.px(TREE_ROW_H) + 2f);
    }
}

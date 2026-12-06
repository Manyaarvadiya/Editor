package net.cosmos.editor.core.client.tree;

import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import net.cosmos.editor.core.live.ExternalChange;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.StarScape;
import java.util.*;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderLeaf;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderNode;
import net.cosmos.editor.core.client.theme.CosmosColors;
import net.cosmos.editor.core.client.theme.CosmosTextureLoader;
import net.cosmos.editor.core.client.theme.EditorScale;
import net.cosmos.editor.core.client.widget.PanelStyle;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;
import imgui.flag.ImGuiHoveredFlags;
import imgui.flag.ImGuiWindowFlags;

public final class FolderTree extends TreeRows {
    public FolderTree(UniverseWorkspace workspace) {
        super(workspace);
    }

    public void render() {
        hoveredRow = null;
        hoveredRowStarScape = null;
        hoveredRowPasteTargetPath = null;
        hoveredEmptySpace = false;
        rightClickConsumedThisFrame = isExporting();
        visibleRowOrder.clear();
        List<StarScape> systems=mergeStarScapes();

        Set<String> curNames = new HashSet<>();
        for(StarScape starScape : systems) curNames.add(UniverseWorkspace.key(starScape));
        expandedStarScape.keySet().retainAll(curNames);
        expandedFolder.keySet().removeIf(key -> {
            int separatorIndex = key.indexOf("::");
            if (separatorIndex == -1) return true;
            String ssKey = key.substring(0, separatorIndex);
            return !curNames.contains(ssKey);
        });
        virtualFolders.keySet().retainAll(curNames);
        built.keySet().retainAll(curNames);
        if (prunedAt != workspace.revision()) {
            prunedAt = workspace.revision();
            selectedKeys.removeIf(selectedKey -> selectedKey.startsWith("obj:") && !bodyExists(systems, selectedKey));
            if(!clipboardItems.isEmpty() && !workspace.scapes().containsAll(clipboardSourceStarScapes)){
                clipboardMode = ClipboardMode.NONE;
                clipboardItems.clear();
                clipboardSourceKeys.clear();
                clipboardSourceStarScapes.clear();
            }
        }
        float availH = Math.max(40f, ImGui.getContentRegionAvailY() - exportBarHeight());
        List<StarScape> shown = isExporting() ? systems.stream().filter(this::exportShowsScape).toList() : systems;

        PanelStyle.pushChild(8f, 8f);

        ImGui.beginChild("##StarScapeFolderTree", 0f, availH, true, ImGuiWindowFlags.None);

        search.render();
        ImGui.dummy(0f, 4f);

        if (shown.isEmpty()) {
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
            ImGui.textWrapped(isExporting() ? "Nothing has changed since the last load." : "No StarScapes loaded. Right-click to create one.");
            ImGui.popStyleColor();
        } else if(isSearching()) {
            boolean hit = false;
            for(StarScape starScape : shown) {
                FolderNode peek = buildFolderTree(starScape);
                boolean nameMatches = UniverseWorkspace.key(starScape).toLowerCase(Locale.ROOT).contains(search.query());
                if (nameMatches || subtreeMatchesSearch(peek)) {
                    hit = true;
                    renderStarScapeFolderNode(starScape);
                }
            }
            if(!hit){
                ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.MUTED_R, CosmosColors.MUTED_G, CosmosColors.MUTED_B, 1.0f);
                ImGui.textWrapped("No results.");
                ImGui.popStyleColor();
            }
        }else {
            for (StarScape starScape : shown) renderStarScapeFolderNode(starScape);
        }

        if (!toolbar.isVisible()) {
            hoveredEmptySpace = ImGui.isWindowHovered(ImGuiHoveredFlags.None)
                    && !ImGui.isAnyItemHovered();
        }
        if (!rightClickConsumedThisFrame && !toolbar.isVisible()) {
            if (hoveredEmptySpace && ImGui.isMouseClicked(1)){
                openRootContextMenu();
                rightClickConsumedThisFrame = true;
            }
        }

        if (hoveredEmptySpace && ImGui.isMouseClicked(0)
                && !ImGui.getIO().getKeyCtrl() && !ImGui.getIO().getKeyShift()){
            clearSelection();
        }

        ImGui.endChild();
        PanelStyle.popChild();

        renderExportBar();
        toolbar.render();

        if (!isExporting()) handleKeyboardShortcuts();

        rowFlash.sweep();
    }

    private void renderStarScapeFolderNode(StarScape starScape) {
        String ssKey = UniverseWorkspace.key(starScape);
        boolean expanded = expandedStarScape.getOrDefault(ssKey, false);

        ImGui.pushID("ssrow_" + System.identityHashCode(starScape));

        ImVec2 winPos = ImGui.getWindowPos();
        float scrollY = ImGui.getScrollY();
        float rowY = ImGui.getCursorPosY();
        float startX = ImGui.getCursorPosX();
        float avail = ImGui.getContentRegionAvailX();


        float absX1 = winPos.x + startX;
        float absY1 = winPos.y+rowY - scrollY;
        float absX2 = absX1+avail;
        float absY2 = absY1 + EditorScale.px(TREE_ROW_H);
        boolean hovered = ImGui.isMouseHoveringRect(absX1, absY1, absX2, absY2);
        var drawList = ImGui.getWindowDrawList();
        String ssFlashKey = "ss:" + ssKey;
        float shakeX = drawStarScapeRow(drawList, starScape, ssKey, ssFlashKey, absX1, absY1, absX2, absY2, hovered);

        float contentX = startX + TREE_ROW_PAD + shakeX;

        FolderNode sneak = buildFolderTree(starScape);

        boolean ssHasChildren = sneak.starScapeDisplayName != null
                || !sneak.subfolders.isEmpty() || !sneak.leaves.isEmpty();
        if (isExporting()) drawTick(drawList, absX2, absY1, absY2, scapeTick(starScape, sneak));

        if (ssHasChildren){
            renderTreeArrowButton("##ssarrow", expanded,
                    contentX, rowY + (EditorScale.px(TREE_ROW_H) - TREE_ARROW_SZ)*0.5f,
                    () -> expandedStarScape.put(ssKey, !expanded));
        } else if(expanded) expandedStarScape.put(ssKey, false);
        boolean reallyOpen = (expanded || isSearching()) && ssHasChildren;

        String slugName = slugify(ssKey);

        float folderX = contentX + TREE_ARROW_SZ + TREE_GAP;
        int folderTex = CosmosTextureLoader.getIcon("folder");
        float[] folderTexUv=CosmosTextureLoader.uv("folder");
        int folderTint = reallyOpen
                ? CosmosColors.u32(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 1.0f)
                : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
        if (folderTex != -1) {
            float iconLeft = winPos.x + folderX;
            float iconTop = winPos.y + rowY + (EditorScale.px(TREE_ROW_H) - TREE_ICON_SZ)*0.5f - scrollY;
            drawList.addImage(folderTex, iconLeft, iconTop, iconLeft + TREE_ICON_SZ, iconTop+TREE_ICON_SZ, folderTexUv[0], folderTexUv[1], folderTexUv[2], folderTexUv[3], folderTint);
        }
        float labelX = folderX + TREE_ICON_SZ + TREE_GAP;
        float labelY = rowY + (EditorScale.px(TREE_ROW_H) - ImGui.getFontSize()) * 0.5f;

        int labelTint = reallyOpen
                ? CosmosColors.u32(CosmosColors.DULL_BLUE_STEEL_R, CosmosColors.DULL_BLUE_STEEL_G, CosmosColors.DULL_BLUE_STEEL_B, 1.0f)
                : CosmosColors.u32(CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
        if (renameTargetKey != null && renameTargetKey.equals("sf:" + ssKey)){
            renderRenameInput(labelX, rowY, avail, startX, slugName, "sf", ssKey);
        } else if(reallyOpen) drawBoldText(labelX, labelY, slugName, labelTint);
        else {
            ImGui.setCursorPos(labelX, labelY);
            ImGui.pushStyleColor(ImGuiCol.Text, CosmosColors.SECONDARY_R, CosmosColors.SECONDARY_G, CosmosColors.SECONDARY_B, 1.0f);
            ImGui.text(slugName);
            ImGui.popStyleColor();
        }
        ExternalChange outside = workspace.outside(ssKey);
        if (outside != null) {
            String badge = outside.kind() == ExternalChange.Kind.DELETED ? "deleted outside" : "changed outside";
            float labelEndX = winPos.x + labelX+ImGui.calcTextSize(slugName).x + 8f;
            drawList.addText(labelEndX, winPos.y + labelY-scrollY, CosmosColors.u32(0.95f, 0.65f, 0.25f, 1f), badge);
        }
        ImGui.setCursorPos(startX, rowY + EditorScale.px(TREE_ROW_H) + 2f);
        float removeX1 = absX2 - TREE_REMOVE_BTN_SZ - TREE_ROW_PAD;
        boolean removeClicked = !isExporting() && renderTreeRemoveButton("##ssremove",
                removeX1-winPos.x, rowY + (EditorScale.px(TREE_ROW_H) - TREE_REMOVE_BTN_SZ) * 0.5f);

        if (removeClicked) {
            removeStarScape(starScape, ssKey);
            ImGui.popID();
            return;
        }

        ImGui.setCursorPos(startX, rowY);
        invisTreeButton("##ssclick", avail, EditorScale.px(TREE_ROW_H));
        ImGui.setCursorPos(startX, rowY+EditorScale.px(TREE_ROW_H) + 2f);
        boolean ssHov = ImGui.isItemHovered();
        if (ssHov && outside != null) outsideTooltip(outside);
        if (ssHov && ImGui.isMouseDoubleClicked(0) && systemPickHandler != null && systemPickEligible.test(starScape)) {
            systemPickHandler.accept(starScape);
        } else if (ssHov && ImGui.isMouseDoubleClicked(0) && ssHasChildren){
            expandedStarScape.put(ssKey, !expanded);
        } else if (ssHov && ImGui.isMouseClicked(0) && !ImGui.isMouseDoubleClicked(0)) {
            if (isExporting()) toggleScape(starScape, sneak);
            else handleRowClicked(ssFlashKey);
        }
        if (reallyOpen){
            float stemX = winPos.x + startX + TREE_ARROW_SZ * 0.5f;
            float stemY1 = winPos.y + rowY + EditorScale.px(TREE_ROW_H) - scrollY;
            ImGui.indent(TREE_INDENT);
            renderFolderTree(sneak, starScape, ssKey, "", stemX, stemY1, winPos, scrollY);
            ImGui.unindent(TREE_INDENT);
        }

        ImGui.popID();
    }

    private void renderFolderRow(String folderName, StarScape starScape, String ssKey, String fullPath, FolderNode node,
                                 float stemX, ImVec2 winPos, float scrollY) {
        String rowKey = ssKey + "::" + fullPath;
        boolean expanded = expandedFolder.getOrDefault(rowKey, false);

        ImGui.pushID("folderrow_" + rowKey);

        float rowY=ImGui.getCursorPosY();
        float startX = ImGui.getCursorPosX();
        float avail = ImGui.getContentRegionAvailX();

        float absX1 = winPos.x + startX;
        float absY1 = winPos.y+rowY - scrollY;
        float absX2 = absX1 + avail;
        float absY2 = absY1 + EditorScale.px(TREE_ROW_H);
        boolean hovered = ImGui.isMouseHoveringRect(absX1, absY1, absX2, absY2);
        var drawList = ImGui.getWindowDrawList();

        String folderFlashKey = "folder:" + rowKey;
        visibleRowOrder.add(folderFlashKey);
        boolean selected = isSelected(folderFlashKey);
        float[] flash = rowFlash.shake(folderFlashKey);
        float shakeX = flash != null ? flash[0] : 0f;

        int bgCol = rowFlash.fill(folderFlashKey, selected, hovered);
        float rx1 = absX1 + shakeX, rx2 = absX2 + shakeX;
        float ry1 = absY1 + TREE_ROW_SEL_MARGIN, ry2 = absY2 - TREE_ROW_SEL_MARGIN;
        TreeWidgets.rowChrome(drawList, rx1, ry1, rx2, ry2, bgCol, selected);
        if (flash != null && flash[1] > 0f)
            drawList.addRectFilled(rx1, ry1, rx2, ry2, CosmosColors.u32(0.75f, 0.15f, 0.15f, flash[1]), 4f);

        if (hovered){
            hoveredRowStarScape=starScape;
            hoveredRowPasteTargetPath=fullPath;
            hoveredRow = new HoveredRowHandle() {
                @Override public void copy() {
                    setClipboardSingle(ClipboardMode.COPY, node, folderFlashKey, starScape);
                }
                @Override public boolean canCut(){ return true; }
                @Override public void cut() {
                    setClipboardSingle(ClipboardMode.CUT, node, folderFlashKey, starScape);
                }
                @Override public boolean canDelete() { return true; }
                @Override public void delete(){ deleteFolder(starScape, fullPath, rowKey); }
                @Override public String flashKey() { return folderFlashKey; }
                @Override public String highlightKey() { return folderFlashKey; }
            };
        }
        if(!rightClickConsumedThisFrame && ImGui.isMouseClicked(1) && hovered){
            openFolderContextMenu(node, starScape, ssKey, fullPath, folderName);
            rightClickConsumedThisFrame = true;
        }

        float midY = winPos.y + rowY+EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
        TreeWidgets.stem(drawList, stemX, midY, winPos.x + startX + TREE_ROW_PAD);

        float contentX = startX + TREE_ROW_PAD+shakeX;

        boolean folderHasChildren = !node.subfolders.isEmpty() || !node.leaves.isEmpty();
        if (isExporting()) drawTick(drawList, absX2, absY1, absY2, folderTick(starScape, node));
        if(folderHasChildren) {
            renderTreeArrowButton("##fnarrow", expanded,
                    contentX, rowY + (EditorScale.px(TREE_ROW_H) - TREE_ARROW_SZ)*0.5f,
                    () -> expandedFolder.put(rowKey, !expanded));
        } else if (expanded) expandedFolder.put(rowKey, false);
        boolean effectiveExpanded = (expanded || isSearching()) && folderHasChildren;

        float folderX = contentX + TREE_ARROW_SZ+TREE_GAP;
        //System.out.println(folderX);
        TreeWidgets.folderIcon(drawList, winPos.x + folderX, winPos.y, rowY, scrollY, effectiveExpanded);
        float labelX = folderX + TREE_ICON_SZ + TREE_GAP;
        float labelY = rowY + (EditorScale.px(TREE_ROW_H) - ImGui.getFontSize())*0.5f;
        // System.out.println("labelY: " + labelY);
        String renameKey = "folder:" + rowKey;
        if (renameTargetKey != null && renameTargetKey.equals(renameKey)){
            renderRenameInput(labelX, rowY, avail, startX, folderName, "folder", rowKey);
        } else {
            TreeWidgets.folderLabel(labelX, labelY, folderName, effectiveExpanded);
            ImGui.setCursorPos(startX, rowY + EditorScale.px(TREE_ROW_H) + 2f);
        }

        float removeX1 = absX2 - TREE_REMOVE_BTN_SZ - TREE_ROW_PAD;
        boolean removeClicked = !isExporting() && renderTreeRemoveButton("##fnremove",
                removeX1 - winPos.x, rowY + (EditorScale.px(TREE_ROW_H) - TREE_REMOVE_BTN_SZ) * 0.5f);

        if (removeClicked) {
            deleteFolder(starScape, fullPath, rowKey);
            ImGui.popID();
            return;
        }

        ImGui.setCursorPos(startX, rowY);
        invisTreeButton("##fnclick", avail, EditorScale.px(TREE_ROW_H));
        ImGui.setCursorPos(startX, rowY + EditorScale.px(TREE_ROW_H)+2f);
        boolean fnItemHovered = ImGui.isItemHovered();
        if(fnItemHovered && ImGui.isMouseDoubleClicked(0) && folderHasChildren){
            expandedFolder.put(rowKey, !expanded);
        } else if(fnItemHovered && ImGui.isMouseClicked(0) && !ImGui.isMouseDoubleClicked(0)) {
            if (isExporting()) toggleFolder(starScape, node);
            else handleRowClicked(folderFlashKey);
        }

        if (effectiveExpanded) {
            float childStemX = winPos.x + startX + TREE_ARROW_SZ*0.5f;
            float childStemY1 = winPos.y+rowY + EditorScale.px(TREE_ROW_H) - scrollY;
            ImGui.indent(TREE_INDENT);
            renderFolderTree(node, starScape, ssKey, fullPath, childStemX, childStemY1, winPos, scrollY);
            ImGui.unindent(TREE_INDENT);
        }

        ImGui.popID();
    }

    private void renderFolderTree(FolderNode node, StarScape starScape, String ssKey, String curPath,
                                  float stemX, float stemY1, ImVec2 winPos, float scrollY){
        List<String> folderNames = new ArrayList<>(node.subfolders.keySet());
        List<FolderLeaf> leaves = new ArrayList<>(node.leaves);
        Collections.sort(folderNames);
        leaves.sort((first, second) -> first.displayName.compareToIgnoreCase(second.displayName));

        if (isSearching()) {
            folderNames.removeIf(folderName -> {
                FolderNode child = node.subfolders.get(folderName);
                boolean nameMatches = folderName.toLowerCase(Locale.ROOT).contains(search.query());
                return !nameMatches && !subtreeMatchesSearch(child);
            });
            leaves.removeIf(leaf -> leaf.isSystemFile ? false : !leafMatchesSearch(leaf));
        }
        if (isExporting()) {
            folderNames.removeIf(folderName -> !exportShowsFolder(starScape, node.subfolders.get(folderName)));
            leaves.removeIf(leaf -> !exportShowsLeaf(starScape, leaf));
        }
        boolean showHeader = node.starScapeDisplayName != null && exportShowsHeader(starScape);

        int total = folderNames.size() + leaves.size() + (showHeader ? 1 : 0);
        int rowsDrawn = 0;

        if (showHeader) {
            rowsDrawn++;
            float midY = winPos.y + ImGui.getCursorPosY() + EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
            renderStarScapeHeaderRow(node.starScapeDisplayName, starScape, ssKey, stemX, winPos, scrollY);
            if (rowsDrawn == total) drawTreeStem(stemX, stemY1, midY);
        }

        for (String folderName : folderNames) {
            rowsDrawn++;
            String fullPath = curPath.isEmpty() ? folderName : curPath + "/" + folderName;
            float midY = winPos.y + ImGui.getCursorPosY() + EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
            renderFolderRow(folderName, starScape, ssKey, fullPath, node.subfolders.get(folderName), stemX, winPos, scrollY);
            if (rowsDrawn == total) drawTreeStem(stemX, stemY1, midY);
        }
        for(FolderLeaf leaf : leaves){
            rowsDrawn++;
            float midY = winPos.y + ImGui.getCursorPosY()+EditorScale.px(TREE_ROW_H) * 0.5f - scrollY;
            renderLeafRow(leaf, starScape, curPath, stemX, winPos, scrollY);
            if (rowsDrawn == total) drawTreeStem(stemX, stemY1, midY);
        }

        if(total == 0) drawTreeStem(stemX, stemY1, stemY1 + 4f);
    }
}
